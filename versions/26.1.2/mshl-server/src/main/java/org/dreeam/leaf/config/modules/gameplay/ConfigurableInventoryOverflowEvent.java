package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class ConfigurableInventoryOverflowEvent extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.GAMEPLAY.getBaseKeyName() + ".inventory-overflow-event";
    }

    public static boolean enabled = false;
    public static String listenerClass = "com.example.package.PlayerInventoryOverflowEvent";

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath() + ".enabled", enabled, """
                플러그인이 Inventory#addItem으로 아이템을 넣을 때 인벤토리가 가득 차 있으면 이벤트를 발생시킵니다.
                사용을 권장하지 않습니다. Inventory#addItem이 돌려주는 맵을 사용하는 편이 좋습니다.""");
        listenerClass = config.getString(getBasePath() + ".listener-class", listenerClass, "이 이벤트를 받을 리스너의 전체 클래스 이름입니다.");
    }
}
