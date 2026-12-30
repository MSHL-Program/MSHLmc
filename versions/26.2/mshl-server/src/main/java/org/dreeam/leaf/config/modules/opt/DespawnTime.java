package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.config.annotations.Experimental;

public class DespawnTime extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".despawn-time";
    }

    @Experimental
    public static boolean proactiveWeakLoading = false;

    @Override
    public void onLoaded() {
        proactiveWeakLoading = globalConfig.getBoolean(basePath() + ".proactive-weak-loading-despawn", proactiveWeakLoading,
            """
                실험 기능입니다. 일부만 불러온 청크의 엔티티도 디스폰을 확인합니다.
                켜면 바닐라와 동작이 달라집니다.""");
    }
}
