package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;
import org.dreeam.leaf.config.annotations.Experimental;

public class Knockback extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.GAMEPLAY.getBaseKeyName() + ".knockback";
    }

    public static boolean snowballCanKnockback = false;
    public static boolean eggCanKnockback = false;
    public static boolean canPlayerKnockbackZombie = true;
    @Experimental
    public static boolean flushKnockback = false;
    public static boolean oldBlastProtectionKnockbackBehavior = false;

    @Override
    public void onLoaded() {
        snowballCanKnockback = config.getBoolean(getBasePath() + ".snowball-knockback-players", snowballCanKnockback,
            "눈덩이로 플레이어를 밀쳐 낼 수 있게 합니다. 켜면 바닐라와 동작이 달라집니다.");
        eggCanKnockback = config.getBoolean(getBasePath() + ".egg-knockback-players", eggCanKnockback,
            "달걀로 플레이어를 밀쳐 낼 수 있게 합니다. 켜면 바닐라와 동작이 달라집니다.");
        canPlayerKnockbackZombie = config.getBoolean(getBasePath() + ".can-player-knockback-zombie", canPlayerKnockbackZombie,
            "플레이어가 좀비를 밀쳐 낼 수 있게 합니다. 끄면 바닐라와 동작이 달라집니다.");
        flushKnockback = config.getBoolean(getBasePath() + ".flush-location-while-knockback-player", flushKnockback,
            "플레이어가 밀쳐질 때 위치를 바로 보냅니다. 켜면 바닐라와 동작이 달라집니다.");
        oldBlastProtectionKnockbackBehavior = config.getBoolean(getBasePath() + ".old-blast-protection-explosion-knockback", oldBlastProtectionKnockbackBehavior);
    }
}
