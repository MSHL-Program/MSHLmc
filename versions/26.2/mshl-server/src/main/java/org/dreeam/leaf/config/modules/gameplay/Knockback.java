package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class Knockback extends ConfigModule {

    public String basePath() {
        return ConfigCategory.GAMEPLAY.basePath() + ".knockback";
    }

    public static boolean snowballCanKnockback = false;
    public static boolean eggCanKnockback = false;
    public static boolean canPlayerKnockbackZombie = true;
    public static boolean oldBlastProtectionKnockbackBehavior = false;
    public static boolean useLegacyTrackerTicking = false;

    @Override
    public void onLoaded() {
        snowballCanKnockback = globalConfig.getBoolean(basePath() + ".snowball-knockback-players", snowballCanKnockback,
            "눈덩이로 플레이어를 밀쳐 낼 수 있게 합니다. 켜면 바닐라와 동작이 달라집니다.");
        eggCanKnockback = globalConfig.getBoolean(basePath() + ".egg-knockback-players", eggCanKnockback,
            "달걀로 플레이어를 밀쳐 낼 수 있게 합니다. 켜면 바닐라와 동작이 달라집니다.");
        canPlayerKnockbackZombie = globalConfig.getBoolean(basePath() + ".can-player-knockback-zombie", canPlayerKnockbackZombie,
            "플레이어가 좀비를 밀쳐 낼 수 있게 합니다. 끄면 바닐라와 동작이 달라집니다.");
        oldBlastProtectionKnockbackBehavior = globalConfig.getBoolean(basePath() + ".old-blast-protection-explosion-knockback", oldBlastProtectionKnockbackBehavior);
        useLegacyTrackerTicking =  globalConfig.getBoolean(basePath() + ".use-legacy-tracker-ticking", useLegacyTrackerTicking);
    }
}
