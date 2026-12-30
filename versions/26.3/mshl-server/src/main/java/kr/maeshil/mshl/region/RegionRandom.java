package kr.maeshil.mshl.region;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.BitRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import org.jspecify.annotations.NullMarked;

/** A shared random source that gives every region thread its own numbers. */
@NullMarked
public final class RegionRandom implements BitRandomSource {
    private final BitRandomSource main;

    private RegionRandom(final BitRandomSource main) {
        this.main = main;
    }

    public static BitRandomSource wrap(final BitRandomSource main) {
        return RegionTicker.isEnabled() ? new RegionRandom(main) : main;
    }

    private BitRandomSource current() {
        return Thread.currentThread() instanceof final RegionThread thread ? thread.random : this.main;
    }

    @Override public RandomSource fork() { return this.current().fork(); }
    @Override public PositionalRandomFactory forkPositional() { return this.current().forkPositional(); }
    @Override public void setSeed(final long seed) { this.current().setSeed(seed); }
    @Override public void consumeCount(final int count) { this.current().consumeCount(count); }
    @Override public int next(final int bits) { return this.current().next(bits); }
    @Override public int nextInt() { return this.current().nextInt(); }
    @Override public int nextInt(final int bound) { return this.current().nextInt(bound); }
    @Override public long nextLong() { return this.current().nextLong(); }
    @Override public boolean nextBoolean() { return this.current().nextBoolean(); }
    @Override public float nextFloat() { return this.current().nextFloat(); }
    @Override public double nextDouble() { return this.current().nextDouble(); }
    @Override public double nextGaussian() { return this.current().nextGaussian(); }
}
