package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class ConfigurableMaxUseItemDistance extends ConfigModule {

    public String basePath() {
        return ConfigCategory.GAMEPLAY.basePath() + ".player";
    }

    public static double maxUseItemDistance = 1.0000001;

    @Override
    public void onLoaded() {
        maxUseItemDistance = globalConfig.getDouble(basePath() + ".max-use-item-distance", maxUseItemDistance, """
                플레이어가 아이템을 사용할 수 있는 최대 거리입니다. -1로 두면 거리를 확인하지 않습니다.
                경고: -1로 두면 해킹 클라이언트의 일부 패킷 기능과 NoCom 취약점을 막을 수 없습니다.""");
    }
}
