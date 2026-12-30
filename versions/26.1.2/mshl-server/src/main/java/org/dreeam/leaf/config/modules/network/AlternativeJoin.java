package org.dreeam.leaf.config.modules.network;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class AlternativeJoin extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.NETWORK.getBaseKeyName();
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath() + ".async-switch-state", enabled, """
                접속 단계 전환을 비동기로 처리합니다.
                접속 이벤트 순서에 의존하는 플러그인이 있으면 끄는 것이 안전합니다.""");
    }
}
