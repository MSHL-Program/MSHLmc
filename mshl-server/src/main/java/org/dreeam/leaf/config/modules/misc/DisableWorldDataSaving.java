package org.dreeam.leaf.config.modules.misc;

import net.minecraft.server.level.ServerLevel;
import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

import java.util.ArrayList;
import java.util.List;

public class DisableWorldDataSaving extends ConfigModules {

    public static List<String> worlds = new ArrayList<>();

    public String getBasePath() {
        return EnumConfigCategory.MISC.getBaseKeyName() + ".disable-world-data-saving";
    }

    @Override
    public void onLoaded() {
        worlds = config.getList(getBasePath() + ".worlds", worlds,
            """
                여기에 적은 월드는 디스크에 저장하지 않습니다.
                청크와 엔티티의 변경 사항은 메모리에만 남고, 청크를 내리거나 서버를 다시 시작하면 사라집니다.""");
    }

    public static boolean shouldSkipSave(ServerLevel serverLevel) {
        return !worlds.isEmpty() && worlds.contains(serverLevel.getWorld().getName());
    }
}
