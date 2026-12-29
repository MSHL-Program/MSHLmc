package kr.maeshil.mshl.thread;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Shares read-only work with a few threads while the main thread waits, so nothing can change in the meantime.
 * The work must not change the world or call plugins, and must not throw.
 */
@NullMarked
public final class ReadOnlyWorkers {
    /** Work in independent batches. Must not change anything outside of its own batch, and must not throw. */
    public interface Job {
        int batches();

        void run(int batch);
    }

    private static final AtomicInteger ID = new AtomicInteger();
    private static final HelperPool POOL = new HelperPool(task -> new Reader(task, "MSHL Reader #" + ID.incrementAndGet()));
    private static @Nullable Thread readingMain; // only its own thread needs to see the current value

    private final Job[] jobs;
    private final int[] ends; // of the batches of each job, when all batches are counted together
    private final int batches;
    private final AtomicInteger next = new AtomicInteger();
    private final AtomicInteger finished = new AtomicInteger();
    private final Thread main = Thread.currentThread();

    private static final class Reader extends Thread {
        private Reader(final Runnable task, final String name) {
            super(task, name);
            this.setDaemon(true);
        }
    }

    /** True on the helper threads, but not on the main thread, which may still use its own caches. */
    public static boolean isReader() {
        return Thread.currentThread() instanceof Reader;
    }

    /** True on every thread that takes part, so nothing may be changed. */
    public static boolean isReading() {
        final Thread thread = Thread.currentThread();
        return thread instanceof Reader || thread == readingMain;
    }

    private ReadOnlyWorkers(final List<? extends Job> jobs) {
        this.jobs = jobs.toArray(new Job[0]);
        this.ends = new int[this.jobs.length];
        int batches = 0;
        for (int i = 0; i < this.jobs.length; i++) this.ends[i] = batches += this.jobs[i].batches();
        this.batches = batches;
    }

    /**
     * Runs all batches of all jobs, on this thread and up to {@code threads} others, and returns when all are done.
     * Waking the others takes a while, so it is better to do much at once.
     */
    public static void run(final List<? extends Job> jobs, final int threads) {
        final ReadOnlyWorkers job = new ReadOnlyWorkers(jobs);
        final int batches = job.batches;
        if (batches == 0) return;
        POOL.start(job::work, Math.min(threads, batches - 1));
        readingMain = job.main;
        try {
            job.work();
        } finally {
            readingMain = null;
            // Never leave before the others are done with the world.
            for (int spins = 0; job.finished.get() < batches; spins++) {
                if (spins < 1000) Thread.onSpinWait(); else LockSupport.parkNanos(50_000L);
            }
        }
    }

    private void work() {
        int job = 0;
        for (int batch; (batch = this.next.getAndIncrement()) < this.batches; ) {
            while (batch >= this.ends[job]) job++;
            try {
                this.jobs[job].run(job == 0 ? batch : batch - this.ends[job - 1]);
            } finally {
                if (this.finished.incrementAndGet() == this.batches && Thread.currentThread() != this.main) LockSupport.unpark(this.main);
            }
        }
    }
}
