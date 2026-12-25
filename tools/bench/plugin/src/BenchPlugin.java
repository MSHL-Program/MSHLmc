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
    private boolean recording;
    private int count;
    private int loaded;
    private int generated;
    private long wallStart;
    private long cpuStart;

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
        if (recording) loaded++;
    }

    @EventHandler
    public void onPopulate(ChunkPopulateEvent event) {
        if (recording) generated++;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        World world = Bukkit.getWorlds().getFirst();
        switch (args[0]) {
            case "pregen" -> pregen(world);
            case "gen" -> generate(world, args[1], Integer.parseInt(args[2]), Integer.parseInt(args[3]));
            case "scene" -> scene(world, args[1]);
            case "start" -> {
                count = loaded = generated = 0;
                wallStart = System.nanoTime();
                cpuStart = os.getProcessCpuTime();
                recording = true;
            }
            case "stop" -> stop(world, args[1]);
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
        count = loaded = generated = 0;
        wallStart = System.nanoTime();
        cpuStart = os.getProcessCpuTime();
        recording = true;
        List<java.util.concurrent.CompletableFuture<Chunk>> all = new ArrayList<>();
        for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) all.add(world.getChunkAtAsync(startX + x, z));
        java.util.concurrent.CompletableFuture.allOf(all.toArray(java.util.concurrent.CompletableFuture[]::new))
            .thenRun(() -> stop(world, name));
    }

    private void scene(World world, String name) {
        world.setTime(6000);
        world.getEntities().stream().filter(e -> !(e instanceof Player)).forEach(Entity::remove);
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        if (name.equals("farm")) buildFarm(world);
        for (int i = 0; i < players.size(); i++) {
            double angle = Math.PI * 2 * i / players.size();
            Location to = switch (name) {
                case "roam" -> new Location(world, (i % 5 - 2) * SPACING, 160, (i / 5 - 1.5) * SPACING);
                case "farm" -> new Location(world, Math.cos(angle) * 10, 206, Math.sin(angle) * 10);
                default -> new Location(world, Math.cos(angle) * 3000, 160, Math.sin(angle) * 3000);
            };
            players.get(i).teleportAsync(to);
        }
        getLogger().info("SCENE " + name + " players=" + players.size());
    }

    private void buildFarm(World world) {
        for (int x = -24; x <= 24; x++) for (int z = -24; z <= 24; z++) {
            world.getBlockAt(x, 200, z).setType(Material.GRASS_BLOCK, false);
            if (Math.abs(x) == 24 || Math.abs(z) == 24)
                for (int y = 201; y <= 203; y++) world.getBlockAt(x, y, z).setType(Material.GLASS, false);
        }
        List<Class<? extends LivingEntity>> types = List.of(Cow.class, Sheep.class, Pig.class, Villager.class);
        for (int i = 0; i < 1000; i++) {
            Location at = new Location(world, i % 40 - 19.5, 201, (i / 40) * 1.6 - 19.5);
            world.spawn(at, types.get(i % types.size()), e -> e.setRemoveWhenFarAway(false));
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
            name, seconds, count / seconds, avg, at(t, .5), at(t, .95), at(t, .99), at(t, 1), loaded, generated, cores,
            world.getEntityCount(), Bukkit.getOnlinePlayers().size()));
    }

    private static double at(double[] sorted, double q) {
        return sorted.length == 0 ? 0 : sorted[Math.min(sorted.length - 1, (int) (sorted.length * q))];
    }
}
