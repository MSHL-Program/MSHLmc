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
                실험 기능입니다. 청크 패킷을 다른 스레드에서 만들어 보냅니다.
                만드는 동안 메인 스레드가 같은 청크를 바꿀 수 있어 안전 근거가 부족합니다.
                여러 플레이어가 동시에 청크를 불러올 때 메인 스레드의 부담을 줄입니다.""");

        if (asyncChunkSendInitialized) {
            config.getConfigSection(getBasePath());
            return;
        }
        asyncChunkSendInitialized = true;

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
    }
}
