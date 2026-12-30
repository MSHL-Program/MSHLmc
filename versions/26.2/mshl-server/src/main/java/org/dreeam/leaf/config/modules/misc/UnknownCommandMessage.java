package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class UnknownCommandMessage extends ConfigModule {

    public String basePath() {
        return ConfigCategory.MISC.basePath() + ".message";
    }

    public static String unknownCommandMessage = "default";

    @Override
    public void onLoaded() {
        unknownCommandMessage = globalConfig.getString(basePath() + ".unknown-command", unknownCommandMessage, """
                없는 명령어를 입력했을 때 보여 줄 메시지입니다.
                MiniMessage 형식을 사용하며, "default"로 두면 바닐라 메시지를 사용합니다.
                사용할 수 있는 변수:
                <message> - 명령어 오류 메시지
                <detail> - 명령어 오류 상세 내용""");
    }
}
