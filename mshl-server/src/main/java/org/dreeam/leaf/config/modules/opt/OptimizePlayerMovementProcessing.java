package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class OptimizePlayerMovementProcessing extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName();
    }

    public static boolean enabled = true;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath() + ".optimize-player-movement", enabled, "필요 없는 가장자리 확인과 중복된 시야 거리 갱신을 건너뛰어 플레이어 이동 처리를 줄입니다.");
    }
}
