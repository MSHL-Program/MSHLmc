package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class AsyncChunkSend extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".async-chunk-send";
    }

    public static boolean enabled = false;
    private static boolean asyncChunkSendInitialized;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                청크 패킷을 다른 스레드에서 만들어 보냅니다.
                여러 플레이어가 동시에 청크를 불러올 때 메인 스레드의 부담을 줄입니다.""");

        if (asyncChunkSendInitialized) {
            config.getConfigSection(getBasePath());
            return;
        }
        asyncChunkSendInitialized = true;

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
    }
}
