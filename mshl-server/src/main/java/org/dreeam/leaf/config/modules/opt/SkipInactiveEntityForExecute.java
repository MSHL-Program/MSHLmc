package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class SkipInactiveEntityForExecute extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName() + ".datapack";
    }

    public static boolean skipInactiveEntityForExecute = false;

    @Override
    public void onLoaded() {
        skipInactiveEntityForExecute = config.getBoolean(getBasePath() + ".skip-inactive-entity-for-execute-command", skipInactiveEntityForExecute,
            """
                execute 명령어가 비활성 엔티티를 건너뛰게 합니다. 데이터팩 함수가 많은 서버에서 효과가 있습니다.
                켜면 멀리 있는 엔티티가 선택되지 않아 바닐라와 동작이 달라집니다.""");
    }
}
