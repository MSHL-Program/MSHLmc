package kr.maeshil.mshl.thread;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.IntConsumer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Shares read-only work with a few threads while the main thread waits, so nothing can change in the meantime.
 * The work must not change the world or call plugins, and must not throw.
 */
@NullMarked
public final class ReadOnlyWorkers {
    private static @Nullable ThreadPoolExecutor pool; // main thread only

    private final int batches;
    private final IntConsumer work;
    private final AtomicInteger next = new AtomicInteger();
    private final AtomicInteger finished = new AtomicInteger();
    private final Thread main = Thread.currentThread();

    private ReadOnlyWorkers(final int batches, final IntConsumer work) {
        this.batches = batches;
        this.work = work;
    }

    /** Runs every batch from 0 to batches - 1, on this thread and up to {@code threads} others, and returns when all are done. */
    public static void run(final int batches, final int threads, final IntConsumer work) {
        final ReadOnlyWorkers job = new ReadOnlyWorkers(batches, work);
        ThreadPoolExecutor pool = ReadOnlyWorkers.pool;
        if (pool == null) {
            final AtomicInteger id = new AtomicInteger();
            pool = new ThreadPoolExecutor(threads, threads, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
                final Thread thread = new Thread(task, "MSHL Reader #" + id.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            });
            pool.allowCoreThreadTimeOut(true);
            ReadOnlyWorkers.pool = pool;
        } else if (pool.getMaximumPoolSize() < threads) {
            pool.setMaximumPoolSize(threads);
            pool.setCorePoolSize(threads);
        }
        for (int i = Math.min(threads, batches - 1); i > 0; i--) {
            pool.execute(job::work);
        }
        try {
            job.work();
        } finally {
            // Never leave before the others are done with the world.
            for (int spins = 0; job.finished.get() < batches; spins++) {
                if (spins < 1000) Thread.onSpinWait(); else LockSupport.parkNanos(50_000L);
            }
        }
    }

    private void work() {
        for (int batch; (batch = this.next.getAndIncrement()) < this.batches; ) {
            try {
                this.work.accept(batch);
            } finally {
                if (this.finished.incrementAndGet() == this.batches && Thread.currentThread() != this.main) LockSupport.unpark(this.main);
            }
        }
    }
}
