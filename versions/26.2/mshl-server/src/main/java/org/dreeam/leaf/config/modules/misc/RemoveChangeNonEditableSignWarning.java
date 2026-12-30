package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class RemoveChangeNonEditableSignWarning extends ConfigModule {

    public String basePath() {
        return ConfigCategory.MISC.basePath();
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath() + ".remove-change-non-editable-sign-warning", enabled,
            "수정할 수 없는 표지판을 바꾸려 할 때 콘솔에 나오는 경고를 숨깁니다.");
    }
}
