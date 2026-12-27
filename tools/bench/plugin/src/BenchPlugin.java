package kr.maeshil.mshl.bench;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.sun.management.OperatingSystemMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkPopulateEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Paper와 MSHL에 똑같이 넣는 측정 플러그인입니다. 공개 API만 사용합니다. */
public final class BenchPlugin extends JavaPlugin implements Listener {
    private static final int SPACING = 112;
    private final OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private final double[] ticks = new double[20_000];
    private volatile boolean recording;
    private int count;
    private final java.util.concurrent.atomic.AtomicInteger loaded = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicInteger generated = new java.util.concurrent.atomic.AtomicInteger();
    private long wallStart;
    private long cpuStart;

    /** 서버를 켠 뒤 자연 생성된 몹의 수입니다. */
    private final java.util.Map<String, Integer> spawns = new java.util.concurrent.ConcurrentSkipListMap<>();

    @EventHandler
    public void onSpawn(org.bukkit.event.entity.CreatureSpawnEvent event) {
        if (event.getSpawnReason() == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL) spawns.merge(event.getEntityType().name(), 1, Integer::sum);
    }

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void onTick(ServerTickEndEvent event) {
        if (recording && count < ticks.length) ticks[count++] = event.getTickDuration();
    }

    @EventHandler
    public void onLoad(ChunkLoadEvent event) {
        if (recording) loaded.incrementAndGet();
    }

    @EventHandler
    public void onPopulate(ChunkPopulateEvent event) {
        if (recording) generated.incrementAndGet();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        World world = Bukkit.getWorlds().getFirst();
        switch (args[0]) {
            case "pregen" -> pregen(world);
            case "gen" -> generate(world, args[1], Integer.parseInt(args[2]), Integer.parseInt(args[3]));
            case "crowd" -> crowd(world);
            case "scene" -> scene(world, args[1]);
            case "start" -> {
                count = 0; loaded.set(0); generated.set(0);
                wallStart = System.nanoTime();
                cpuStart = os.getProcessCpuTime();
                recording = true;
            }
            case "stop" -> { stop(world, args[1]); getLogger().info("SPAWNS " + args[1] + " total=" + spawns.values().stream().mapToInt(Integer::intValue).sum() + " " + spawns); }
            case "chaos" -> new Chaos(this, world).start();
            case "check" -> Chaos.check(this);
            default -> { return false; }
        }
        return true;
    }

    private void pregen(World world) {
        List<java.util.concurrent.CompletableFuture<Chunk>> all = new ArrayList<>();
        for (int x = -28; x <= 28; x++) for (int z = -25; z <= 25; z++) all.add(world.getChunkAtAsync(x, z));
        java.util.concurrent.CompletableFuture.allOf(all.toArray(java.util.concurrent.CompletableFuture[]::new))
            .thenRun(() -> getLogger().info("PREGEN DONE " + all.size()));
    }

    /** 새 지역의 청크를 한 변이 size인 정사각형만큼 끝까지 만드는 시간을 잽니다. */
    private void generate(World world, String name, int startX, int size) {
        count = 0; loaded.set(0); generated.set(0);
        wallStart = System.nanoTime();
        cpuStart = os.getProcessCpuTime();
        recording = true;
        List<java.util.concurrent.CompletableFuture<Chunk>> all = new ArrayList<>();
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) all.add(world.getChunkAtAsync(startX + x, z));
        java.util.concurrent.CompletableFuture.allOf(all.toArray(java.util.concurrent.CompletableFuture[]::new))
            .thenRun(() -> stop(world, name));
    }

    /** 접속한 모든 봇을 미리 만든 지역에 고르게 놓습니다. 봇이 도는 원에서 가장 높은 땅보다 조금 위에 둡니다. */
    private void crowd(World world) {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        int columns = (int) Math.ceil(Math.sqrt(players.size() * 1.25)), rows = (int) Math.ceil(players.size() / (double) columns);
        for (int i = 0; i < players.size(); i++) {
            double x = -260 + 520.0 * (i % columns + .5) / columns, z = -220 + 440.0 * (i / columns + .5) / rows;
            int y = 0;
            for (int k = 0; k < 32; k++) {
                double a = Math.PI * 2 * k / 32;
                y = Math.max(y, world.getHighestBlockYAt((int) (x + Math.cos(a) * 20 - 20), (int) (z + Math.sin(a) * 20)));
            }
            players.get(i).teleportAsync(new Location(world, x, y + 6, z));
        }
        getLogger().info("CROWD players=" + players.size());
    }

    /** 지역별로 스레드를 나누는 서버에서도 같은 코드가 돌도록 지역 스케줄러를 사용합니다. Paper와 MSHL에서는 메인 스레드에서 실행됩니다. */
    private void scene(World world, String name) {
        for (Chunk chunk : world.getLoadedChunks())
            Bukkit.getRegionScheduler().execute(this, world, chunk.getX(), chunk.getZ(), () -> {
                for (Entity entity : chunk.getEntities()) if (!(entity instanceof Player)) entity.remove();
            });
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        for (int i = 0; i < players.size(); i++) {
            double angle = Math.PI * 2 * i / players.size();
            Location to = switch (name) {
                case "roam", "farms" -> new Location(world, (i % 5 - 2) * SPACING, name.equals("roam") ? 160 : 206, (i / 5 - 1.5) * SPACING);
                case "farm" -> new Location(world, Math.cos(angle) * 10, 206, Math.sin(angle) * 10);
                default -> new Location(world, Math.cos(angle) * 3000, 160, Math.sin(angle) * 3000);
            };
            players.get(i).teleportAsync(to);
        }
        getLogger().info("SCENE " + name + " players=" + players.size());
        // 도착한 곳의 청크가 준비된 뒤에 농장을 만듭니다.
        Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> {
            if (name.equals("farm")) buildFarm(world, 0, 0, 24, 1000);
            if (name.equals("farms"))
                for (int i = 0; i < 20; i++) buildFarm(world, (i % 5 - 2) * SPACING, (int) ((i / 5 - 1.5) * SPACING), 7, 50);
        }, 60L);
    }

    private void buildFarm(World world, int cx, int cz, int radius, int mobs) {
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            int bx = cx + x, bz = cz + z;
            boolean wall = Math.abs(x) == radius || Math.abs(z) == radius;
            Bukkit.getRegionScheduler().execute(this, world, bx >> 4, bz >> 4, () -> {
                world.getBlockAt(bx, 200, bz).setType(Material.GRASS_BLOCK, false);
                if (wall) for (int y = 201; y <= 203; y++) world.getBlockAt(bx, y, bz).setType(Material.GLASS, false);
            });
        }
        List<Class<? extends LivingEntity>> types = List.of(Cow.class, Sheep.class, Pig.class, Villager.class);
        int side = 2 * radius - 7, perRow = (int) Math.ceil(Math.sqrt(mobs));
        for (int i = 0; i < mobs; i++) {
            Class<? extends LivingEntity> type = types.get(i % types.size());
            Location at = new Location(world, cx - side / 2.0 + (i % perRow) * (double) side / perRow, 201,
                cz - side / 2.0 + (i / perRow) * (double) side / perRow);
            Bukkit.getRegionScheduler().execute(this, at, () -> world.spawn(at, type, e -> e.setRemoveWhenFarAway(false)));
        }
    }

    private void stop(World world, String name) {
        recording = false;
        double seconds = (System.nanoTime() - wallStart) / 1e9;
        double cores = (os.getProcessCpuTime() - cpuStart) / 1e9 / seconds;
        double[] t = Arrays.copyOf(ticks, count);
        Arrays.sort(t);
        double avg = Arrays.stream(t).average().orElse(0);
        getLogger().info(String.format(Locale.ROOT,
            "RESULT {\"scene\":\"%s\",\"seconds\":%.1f,\"tps\":%.2f,\"mspt_avg\":%.2f,\"mspt_p50\":%.2f,\"mspt_p95\":%.2f,\"mspt_p99\":%.2f,\"mspt_max\":%.2f,\"chunks_loaded\":%d,\"chunks_generated\":%d,\"cpu_cores\":%.2f,\"entities\":%d,\"players\":%d}",
            name, seconds, count / seconds, avg, at(t, .5), at(t, .95), at(t, .99), at(t, 1), loaded.get(), generated.get(), cores,
            world.getEntityCount(), Bukkit.getOnlinePlayers().size()));
    }

    private static double at(double[] sorted, double q) {
        return sorted.length == 0 ? 0 : sorted[Math.min(sorted.length - 1, (int) (sorted.length * q))];
    }
}
