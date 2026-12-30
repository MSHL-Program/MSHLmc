package org.dreeam.leaf.config.modules.fixes;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class MCBugFix extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.FIXES.getBaseKeyName() + ".vanilla-bug-fix";
    }

    public static final Logger LOGGER = LogManager.getLogger("MSHL Vanilla Bug Fix");

    public static boolean mc270656 = false;
    public static boolean mc301114 = false;
    public static int mc301114maxCombatEntries = 10240;
    public static boolean mc152094 = false;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), "바닐라 마인크래프트의 버그를 고칩니다. 켜면 바닐라와 동작이 달라집니다.");
        mc270656 = config.getBoolean(getBasePath() + ".mc-270656", mc270656, """
                '로켓이 필요 없는 사람?' 발전 과제가 잘못 달성되는 버그를 고칩니다.
                버그 주소: https://mojira.dev/MC-270656""");
        mc301114 = config.getBoolean(getBasePath() + ".mc-301114", mc301114, """
                몹이 계속 피해를 받을 때 전투 기록이 쌓여 메모리가 새는 버그를 고칩니다.
                버그 주소: https://mojira.dev/MC-301114""");
        mc301114maxCombatEntries = config.getInt(getBasePath() + ".mc-301114-max-entries", mc301114maxCombatEntries, "몹 한 마리의 전투 기록에 남길 수 있는 최대 개수입니다.");

        mc301114maxCombatEntries = Math.max(1, mc301114maxCombatEntries);

        mc152094 = config.getBoolean(getBasePath() + ".mc-152094", mc152094, """
                엔드 시티의 배가 청크 경계에서 잘려 생성되는 버그를 고칩니다.
                버그 주소: https://mojira.dev/MC-152094""");
    }
}
