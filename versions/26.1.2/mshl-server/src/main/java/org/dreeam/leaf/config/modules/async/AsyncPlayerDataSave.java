package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class AsyncPlayerDataSave extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".async-playerdata-save";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                플레이어 데이터를 다른 스레드에서 저장합니다.
                저장할 내용은 메인 스레드에서 만들고, 압축과 파일 쓰기만 다른 스레드에서 합니다.""");

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);

        if (enabled) {
            org.dreeam.leaf.async.AsyncPlayerDataSaving.init();
        }
    }
}
