package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModules;
import org.dreeam.leaf.config.EnumConfigCategory;

public class VirtualThreadSupport extends ConfigModules {

    public String getBasePath() {
        return EnumConfigCategory.PERF.getBaseKeyName() + ".use-virtual-thread";
    }

    public static boolean bukkitAsyncScheduler = false;
    public static boolean foliaAsyncScheduler = false;
    public static boolean asyncChatExecutor = true;
    public static boolean downloadPool = false;
    public static boolean authPool = true;
    public static boolean paperConfigurationPool = true;

    @Override
    public void onLoaded() {
        bukkitAsyncScheduler = config.getBoolean(getBasePath() + ".bukkit-async-scheduler", bukkitAsyncScheduler,
            "Bukkit 비동기 스케줄러에 가상 스레드를 사용합니다.");
        foliaAsyncScheduler = config.getBoolean(getBasePath() + ".folia-async-scheduler", foliaAsyncScheduler,
            "Folia 비동기 스케줄러에 가상 스레드를 사용합니다.");
        asyncChatExecutor = config.getBoolean(getBasePath() + ".async-chat-executor", asyncChatExecutor,
            "비동기 채팅 처리에 가상 스레드를 사용합니다.");
        downloadPool = config.getBoolean(getBasePath() + ".download-pool", downloadPool,
            "프로필 조회에 가상 스레드를 사용합니다.");
        authPool = config.getBoolean(getBasePath() + ".auth-pool", authPool,
            "접속 인증에 가상 스레드를 사용합니다.");
        paperConfigurationPool = config.getBoolean(getBasePath() + ".paper-configuration-pool", paperConfigurationPool,
            "접속 설정 단계의 Paper 작업에 가상 스레드를 사용합니다.");
    }
}
