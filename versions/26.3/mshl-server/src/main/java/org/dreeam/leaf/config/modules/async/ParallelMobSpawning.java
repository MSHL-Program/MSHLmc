package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.*;
import org.dreeam.leaf.config.annotations.*;

@HotReloadUnsupported
@ConfigClassInfo(category = ConfigCategory.ASYNC, name = "parallel-mob-spawning", comments = {
    """
        몹이 나올 자리를 여러 스레드에서 미리 찾습니다. 그동안 메인 스레드는 멈춰 있으므로 월드가 바뀌지 않습니다.
        다른 스레드는 아무것도 나오지 않을 자리만 걸러 냅니다. 몹 소환과 이벤트는 항상 메인 스레드에서 처리합니다.
        몹의 양과 종류는 바닐라와 같은 규칙으로 정해집니다.
        threads는 메인 스레드 말고 더 쓸 스레드 수입니다. 0이면 CPU에 맞춰 정합니다.
        Paper 설정의 per-player-mob-spawns가 켜져 있어야 동작합니다. 바꾼 값은 서버를 다시 켜면 적용됩니다."""
})
public class ParallelMobSpawning implements ConfigModule {

    @ConfigInfo(name = "enabled")
    public static boolean enabled = false;

    @ConfigInfo(name = "threads")
    public static int rawThreads = 0;

    public static @DoNotLoad int threads;

    @Override
    public void onLoaded() {
        threads = Math.clamp(rawThreads <= 0 ? Runtime.getRuntime().availableProcessors() - 1 : rawThreads, 1, rawThreads <= 0 ? 7 : Integer.MAX_VALUE);
    }
}
