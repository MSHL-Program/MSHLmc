package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class ParallelRandomTicks extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".parallel-random-ticks";
    }

    public static boolean enabled = false;
    public static int threads = 0;
    private static boolean initialized;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                작물이 자라거나 잔디가 번지는 무작위 블록 틱의 자리를 여러 스레드에서 고릅니다. 그동안 메인 스레드는 멈춰 있으므로 월드가 바뀌지 않습니다.
                다른 스레드는 자리만 고릅니다. 블록 변경과 이벤트는 항상 메인 스레드에서 처리합니다.
                자라는 속도는 바닐라와 같습니다.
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
