package org.dreeam.leaf.config.modules.misc;

import net.minecraft.server.level.ServerLevel;
import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;
import org.dreeam.leaf.util.list.WorldList;

import java.util.ArrayList;

public class DisableWorldDataSaving extends ConfigModule {

    public static WorldList worlds = WorldList.EMPTY;

    public String basePath() {
        return ConfigCategory.MISC.basePath() + ".disable-world-data-saving";
    }

    @Override
    public void onLoaded() {
        worlds = new WorldList(globalConfig.getList(basePath() + ".worlds", new ArrayList<>(),
            """
                여기에 적은 월드는 디스크에 저장하지 않습니다.
                청크와 엔티티의 변경 사항은 메모리에만 남고, 청크를 내리거나 서버를 다시 시작하면 사라집니다.
                '*'를 쓸 수 있습니다. 'hub*'는 hub01과 hub02에, '*hub*'는 이름에 hub가 들어간 모든 월드에 적용됩니다."""));
    }

    public static boolean shouldSkipSave(ServerLevel serverLevel) {
        return !worlds.isEmpty() && worlds.contains(serverLevel.getWorld().getName());
    }
}
