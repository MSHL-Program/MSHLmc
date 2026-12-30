package org.dreeam.leaf.config.modules.network;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class OptimizeNonFlushPacketSending extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.NETWORK.getBaseKeyName();
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath() + ".OptimizeNonFlushPacketSending", enabled, """
                경고: ProtocolLib과 함께 쓸 수 없으며, 패킷을 다루는 다른 플러그인에도 문제가 생길 수 있습니다.

                플러시하지 않는 패킷을 보낼 때 Netty의 lazyExecute를 사용해 스레드를 깨우는 비용을 줄입니다.

                서버를 다시 시작해야 적용됩니다.""");
    }
}
