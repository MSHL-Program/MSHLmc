package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class AfkCommand extends ConfigModule {

    public String basePath() {
        return ConfigCategory.GAMEPLAY.basePath() + ".afk-command";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled, """
                바닐라의 자리 비움 시간(idle-timeout)을 이용한 AFK 명령어입니다.
                나머지 AFK 설정은 Purpur 설정에 있습니다.""");
    }
}
