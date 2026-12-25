package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class Knockback extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.GAMEPLAY.getBaseKeyName() + ".knockback";
    }

    public static boolean snowballCanKnockback = false;
    public static boolean eggCanKnockback = false;
    public static boolean canPlayerKnockbackZombie = true;
    public static boolean oldBlastProtectionKnockbackBehavior = false;
    public static boolean useLegacyTrackerTicking = false;

    @Override
    public void onLoaded() {
        snowballCanKnockback = config.getBoolean(getBasePath() + ".snowball-knockback-players", snowballCanKnockback,
            "눈덩이로 플레이어를 밀쳐 낼 수 있게 합니다. 켜면 바닐라와 동작이 달라집니다.");
        eggCanKnockback = config.getBoolean(getBasePath() + ".egg-knockback-players", eggCanKnockback,
            "달걀로 플레이어를 밀쳐 낼 수 있게 합니다. 켜면 바닐라와 동작이 달라집니다.");
        canPlayerKnockbackZombie = config.getBoolean(getBasePath() + ".can-player-knockback-zombie", canPlayerKnockbackZombie,
            "플레이어가 좀비를 밀쳐 낼 수 있게 합니다. 끄면 바닐라와 동작이 달라집니다.");
        oldBlastProtectionKnockbackBehavior = config.getBoolean(getBasePath() + ".old-blast-protection-explosion-knockback", oldBlastProtectionKnockbackBehavior);
        useLegacyTrackerTicking =  config.getBoolean(getBasePath() + ".use-legacy-tracker-ticking", useLegacyTrackerTicking);
    }
}
