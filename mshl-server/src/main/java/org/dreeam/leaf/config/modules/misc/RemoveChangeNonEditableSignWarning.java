package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class RemoveChangeNonEditableSignWarning extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.MISC.getBaseKeyName();
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath() + ".remove-change-non-editable-sign-warning", enabled,
            "수정할 수 없는 표지판을 바꾸려 할 때 콘솔에 나오는 경고를 숨깁니다.");
    }
}
