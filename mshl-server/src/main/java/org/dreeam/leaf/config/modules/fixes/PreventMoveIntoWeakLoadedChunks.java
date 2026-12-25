package org.dreeam.leaf.config.modules.fixes;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class PreventMoveIntoWeakLoadedChunks extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.FIXES.getBaseKeyName() + ".prevent-moving-into-weak-loaded-chunks";
    }

    public static boolean enabled = false;
    public static boolean projectiles = false;

    public static boolean isProjectileEnabled() {
        return enabled && projectiles;
    }

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), "엔티티가 일부만 불러온 청크로 들어가지 못하게 합니다. 켜면 바닐라와 동작이 달라집니다.");

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled, "아래 기능을 사용하려면 true로 설정합니다.");

        projectiles = config.getBoolean(getBasePath() + ".projectiles", projectiles, "투사체가 일부만 불러온 청크로 들어가지 못하게 합니다.");
    }
}
