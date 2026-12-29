package kr.maeshil.mshl.bench;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 무작위 블록 틱이 바닐라와 같은 횟수로 일어나는지 봅니다. 작물이 자라고, 잔디가 번지고, 물이 얼고, 눈이 쌓이는 횟수를 종류별로 셉니다.
 * 이벤트를 모두 취소해서 월드가 바뀌지 않으므로, 기능을 켜고 끈 두 서버의 횟수를 그대로 비교할 수 있습니다.
 */
final class Growth {
    private static final int TICKS = 600, WAIT = 300, SPEED = 200;
    private final JavaPlugin plugin;
    private final World world;
    private final Map<String, Integer> counts = new TreeMap<>();
    private final Thread main = Thread.currentThread();
    private boolean counting;

    Growth(JavaPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    void start() {
        world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setTime(6000);
        world.setStorm(true);
        for (int x = -32; x < 32; x++) for (int z = -32; z < 32; z++) {
            for (int y = 200; y < 204; y++) world.setBiome(x, y, z, Biome.SNOWY_PLAINS);
            world.getBlockAt(x, 200, z).setType(Material.STONE, false);
            // 밀, 가장자리에 돌이 있는 물, 흙이 섞인 잔디
            Material ground = x < 0 ? Material.FARMLAND : z < 0 ? (x % 2 == 0 ? Material.WATER : Material.STONE) : (x + z) % 2 == 0 ? Material.GRASS_BLOCK : Material.DIRT;
            world.getBlockAt(x, 201, z).setType(ground, false);
            if (x < 0) world.getBlockAt(x, 202, z).setType(z < 0 ? Material.WHEAT : Material.CARROTS, false);
        }
        for (Class<? extends Event> type : List.<Class<? extends Event>>of(BlockGrowEvent.class, BlockSpreadEvent.class, BlockFormEvent.class, BlockFadeEvent.class, MoistureChangeEvent.class, LeavesDecayEvent.class))
            Bukkit.getPluginManager().registerEvent(type, new Listener() {}, EventPriority.LOWEST, (ignored, event) -> on(event), plugin);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            counting = true;
            world.setGameRule(GameRule.RANDOM_TICK_SPEED, SPEED);
        }, WAIT);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            counting = false;
            world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
            plugin.getLogger().info("GROWTH ticks=" + TICKS + " total=" + counts.values().stream().mapToInt(Integer::intValue).sum() + " " + counts);
        }, WAIT + TICKS);
    }

    private void on(Event event) {
        if (Thread.currentThread() != main) counts.merge("다른 스레드", 1, Integer::sum);
        ((Cancellable) event).setCancelled(true);
        Block block = ((BlockEvent) event).getBlock();
        if (!counting || block.getY() < 200) return;
        String to = event instanceof BlockGrowEvent grow ? grow.getNewState().getType().toString() : block.getType().toString();
        counts.merge(event.getClass().getSimpleName() + ":" + to, 1, Integer::sum);
    }
}
