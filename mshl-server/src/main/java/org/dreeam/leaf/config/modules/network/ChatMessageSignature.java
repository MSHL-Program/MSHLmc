package org.dreeam.leaf.config.modules.network;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class ChatMessageSignature extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.NETWORK.getBaseKeyName();
    }

    public static boolean enabled = true;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath() + ".chat-message-signature", enabled, """
                채팅 메시지 서명을 사용할지 정합니다.
                끄면 플레이어가 채팅을 신고할 수 없고,
                오프라인 모드처럼 보안 채팅이 없는 서버에 들어올 때 뜨는 안내 창도 사라집니다.""");
    }
}
