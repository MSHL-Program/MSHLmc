package org.dreeam.leaf.config.modules.misc;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class ConnectionMessage extends ConfigModule {

    public String basePath() {
        return ConfigCategory.MISC.basePath() + ".connection-message";
    }

    public static boolean joinEnabled = true;
    public static String joinMessage = "default";
    public static boolean quitEnabled = true;
    public static String quitMessage = "default";

    @Override
    public void onLoaded() {
        globalConfig.addComment(basePath(), """
                접속·퇴장 메시지입니다. MiniMessage 형식을 사용하며, "default"로 두면 바닐라 메시지를 사용합니다.
                사용할 수 있는 변수:
                <player_name> - 플레이어 이름
                <player_displayname> - 플레이어 표시 이름""");

        joinEnabled = globalConfig.getBoolean(basePath() + ".join.enabled", joinEnabled);
        joinMessage = globalConfig.getString(basePath() + ".join.message", joinMessage, "플레이어가 들어올 때 보여 줄 메시지입니다.");

        quitEnabled = globalConfig.getBoolean(basePath() + ".quit.enabled", quitEnabled);
        quitMessage = globalConfig.getString(basePath() + ".quit.message", quitMessage, "플레이어가 나갈 때 보여 줄 메시지입니다.");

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
