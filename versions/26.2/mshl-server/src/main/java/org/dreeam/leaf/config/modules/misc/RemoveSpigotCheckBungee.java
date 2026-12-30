package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class RemoveSpigotCheckBungee extends ConfigModule {

    public String basePath() {
        return ConfigCategory.MISC.basePath() + ".remove-spigot-check-bungee-config";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath(), enabled, "뒤쪽 서버에서 번지 모드를 켜지 않아도 프록시를 거쳐 들어올 수 있게 합니다.");
    }
}
