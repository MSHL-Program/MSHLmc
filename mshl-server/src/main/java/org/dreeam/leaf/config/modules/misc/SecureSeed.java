package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class SecureSeed extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.MISC.getBaseKeyName() + ".secure-seed";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                켜면 광물과 구조물을 바닐라의 64비트 시드 대신 1024비트 시드로 생성해 시드를 알아낼 수 없게 합니다.
                경고: 같은 시드라도 바닐라와 다른 위치에 광물과 구조물이 생성됩니다.""");

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
    }
}
