package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class OptimizedPoweredRails extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName() + ".optimized-powered-rails";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath(), enabled,
            """
                전동 레일 계산을 최적화합니다. GitHub@FxMorin의 RailOptimization을 바탕으로 만들었습니다.
                켜면 레일의 블록 업데이트 순서가 바닐라와 달라집니다.""");
    }
}
