package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class DeathItemDropKnockback extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.GAMEPLAY.getBaseKeyName() + ".death-item-drop-knockback";
    }

    public static boolean dropAround = true;
    public static double horizontalForce = 0.5;
    public static double verticalForce = 0.2;

    @Override
    public void onLoaded() {
        dropAround = config.getBoolean(getBasePath() + ".drop-around", dropAround,
            "true로 두면 죽었을 때 아이템이 주변에 무작위로 흩어집니다. 바닐라 기본 동작입니다.");

        horizontalForce = config.getDouble(getBasePath() + ".horizontal-force", horizontalForce,
            "아이템이 흩어질 때의 수평 속도입니다.");

        verticalForce = config.getDouble(getBasePath() + ".vertical-force", verticalForce,
            "아이템이 흩어질 때의 위쪽 속도입니다.");
    }
}
