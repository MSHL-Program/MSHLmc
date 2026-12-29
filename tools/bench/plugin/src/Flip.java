package kr.maeshil.mshl.bench;

import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * 몹 생성 이벤트 안에서 플러그인이 막혀 있던 자리를 비우는 경우를 봅니다. 넓은 판의 절반을 레일로 덮어 몹이 나오지 못하게 하고,
 * 몹이 하나 나올 때마다 레일을 모두 치웠다가 다음 틱에 다시 덮습니다. -Dmshl.verify-spawning=true와 함께 쓰면 틀린 예측이 기록됩니다.
 */
final class Flip {
    private static final int SIZE = 56, Y = 220;
    private final JavaPlugin plugin;
    private final World world;
    private final BlockData rail = Material.RAIL.createBlockData(), air = Material.AIR.createBlockData();
    private boolean open;
    private int flips;

    Flip(JavaPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
    }

    void start() {
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setTime(18000);
        for (int x = -SIZE; x < SIZE; x++) for (int z = -SIZE; z < SIZE; z++) world.getBlockAt(x, Y, z).setType(Material.STONE, false);
        cover(rail);
        Bukkit.getPluginManager().registerEvent(CreatureSpawnEvent.class, new Listener() {}, EventPriority.NORMAL, (ignored, event) -> {
            if (!(event instanceof CreatureSpawnEvent spawn) || open || spawn.getEntity().getWorld() != world || spawn.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
            open = true;
            flips++;
            cover(air);
        }, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (LivingEntity entity : world.getLivingEntities()) if (!(entity instanceof Player)) entity.remove(); // 생성 한도에 걸리지 않게 합니다.
            if (open) cover(rail);
            open = false;
        }, 1L, 1L);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> plugin.getLogger().info("FLIPS " + flips), 200L, 200L);
    }

    private void cover(BlockData data) {
        for (int x = -SIZE; x < 0; x++) for (int z = -SIZE; z < SIZE; z++) world.getBlockAt(x, Y + 1, z).setBlockData(data, false);
    }
}
