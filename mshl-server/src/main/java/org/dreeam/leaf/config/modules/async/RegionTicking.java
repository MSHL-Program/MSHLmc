package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;
import org.dreeam.leaf.config.LeafConfig;

public class RegionTicking extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".region-ticking";
    }

    public static boolean enabled = false;
    public static int threads = 0;
    private static boolean initialized;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                [실험 기능] 멀리 떨어진 구역의 몹을 여러 스레드에서 동시에 처리합니다. 실제로 쓰는 서버에서는 켜지 않습니다.
                플러그인 이벤트, 블록 변경, 소환과 제거는 모든 구역을 멈춘 뒤 메인 스레드에서 처리합니다.
                켜면 몹을 처리하는 순서가 Paper와 달라집니다. 몹이 한곳에 모여 있으면 빨라지지 않습니다.
                threads는 메인 스레드 말고 더 쓸 스레드 수입니다. 0이면 CPU에 맞춰 정합니다.
                async-pathfinding이나 월드 병렬 틱과 함께 쓸 수 없습니다. 바꾼 값은 서버를 다시 켜면 적용됩니다.""");
        if (initialized) {
            config.getConfigSection(getBasePath());
            return;
        }
        initialized = true;

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
        threads = config.getInt(getBasePath() + ".threads", threads);
        threads = Math.clamp(threads <= 0 ? Runtime.getRuntime().availableProcessors() / 2 : threads, 1, 15);
    }

    @Override
    public void onPostLoaded() {
        if (enabled && (AsyncPathfinding.enabled || SparklyPaperParallelWorldTicking.enabled)) {
            enabled = false;
            LeafConfig.LOGGER.warn("region-ticking은 async-pathfinding이나 월드 병렬 틱과 함께 쓸 수 없어 끕니다.");
        }
    }
}
