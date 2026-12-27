package kr.maeshil.mshl.region;

import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.common.util.ThreadUnsafeRandom;
import net.minecraft.world.level.levelgen.BitRandomSource;
import net.minecraft.world.level.levelgen.RandomSupport;
import org.dreeam.leaf.util.FastBitRadixSort;

import org.dreeam.leaf.world.EntityCollisionCache;
import org.jspecify.annotations.NullMarked;

/** Ticks mobs of one region at a time. Holds its own copy of everything the server normally reuses between entity ticks. */
@NullMarked
public final class RegionThread extends TickThread {
    public final int index;
    public final FastBitRadixSort sort = new FastBitRadixSort();
    public final EntityCollisionCache collisions = new EntityCollisionCache();
    final BitRandomSource random = new ThreadUnsafeRandom(RandomSupport.generateUniqueSeed());

    RegionThread(final Runnable task, final int index) {
        super(task, "MSHL Region #" + (index + 1));
        this.index = index;
        this.setDaemon(true);
    }
}
