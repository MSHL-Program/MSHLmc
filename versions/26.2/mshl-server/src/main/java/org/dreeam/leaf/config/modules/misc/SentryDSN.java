package org.dreeam.leaf.config.modules.misc;

import org.apache.logging.log4j.Level;
import org.dreeam.leaf.config.ConfigModule;
import org.dreeam.leaf.config.ConfigCategory;

public class SentryDSN extends ConfigModule {

    public String basePath() {
        return ConfigCategory.MISC.basePath() + ".sentry";
    }

    public static String sentryDsnConfigPath;
    public static String sentryDsn = "";
    public static String logLevel = "WARN";
    public static boolean onlyLogThrown = true;

    @Override
    public void onLoaded() {
        String sentryEnvironment = System.getenv("SENTRY_DSN");
        String sentryConfig = globalConfig.getString(sentryDsnConfigPath = basePath() + ".dsn", sentryDsn, """
                오류를 모아 보는 Sentry의 DSN 주소입니다. 비워 두면 사용하지 않습니다.
                https://sentry.io/ 에서 받을 수 있습니다.""");

        sentryDsn = sentryEnvironment == null
            ? sentryConfig
            : sentryEnvironment;
        logLevel = globalConfig.getString(basePath() + ".log-level", logLevel, "이 등급 이상의 로그만 기록합니다.");
        onlyLogThrown = globalConfig.getBoolean(basePath() + ".only-log-thrown", onlyLogThrown, "예외(Throwable)가 포함된 로그만 기록합니다.");

        if (sentryDsn != null && !sentryDsn.isBlank()) {
            gg.pufferfish.pufferfish.sentry.SentryManager.init(Level.getLevel(logLevel));
        }
    }
}
