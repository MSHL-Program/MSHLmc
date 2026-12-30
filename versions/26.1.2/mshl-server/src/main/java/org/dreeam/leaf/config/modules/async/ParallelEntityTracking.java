package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class ParallelEntityTracking extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".parallel-entity-tracking";
    }

    public static boolean enabled = false;
    public static int threads = 0;
    private static boolean initialized;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                누구에게 어떤 엔티티를 보여 줄지 여러 스레드에서 미리 확인합니다. 그동안 메인 스레드는 멈춰 있으므로 월드가 바뀌지 않습니다.
                다른 스레드는 바뀐 것이 없는 엔티티만 걸러 냅니다. 보여 주기, 숨기기, 이벤트는 항상 메인 스레드에서 처리합니다.
                보이는 거리와 순서는 바닐라와 같습니다. 플레이어와 엔티티가 적으면 저절로 쓰지 않습니다.
                threads는 메인 스레드 말고 더 쓸 스레드 수입니다. 0이면 CPU에 맞춰 정합니다.
                바꾼 값은 서버를 다시 켜면 적용됩니다.""");
        if (initialized) {
            config.getConfigSection(getBasePath());
            return;
        }
        initialized = true;

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
        threads = config.getInt(getBasePath() + ".threads", threads);
        if (threads <= 0) {
            threads = Math.clamp(Runtime.getRuntime().availableProcessors() - 1, 1, 7);
        }
    }
}
