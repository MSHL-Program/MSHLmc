package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.async.world.UnsafeReadPolicy;
import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;
import org.dreeam.leaf.config.LeafConfig;

/**
 * 월드마다 다른 스레드에서 틱을 돌리는 기능입니다.
 *
 * <p>MSHL은 월드 상태 변경과 플러그인 이벤트를 메인 스레드 하나에서만 처리하므로 이 기능을 제공하지 않습니다.
 * 원본 패치가 참조하는 필드만 꺼진 값으로 남겨 둡니다.</p>
 */
public class SparklyPaperParallelWorldTicking extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".parallel-world-ticking";
    }

    public static final boolean enabled = false;
    public static final int threads = 0;
    public static final boolean logContainerCreationStacktraces = false;
    public static final boolean disableHardThrow = false;
    public static final UnsafeReadPolicy asyncUnsafeReadHandling = UnsafeReadPolicy.DISABLED;

    @Override
    public void onLoaded() {
        if (Boolean.TRUE.equals(config.getBoolean(getBasePath() + ".enabled"))) {
            LeafConfig.LOGGER.warn("MSHL은 플러그인 호환성을 위해 월드 병렬 틱을 지원하지 않습니다. '{}' 설정을 무시합니다.", getBasePath());
        }
    }
}
