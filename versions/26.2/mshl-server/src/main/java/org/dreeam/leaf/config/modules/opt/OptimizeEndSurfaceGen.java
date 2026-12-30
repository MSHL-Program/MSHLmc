package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.config.ConfigModule;

public class OptimizeEndSurfaceGen extends ConfigModule {
    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".optimize-end-surface-gen";
    }

    public static boolean enabled = false;

    @Override
    public void onLoaded() {
        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled, """
                엔드 지형 표면을 만들 때 필요 없는 규칙 계산을 건너뜁니다.
                엔드 지형 생성을 바꾸는 데이터 팩과 맞지 않을 수 있습니다.""");
    }
}
