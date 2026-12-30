package org.dreeam.leaf.config.modules.network;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class AlternativeJoin extends ConfigModule {

    public String basePath() {
        return ConfigCategory.NETWORK.basePath();
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath() + ".async-switch-state", enabled, """
                접속 단계 전환을 비동기로 처리합니다.
                접속 이벤트 순서에 의존하는 플러그인이 있으면 끄는 것이 안전합니다.""");
    }
}
