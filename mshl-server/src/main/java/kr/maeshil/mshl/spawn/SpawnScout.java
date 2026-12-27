package kr.maeshil.mshl.spawn;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.dreeam.leaf.config.modules.async.ParallelMobSpawning;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Tries this tick's natural spawn attempts ahead of time on several threads while the main thread waits, so the world does not change.
 * <p>
 * Workers only read, and only ever answer "this attempt does nothing". Every other attempt is run from the start by the main thread,
 * with the same random seed and the original code, so spawning, limits and plugin events stay on the main thread and in order.
 * Anything that is not safe to read from another thread calls {@link #bailIfScouting()}, which leaves the attempt to the main thread.
 */
@NullMarked
public final class SpawnScout {
    /** -Dmshl.verify-spawning=true runs every attempt on the main thread as well and reports wrong predictions. */
    public static final boolean VERIFY = Boolean.getBoolean("mshl.verify-spawning");
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int MIN_CHUNKS = 64;
    private static final int BATCH = 8;
    private static final byte NOTHING = 1;
    private static @Nullable ThreadPoolExecutor pool;
    private static @Nullable Thread scoutingMain; // only its own thread needs to see the current value
    private static boolean reportedFailure;
    private static long attempts, skipped, wrong, spawned, nextReport;

    private final ServerLevel level;
    private final Object[] chunks;
    private final MobCategory[] categories;
    private final byte[] results;
    private final long seed;
    private final double[] playerX, playerY, playerZ;
    private final double maxDistanceSqr;
    public final boolean hasPreSpawnListeners;
    private final ChunkGenerator generator;
    private final AtomicInteger next = new AtomicInteger();
    private final AtomicInteger finished = new AtomicInteger();
    private final Thread main = Thread.currentThread();

    private static final class Worker extends Thread {
        private static final AtomicInteger ID = new AtomicInteger();

        private Worker(final Runnable task) {
            super(task, "MSHL Mob Spawning #" + ID.incrementAndGet());
            this.setDaemon(true);
        }
    }

    private static final class Bail extends RuntimeException {
        private static final Bail INSTANCE = new Bail();

        private Bail() {
            super("Not safe to read while scouting mob spawns", null, false, false);
        }
    }

    public static boolean isWorker() {
        return Thread.currentThread() instanceof Worker;
    }

    public static void bailIfScouting() {
        final Thread thread = Thread.currentThread();
        if (thread instanceof Worker || thread == scoutingMain) {
            throw Bail.INSTANCE;
        }
    }

    private SpawnScout(final ServerLevel level, final List<LevelChunk> chunks, final List<MobCategory> categories) {
        this.level = level;
        this.chunks = chunks.toArray();
        this.categories = categories.toArray(new MobCategory[0]);
        this.results = new byte[this.chunks.length * this.categories.length];
        this.seed = level.random.nextLong();
        this.generator = level.getChunkSource().getGenerator();
        this.hasPreSpawnListeners = com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent.getHandlerList().getRegisteredListeners().length != 0;
        this.maxDistanceSqr = org.dreeam.leaf.config.modules.opt.OptimizeMobSpawning.enabled ? 16384.0 : Double.POSITIVE_INFINITY; // same cap as NatureSpawnChunkMap
        final List<ServerPlayer> players = level.players();
        final double[] x = new double[players.size()], y = new double[players.size()], z = new double[players.size()];
        int count = 0;
        for (final ServerPlayer player : players) {
            if (!player.isSpectator() && !(level.purpurConfig.mobSpawningIgnoreCreativePlayers && player.isCreative())) {
                x[count] = player.getX();
                y[count] = player.getY();
                z[count++] = player.getZ();
            }
        }
        this.playerX = java.util.Arrays.copyOf(x, count);
        this.playerY = java.util.Arrays.copyOf(y, count);
        this.playerZ = java.util.Arrays.copyOf(z, count);
    }

    /** Returns null when the attempts should simply run as usual. */
    public static @Nullable SpawnScout run(final ServerLevel level, final List<LevelChunk> chunks, final List<MobCategory> categories) {
        if (!ParallelMobSpawning.enabled || categories.isEmpty() || chunks.size() < MIN_CHUNKS
            || !level.paperConfig().entities.spawning.perPlayerMobSpawns // the other limit calculator caches while reading
            || org.dreeam.leaf.config.modules.misc.SecureSeed.enabled) {
            return null;
        }
        final SpawnScout scout = new SpawnScout(level, chunks, categories);
        final int batches = scout.batches();
        ThreadPoolExecutor pool = SpawnScout.pool;
        if (pool == null) {
            final int threads = ParallelMobSpawning.threads;
            pool = new ThreadPoolExecutor(threads, threads, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), Worker::new);
            pool.allowCoreThreadTimeOut(true);
            SpawnScout.pool = pool;
        }
        for (int i = Math.min(pool.getMaximumPoolSize(), batches - 1); i > 0; i--) {
            pool.execute(scout::work);
        }
        scoutingMain = scout.main;
        try {
            scout.work();
        } finally {
            scoutingMain = null;
            // Never leave before the workers are done with the world.
            for (int spins = 0; scout.finished.get() < batches; spins++) {
                if (spins < 1000) Thread.onSpinWait(); else LockSupport.parkNanos(50_000L);
            }
        }
        return scout;
    }

    private int batches() {
        return (this.chunks.length + BATCH - 1) / BATCH;
    }

    private void work() {
        final int batches = this.batches();
        for (int batch; (batch = this.next.getAndIncrement()) < batches; ) {
            try {
                for (int i = batch * BATCH, end = Math.min(this.chunks.length, i + BATCH); i < end; i++) {
                    this.scoutChunk(i);
                }
            } finally {
                if (this.finished.incrementAndGet() == batches && Thread.currentThread() != this.main) LockSupport.unpark(this.main);
            }
        }
    }

    private void scoutChunk(final int index) {
        final LevelChunk chunk = (LevelChunk) this.chunks[index];
        if (!this.level.getWorldBorder().isWithinBounds(chunk.getPos())) return;
        for (int c = 0; c < this.categories.length; c++) {
            final MobCategory category = this.categories[c];
            try {
                if (NaturalSpawner.mshl$mayAttempt(this.level, chunk, category)
                    && !NaturalSpawner.mshl$scoutAttempt(category, this.level, chunk, this.generator, this.random(chunk, category), this)) {
                    this.results[index * this.categories.length + c] = NOTHING;
                }
            } catch (final Bail ignored) {
                // left to the main thread
            } catch (final Throwable throwable) {
                if (!reportedFailure) {
                    reportedFailure = true;
                    LOGGER.warn("Could not scout a mob spawn attempt, leaving it to the main thread", throwable);
                }
            }
        }
    }

    public boolean nothingSpawns(final int chunkIndex, final int categoryIndex) {
        return this.results[chunkIndex * this.categories.length + categoryIndex] == NOTHING;
    }

    /** The scout and the main thread must get the same numbers for the same attempt. */
    public RandomSource random(final LevelChunk chunk, final MobCategory category) {
        return new XoroshiroRandomSource(this.seed ^ it.unimi.dsi.fastutil.HashCommon.murmurHash3(chunk.coordinateKey * 31L + category.ordinal()));
    }

    public double nearestPlayerSqr(final double x, final double y, final double z) {
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < this.playerX.length; i++) {
            final double dx = this.playerX[i] - x, dy = this.playerY[i] - y, dz = this.playerZ[i] - z;
            nearest = Math.min(nearest, dx * dx + dy * dy + dz * dz);
        }
        return nearest == Double.POSITIVE_INFINITY ? nearest : Math.min(nearest, this.maxDistanceSqr);
    }

    public void verify(final boolean nothing, final int spawnCount, final LevelChunk chunk, final MobCategory category) {
        attempts++;
        spawned += spawnCount;
        if (nothing) {
            skipped++;
            if (spawnCount != 0) {
                wrong++;
                LOGGER.error("Wrong mob spawn prediction: {} {} spawned {}", chunk.getPos(), category, spawnCount);
            }
        }
        if (System.nanoTime() - nextReport > 0L) {
            nextReport = System.nanoTime() + TimeUnit.SECONDS.toNanos(10L);
            LOGGER.info("Mob spawn check: {} attempts, {} predicted empty, {} wrong, {} spawned", attempts, skipped, wrong, spawned);
        }
    }
}
