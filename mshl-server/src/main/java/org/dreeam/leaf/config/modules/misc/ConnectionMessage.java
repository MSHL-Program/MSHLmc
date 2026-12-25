package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class ConnectionMessage extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.MISC.getBaseKeyName() + ".connection-message";
    }

    public static boolean joinEnabled = true;
    public static String joinMessage = "default";
    public static boolean quitEnabled = true;
    public static String quitMessage = "default";

    @Override
    public void onLoaded() {
        config.addComment(getBasePath(), """
                접속·퇴장 메시지입니다. MiniMessage 형식을 사용하며, "default"로 두면 바닐라 메시지를 사용합니다.
                사용할 수 있는 변수:
                <player_name> - 플레이어 이름
                <player_displayname> - 플레이어 표시 이름""");

        joinEnabled = config.getBoolean(getBasePath() + ".join.enabled", joinEnabled);
        joinMessage = config.getString(getBasePath() + ".join.message", joinMessage, "플레이어가 들어올 때 보여 줄 메시지입니다.");

        quitEnabled = config.getBoolean(getBasePath() + ".quit.enabled", quitEnabled);
        quitMessage = config.getString(getBasePath() + ".quit.message", quitMessage, "플레이어가 나갈 때 보여 줄 메시지입니다.");

        // Legacy compatibility
        // TODO: config migration
        joinMessage = joinMessage
            .replace("%player_name%", "<player_name>")
            .replace("%player_displayname%", "<player_displayname>");
        quitMessage = quitMessage
            .replace("%player_name%", "<player_name>")
            .replace("%player_displayname%", "<player_displayname>");
    }
}
