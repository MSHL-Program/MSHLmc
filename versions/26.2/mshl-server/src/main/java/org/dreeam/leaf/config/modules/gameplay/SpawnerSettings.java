package org.dreeam.leaf.config.modules.gameplay;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class SpawnerSettings extends ConfigModule {

    public String basePath() {
        return ConfigCategory.GAMEPLAY.basePath() + ".spawner-settings";
    }

    // Global toggle
    public static boolean enabled = false;

    // Default values for spawner settings
    public static boolean lightLevelCheck = false;
    public static boolean spawnerMaxNearbyCheck = true;
    public static boolean checkForNearbyPlayers = true;
    public static boolean spawnerBlockChecks = false;
    public static boolean waterPreventSpawnCheck = false;
    public static boolean ignoreSpawnRules = false;

    public static int minSpawnDelay = 200;
    public static int maxSpawnDelay = 800;

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), "몬스터 생성기 설정입니다. 켜면 바닐라와 동작이 달라집니다.");

        // Global toggle
        enabled = globalConfig.getBoolean(basePath() + ".enabled", enabled,
            "아래 생성기 설정을 모두 사용하려면 true로 설정합니다.");

        // Checks section
        globalConfig.addComment(basePath() + ".checks", "생성기가 몹을 만들기 전에 확인할 조건입니다.");

        lightLevelCheck = globalConfig.getBoolean(basePath() + ".checks.light-level-check", lightLevelCheck,
            "Leaf가 추가한 밝기 확인을 사용합니다. 직접 정한 밝기 제한은 항상 확인합니다.");

        spawnerMaxNearbyCheck = globalConfig.getBoolean(basePath() + ".checks.spawner-max-nearby-check", spawnerMaxNearbyCheck,
            "근처의 몹 수가 최대치에 도달했는지 확인합니다.");

        checkForNearbyPlayers = globalConfig.getBoolean(basePath() + ".checks.check-for-nearby-players", checkForNearbyPlayers,
            "정해진 거리 안에 플레이어가 있는지 확인합니다.");

        spawnerBlockChecks = globalConfig.getBoolean(basePath() + ".checks.spawner-block-checks", spawnerBlockChecks,
            "생성 위치가 막혀 있는지와 블록 조건을 확인합니다. 직접 정한 밝기 제한은 항상 확인합니다.");

        waterPreventSpawnCheck = globalConfig.getBoolean(basePath() + ".checks.water-prevent-spawn-check", waterPreventSpawnCheck,
            "주변의 물이 생성을 막는지 확인합니다.");
        ignoreSpawnRules = globalConfig.getBoolean(basePath() + ".checks.ignore-spawn-rules", ignoreSpawnRules,
            """
                동물이 잔디나 특정 바이옴·블록을 필요로 하는 것과 같은 몹별 생성 규칙을 무시합니다.
                밝기와 블록 막힘 확인에는 영향을 주지 않습니다.""");

        // Delay settings

        minSpawnDelay = globalConfig.getInt(basePath() + ".min-spawn-delay", minSpawnDelay,
            "생성 사이의 최소 간격(틱)입니다. 값이 클수록 생성이 느려집니다.");

        maxSpawnDelay = globalConfig.getInt(basePath() + ".max-spawn-delay", maxSpawnDelay,
            "생성 사이의 최대 간격(틱)입니다. 값이 클수록 생성이 느려집니다.");
    }
}
