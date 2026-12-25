package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class AsyncMobSpawning extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".async-mob-spawning";
    }

    public static boolean enabled = false; // MSHL - 한 틱 전 몹 수로 계산하고 늦으면 생성을 건너뛰므로 기본으로 끕니다
    private static boolean asyncMobSpawningInitialized;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                몹 생성에 필요한 계산 일부를 다른 스레드에서 합니다.
                몹을 실제로 만드는 일과 이벤트는 항상 메인 스레드에서 처리합니다.
                켜면 한 틱 전의 몹 수로 생성 한도를 계산하고, 계산이 늦으면 그 틱의 몹 생성을 건너뜁니다.
                Paper 설정의 per-player-mob-spawns가 켜져 있어야 동작합니다.""");

        // This prevents us from changing the value during a reload.
        if (asyncMobSpawningInitialized) {
            config.getConfigSection(getBasePath());
            return;
        }
        asyncMobSpawningInitialized = true;

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
    }
}
