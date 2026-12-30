package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.async.tracker.AsyncTracker;
import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.config.LeafConfig;
import org.dreeam.leaf.config.annotations.Experimental;

public class MultithreadedTracker extends ConfigModule {

    public String basePath() {
        return ConfigCategory.ASYNC.basePath() + ".async-entity-tracker";
    }

    @Experimental
    public static boolean enabled = false;
    public static int threads = 0;
    private static boolean asyncMultithreadedTrackerInitialized;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                실험 기능입니다.
                누가 어떤 엔티티를 보는지 여러 스레드에서 계산합니다.
                좁은 곳에 엔티티가 많을 때 효과가 있습니다.""");

        if (asyncMultithreadedTrackerInitialized) {
            globalConfig.getConfigSection(basePath());
            return;
        }
        asyncMultithreadedTrackerInitialized = true;

        enabled = globalConfig.getBoolean(basePath() + ".enabled", false);
        threads = globalConfig.getInt(basePath() + ".threads", 0);

        if (threads <= 0) {
            threads = Math.min(Runtime.getRuntime().availableProcessors(), 4);
        }
        threads = Math.max(threads, 1);

        if (enabled) {
            LeafConfig.LOGGER.info("Using {} threads for Async Entity Tracker", threads);
            AsyncTracker.init();
        }
    }
}
