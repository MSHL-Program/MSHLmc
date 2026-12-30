package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class LocatorBarRange extends ConfigModule {

    public String basePath() {
        return ConfigCategory.GAMEPLAY.basePath();
    }

    public static double maxDistance = 0.0D;

    @Override
    public void onLoaded() {
        maxDistance = globalConfig.getDouble(basePath() + ".locator-bar-max-distance", maxDistance, """
                위치 표시줄에 다른 플레이어를 보여 줄 최대 거리(블록)입니다.
                0이면 바닐라와 같습니다.""");
    }
}
