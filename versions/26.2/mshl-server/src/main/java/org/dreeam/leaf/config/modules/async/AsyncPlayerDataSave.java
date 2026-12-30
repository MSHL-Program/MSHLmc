package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class AsyncPlayerDataSave extends ConfigModule {

    public String basePath() {
        return ConfigCategory.ASYNC.basePath() + ".async-playerdata-save";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                플레이어 데이터를 다른 스레드에서 저장합니다.
                저장할 내용은 메인 스레드에서 만들고, 압축과 파일 쓰기만 다른 스레드에서 합니다.""");

        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled);

        if (enabled) {
            org.dreeam.leaf.async.AsyncPlayerDataSaving.init();
        }
    }
}
