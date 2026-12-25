package kr.maeshil.mshl.thread;

import ca.spottedleaf.moonrise.common.util.TickThread;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 개발 모드 스레드 검사 장치입니다. Spigot의 AsyncCatcher가 놓치는 읽기 작업과 인벤토리·엔티티 접근까지 확인합니다.
 *
 * <p>{@code -Dmshl.strict-threads=true}로 서버를 켜면 메인 스레드가 아닌 곳에서 월드나 Bukkit API에 접근하는
 * 즉시 예외를 던집니다. 기본값은 꺼짐이며, 이때 {@link #STRICT}는 상수라서 JIT가 검사 코드를 제거합니다.</p>
 *
 * <p>일반 Paper는 다른 스레드에서 블록을 읽는 것을 막지 않습니다. 이 동작에 기대는 플러그인이 있으므로
 * 운영 서버에서는 켜지 않습니다.</p>
 */
public final class ThreadGuard {

    public static final boolean STRICT = Boolean.getBoolean("mshl.strict-threads");
    private static final Logger LOGGER = LoggerFactory.getLogger("MSHL ThreadGuard");

    private ThreadGuard() {
    }

    public static void check(final String operation) {
        if (STRICT && !TickThread.isTickThread()) {
            fail(operation);
        }
    }

    private static void fail(final String operation) {
        final MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.hasStopped()) {
            return; // 서버를 켜기 전이나 완전히 끈 뒤에는 메인 스레드가 없습니다.
        }
        final IllegalStateException ex = new IllegalStateException(
            "메인 스레드가 아닌 '" + Thread.currentThread().getName() + "' 스레드에서 접근했습니다: " + operation);
        LOGGER.error("스레드 검사 실패", ex);
        throw ex;
    }
}
