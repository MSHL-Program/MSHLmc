package org.dreeam.leaf.config;

import io.github.thatsmusic99.configurationmaster.api.ConfigFile;
import org.dreeam.leaf.config.util.ConfigVersion;


public final class LeafGlobalConfig extends LeafConfigAccessor {

    LeafGlobalConfig(ConfigFile configFile, ConfigVersion.Check version) {
        super(configFile);

        configFile.set(LeafConfig.VERSION_PATH, version.valueToWrite());

        configFile.addComments(LeafConfig.VERSION_PATH, """
                MSHL 설정 파일

                플러그인에 문제가 생기면 아래 기능을 하나씩 꺼서 원인을 찾을 수 있습니다.
                async 항목은 서버를 다시 시작해야 적용됩니다.
                스레드 기능의 안전 근거는 docs/threading.md에 있습니다.

                저장소: https://github.com/MSHL-Program/MSHLmc
                원본: Leaf (https://github.com/Winds-Studio/Leaf), Paper (https://papermc.io)""");

        structureConfig();
    }

    private void structureConfig() {
        for (ConfigCategory category : ConfigCategory.values()) {
            // Registering the title resets the category to what was loaded from the file, which would drop
            // options that were migrated into it before this point.
            Object existing = this.configFile.get(category.basePath());
            createTitledSection(category.name(), category.basePath());
            if (existing != null) {
                this.configFile.set(category.basePath(), existing);
            }
        }
    }
}
