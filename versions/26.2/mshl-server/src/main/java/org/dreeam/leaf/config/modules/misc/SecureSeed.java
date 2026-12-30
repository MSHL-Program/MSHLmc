package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class SecureSeed extends ConfigModule {

    public String basePath() {
        return ConfigCategory.MISC.basePath() + ".secure-seed";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                켜면 광물과 구조물을 바닐라의 64비트 시드 대신 1024비트 시드로 생성해 시드를 알아낼 수 없게 합니다.
                경고: 같은 시드라도 바닐라와 다른 위치에 광물과 구조물이 생성됩니다.""");

        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled);
    }
}
