package org.dreeam.leaf.config.modules.opt;

import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class VirtualThreadSupport extends ConfigModule {

    public String basePath() {
        return ConfigCategory.PERF.basePath() + ".use-virtual-thread";
    }

    public static boolean bukkitAsyncScheduler = false;
    public static boolean foliaAsyncScheduler = false;
    public static boolean asyncChatExecutor = true;
    public static boolean downloadPool = false;

    @Override
    public void onLoaded() {
        bukkitAsyncScheduler = globalConfig.getBoolean(basePath() + ".bukkit-async-scheduler", bukkitAsyncScheduler,
            "Bukkit 비동기 스케줄러에 가상 스레드를 사용합니다.");
        foliaAsyncScheduler = globalConfig.getBoolean(basePath() + ".folia-async-scheduler", foliaAsyncScheduler,
            "Folia 비동기 스케줄러에 가상 스레드를 사용합니다.");
        asyncChatExecutor = globalConfig.getBoolean(basePath() + ".async-chat-executor", asyncChatExecutor,
            "비동기 채팅 처리에 가상 스레드를 사용합니다.");
        downloadPool = globalConfig.getBoolean(basePath() + ".download-pool", downloadPool,
            "프로필 조회에 가상 스레드를 사용합니다.");
    }
}
