package org.dreeam.leaf.config.modules.async;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class LowPriorityChunkWorkers extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.ASYNC.getBaseKeyName() + ".low-priority-chunk-workers";
    }

    public static boolean enabled = true;
    private static boolean initialized;

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                CPU가 모자랄 때 메인 스레드가 청크 작업 스레드보다 먼저 CPU를 쓰게 합니다. 청크를 만드는 동안 틱이 덜 길어집니다.
                서버를 켠 뒤 뒤에서 하는 계산(스트롱홀드 위치 찾기 등)도 메인 스레드에 양보합니다.
                리눅스에서만 동작합니다. 게임의 동작은 바뀌지 않습니다.
                한 컴퓨터에서 CPU를 많이 쓰는 프로그램을 함께 돌리면 청크가 늦게 만들어질 수 있습니다. 그때는 끄면 됩니다.
                바꾼 값은 서버를 다시 켜면 적용됩니다.""");
        if (initialized) {
            config.getConfigSection(getBasePath());
            return;
        }
        initialized = true;

        enabled = config.getBoolean(getBasePath() + ".enabled", enabled);
    }
}
