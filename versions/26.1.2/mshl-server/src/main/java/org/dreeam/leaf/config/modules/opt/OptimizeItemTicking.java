package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class OptimizeItemTicking extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName();
    }

    public static boolean onlyTickItemsInHand = false;

    @Override
    public void onLoaded() {
        onlyTickItemsInHand = config.getBoolean(getBasePath() + ".only-tick-items-in-hand", onlyTickItemsInHand, """
                인벤토리 전체가 아니라 양손에 든 아이템만 갱신합니다.
                켜면 인벤토리 안의 지도나 나침반이 갱신되지 않아 바닐라와 동작이 달라집니다.""");
    }
}
