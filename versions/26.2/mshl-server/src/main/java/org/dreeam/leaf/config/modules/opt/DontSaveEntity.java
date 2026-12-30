package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class DontSaveEntity extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".dont-save-entity";
    }

    public static boolean dontSavePrimedTNT = false;
    public static boolean dontSaveFallingBlock = false;

    @Override
    public void onLoaded() {
        dontSavePrimedTNT = globalConfig.getBoolean(basePath() + ".dont-save-primed-tnt", dontSavePrimedTNT,
            """
                청크를 내릴 때 점화된 TNT를 저장하지 않습니다.
                접속이 끊겨 TNT 기계가 터지는 일을 막을 수 있습니다. 켜면 바닐라와 동작이 달라집니다.""");
        dontSaveFallingBlock = globalConfig.getBoolean(basePath() + ".dont-save-falling-block", dontSaveFallingBlock);
    }
}
