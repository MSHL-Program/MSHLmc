package kr.maeshil.mshl.tracker;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers;
import ca.spottedleaf.moonrise.patches.chunk_system.entity.ChunkSystemEntity;
import ca.spottedleaf.moonrise.patches.entity_tracker.EntityTrackerEntity;
import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import kr.maeshil.mshl.thread.ReadOnlyWorkers;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import org.dreeam.leaf.config.modules.async.ParallelEntityTracking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Finds the entities whose viewers do not change this tick, on several threads while the main thread waits.
 * <p>
 * Workers only read, and only ever answer "nothing changes". The main thread runs the original code for every other entity,
 * so showing, hiding and plugin events stay on the main thread and in order.
 */
@NullMarked
public final class TrackerScout {
    /** -Dmshl.verify-tracking=true runs the original code for every entity as well and reports wrong answers. */
    public static final boolean VERIFY = Boolean.getBoolean("mshl.verify-tracking");
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int MIN_PAIRS = VERIFY ? 1 : 4096;
    private static final int BATCH = 8;
    private static boolean applying; // main thread only, others may see an old value and that is fine
    private static boolean outdated;
    private static boolean reportedFailure;
    private static long checked, unchanged, wrong, changed, nextReport;

    private final Entity[] entities;
    private final boolean[] upToDate;

    private TrackerScout(final Entity[] entities) {
        this.entities = entities;
        this.upToDate = new boolean[entities.length];
    }

    /** Returns null when the tracker should simply run as usual. */
    public static @Nullable TrackerScout run(final ServerLevel level, final ReferenceList<Entity> trackerEntities) {
        if (!ParallelEntityTracking.enabled || (long) trackerEntities.size() * level.players().size() < MIN_PAIRS) {
            return null;
        }
        final TrackerScout scout = new TrackerScout(java.util.Arrays.copyOf(trackerEntities.getRawDataUnchecked(), trackerEntities.size(), Entity[].class));
        ReadOnlyWorkers.run((scout.entities.length + BATCH - 1) / BATCH, ParallelEntityTracking.threads, scout::scout);
        outdated = false;
        applying = true;
        return scout;
    }

    public static void finish() {
        applying = false;
    }

    /** Plugins may move entities from events while the tracker runs. The answers for the entities that are left are then not used. */
    public static void stateChanged() {
        if (applying) outdated = true;
    }

    /** Entities and players from plugins may run plugin code, which belongs on the main thread. */
    public static boolean isFromPlugin(final Object object) {
        return object.getClass().getClassLoader() != TrackerScout.class.getClassLoader();
    }

    private void scout(final int batch) {
        for (int i = batch * BATCH, end = Math.min(this.entities.length, i + BATCH); i < end; i++) {
            final Entity entity = this.entities[i];
            try {
                final ChunkMap.TrackedEntity tracker = ((EntityTrackerEntity) entity).moonrise$getTrackedEntity();
                this.upToDate[i] = tracker != null && tracker.getClass() == ChunkMap.TrackedEntity.class && !isFromPlugin(entity)
                    && tracker.mshl$isUpToDate(((ChunkSystemEntity) entity).moonrise$getChunkData().nearbyPlayers);
            } catch (final Throwable throwable) {
                if (!reportedFailure) {
                    reportedFailure = true;
                    LOGGER.warn("Could not check who sees an entity, leaving it to the main thread", throwable);
                }
            }
        }
    }

    public void tick(final int index, final Entity entity, final ChunkMap.TrackedEntity tracker, final NearbyPlayers.@Nullable TrackedChunk chunk) {
        final boolean skip = !outdated && index < this.entities.length && this.entities[index] == entity && this.upToDate[index];
        if (VERIFY) {
            this.verify(skip, entity, tracker, chunk);
        } else if (skip) {
            tracker.mshl$markUpToDate(chunk);
        } else {
            tracker.moonrise$tick(chunk);
        }
    }

    private void verify(final boolean skip, final Entity entity, final ChunkMap.TrackedEntity tracker, final NearbyPlayers.@Nullable TrackedChunk chunk) {
        final Set<ServerPlayerConnection> before = Set.copyOf(tracker.seenBy);
        tracker.moonrise$tick(chunk);
        final boolean same = before.equals(tracker.seenBy);
        checked++;
        if (!same) changed++;
        if (skip) {
            unchanged++;
            if (!same) {
                wrong++;
                LOGGER.error("Wrong entity tracking prediction: {} was seen by {} players, now {}", entity, before.size(), tracker.seenBy.size());
            }
        }
        if (System.nanoTime() - nextReport > 0L) {
            nextReport = System.nanoTime() + TimeUnit.SECONDS.toNanos(10L);
            LOGGER.info("Entity tracking check: {} entities, {} predicted unchanged, {} wrong, {} changed", checked, unchanged, wrong, changed);
        }
    }
}
