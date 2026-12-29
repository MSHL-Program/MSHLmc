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
    private static final int BLOCK = 40;
    private java.lang.reflect.Field toggled; // 측정하는 동안 껐다 켤 설정
    private final boolean[] toggledOn = new boolean[20_000];
    private boolean firstOn;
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

    private final Pauses pauses = new Pauses();

    @EventHandler
    public void onTickStart(com.destroystokyo.paper.event.server.ServerTickStartEvent event) {
        pauses.start();
    }

    @EventHandler
    public void onTick(ServerTickEndEvent event) {
        if (recording && count < ticks.length) { pauses.tick(count, event.getTickDuration()); ticks[count++] = event.getTickDuration(); }
        if (recording && toggled != null && count % BLOCK == 0) toggle();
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
            case "toggle" -> {
                try {
                    toggled = Class.forName(args[1]).getField("enabled");
                } catch (ReflectiveOperationException e) {
                    getLogger().warning("ERROR " + e);
                }
            }
            case "crowd" -> crowd(world);
            case "fight" -> fight(world);
            case "fly" -> fly(world);
            case "worlds" -> createWorlds(args.length > 1);
            case "scene" -> scene(world, args[1]);
            case "start" -> {
                count = 0; loaded.set(0); generated.set(0);
                wallStart = System.nanoTime();
                cpuStart = os.getProcessCpuTime();
                if (toggled != null) toggle();
                recording = true;
            }
            case "stop" -> { stop(world, args[1]); getLogger().info("SPAWNS " + args[1] + " total=" + spawns.values().stream().mapToInt(Integer::intValue).sum() + " " + spawns); }
            case "chaos" -> new Chaos(this, world).start();
            case "soak" -> new Chaos(this, world).soak();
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

    /** 미리 만든 지역의 높은 곳에 봇을 흩어 놓습니다. 봇은 x축을 따라 초당 20블록으로 오갑니다(crowd.js의 fly). */
    private void fly(World world) {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        for (int i = 0; i < players.size(); i++)
            players.get(i).teleportAsync(new Location(world, -290 + 580.0 * (i * 7 % players.size()) / players.size(), 170, -240 + 480.0 * i / players.size()));
        getLogger().info("CROWD fly players=" + players.size());
    }

    /** 접속한 모든 봇을 미리 만든 지역에 고르게 놓습니다. 봇이 도는 원에서 가장 높은 땅보다 조금 위에 둡니다. */
    /** 모두 한곳에 모여 서로와 몹을 때리고, 1초에 4번 엔드 수정만 한 폭발이 일어납니다. */
    private void fight(World world) {
        java.util.Random random = new java.util.Random(42);
        for (int x = -28; x <= 28; x++) for (int z = -28; z <= 28; z++) {
            world.getBlockAt(x, 200, z).setType(Material.OBSIDIAN, false);
            for (int y = 201; y <= 204; y++) world.getBlockAt(x, y, z).setType(Math.max(Math.abs(x), Math.abs(z)) == 28 ? Material.OBSIDIAN : Material.AIR, false);
        }
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        int side = (int) Math.ceil(Math.sqrt(players.size()));
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            player.setGameMode(GameMode.SURVIVAL);
            player.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(Material.DIAMOND_SWORD));
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.RESISTANCE, -1, 3));
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.REGENERATION, -1, 5));
            player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SATURATION, -1, 0));
            player.teleportAsync(new Location(world, -17 + 40.0 * (i % side + .5) / side, 201, -20 + 40.0 * (i / side + .5) / side));
        }
        EntityType[] types = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.HUSK};
        List<Entity> mobs = new ArrayList<>();
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            mobs.removeIf(mob -> !mob.isValid());
            while (mobs.size() < 150) mobs.add(world.spawnEntity(new Location(world, random.nextInt(50) - 25, 201, random.nextInt(50) - 25), types[random.nextInt(types.length)]));
        }, 60, 20);
        Bukkit.getScheduler().runTaskTimer(this, () -> world.createExplosion(new Location(world, random.nextInt(44) - 22, 201.5, random.nextInt(44) - 22), 6F, false, true), 80, 5);
        getLogger().info("CROWD fight players=" + players.size());
    }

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
    private final List<World> worlds = new ArrayList<>();

    /**
     * 지형이 같은 월드 네 개를 만듭니다. worldfarms와 worldfarm 장면은 봇과 몹을 네 월드에 똑같이 나눕니다.
     * "bench worlds gen"은 청크까지 미리 만듭니다. 만든 월드를 복사해 두고 비교할 서버마다 똑같이 씁니다.
     */
    private void createWorlds(boolean generate) {
        for (int i = 1; i <= 4; i++) {
            World world = new org.bukkit.WorldCreator("bench" + i).seed(7).createWorld();
            world.setTime(6000);
            worlds.add(world);
        }
        if (!generate) return;
        List<java.util.concurrent.CompletableFuture<Chunk>> all = new ArrayList<>();
        for (World world : worlds) for (int x = -45; x <= 45; x++) for (int z = -14; z <= 14; z++) all.add(world.getChunkAtAsync(x, z));
        java.util.concurrent.CompletableFuture.allOf(all.toArray(java.util.concurrent.CompletableFuture[]::new))
            .thenRun(() -> getLogger().info("WORLDS " + worlds.size() + " chunks=" + all.size()));
    }

    private void worldScene(String name) {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        boolean spread = name.equals("worldfarms");
        for (int i = 0; i < players.size(); i++) {
            double angle = Math.PI * 2 * i / players.size();
            players.get(i).teleportAsync(new Location(worlds.get(i % worlds.size()), spread ? (i / worlds.size() - 2) * SPACING : Math.cos(angle) * 6, 206, spread ? 0 : Math.sin(angle) * 6));
        }
        getLogger().info("SCENE " + name + " players=" + players.size());
        Bukkit.getScheduler().runTaskLater(this, () -> {
            for (World world : worlds) {
                for (Entity entity : world.getEntities()) if (!(entity instanceof Player)) entity.remove();
                if (spread) for (int i = -2; i <= 2; i++) buildFarm(world, i * SPACING, 0, 7, 50);
                else buildFarm(world, 0, 0, 14, 250);
            }
        }, 60L);
    }

    private void scene(World world, String name) {
        if (name.startsWith("world")) { worldScene(name); return; }
        for (Chunk chunk : world.getLoadedChunks())
            Bukkit.getRegionScheduler().execute(this, world, chunk.getX(), chunk.getZ(), () -> {
                for (Entity entity : chunk.getEntities()) if (!(entity instanceof Player)) entity.remove();
            });
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        for (int i = 0; i < players.size(); i++) {
            double angle = Math.PI * 2 * i / players.size();
            Location to = switch (name) {
                case "roam", "farms", "factory", "growth" -> new Location(world, (i % 5 - 2) * SPACING, name.equals("roam") || name.equals("growth") ? 160 : 206, (i / 5 - 1.5) * SPACING);
                case "flip" -> new Location(world, i % 5 - 2, 222, i / 5 - 2);
                case "farm" -> new Location(world, Math.cos(angle) * 10, 206, Math.sin(angle) * 10);
                default -> new Location(world, Math.cos(angle) * 3000, 160, Math.sin(angle) * 3000);
            };
            players.get(i).teleportAsync(to);
        }
        getLogger().info("SCENE " + name + " players=" + players.size());
        // 도착한 곳의 청크가 준비된 뒤에 농장을 만듭니다.
        Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> {
            if (name.equals("growth")) new Growth(this, world).start();
            if (name.equals("flip")) new Flip(this, world).start();
            if (name.equals("farm")) buildFarm(world, 0, 0, 24, 1000);
            if (name.equals("factory"))
                for (int i = 0; i < 20; i++) buildFactory(world, (i % 5 - 2) * SPACING, (int) ((i / 5 - 1.5) * SPACING));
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

    private final List<org.bukkit.block.Block> pistons = new ArrayList<>(), outputs = new ArrayList<>();

    /** 자동화 공장입니다. 서로 이어진 호퍼 고리 48칸, 상자를 비우는 호퍼 12칸, 4틱마다 움직이는 피스톤 20개, 바닥에 쌓인 아이템 60묶음을 만듭니다. */
    private void buildFactory(World world, int cx, int cz) {
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) world.getBlockAt(cx + x, 200, cz + z).setType(Material.SMOOTH_STONE, false);
        // 호퍼 고리
        int side = 12;
        for (int i = 0; i < side * 4; i++) {
            int edge = i / side, k = i % side;
            int x = switch (edge) { case 0 -> k; case 1 -> side; case 2 -> side - k; default -> 0; } - 6;
            int z = switch (edge) { case 0 -> 0; case 1 -> k; case 2 -> side; default -> side - k; } - 6;
            var hopper = (org.bukkit.block.data.type.Hopper) Material.HOPPER.createBlockData();
            hopper.setFacing(new org.bukkit.block.BlockFace[] {org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.NORTH}[edge]);
            var block = world.getBlockAt(cx + x, 201, cz + z);
            block.setBlockData(hopper, false);
            ((org.bukkit.block.Hopper) block.getState()).getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.SUGAR_CANE, 20));
        }
        // 상자에서 상자로 옮기는 호퍼
        for (int i = 0; i < 12; i++) {
            var output = world.getBlockAt(cx - 12 + i * 2, 201, cz + 10);
            output.setType(Material.BARREL, false);
            outputs.add(output);
            var hopper = world.getBlockAt(cx - 12 + i * 2, 202, cz + 10);
            hopper.setType(Material.HOPPER, false);
            var barrel = world.getBlockAt(cx - 12 + i * 2, 203, cz + 10);
            barrel.setType(Material.BARREL, false);
            for (int slot = 0; slot < 27; slot++) ((org.bukkit.block.Barrel) barrel.getState()).getInventory().setItem(slot, new org.bukkit.inventory.ItemStack(Material.PUMPKIN, 64));
        }
        // 마주 보는 관측기 두 개가 만드는 회로와 피스톤
        for (int x = 2; x <= 11; x++) {
            world.getBlockAt(cx + x - 6, 201, cz).setType(Material.STONE, false);
            for (int z = -1; z <= 1; z += 2) {
                var piston = (org.bukkit.block.data.type.Piston) Material.PISTON.createBlockData();
                piston.setFacing(org.bukkit.block.BlockFace.UP);
                var block = world.getBlockAt(cx + x - 6, 201, cz + z);
                block.setBlockData(piston, false);
                pistons.add(block);
            }
        }
        for (int x = 2; x <= 11; x++) world.getBlockAt(cx + x - 6, 202, cz).setType(Material.REDSTONE_WIRE, true);
        for (int x = 0; x <= 1; x++) {
            world.getBlockAt(cx + x - 6, 201, cz).setType(Material.STONE, false);
            var observer = (org.bukkit.block.data.type.Observer) Material.OBSERVER.createBlockData();
            observer.setFacing(x == 0 ? org.bukkit.block.BlockFace.EAST : org.bukkit.block.BlockFace.WEST);
            world.getBlockAt(cx + x - 6, 202, cz).setBlockData(observer, true);
        }
        // 바닥에 쌓인 아이템. 종류가 달라 합쳐지지 않습니다.
        List<Material> items = Arrays.stream(Material.values()).filter(m -> m.isItem() && !m.isLegacy() && !m.isAir()).limit(60).toList();
        for (int i = 0; i < 60; i++) {
            Item item = world.dropItem(new Location(world, cx - 4 + i % 10 * 0.8, 201.2, cz - 11 + i / 10 * 0.6), new org.bukkit.inventory.ItemStack(items.get(i), 16));
            item.setVelocity(new org.bukkit.util.Vector());
            item.setUnlimitedLifetime(true);
        }
    }

    private int outputItems() {
        int sum = 0;
        for (var block : outputs)
            if (block.getState(false) instanceof org.bukkit.block.Barrel barrel)
                for (var item : barrel.getInventory().getContents()) if (item != null) sum += item.getAmount();
        return sum;
    }

    /** 공장이 실제로 돌고 있는지 12틱 동안 확인합니다. */
    private void checkFactory() {
        int[] moved = new int[pistons.size()];
        boolean[] last = new boolean[pistons.size()];
        int before = outputItems();
        Bukkit.getScheduler().runTaskTimer(this, new java.util.function.Consumer<>() {
            int tick;
            @Override public void accept(org.bukkit.scheduler.BukkitTask task) {
                for (int i = 0; i < moved.length; i++) {
                    boolean out = pistons.get(i).getBlockData() instanceof org.bukkit.block.data.type.Piston p && p.isExtended();
                    if (tick > 0 && out != last[i]) moved[i]++;
                    last[i] = out;
                }
                if (++tick > 12) {
                    task.cancel();
                    getLogger().info("FACTORY pistons=" + Arrays.stream(moved).filter(n -> n > 0).count() + "/" + moved.length + " moves=" + Arrays.stream(moved).sum()
                        + " hoppers=" + outputs.size() + " hopperItems=" + (outputItems() - before)
                        + " items=" + Bukkit.getWorlds().getFirst().getEntitiesByClass(Item.class).size());
                }
            }
        }, 1, 1);
    }

    /** 켠 40틱과 끈 40틱을 한 묶음으로 번갈아 잽니다. 주기적으로 도는 작업이 한쪽에 몰리지 않도록 묶음마다 순서를 무작위로 정합니다. */
    private void toggle() {
        int block = count / BLOCK;
        if (block % 2 == 0) firstOn = java.util.concurrent.ThreadLocalRandom.current().nextBoolean();
        boolean on = (block % 2 == 0) == firstOn;
        if (block < toggledOn.length) toggledOn[block] = on;
        try {
            toggled.setBoolean(null, on);
        } catch (ReflectiveOperationException e) {
            getLogger().warning("ERROR " + e);
        }
    }

    private void compareToggled(String name) {
        double sumOn = 0, sumOff = 0, sum = 0, squares = 0;
        int pairs = count / BLOCK / 2, faster = 0;
        for (int p = 0; p < pairs; p++) {
            double[] mean = new double[2];
            for (int b = 0; b < 2; b++) for (int i = 0; i < BLOCK; i++) mean[toggledOn[p * 2 + b] ? 1 : 0] += ticks[(p * 2 + b) * BLOCK + i] / BLOCK;
            double saved = mean[0] - mean[1];
            sumOff += mean[0]; sumOn += mean[1]; sum += saved; squares += saved * saved;
            if (saved > 0) faster++;
        }
        double saved = sum / pairs;
        getLogger().info(String.format(java.util.Locale.ROOT, "TOGGLE %s pairs=%d off=%.2fms on=%.2fms saved=%.2fms error=%.2fms faster=%d/%d", name, pairs, sumOff / pairs, sumOn / pairs, saved,
            Math.sqrt((squares / pairs - saved * saved) / Math.max(1, pairs - 1)), faster, pairs));
    }

    private void stop(World world, String name) {
        if (name.equals("factory")) checkFactory();
        recording = false;
        double seconds = (System.nanoTime() - wallStart) / 1e9;
        double cores = (os.getProcessCpuTime() - cpuStart) / 1e9 / seconds;
        if (toggled != null) compareToggled(name);
        getLogger().info("PAUSES " + name + " " + pauses.report(count));
        double[] t = Arrays.copyOf(ticks, count);
        Arrays.sort(t);
        double avg = Arrays.stream(t).average().orElse(0);
        getLogger().info(String.format(Locale.ROOT,
            "RESULT {\"scene\":\"%s\",\"seconds\":%.1f,\"tps\":%.2f,\"mspt_avg\":%.2f,\"mspt_p50\":%.2f,\"mspt_p95\":%.2f,\"mspt_p99\":%.2f,\"mspt_max\":%.2f,\"over50\":%d,\"chunks_loaded\":%d,\"chunks_generated\":%d,\"cpu_cores\":%.2f,\"entities\":%d,\"players\":%d}",
            name, seconds, count / seconds, avg, at(t, .5), at(t, .95), at(t, .99), at(t, 1), Arrays.stream(t).filter(v -> v > 50).count(), loaded.get(), generated.get(), cores,
            Bukkit.getWorlds().stream().mapToInt(World::getEntityCount).sum(), Bukkit.getOnlinePlayers().size()));
    }

    private static double at(double[] sorted, double q) {
        return sorted.length == 0 ? 0 : sorted[Math.min(sorted.length - 1, (int) (sorted.length * q))];
    }
}
