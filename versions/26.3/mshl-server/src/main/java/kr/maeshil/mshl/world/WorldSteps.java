package kr.maeshil.mshl.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import kr.maeshil.mshl.region.RegionTicker;
import kr.maeshil.mshl.thread.ReadOnlyWorkers;
import kr.maeshil.mshl.tracker.TrackerScout;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.dreeam.leaf.config.modules.async.ParallelEntityTracking;
import org.dreeam.leaf.config.modules.async.ParallelMobSpawning;
import org.dreeam.leaf.config.modules.async.ParallelRandomTicks;
import org.dreeam.leaf.config.modules.async.RegionTicking;
import org.dreeam.leaf.config.modules.gameplay.Knockback;
import org.jspecify.annotations.NullMarked;

/**
 * Ticks all worlds step by step instead of one after another, so that helper threads get the work of all worlds at once.
 * The main thread still does one world after another in every step, and the order inside of a world stays the same.
 */
@NullMarked
public final class WorldSteps {
    private WorldSteps() {
    }

    public static boolean isEnabled() {
        return ParallelMobSpawning.enabled || ParallelEntityTracking.enabled || ParallelRandomTicks.enabled || RegionTicking.enabled;
    }

    /** Continues after {@link ServerLevel#tick}, which stops before the chunks are ticked. */
    public static void finish(final MinecraftServer server, final BooleanSupplier hasTimeLeft) {
        final List<ServerLevel> levels = new ArrayList<>();
        server.getAllLevels().forEach(levels::add);

        final List<ReadOnlyWorkers.Job> jobs = new ArrayList<>();
        server.mshl$forEachLevel(levels, level -> level.getChunkSource().mshl$prepareChunkTick(jobs));
        ReadOnlyWorkers.run(jobs, Math.max(ParallelMobSpawning.threads, ParallelRandomTicks.threads));
        server.mshl$forEachLevel(levels, ServerLevel::mshl$tickChunks);

        if (!Knockback.useLegacyTrackerTicking) {
            TrackerScout.run(levels);
            server.mshl$forEachLevel(levels, level -> level.getChunkSource().chunkMap.tick());
            TrackerScout.finish(levels);
        }

        server.mshl$forEachLevel(levels, level -> {
            level.getChunkSource().mshl$tickEnd(hasTimeLeft);
            level.mshl$tickAfterChunks();
        });
        RegionTicker.tickCollected();
        server.mshl$forEachLevel(levels, level -> {
            level.mshl$tickAfterEntities();
            level.explosionDensityCache.clear();
        });
        levels.forEach(server::mshl$recordTickTimes);
    }
}
