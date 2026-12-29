package kr.maeshil.mshl.bench;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 스레드 오류를 찾는 시험입니다. 전투, 폭발, 번식을 계속 일으키고, 이벤트 안에서 먼 곳의 월드까지 바꿉니다. 성능 측정에는 쓰지 않습니다. */
final class Chaos {
    private static final EntityType[] MOBS = {
        EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.ENDERMAN, EntityType.SLIME, EntityType.WITCH,
        EntityType.BLAZE, EntityType.PIGLIN, EntityType.HOGLIN, EntityType.ZOMBIFIED_PIGLIN, EntityType.PHANTOM, EntityType.DROWNED, EntityType.GUARDIAN,
        EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM, EntityType.VILLAGER, EntityType.WOLF, EntityType.CAT, EntityType.FOX, EntityType.BEE, EntityType.CHICKEN,
        EntityType.COW, EntityType.SHEEP, EntityType.RABBIT, EntityType.TURTLE, EntityType.GOAT, EntityType.FROG, EntityType.AXOLOTL, EntityType.HORSE,
        EntityType.SHULKER, EntityType.VEX, EntityType.BREEZE, EntityType.ZOGLIN, EntityType.PILLAGER, EntityType.BOGGED, EntityType.CAMEL, EntityType.BAT
    };
    private final JavaPlugin plugin;
    private final World world;
    private final Thread main = Thread.currentThread();
    private final Random random = new Random(1);
    private final Map<String, Integer> events = new TreeMap<>();
    private boolean inside;

    Chaos(JavaPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    private final List<Listener> listeners = new ArrayList<>();
    private int cap = 1800, minutes;

    private void listen() {
        List<Class<? extends Event>> types = List.of(EntityDamageEvent.class, EntityDeathEvent.class, EntityTargetEvent.class, CreatureSpawnEvent.class,
            EntityChangeBlockEvent.class, EntityExplodeEvent.class, EntityTeleportEvent.class, EntityCombustEvent.class, EntityShootBowEvent.class,
            ProjectileLaunchEvent.class, EntityBreedEvent.class, EntityPickupItemEvent.class, EntityInteractEvent.class, EntityRemoveEvent.class,
            EntityPotionEffectEvent.class, EntityRegainHealthEvent.class, EntityTransformEvent.class, EntityEnterBlockEvent.class, EntityDropItemEvent.class,
            com.destroystokyo.paper.event.entity.EntityPathfindEvent.class, com.destroystokyo.paper.event.entity.EntityJumpEvent.class,
            com.destroystokyo.paper.event.entity.CreeperIgniteEvent.class, org.bukkit.event.world.GenericGameEvent.class, org.bukkit.event.block.BlockPhysicsEvent.class);
        for (Class<? extends Event> type : types) {
            Listener listener = new Listener() {};
            listeners.add(listener);
            Bukkit.getPluginManager().registerEvent(type, listener, EventPriority.NORMAL, (ignored, event) -> on(event), plugin);
        }
    }

    /** 오래 켜 두는 시험입니다. 봇을 세 월드에 나누고, 2분마다 이벤트를 듣거나 듣지 않으며, 1분마다 상태를 기록합니다. */
    void soak() {
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        players.sort(Comparator.comparing(Player::getName));
        List<World> worlds = Bukkit.getWorlds();
        for (int i = 8; i < players.size(); i++) {
            World to = worlds.get(i < 14 ? 1 : 2);
            double x = i < 14 ? (i % 3 - 1) * 112 : (i % 3 - 1) * 56, z = i < 14 ? (i / 3 - 3) * 112 : (i / 3 - 5) * 56;
            players.get(i).teleport(new Location(to, x, i < 14 ? 131 : Math.max(to.getHighestBlockYAt((int) x, (int) z), 60) + 5, z));
        }
        cap = 450;
        Bukkit.getPluginManager().registerEvent(org.bukkit.event.entity.PlayerDeathEvent.class, new Listener() {}, EventPriority.NORMAL, (ignored, event) -> {
            if (!(event instanceof org.bukkit.event.entity.PlayerDeathEvent death)) return; // EntityDeathEvent와 같은 목록을 씁니다.
            Player player = death.getEntity();
            Location at = player.getLocation();
            at.setY(Math.max(at.getY(), 131));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                player.spigot().respawn();
                player.teleport(at);
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 4));
            }, 5);
        }, plugin);
        start();
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            minutes++;
            check(plugin);
            System.gc();
            Runtime runtime = Runtime.getRuntime();
            plugin.getLogger().info("SOAK minute=" + minutes + " tick=" + Bukkit.getCurrentTick() + " heapMB=" + (runtime.totalMemory() - runtime.freeMemory() >> 20)
                + " threads=" + Thread.activeCount() + " mobs=" + worlds.stream().map(w -> w.getLivingEntities().size()).toList()
                + " players=" + worlds.stream().map(w -> w.getPlayers().size()).toList() + " listening=" + !listeners.isEmpty() + " events=" + events.values().stream().mapToInt(Integer::intValue).sum());
            // 쌓이는 엔티티의 종류와 가장 오래된 아이템의 나이(틱)를 기록합니다.
            Map<EntityType, Integer> types = new TreeMap<>();
            int oldest = 0;
            for (World each : worlds) for (Entity entity : each.getEntities()) {
                if (!(entity instanceof LivingEntity)) types.merge(entity.getType(), 1, Integer::sum);
                if (entity instanceof Item) oldest = Math.max(oldest, entity.getTicksLived());
            }
            plugin.getLogger().info("SOAK TYPES " + types + " oldestItem=" + oldest);
            worlds.getFirst().setTime(minutes % 4 < 2 ? 18000 : 6000);
            if (minutes % 2 == 0) {
                if (listeners.isEmpty()) listen();
                else { listeners.forEach(HandlerList::unregisterAll); listeners.clear(); }
            }
        }, 1200, 1200);
    }

    void start() {
        listen();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setGameMode(GameMode.SURVIVAL);
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, PotionEffect.INFINITE_DURATION, 4));
        }
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                World world = player.getWorld();
                for (int i = 0; i < 4 && world.getLivingEntities().size() < cap; i++) {
                    Location at = player.getLocation().add(random.nextInt(24) - 12, 2, random.nextInt(24) - 12);
                    Entity entity = world.spawnEntity(at, MOBS[random.nextInt(MOBS.length)]);
                    if (entity instanceof Animals animal && random.nextBoolean()) {
                        animal.setLoveModeTicks(600);
                        ((Animals) world.spawnEntity(at, animal.getType())).setLoveModeTicks(600);
                    }
                }
            }
        }, 20, 20);
        plugin.getLogger().info("CHAOS START");
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.getLogger().info("CHAOS EVENTS " + events), 20 * 40);
    }

    private void on(Event event) {
        if (Thread.currentThread() != main) {
            plugin.getLogger().severe("CHAOS WRONG THREAD " + event.getEventName() + " " + Thread.currentThread().getName());
            return;
        }
        events.merge(event.getEventName(), 1, Integer::sum);
        if (inside || event instanceof org.bukkit.event.block.BlockPhysicsEvent || random.nextInt(60) != 0) return;
        inside = true; // 플러그인이 이벤트 안에서 먼 곳을 바꾸는 경우를 흉내 냅니다.
        try {
            List<LivingEntity> all = Bukkit.getWorlds().get(random.nextInt(3)).getLivingEntities();
            if (all.isEmpty()) all = world.getLivingEntities();
            LivingEntity far = all.get(random.nextInt(all.size()));
            LivingEntity other = all.get(random.nextInt(all.size()));
            if (far instanceof Player || !far.isValid()) return;
            switch (random.nextInt(6)) {
                case 0 -> far.remove();
                case 1 -> far.teleport(other);
                case 2 -> far.damage(3, other);
                case 4 -> { // 지금 처리하고 있는 몹을 먼 곳으로 옮깁니다.
                    if (event instanceof EntityEvent own && own.getEntity() instanceof Mob mob && mob.isValid()) mob.teleport(other);
                }
                case 3 -> far.getLocation().getBlock().setType(random.nextBoolean() ? Material.AIR : Material.COBWEB);
                default -> far.getNearbyEntities(16, 16, 16).forEach(near -> near.setVelocity(new org.bukkit.util.Vector(0, 0.3, 0)));
            }
        } finally {
            inside = false;
        }
    }

    /** 월드의 엔티티 목록과 청크별 목록이 서로 맞는지 확인합니다. */
    static void check(JavaPlugin plugin) {
        int total = 0, wrong = 0;
        for (World world : Bukkit.getWorlds()) {
            Map<UUID, Integer> inChunks = new HashMap<>();
            for (Chunk chunk : world.getLoadedChunks()) {
                for (Entity entity : chunk.getEntities()) {
                    inChunks.merge(entity.getUniqueId(), 1, Integer::sum);
                    Location at = entity.getLocation();
                    if (at.getBlockX() >> 4 != chunk.getX() || at.getBlockZ() >> 4 != chunk.getZ()) wrong++;
                }
            }
            Set<UUID> listed = new HashSet<>();
            for (Entity entity : world.getEntities()) {
                total++;
                if (!listed.add(entity.getUniqueId()) || inChunks.getOrDefault(entity.getUniqueId(), 0) != 1 || world.getEntity(entity.getUniqueId()) != entity) wrong++;
            }
            if (!listed.equals(inChunks.keySet())) wrong++;
        }
        plugin.getLogger().info("INTEGRITY entities=" + total + " wrong=" + wrong);
    }
}
