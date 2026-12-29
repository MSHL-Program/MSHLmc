package kr.maeshil.mshl.thread;

import com.mojang.logging.LogUtils;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Threads that help the main thread for a few milliseconds of every tick. Only the main thread may call the methods.
 * The threads never end, so their number never exceeds the most threads that were asked for, and neither do numbers given to them.
 * Do not let them spin while they wait for work: on a busy computer that takes the CPU away from the main thread and makes ticks longer.
 */
@NullMarked
public final class HelperPool {
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private final ThreadFactory factory;
    private @Nullable ThreadPoolExecutor pool;

    public HelperPool(final ThreadFactory factory) {
        this.factory = factory;
    }

    /** Lets up to that many threads run the work, which must return at once when there is nothing left to do. */
    public void start(final Runnable work, final int threads) {
        ThreadPoolExecutor pool = this.pool;
        if (pool == null) {
            this.pool = pool = new ThreadPoolExecutor(threads, threads, 0L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), this.factory);
        } else if (pool.getMaximumPoolSize() < threads) {
            pool.setMaximumPoolSize(threads);
            pool.setCorePoolSize(threads);
        }
        final Runnable task = () -> {
            try {
                work.run();
            } catch (final Throwable throwable) { // would end the thread
                LOGGER.error("A helper thread failed", throwable);
            }
        };
        for (int i = 0; i < threads; i++) pool.execute(task);
    }
}
