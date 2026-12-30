package kr.maeshil.mshl.spawn;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers;
import com.mojang.logging.LogUtils;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import kr.maeshil.mshl.thread.ReadOnlyWorkers;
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
 * When a plugin changes a block from a spawn event, all answers that are left are dropped, as mobs may fit there now.
 * Chunks without any attempt left are not visited by the main thread at all, so the worker also counts their inhabited time.
 * Anything that is not safe to read from another thread calls {@link #bailIfScouting()}, which leaves the attempt to the main thread.
 */
@NullMarked
public final class SpawnScout implements ReadOnlyWorkers.Job {
    /** -Dmshl.verify-spawning=true runs every attempt on the main thread as well and reports wrong predictions. */
    public static final boolean VERIFY = Boolean.getBoolean("mshl.verify-spawning");
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int MIN_CHUNKS = 64;
    private static final int BATCH = 8;
    private static final byte NOTHING = 1;
    /** What the main thread still has to do for a chunk. */
    private static final byte FAR = 0, QUIET = 1, PENDING = 2;
    private static boolean reportedFailure;
    private static long attempts, skipped, wrong, spawned, nextReport;

    private final ServerLevel level;
    private final LevelChunk[] chunks;
    private final boolean allNear;
    private final byte[] states;
    private final long timeInhabited;
    private final boolean visitAll;
    private final int[] limits;
    private final MobCategory[] categories;
    private final byte[] results;
    private final long seed;
    private final double[] playerX, playerY, playerZ;
    private final double maxDistanceSqr;
    public final boolean hasPreSpawnListeners;
    private final ChunkGenerator generator;
    private boolean outdated;

    private static final class Bail extends RuntimeException {
        private static final Bail INSTANCE = new Bail();

        private Bail() {
            super("Not safe to read while scouting mob spawns", null, false, false);
        }
    }

    public static boolean isWorker() {
        return ReadOnlyWorkers.isReader();
    }

    public static void bailIfScouting() {
        if (ReadOnlyWorkers.isReading()) throw Bail.INSTANCE;
    }

    /** Called on every block change. The answers of the world are only kept until its mobs were spawned, so this is rare. */
    public static void blockChanged(final ServerLevel level) {
        final SpawnScout scout = level.getChunkSource().mshl$spawnScout;
        if (scout != null) scout.outdated = true;
    }

    private SpawnScout(final ServerLevel level, final LevelChunk[] chunks, final boolean allNear, final List<MobCategory> categories, final long timeInhabited) {
        this.level = level;
        this.chunks = chunks;
        this.allNear = allNear;
        this.states = new byte[chunks.length];
        this.timeInhabited = timeInhabited;
        // These count failed attempts for each chunk, or roll again for each attempt.
        this.visitAll = VERIFY || org.dreeam.leaf.config.modules.opt.ThrottleNaturalMobSpawning.enabled
            || level.paperConfig().entities.spawning.spawningThrottle.failedAttemptsThreshold.enabled();
        this.categories = categories.toArray(new MobCategory[0]);
        this.limits = categories.stream().mapToInt(category -> NaturalSpawner.mshl$limit(level, category)).toArray();
        this.results = new byte[this.chunks.length * this.categories.length];
        this.seed = level.getRandom().nextLong();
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

    /** False when the attempts should simply run as usual. */
    public static boolean canRun(final ServerLevel level, final List<MobCategory> categories) {
        return ParallelMobSpawning.enabled && !categories.isEmpty() && level.moonrise$getPlayerTickingChunks().size() >= MIN_CHUNKS
            && level.paperConfig().entities.spawning.perPlayerMobSpawns // the other limit calculator caches while reading
            && !org.dreeam.leaf.config.modules.misc.SecureSeed.enabled;
    }

    /** Only call this when {@link #canRun} is true. Finds the chunks near players itself when they are not given. */
    public static SpawnScout prepare(final ServerLevel level, final @Nullable List<LevelChunk> nearChunks, final List<MobCategory> categories, final long timeInhabited) {
        final ReferenceList<LevelChunk> ticking = level.moonrise$getPlayerTickingChunks();
        final LevelChunk[] chunks = nearChunks != null ? nearChunks.toArray(new LevelChunk[0]) : Arrays.copyOf(ticking.getRawDataUnchecked(), ticking.size());
        return new SpawnScout(level, chunks, nearChunks != null, categories, timeInhabited);
    }

    @Override
    public int batches() {
        return (this.chunks.length + BATCH - 1) / BATCH;
    }

    @Override
    public void run(final int batch) {
        for (int i = batch * BATCH, end = Math.min(this.chunks.length, i + BATCH); i < end; i++) {
            this.states[i] = PENDING;
            try {
                this.states[i] = this.scoutChunk(i);
            } catch (final Throwable throwable) {
                this.failed(throwable);
            }
        }
    }

    private byte scoutChunk(final int index) {
        final LevelChunk chunk = this.chunks[index];
        if (!this.allNear && !this.level.getChunkSource().chunkMap.mshl$isNearPlayer(chunk)) return FAR;
        chunk.incrementInhabitedTime(this.timeInhabited);
        if (!this.level.getWorldBorder().isWithinBounds(chunk.getPos())) return QUIET;
        final NearbyPlayers.TrackedChunk nearby = chunk.moonrise$getChunkHolder().holderData.nearbyPlayers;
        final ReferenceList<ServerPlayer> players = nearby == null ? null : nearby.getPlayers(NearbyPlayers.NearbyMapType.TICK_VIEW_DISTANCE);
        if (players == null) return QUIET;
        boolean pending = false;
        long nothing = 0L;
        for (int c = 0; c < this.categories.length; c++) {
            final MobCategory category = this.categories[c];
            try {
                if (!this.mayAttempt(players, category, this.limits[c])) continue;
                if (NaturalSpawner.mshl$scoutAttempt(category, this.level, chunk, this.generator, this.random(chunk, category), this)) {
                    pending = true;
                } else {
                    this.results[index * this.categories.length + c] = NOTHING;
                    nothing |= 1L << c;
                }
            } catch (final Bail ignored) {
                pending = true; // left to the main thread
            } catch (final Throwable throwable) {
                pending = true;
                this.failed(throwable);
            }
        }
        if (pending || this.visitAll) return PENDING;
        for (int c = 0; nothing != 0L; c++, nothing >>>= 1) {
            if ((nothing & 1L) != 0L) chunk.failedSpawnAttempts[this.categories[c].ordinal()]++;
        }
        return QUIET;
    }

    /** Same per-player limit as in spawnForChunk. Spawning only ever counts up, so a limit that is reached now stays reached. */
    private boolean mayAttempt(final ReferenceList<ServerPlayer> players, final MobCategory category, final int limit) {
        final ServerPlayer[] raw = players.getRawDataUnchecked();
        final int size = players.size();
        for (int i = 0; i < size; i++) {
            if (limit - this.level.getChunkSource().chunkMap.getMobCountNear(raw[i], category) <= 0) return false;
        }
        return size > 0;
    }

    private void failed(final Throwable throwable) {
        if (reportedFailure) return;
        reportedFailure = true;
        LOGGER.warn("Could not scout a mob spawn attempt, leaving it to the main thread", throwable);
    }

    public int size() {
        return this.chunks.length;
    }

    /** The chunk when mobs may spawn in it this tick, or null when it is too far from players. */
    public @Nullable LevelChunk near(final int index) {
        return this.states[index] == FAR ? null : this.chunks[index];
    }

    /** The chunk when the main thread still has to try to spawn mobs in it, otherwise null. */
    public @Nullable LevelChunk pending(final int index) {
        return this.states[index] == PENDING || this.outdated && this.states[index] == QUIET ? this.chunks[index] : null;
    }

    public boolean nothingSpawns(final int chunkIndex, final int categoryIndex) {
        return !this.outdated && this.results[chunkIndex * this.categories.length + categoryIndex] == NOTHING;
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
                // When this finds the mob, something changed the world after it was scouted. Otherwise the scout follows other rules than the game.
                LOGGER.error("Wrong mob spawn prediction: {} {} {} spawned {}, scouting again finds {}", this.level.dimension().identifier(), chunk.getPos(), category, spawnCount,
                    NaturalSpawner.mshl$scoutAttempt(category, this.level, chunk, this.generator, this.random(chunk, category), this));
            }
        }
        if (System.nanoTime() - nextReport > 0L) {
            nextReport = System.nanoTime() + TimeUnit.SECONDS.toNanos(10L);
            LOGGER.info("Mob spawn check: {} attempts, {} predicted empty, {} wrong, {} spawned", attempts, skipped, wrong, spawned);
        }
    }
}
