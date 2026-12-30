package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class CheckSurvivalBeforeGrowth extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".check-survival-before-growth";
    }

    public static boolean cactusCheckSurvivalBeforeGrowth = false;

    @Override
    public void onLoaded() {
        cactusCheckSurvivalBeforeGrowth = globalConfig.getBoolean(basePath() + ".cactus-check-survival", cactusCheckSurvivalBeforeGrowth,
            """
                선인장이 자라기 전에 그 자리에서 살아남을 수 있는지 먼저 확인합니다.
                켜면 선인장이 부서지며 아이템을 떨어뜨리지 않아 선인장 농장이 동작하지 않을 수 있습니다.""");
    }
}
