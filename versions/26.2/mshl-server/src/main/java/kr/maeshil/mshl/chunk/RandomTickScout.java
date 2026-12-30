package kr.maeshil.mshl.chunk;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.list.ShortList;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Arrays;
import kr.maeshil.mshl.thread.ReadOnlyWorkers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.gamerules.GameRules;
import org.dreeam.leaf.config.modules.async.ParallelRandomTicks;
import org.dreeam.leaf.config.modules.gameplay.IceAndSnowChance;
import org.dreeam.leaf.config.modules.opt.OptimizeRandomTick;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Rolls this tick's random block ticks on several threads while the main thread waits.
 * <p>
 * Workers only read: they pick random positions and remember those where a block wants random ticks, and where ice or snow may form.
 * The main thread then ticks these blocks one after another with the original code, so block changes and plugin events stay there.
 */
@NullMarked
public final class RandomTickScout implements ReadOnlyWorkers.Job {
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int MIN_CHUNKS = 64;
    private static final int BATCH = 8;
    private static final int WEATHER = 1 << 31; // otherwise the index of the section above the position inside of it
    private static boolean reportedFailure;

    private final ServerLevel level;
    private final LevelChunk[] chunks;
    private final LongArrayList[] picks; // for each batch: the index of the chunk above one of the above
    private final int speed;
    private final long seed;
    private final boolean weather;
    private final boolean raining;

    private RandomTickScout(final ServerLevel level, final LevelChunk[] chunks, final int speed) {
        this.level = level;
        this.chunks = chunks;
        this.picks = new LongArrayList[(chunks.length + BATCH - 1) / BATCH];
        this.speed = speed;
        this.seed = level.getRandom().nextLong();
        this.weather = !level.paperConfig().environment.disableIceAndSnow;
        this.raining = level.isRaining();
    }

    /** Returns null when the chunks should be ticked as usual. */
    public static @Nullable RandomTickScout prepare(final ServerLevel level) {
        final ReferenceList<LevelChunk> chunks = level.moonrise$getEntityTickingChunks();
        final int speed = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        if (!ParallelRandomTicks.enabled || speed <= 0 || chunks.size() < MIN_CHUNKS || OptimizeRandomTick.enabled) return null;
        return new RandomTickScout(level, Arrays.copyOf(chunks.getRawDataUnchecked(), chunks.size()), speed);
    }

    @Override
    public int batches() {
        return this.picks.length;
    }

    @Override
    public void run(final int batch) {
        final LongArrayList picks = this.picks[batch] = new LongArrayList();
        final XoroshiroRandomSource random = new XoroshiroRandomSource(this.seed ^ HashCommon.murmurHash3(batch + 1L));
        for (int i = batch * BATCH, end = Math.min(this.chunks.length, i + BATCH); i < end; i++) {
            try {
                this.pick(i, picks, random);
            } catch (final Throwable throwable) {
                if (!reportedFailure) {
                    reportedFailure = true;
                    LOGGER.warn("Could not pick the random ticks of a chunk", throwable);
                }
            }
        }
    }

    private void pick(final int index, final LongArrayList picks, final XoroshiroRandomSource random) {
        final LevelChunk chunk = this.chunks[index];
        if (this.weather) {
            for (int i = 0; i < this.speed; i++) {
                if (random.nextInt(IceAndSnowChance.iceAndSnowChance) != 0) continue;
                final int position = random.nextInt() & 0xFF;
                if (this.mayFreeze(chunk, position)) picks.add((long) index << 32 | (WEATHER | position) & 0xFFFFFFFFL);
            }
        }
        final LevelChunkSection[] sections = chunk.getSections();
        for (int s = 0; s < sections.length; s++) {
            final LevelChunkSection section = sections[s];
            if (!section.isRandomlyTickingBlocks()) continue;
            final ShortList ticking = section.moonrise$getTickingBlockList();
            for (int i = 0; i < this.speed; i++) {
                final int block = random.nextInt() & 0xFFF;
                if (block < ticking.size()) picks.add((long) index << 32 | (long) s << 12 | ticking.getRaw(block) & 0xFFF);
            }
        }
    }

    /** While it does not rain, only cold places do anything. When in doubt, the main thread looks again. */
    private boolean mayFreeze(final LevelChunk chunk, final int position) {
        if (this.raining || !chunk.hasPrimedHeightmap(Heightmap.Types.MOTION_BLOCKING)) return true;
        try {
            return this.isCold(chunk, position);
        } catch (final RuntimeException exception) { // not safe to read from here, see SpawnScout.bailIfScouting
            return true;
        }
    }

    private boolean isCold(final LevelChunk chunk, final int position) {
        final int x = position & 15, z = position >> 4;
        final BlockPos surface = new BlockPos(chunk.getPos().getMinBlockX() + x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1, chunk.getPos().getMinBlockZ() + z);
        return !this.level.getBiome(surface).value().warmEnoughToRain(surface.below(), this.level.getSeaLevel());
    }

    /** Ticks the blocks that were picked. */
    public void apply() {
        final ReferenceList<LevelChunk> ticking = this.level.moonrise$getEntityTickingChunks();
        for (final LongArrayList picks : this.picks) {
            final long[] raw = picks.elements();
            LevelChunk last = null;
            boolean stillTicking = false;
            for (int i = 0, size = picks.size(); i < size; i++) {
                final LevelChunk chunk = this.chunks[(int) (raw[i] >>> 32)];
                if (chunk != last) {
                    last = chunk;
                    stillTicking = ticking.contains(chunk); // a plugin may have unloaded it since
                }
                if (!stillTicking) continue;
                final int pick = (int) raw[i];
                final int blockX = chunk.getPos().getMinBlockX(), blockZ = chunk.getPos().getMinBlockZ();
                if ((pick & WEATHER) != 0) {
                    this.level.tickPrecipitation(new BlockPos(blockX + (pick & 15), 0, blockZ + (pick >> 4 & 15)));
                    continue;
                }
                final int section = pick >>> 12;
                final BlockState state = chunk.getSection(section).getBlockState(pick & 15, pick >> 8 & 15, pick >> 4 & 15);
                if (!state.isRandomlyTicking()) continue; // changed by an earlier random tick
                state.randomTick(this.level, new BlockPos(blockX | pick & 15, chunk.getSectionYFromSectionIndex(section) << 4 | pick >> 8 & 15, blockZ | pick >> 4 & 15), this.level.simpleRandom);
            }
            this.level.moonrise$midTickTasks();
        }
    }
}
