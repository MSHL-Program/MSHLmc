package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;
import org.dreeam.leaf.config.annotations.Experimental;

public class OptimizeWaypoint extends ConfigModules {
    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName() + ".optimize-waypoint";
    }

    @Experimental
    public static boolean enabled = false;
    public static boolean oncePerTick = true;

    @Override
    public void onLoaded() {
        enabled = config.getBoolean(getBasePath(), enabled, """
            플레이어가 다른 블록으로 넘어갈 때만 위치 표시줄(locator bar)을 갱신합니다.
            켜면 가까운 플레이어의 방향 표시가 조금 늦게 바뀔 수 있습니다.""");
        oncePerTick = config.getBoolean(EnumConfigCategory.PERF.getBaseKeyName() + ".locator-bar-once-per-tick", oncePerTick, """
            위치 표시줄(locator bar)을 한 틱에 한 번, 마지막 위치로만 갱신합니다.
            플레이어가 많을 때 메인 스레드의 부담을 크게 줄입니다. 같은 틱 안에서 거쳐 간 중간 위치만 보내지 않습니다.""");
    }
}
