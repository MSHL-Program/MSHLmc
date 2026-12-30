package org.dreeam.leaf.config.modules.opt;

import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class ThrottleNaturalMobSpawning extends ConfigModule {
    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".throttle-mob-spawning";
    }

    public static boolean enabled = false;
    public static long[] failedAttempts;
    public static int[] spawnChance;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                생성 실패가 `min-failed`번 이상 반복된 청크에서는 몹 생성을 건너뜁니다.
                `spawn-chance`는 0.0부터 100.0까지 설정할 수 있습니다.
                생성 한도에 도달했을 때는 실패 횟수를 세지 않습니다.
                켜면 몹 생성량이 줄어 바닐라와 동작이 달라집니다.""");
        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled);
        MobCategory[] categories = NaturalSpawner.SPAWNING_CATEGORIES;
        failedAttempts = new long[categories.length];
        spawnChance = new int[categories.length];
        for (int i = 0; i < categories.length; i++) {
            String category = basePath() + "." + categories[i].getSerializedName();
            long attempts = globalConfig.getLong(category + ".min-failed", 8);
            double chance = globalConfig.getDouble(category + ".spawn-chance", 25.0);

            failedAttempts[i] = Math.max(-1, attempts);
            chance = Math.clamp(chance, 0.0, 100.0) / 100.0;
            spawnChance[i] = Math.toIntExact(Math.round((chance * Integer.MAX_VALUE)));
        }
    }
}
