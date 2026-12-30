package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.async.world.UnsafeReadPolicy;
import org.dreeam.leaf.config.*;
import org.dreeam.leaf.config.annotations.*;

/**
 * 월드마다 스레드를 나누는 기능입니다.
 * <p>MSHL은 월드 상태 변경과 플러그인 이벤트를 메인 스레드 하나에서만 처리하므로 이 기능을 제공하지 않습니다.
 * 원본 코드가 이 값을 읽으므로 항상 꺼진 상태의 상수로 남겨 둡니다.</p>
 */
@HotReloadUnsupported
@ConfigClassInfo(category = ConfigCategory.ASYNC, name = "parallel-world-ticking")
public class SparklyPaperParallelWorldTicking implements ConfigModule {

    public static final boolean enabled = false;
    public static final int threads = 0;
    public static final boolean logContainerCreationStacktraces = false;
    public static final boolean disableHardThrow = false;
    public static final UnsafeReadPolicy asyncUnsafeReadHandling = UnsafeReadPolicy.DISABLED;
}
