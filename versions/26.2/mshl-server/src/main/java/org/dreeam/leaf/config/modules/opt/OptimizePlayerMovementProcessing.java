package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class OptimizePlayerMovementProcessing extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath();
    }

    public static boolean enabled = true;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath() + ".optimize-player-movement", enabled, "필요 없는 가장자리 확인과 중복된 시야 거리 갱신을 건너뛰어 플레이어 이동 처리를 줄입니다.");
    }
}
