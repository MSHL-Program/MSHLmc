package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class OptimizedPoweredRails extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".optimized-powered-rails";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath(), enabled,
            """
                전동 레일 계산을 최적화합니다. GitHub@FxMorin의 RailOptimization을 바탕으로 만들었습니다.
                켜면 레일의 블록 업데이트 순서가 바닐라와 달라집니다.""");
    }
}
