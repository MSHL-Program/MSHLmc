package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class DeathItemDropKnockback extends ConfigModule {

    public String basePath() {
        return ConfigCategory.GAMEPLAY.basePath() + ".death-item-drop-knockback";
    }

    public static boolean dropAround = true;
    public static double horizontalForce = 0.5;
    public static double verticalForce = 0.2;

    @Override
    public void onLoaded() {
        dropAround = globalConfig.getBoolean(basePath() + ".drop-around", dropAround,
            "true로 두면 죽었을 때 아이템이 주변에 무작위로 흩어집니다. 바닐라 기본 동작입니다.");

        horizontalForce = globalConfig.getDouble(basePath() + ".horizontal-force", horizontalForce,
            "아이템이 흩어질 때의 수평 속도입니다.");

        verticalForce = globalConfig.getDouble(basePath() + ".vertical-force", verticalForce,
            "아이템이 흩어질 때의 위쪽 속도입니다.");
    }
}
