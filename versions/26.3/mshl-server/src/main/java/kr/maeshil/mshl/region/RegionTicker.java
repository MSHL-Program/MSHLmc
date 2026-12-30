package kr.maeshil.mshl.region;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Supplier;
import kr.maeshil.mshl.thread.HelperPool;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.entity.EntityTickList;
import org.dreeam.leaf.config.modules.async.RegionTicking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Ticks vanilla mobs of regions that are far apart at the same time.
 * <p>
 * Regions are {@value #REGION_CHUNKS}x{@value #REGION_CHUNKS} chunks. A region only starts while none of the eight regions around it is
 * ticked, so two regions of one world that are ticked at the same time always have a whole region between them. The mobs of all worlds
 * are ticked together, after everything else that worlds do before their mobs. While a round runs, no thread may change anything but the mobs of its own region.
 * Everything else, above all every plugin event and every change to blocks or to the list of entities, goes through {@link #sync}:
 * all threads stop at the next safe point and the main thread alone runs it. Plugins therefore only ever run on the main thread,
 * in a world that nobody else is changing. A mob that was moved far away while it was ticked, usually by a plugin, is next to mobs that
 * another thread may be ticking, so everything else waits until it is done.
 */
@NullMarked
public final class RegionTicker {
    /** -Dmshl.trace-regions=true logs how often and why the regions had to stop, and thread checks passed by region threads. */
    public static final boolean TRACE = Boolean.getBoolean("mshl.trace-regions");
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int REGION_SHIFT = 2;
    private static final int REGION_CHUNKS = 1 << REGION_SHIFT;
    private static final int MIN_ENTITIES = 48;

    private static final AtomicInteger ID = new AtomicInteger();
    private static final HelperPool POOL = new HelperPool(task -> new RegionThread(task, ID.getAndIncrement()));
    /** The main thread, but only while it ticks a region next to the others. */
    private static volatile @Nullable Thread sharingMain;
    private static volatile @Nullable Thread main;
    /** What the main thread ticks right now while it is {@link #sharingMain}. Only used by the main thread. */
    private static @Nullable Region mainRegion;
    private static @Nullable Entity mainTicking;
    private static volatile boolean stop;
    private static final AtomicInteger running = new AtomicInteger();
    private static final ConcurrentLinkedQueue<Op> ops = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<Op> aloneOps = new ConcurrentLinkedQueue<>(); // of the only thread that is not waiting
    private static final ConcurrentLinkedQueue<Runnable> later = new ConcurrentLinkedQueue<>();

    /** The worlds whose region mobs still wait in this tick. Only used by the main thread. */
    private static final List<Source> collected = new ArrayList<>();

    private static final Map<String, LongAdder> stops = new ConcurrentHashMap<>();
    private static long ticks, rounds, regionEntities, otherEntities, stoppedNanos, roundNanos, nextReport;

    private static final ClassValue<Boolean> SAFE_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(final Class<?> type) {
            return Mob.class.isAssignableFrom(type)
                && type.getName().startsWith("net.minecraft.") // never plugin entities
                // These reach far beyond their own region, or touch state of the whole world.
                && !net.minecraft.world.entity.boss.enderdragon.EnderDragon.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.boss.wither.WitherBoss.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.monster.PatrollingMonster.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.monster.ElderGuardian.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.monster.warden.Warden.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.monster.creaking.Creaking.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.animal.allay.Allay.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.animal.dolphin.Dolphin.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.animal.equine.Llama.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.animal.happyghast.HappyGhast.class.isAssignableFrom(type)
                && !net.minecraft.world.entity.animal.golem.CopperGolem.class.isAssignableFrom(type);
        }
    };

    private static final class Op {
        private final Supplier<?> action;
        private final Thread thread = Thread.currentThread();
        private @Nullable Object result;
        private @Nullable Throwable failure;
        private volatile boolean done;

        private Op(final Supplier<?> action) {
            this.action = action;
        }

        private void run() {
            try {
                this.result = this.action.get();
            } catch (final Throwable throwable) {
                this.failure = throwable;
            }
            this.done = true;
            LockSupport.unpark(this.thread);
        }
    }

    private RegionTicker() {
    }

    public static boolean isEnabled() {
        return RegionTicking.enabled;
    }

    /** True while this thread ticks a region and must not change anything outside of it. */
    public static boolean sharing() {
        if (!RegionTicking.enabled) return false;
        final Thread thread = Thread.currentThread();
        return thread instanceof RegionThread || thread == sharingMain;
    }

    /** Stops all regions and runs the action on the main thread. Only call this when {@link #sharing()} is true. */
    public static <T> T sync(final String reason, final Supplier<T> action) {
        if (TRACE) stops.computeIfAbsent(reason, r -> new LongAdder()).increment();
        if (!(Thread.currentThread() instanceof final RegionThread thread)) {
            final Thread self = sharingMain;
            stopRegions();
            try {
                return action.get();
            } finally {
                if (!hasLeft(mainRegion, mainTicking)) { // otherwise the others wait until it is done
                    sharingMain = self;
                    stop = false;
                }
            }
        }
        final Op op = new Op(action);
        if (thread.alone) {
            aloneOps.add(op);
            LockSupport.unpark(main);
            await(op);
            return result(op);
        }
        ops.add(op);
        running.decrementAndGet(); // this thread is at a safe point until enter() returns
        LockSupport.unpark(main);
        await(op);
        enter();
        if (hasLeft(thread.region, thread.ticking)) goAlone(thread);
        return result(op);
    }

    private static void await(final Op op) {
        for (int spins = 0; !op.done; spins++) {
            if (spins < 2000) Thread.onSpinWait(); else LockSupport.parkNanos(100_000L);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T result(final Op op) {
        if (op.failure != null) RegionTicker.<RuntimeException>rethrow(op.failure);
        return (T) op.result;
    }

    /**
     * True when another thread may be ticking that mob right now, so it may only be changed with {@link #sync}.
     * Mobs usually only change others next to them, but they may remember one that a plugin has moved far away since.
     */
    public static boolean isFar(final Entity other) {
        if (!sharing()) return false;
        final Region region = Thread.currentThread() instanceof final RegionThread thread ? thread.region : mainRegion;
        return region != null && !region.isNear(other);
    }

    private static boolean hasLeft(final @Nullable Region region, final @Nullable Entity ticking) {
        return region != null && ticking != null && !region.isNear(ticking);
    }

    /** Stops the main thread and all other regions until this thread is done with its mob. Until then the main thread only runs its actions. */
    private static void goAlone(final RegionThread thread) {
        if (TRACE) stops.computeIfAbsent("moved away", r -> new LongAdder()).increment();
        final AtomicInteger started = new AtomicInteger();
        ops.add(new Op(() -> {
            thread.alone = true;
            started.set(1);
            LockSupport.unpark(thread);
            for (int spins = 0; thread.alone; spins++) {
                final Op op = aloneOps.poll();
                if (op != null) {
                    op.run();
                    spins = 0;
                } else if (spins < 2000) Thread.onSpinWait(); else LockSupport.parkNanos(20_000L);
            }
            return null;
        }));
        running.decrementAndGet(); // and stays that way until the mob is done
        LockSupport.unpark(main);
        for (int spins = 0; started.get() == 0; spins++) {
            if (spins < 2000) Thread.onSpinWait(); else LockSupport.parkNanos(100_000L);
        }
    }

    public static void syncRun(final String reason, final Runnable action) {
        sync(reason, () -> {
            action.run();
            return null;
        });
    }

    /** For packets: runs on the main thread when the current round is over. Only call this when {@link #sharing()} is true. */
    public static void afterRound(final Runnable action) {
        later.add(action);
    }

    public static void trace(final String check) {
        if (TRACE && sharing() && stops.putIfAbsent("check: " + check, new LongAdder()) == null) {
            LOGGER.warn("Region thread passed a main thread check: {}", check, new Throwable());
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> void rethrow(final Throwable throwable) throws T {
        throw (T) throwable;
    }

    private static void enter() {
        for (int spins = 0; ; ) {
            running.incrementAndGet();
            if (!stop) return;
            running.decrementAndGet();
            for (; stop; spins++) {
                if (spins < 2000) Thread.onSpinWait(); else LockSupport.parkNanos(20_000L);
            }
        }
    }

    private static void stopRegions() {
        final long start = TRACE ? System.nanoTime() : 0L;
        stop = true;
        for (int spins = 0; running.get() != 0; spins++) {
            if (spins < 20_000) Thread.onSpinWait(); else Thread.yield();
        }
        sharingMain = null;
        if (TRACE) stoppedNanos += System.nanoTime() - start;
    }

    private static void serve() {
        if (ops.isEmpty()) return;
        final Thread self = sharingMain;
        stopRegions();
        for (Op op; (op = ops.poll()) != null; ) {
            op.run();
        }
        sharingMain = self;
        stop = false;
    }

    /** Only call this for entities of a {@link #SAFE_CLASS}. */
    private static boolean belongsToRegion(final Entity entity) {
        return !entity.isPassenger() && !entity.isVehicle()
            && entity instanceof final Mob mob && !mob.isLeashed()
            && !(mob instanceof final TamableAnimal tamable && tamable.isTame()) // may teleport to its owner
            && !mob.getGoalSelector().mshl$hasForeignGoals && !mob.targetSelector.mshl$hasForeignGoals;
    }

    /**
     * Ticks everything but the region mobs of the world. Those wait for {@link #tickCollected}, which ticks the mobs of all worlds together,
     * so worlds share the threads even if each of them has its mobs in one place. Returns false when the entities should be ticked as usual.
     */
    public static boolean collect(final ServerLevel level, final EntityTickList list, final Consumer<Entity> tickEntity) {
        if (!RegionTicking.enabled) return false;
        final List<Entity> mobs = new ArrayList<>(), others = new ArrayList<>();
        list.forEach(entity -> (SAFE_CLASS.get(entity.getClass()) ? mobs : others).add(entity)); // the rest is checked when it is their turn
        for (final Entity entity : others) {
            if (list.contains(entity)) tickEntity.accept(entity);
        }
        collected.add(new Source(level, list, tickEntity, mobs));
        if (TRACE) otherEntities += others.size();
        return true;
    }

    /** Ticks the region mobs of all worlds. */
    public static void tickCollected() {
        if (collected.isEmpty()) return;
        final long start = System.nanoTime();
        int mobs = 1;
        final List<Source> sources = List.copyOf(collected);
        collected.clear();
        final List<Region> all = new ArrayList<>();
        for (final Source source : sources) {
            mobs += source.mobs.size();
            final Long2ObjectLinkedOpenHashMap<Region> regions = new Long2ObjectLinkedOpenHashMap<>();
            for (final Entity entity : source.mobs) {
                if (!belongsToRegion(entity)) {
                    source.tick(entity);
                    continue;
                }
                final int x = entity.chunkPosition().x() >> REGION_SHIFT, z = entity.chunkPosition().z() >> REGION_SHIFT;
                regions.computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, key -> new Region(source, x, z)).entities.add(entity);
            }
            for (final Region region : regions.values()) {
                region.weight = region.entities.size();
                for (int x = region.x - 1; x <= region.x + 1; x++) {
                    for (int z = region.z - 1; z <= region.z + 1; z++) {
                        final Region other = regions.get((long) x << 32 | z & 0xFFFFFFFFL);
                        if (other == null || other == region) continue;
                        region.neighbours.add(other);
                        region.weight += other.entities.size();
                    }
                }
                all.add(region);
            }
        }
        for (final Source source : sources) source.level.environmentAttributes().mshl$fillTickCache();
        tickRound(sources.getFirst().level, all);
        final long nanos = System.nanoTime() - start; // the worlds share it by their number of mobs
        for (final Source source : sources) source.level.mshl$tickNanos += nanos * source.mobs.size() / mobs;
        if (TRACE) {
            ticks++;
            report();
        }
    }

    private static void tickRound(final ServerLevel anyLevel, final List<Region> regions) {
        int entities = 0;
        for (final Region region : regions) entities += region.entities.size();
        if (regions.size() < 2 || entities < MIN_ENTITIES) {
            for (final Region region : regions) {
                for (final Entity entity : region.entities) {
                    region.source.tick(entity);
                }
            }
            return;
        }
        final long start = TRACE ? System.nanoTime() : 0L;
        regions.sort(Comparator.comparingInt((Region region) -> region.weight).reversed()); // crowds need the longest, as they have to take turns
        final Round round = new Round(regions);
        final Thread self = Thread.currentThread();
        main = self;
        sharingMain = self;
        POOL.start(round::work, Math.min(RegionTicking.threads, regions.size() - 1));
        try {
            round.work();
        } finally {
            sharingMain = null;
            // Never leave while another thread still ticks a region.
            for (int spins = 0; round.ticking() != 0; spins++) {
                serve();
                if (spins < 20_000) Thread.onSpinWait(); else LockSupport.parkNanos(20_000L);
            }
        }
        for (Runnable action; (action = later.poll()) != null; ) {
            try {
                action.run();
            } catch (final Throwable throwable) {
                LOGGER.error("Failed to send an update of a region", throwable);
            }
        }
        anyLevel.moonrise$midTickTasks(); // of the whole server
        if (TRACE) {
            rounds++;
            regionEntities += entities;
            roundNanos += System.nanoTime() - start;
        }
    }

    private record Source(ServerLevel level, EntityTickList list, Consumer<Entity> tickEntity, List<Entity> mobs) {
        private void tick(final Entity entity) {
            if (this.list.contains(entity)) this.tickEntity.accept(entity); // reports failures itself
        }
    }

    static final class Region {
        private final Source source;
        private final int x, z;
        private final List<Entity> entities = new ArrayList<>();
        private final List<Region> neighbours = new ArrayList<>(8);
        private int weight;
        private int tickingNeighbours; // only used while holding the lock of the round

        private Region(final Source source, final int x, final int z) {
            this.source = source;
            this.x = x;
            this.z = z;
        }

        /** Still in the region, or at most one chunk outside of it. */
        private boolean isNear(final Entity entity) {
            final int x = entity.chunkPosition().x() - (this.x << REGION_SHIFT), z = entity.chunkPosition().z() - (this.z << REGION_SHIFT);
            return x >= -1 && x <= REGION_CHUNKS && z >= -1 && z <= REGION_CHUNKS;
        }
    }

    private static final class Round {
        private final Region[] waiting; // the most important one first
        private int count;
        private int ticking;

        private Round(final List<Region> regions) {
            this.waiting = regions.toArray(new Region[0]);
            this.count = this.waiting.length;
        }

        private synchronized int ticking() {
            return this.ticking;
        }

        /** True when every region was started. */
        private synchronized boolean isEmpty() {
            return this.count == 0;
        }

        private synchronized @Nullable Region start() {
            for (int i = 0; i < this.count; i++) {
                final Region region = this.waiting[i];
                if (region.tickingNeighbours != 0) continue;
                System.arraycopy(this.waiting, i + 1, this.waiting, i, --this.count - i);
                for (final Region neighbour : region.neighbours) neighbour.tickingNeighbours++;
                this.ticking++;
                return region;
            }
            return null;
        }

        private synchronized void finish(final Region region) {
            for (final Region neighbour : region.neighbours) neighbour.tickingNeighbours--;
            this.ticking--;
        }

        private void work() {
            final boolean worker = Thread.currentThread() instanceof RegionThread;
            for (int spins = 0; ; ) {
                final Region region = this.start();
                if (region != null) {
                    spins = 0;
                    try {
                        this.tick(region, worker);
                    } finally {
                        this.finish(region);
                        if (worker) LockSupport.unpark(main);
                    }
                    continue;
                }
                if (this.isEmpty()) return;
                // The rest is next to regions that other threads tick right now.
                if (!worker) serve();
                if (spins++ < 500) Thread.onSpinWait(); else LockSupport.parkNanos(20_000L);
            }
        }

        private void tick(final Region region, final boolean isWorker) {
            final RegionThread worker = isWorker ? (RegionThread) Thread.currentThread() : null;
            if (worker != null) worker.region = region; else mainRegion = region;
            for (final Entity entity : region.entities) {
                if (worker != null) enter();
                try {
                    if (region.isNear(entity)) {
                        if (worker != null) worker.ticking = entity; else mainTicking = entity;
                        region.source.tick(entity);
                    } else {
                        // A plugin moved it next to mobs that another thread may be ticking right now.
                        later.add(() -> region.source.tick(entity));
                    }
                } catch (final Throwable throwable) {
                    LOGGER.error("Failed to tick {}", entity, throwable);
                } finally {
                    if (worker != null) {
                        worker.ticking = null;
                        if (worker.alone) worker.alone = false; else running.decrementAndGet();
                    } else {
                        mainTicking = null;
                        if (sharingMain == null) { // everything waited for this mob
                            sharingMain = main;
                            stop = false;
                        }
                    }
                }
                if (worker == null) serve();
            }
            if (worker != null) worker.region = null; else mainRegion = null;
        }
    }

    private static void report() {
        final long now = System.nanoTime();
        if (now - nextReport < 0L) return;
        if (nextReport != 0L && ticks > 0) {
            final StringBuilder reasons = new StringBuilder();
            stops.entrySet().stream().filter(entry -> entry.getValue().sum() > 0)
                .sorted(Comparator.comparingLong((Map.Entry<String, LongAdder> entry) -> -entry.getValue().sum())).limit(20)
                .forEach(entry -> reasons.append(' ').append(entry.getKey()).append('=').append(String.format("%.2f", (double) entry.getValue().sum() / ticks)));
            LOGGER.info(String.format("Per tick: %.1f rounds, %.0f region mobs, %.0f others, %.2f ms in rounds, %.2f ms waiting for stops. Stops:%s",
                (double) rounds / ticks, (double) regionEntities / ticks, (double) otherEntities / ticks, roundNanos / 1e6 / ticks, stoppedNanos / 1e6 / ticks, reasons));
            stops.values().forEach(LongAdder::reset);
            ticks = rounds = regionEntities = otherEntities = stoppedNanos = roundNanos = 0L;
        }
        nextReport = now + TimeUnit.SECONDS.toNanos(10L);
    }
}
