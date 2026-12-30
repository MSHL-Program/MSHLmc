package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class ParallelRandomTicks extends ConfigModule {

    public String basePath() {
        return ConfigCategory.ASYNC.basePath() + ".parallel-random-ticks";
    }

    public static boolean enabled = false;
    public static int threads = 0;
    private static boolean initialized;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                작물이 자라거나 잔디가 번지는 무작위 블록 틱의 자리를 여러 스레드에서 고릅니다. 그동안 메인 스레드는 멈춰 있으므로 월드가 바뀌지 않습니다.
                다른 스레드는 자리만 고릅니다. 블록 변경과 이벤트는 항상 메인 스레드에서 처리합니다.
                자라는 속도는 바닐라와 같습니다.
                threads는 메인 스레드 말고 더 쓸 스레드 수입니다. 0이면 CPU에 맞춰 정합니다.
                바꾼 값은 서버를 다시 켜면 적용됩니다.""");
        if (initialized) {
            globalConfig.getConfigSection(basePath());
            return;
        }
        initialized = true;

        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled);
        threads = globalConfig.getInt(basePath() + ".threads", threads);
        if (threads <= 0) {
            threads = Math.clamp(Runtime.getRuntime().availableProcessors() - 1, 1, 7);
        }
    }
}
