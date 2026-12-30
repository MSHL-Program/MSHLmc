package kr.maeshil.mshl.thread;

import com.mojang.logging.LogUtils;
import com.sun.jna.Native;
import java.util.concurrent.CompletableFuture;
import org.dreeam.leaf.config.modules.async.LowPriorityChunkWorkers;
import org.slf4j.Logger;

/**
 * Starts background threads that only get the CPU time the main thread does not need.
 *
 * <p>Java ignores {@link Thread#setPriority(int)} on Linux unless a JVM flag is set, so the chunk workers and the main thread compete
 * as equals there. Raising the nice value needs no permission. It belongs to a single thread, and a new thread takes it over from the
 * thread that starts it. So a short-lived thread raises its own value and then starts the workers.</p>
 *
 * <p>Other systems are left alone: Paper already raises the Java priority of the main thread, which works on Windows.</p>
 */
public final class LowPriority {

    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int NICE = 10; // about a tenth of the share of a normal thread, so workers still progress on a full machine
    private static final boolean LINUX = System.getProperty("os.name", "").startsWith("Linux");

    private LowPriority() {
    }

    /** Runs the action and waits for it. Threads started by the action get a low priority where this is possible. */
    public static void startThreads(final Runnable action) {
        if (!LINUX || !LowPriorityChunkWorkers.enabled) {
            action.run();
            return;
        }
        final CompletableFuture<Void> done = new CompletableFuture<>();
        final Thread starter = new Thread(() -> {
            try {
                lowerCurrentThread();
                action.run();
                done.complete(null);
            } catch (final Throwable throwable) {
                done.completeExceptionally(throwable);
            }
        }, "MSHL Low Priority Starter");
        starter.setDaemon(true);
        starter.start();
        done.join();
    }

    /** For threads that can do this themselves when they start. It cannot be undone. */
    public static void lowerCurrentThread() {
        if (!LINUX || !LowPriorityChunkWorkers.enabled) return;
        try {
            LibC.nice(NICE);
        } catch (final Throwable throwable) { // no native access, for example a system without glibc
            LOGGER.warn("Could not lower the priority of background threads, they keep the normal one: {}", throwable.toString());
        }
    }

    private static final class LibC {
        static {
            Native.register(LibC.class, "c");
        }

        /** Linux changes only the calling thread. */
        static native int nice(int increment);
    }
}
