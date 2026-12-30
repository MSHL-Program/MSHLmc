package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class UnknownCommandMessage extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.MISC.getBaseKeyName() + ".message";
    }

    public static String unknownCommandMessage = "default";

    @Override
    public void onLoaded() {
        unknownCommandMessage = config.getString(getBasePath() + ".unknown-command", unknownCommandMessage, """
                없는 명령어를 입력했을 때 보여 줄 메시지입니다.
                MiniMessage 형식을 사용하며, "default"로 두면 바닐라 메시지를 사용합니다.
                사용할 수 있는 변수:
                <message> - 명령어 오류 메시지
                <detail> - 명령어 오류 상세 내용""");
    }
}
