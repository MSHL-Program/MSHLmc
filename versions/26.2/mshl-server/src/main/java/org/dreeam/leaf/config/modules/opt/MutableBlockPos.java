package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.config.annotations.Experimental;

public class MutableBlockPos extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath();
    }

    @Experimental
    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath() + ".reuse-random-ticking-blockpos", enabled,
            """
                실험 기능입니다.
                무작위 틱에서 BlockPos를 재사용해 메모리 할당을 조금 줄입니다.
                일부 플러그인과 충돌할 수 있으므로 위치가 이상해지면 꺼야 합니다.""");
    }
}
