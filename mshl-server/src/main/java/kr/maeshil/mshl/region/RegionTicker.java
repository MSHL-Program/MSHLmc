package kr.maeshil.mshl.region;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Supplier;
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
 * Regions are {@value #REGION_CHUNKS}x{@value #REGION_CHUNKS} chunks and are ticked in four rounds, so two regions of the same round
 * always have a whole region between them. While a round runs, no thread may change anything but the mobs of its own region.
 * Everything else, above all every plugin event and every change to blocks or to the list of entities, goes through {@link #sync}:
 * all threads stop at the next safe point and the main thread alone runs it. Plugins therefore only ever run on the main thread,
 * in a world that nobody else is changing.
 */
@NullMarked
public final class RegionTicker {
    /** -Dmshl.trace-regions=true logs how often and why the regions had to stop, and thread checks passed by region threads. */
    public static final boolean TRACE = Boolean.getBoolean("mshl.trace-regions");
    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final int REGION_SHIFT = 2;
    private static final int REGION_CHUNKS = 1 << REGION_SHIFT;
    private static final int MIN_ENTITIES = 48;

    private static @Nullable ThreadPoolExecutor pool;
    /** The main thread, but only while it ticks a region next to the others. */
    private static volatile @Nullable Thread sharingMain;
    private static volatile @Nullable Thread main;
    private static volatile boolean stop;
    private static final AtomicInteger running = new AtomicInteger();
    private static final ConcurrentLinkedQueue<Op> ops = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<Runnable> later = new ConcurrentLinkedQueue<>();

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
    @SuppressWarnings("unchecked")
    public static <T> T sync(final String reason, final Supplier<T> action) {
        if (TRACE) stops.computeIfAbsent(reason, r -> new LongAdder()).increment();
        if (!(Thread.currentThread() instanceof RegionThread)) {
            final Thread self = sharingMain;
            stopRegions();
            try {
                return action.get();
            } finally {
                stop = false;
                sharingMain = self;
            }
        }
        final Op op = new Op(action);
        ops.add(op);
        running.decrementAndGet(); // this thread is at a safe point until enter() returns
        LockSupport.unpark(main);
        for (int spins = 0; !op.done; spins++) {
            if (spins < 2000) Thread.onSpinWait(); else LockSupport.parkNanos(100_000L);
        }
        enter();
        if (op.failure != null) RegionTicker.<RuntimeException>rethrow(op.failure);
        return (T) op.result;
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
        stop = false;
        sharingMain = self;
    }

    private static boolean belongsToRegion(final Entity entity) {
        return SAFE_CLASS.get(entity.getClass())
            && !entity.isPassenger() && !entity.isVehicle()
            && entity instanceof final Mob mob && !mob.isLeashed()
            && !(mob instanceof final TamableAnimal tamable && tamable.isTame()) // may teleport to its owner
            && !mob.goalSelector.mshl$hasForeignGoals && !mob.targetSelector.mshl$hasForeignGoals;
    }

    /** Returns false when the entities should be ticked as usual. */
    public static boolean tick(final ServerLevel level, final EntityTickList list, final Consumer<Entity> tickEntity) {
        if (!RegionTicking.enabled) return false;
        final List<Long2ObjectLinkedOpenHashMap<List<Entity>>> colours = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) colours.add(new Long2ObjectLinkedOpenHashMap<>());
        final List<Entity> others = new ArrayList<>();
        list.forEach(entity -> {
            if (belongsToRegion(entity)) {
                final int x = entity.chunkPosition().x >> REGION_SHIFT, z = entity.chunkPosition().z >> REGION_SHIFT;
                colours.get(x & 1 | (z & 1) << 1).computeIfAbsent((long) x << 32 | z & 0xFFFFFFFFL, k -> new ArrayList<>()).add(entity);
            } else {
                others.add(entity);
            }
        });
        for (final Entity entity : others) {
            if (list.contains(entity)) tickEntity.accept(entity);
        }
        level.environmentAttributes().mshl$fillTickCache();
        for (final Long2ObjectLinkedOpenHashMap<List<Entity>> colour : colours) {
            final List<Region> regions = new ArrayList<>(colour.size());
            colour.forEach((key, entities) -> regions.add(new Region((int) (key >> 32), (int) (long) key, entities)));
            tickRound(level, list, regions, tickEntity);
        }
        if (TRACE) {
            if (level.dimension() == net.minecraft.world.level.Level.OVERWORLD) ticks++;
            otherEntities += others.size();
            report();
        }
        return true;
    }

    private static void tickRound(final ServerLevel level, final EntityTickList list, final List<Region> regions, final Consumer<Entity> tickEntity) {
        int entities = 0;
        for (final Region region : regions) entities += region.entities.size();
        if (regions.size() < 2 || entities < MIN_ENTITIES) {
            for (final Region region : regions) {
                for (final Entity entity : region.entities) {
                    if (list.contains(entity)) tickEntity.accept(entity);
                }
            }
            return;
        }
        final long start = TRACE ? System.nanoTime() : 0L;
        regions.sort(Comparator.comparingInt((Region region) -> region.entities.size()).reversed());
        final Round round = new Round(level, list, regions, tickEntity);
        ThreadPoolExecutor pool = RegionTicker.pool;
        if (pool == null) {
            final AtomicInteger index = new AtomicInteger();
            pool = new ThreadPoolExecutor(RegionTicking.threads, RegionTicking.threads, 0L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(),
                task -> new RegionThread(task, index.getAndIncrement()));
            RegionTicker.pool = pool;
        }
        final Thread self = Thread.currentThread();
        main = self;
        sharingMain = self;
        for (int i = Math.min(RegionTicking.threads, regions.size() - 1); i > 0; i--) {
            pool.execute(round::work);
        }
        try {
            round.work();
        } finally {
            sharingMain = null;
            // Never leave while another thread still ticks a region.
            for (int spins = 0; round.finished.get() < regions.size(); spins++) {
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
        level.moonrise$midTickTasks();
        if (TRACE) {
            rounds++;
            regionEntities += entities;
            roundNanos += System.nanoTime() - start;
        }
    }

    private record Region(int x, int z, List<Entity> entities) {
        /** Still in the region, or at most one chunk outside of it. */
        private boolean isNear(final Entity entity) {
            final int x = entity.chunkPosition().x - (this.x << REGION_SHIFT), z = entity.chunkPosition().z - (this.z << REGION_SHIFT);
            return x >= -1 && x <= REGION_CHUNKS && z >= -1 && z <= REGION_CHUNKS;
        }
    }

    private record Round(ServerLevel level, EntityTickList list, List<Region> regions, Consumer<Entity> tickEntity, AtomicInteger next, AtomicInteger finished) {
        private Round(final ServerLevel level, final EntityTickList list, final List<Region> regions, final Consumer<Entity> tickEntity) {
            this(level, list, regions, tickEntity, new AtomicInteger(), new AtomicInteger());
        }

        private void work() {
            final boolean worker = Thread.currentThread() instanceof RegionThread;
            for (int i; (i = this.next.getAndIncrement()) < this.regions.size(); ) {
                try {
                    final Region region = this.regions.get(i);
                    for (final Entity entity : region.entities) {
                        if (worker) enter();
                        try {
                            if (this.list.contains(entity)) {
                                if (region.isNear(entity)) {
                                    this.tickEntity.accept(entity); // reports failures itself
                                } else {
                                    // A plugin moved it next to mobs that another thread may be ticking right now.
                                    later.add(() -> {
                                        if (this.list.contains(entity)) this.tickEntity.accept(entity);
                                    });
                                }
                            }
                        } catch (final Throwable throwable) {
                            LOGGER.error("Failed to tick {}", entity, throwable);
                        } finally {
                            if (worker) running.decrementAndGet();
                        }
                        if (!worker) serve();
                    }
                } finally {
                    this.finished.incrementAndGet();
                    if (worker) LockSupport.unpark(main);
                }
            }
        }
    }

    private static void report() {
        final long now = System.nanoTime();
        if (now - nextReport < 0L) return;
        if (nextReport != 0L && ticks > 0) {
            final StringBuilder reasons = new StringBuilder();
            stops.entrySet().stream().filter(entry -> entry.getValue().sum() > 0)
                .sorted(Comparator.comparingLong((Map.Entry<String, LongAdder> entry) -> -entry.getValue().sum())).limit(12)
                .forEach(entry -> reasons.append(' ').append(entry.getKey()).append('=').append(String.format("%.2f", (double) entry.getValue().sum() / ticks)));
            LOGGER.info(String.format("Per tick: %.1f rounds, %.0f region mobs, %.0f others, %.2f ms in rounds, %.2f ms waiting for stops. Stops:%s",
                (double) rounds / ticks, (double) regionEntities / ticks, (double) otherEntities / ticks, roundNanos / 1e6 / ticks, stoppedNanos / 1e6 / ticks, reasons));
            stops.values().forEach(LongAdder::reset);
            ticks = rounds = regionEntities = otherEntities = stoppedNanos = roundNanos = 0L;
        }
        nextReport = now + TimeUnit.SECONDS.toNanos(10L);
    }
}
