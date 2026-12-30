package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.annotations.Experimental;
import org.dreeam.leaf.config.annotations.HotReloadUnsupported;

public class DensityFunctionCompiler extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".density-function-compiler";
    }

    @HotReloadUnsupported
    @Experimental
    public static boolean enabled = false;
    private static boolean densityFunctionCompilerInitialized;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                지형 생성에 쓰는 계산식을 JVM 코드로 바꿔 실행합니다.
                서버를 다시 시작해야 적용됩니다.""");

        if (densityFunctionCompilerInitialized) {
            globalConfig.getConfigSection(basePath());
            return;
        }
        densityFunctionCompilerInitialized = true;

        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled);
    }
}
