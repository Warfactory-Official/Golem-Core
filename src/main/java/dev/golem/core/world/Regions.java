package dev.golem.core.world;

import dev.golem.core.platform.Lifecycle;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The only door to Tessellate's async region ticking. Host-less (class absent or regions off) every call
 * degrades to a plain inline call on the server thread.
 *
 * <p>Exclusive window: after region quiesce at tick end, no region worker runs until the main thread dispatches the next
 * level tick, because only the main thread claims regions. Plain {@link Lifecycle#onServerTick} listeners are NOT in
 * the window: it runs first at tick end, so they follow it. A tick where no task is due skips the quiesce: plain
 * listeners then run with region workers live, and region-originated work waits for a later window.
 */
public final class Regions {

    private record Task(Runnable run, BooleanSupplier due, Runnable idle) {}

    private static final List<Task> EXCLUSIVE_TASKS = new CopyOnWriteArrayList<>();
    private static final BooleanSupplier ALWAYS = () -> true;
    private static final Runnable NOTHING = () -> {};
    private static boolean driverHooked;
    private static volatile boolean exclusive;

    private Regions() {}

    /** Mod init. Resolves Tessellate's API as the server starts, so a mismatched Tessellate fails there. */
    public static synchronized void init() {
        Lifecycle.onServerStarting(server -> Host.resolve());
        hookDriver();
    }

    /**
     * Tessellate present with regions on and parallel ticking configured. Not tied to Tessellate's runtime
     * serial degrade: workers submitted before a degrade are still running.
     */
    public static boolean hosted() {
        return Host.PRESENT && Host.configured();
    }

    /** Whether the calling thread runs inside a Tessellate region scope. */
    public static boolean onRegionThread() {
        return Host.PRESENT && Host.isRegionThread();
    }

    /**
     * Runs {@code work} where {@code pos} may be mutated: inline unless a region other than the caller's owns it, in
     * which case it is queued to that region's next tick and this returns first (fire-and-forget: never read the result
     * back on the calling thread). {@code level} may be null host-less.
     */
    public static void onOwner(ServerLevel level, BlockPos pos, Runnable work) {
        if (runsInline(level, pos)) {
            work.run();
            return;
        }
        Host.executeOnRegion(level, pos, work);
    }

    /** Whether {@link #onOwner} would run work for {@code pos} inline on the calling thread rather than queue it. */
    public static boolean runsInline(ServerLevel level, BlockPos pos) {
        return !hosted() || Host.ownsCurrentRegion(level, pos)
                || (!Host.isRegionThread() && level.getServer().isSameThread() && (exclusive || !Host.regionOwned(level, pos)));
    }

    /**
     * Runs {@code work} on the server thread; from a region worker it is queued and this never blocks. Inline on the
     * main thread, after leasing (waiting out) the region owning {@code lease} unless in the exclusive window. The leasing form
     * blocks on a region worker: caller MUST NOT hold any lock or monitor a region worker may take.
     */
    public static void onMain(ServerLevel level, @Nullable BlockPos lease, Runnable work) {
        MinecraftServer server = level.getServer();
        if (server.isSameThread()) {
            if (lease != null && hosted() && !exclusive) Host.lease(level, lease);
            work.run();
        } else if (onRegionThread()) {
            if (lease != null) Host.executeOnMainThread(level, lease, work);
            else Host.executeOnMainThread(work);
        } else {
            server.execute(work);
        }
    }

    /**
     * Registers {@code task} to run once per server tick at tick end, in registration order, with no region worker
     * running. Init-time. Host-less equals a plain end-of-tick listener. Listeners of other mods at HIGHEST priority
     * may still precede the window.
     */
    public static synchronized void exclusive(Runnable task) {
        exclusive(task, ALWAYS, NOTHING);
    }

    /**
     * {@link #exclusive(Runnable)} for a task that is often idle. Each tick, {@code due} (pure, server thread, no
     * exclusivity: may read racy state, a false negative only delays the work to a later tick) is polled for every task;
     * when none is due the region quiesce is skipped and every {@code idle} runs instead. Otherwise the window opens and
     * each task in order re-polls {@code due} at its turn, so work made by an earlier task is not delayed, and runs
     * {@code task} or {@code idle}. {@code idle} runs exactly once per tick the task does not, for per-tick counters.
     * Host-less {@code due} and {@code idle} are never called: {@code task} runs every tick.
     */
    public static synchronized void exclusive(Runnable task, BooleanSupplier due, Runnable idle) {
        addTask(task, due, idle);
        hookDriver();
    }

    private static synchronized void hookDriver() {
        if (driverHooked) return;
        driverHooked = true;
        Lifecycle.onServerTickFirst(server -> drive());
    }

    /**
     * Runs {@code work} on the server thread with every region worker quiesced and {@link #inExclusive} true, for
     * callers that drive tick logic by hand (tests). Host-less or already exclusive: inline. Throws on a region worker.
     */
    public static void quiesced(Runnable work) {
        assertMainOrExclusive("Regions.quiesced");
        if (!hosted() || exclusive) {
            work.run();
            return;
        }
        Host.quiesce();
        exclusive = true;
        try {
            work.run();
        } finally {
            exclusive = false;
        }
    }

    /**
     * Opens the exclusive window early, to be closed by the tick-end driver; for the test runner, which ticks inside the
     * level phase while region workers are still in flight.
     */
    public static void openWindowEarly() {
        assertMainOrExclusive("Regions.openWindowEarly");
        if (!hosted() || exclusive) return;
        Host.quiesce();
        exclusive = true;
    }

    /** True where no region worker can run: inside the exclusive window, or host-less. */
    public static boolean inExclusive() {
        return exclusive || !hosted();
    }

    /** Fails fast when a main-only API is reached from a region worker. */
    public static void assertMainOrExclusive(String what) {
        if (hosted() && Host.isRegionThread()) {
            throw new IllegalStateException(what + " is main-thread only; called on region thread " + Thread.currentThread().getName());
        }
    }

    static boolean exclusiveFlag() {
        return exclusive;
    }

    static void addTask(Runnable task) {
        addTask(task, ALWAYS, NOTHING);
    }

    static void addTask(Runnable task, BooleanSupplier due, Runnable idle) {
        EXCLUSIVE_TASKS.add(new Task(task, due, idle));
    }

    static void clearTasksForTest() {
        EXCLUSIVE_TASKS.clear();
    }

    /** Host-less every task runs every tick, as a plain end-of-tick listener would, and a failure fails the tick. */
    static void drive() {
        if (!hosted()) {
            for (Task task : EXCLUSIVE_TASKS) task.run.run();
            return;
        }
        driveGated(Host::quiesce);
    }

    static void driveGated(Runnable quiesce) {
        boolean any = false;
        for (Task task : EXCLUSIVE_TASKS) {
            if (task.due.getAsBoolean()) {
                any = true;
                break;
            }
        }
        if (!any && !exclusive) {
            for (Task task : EXCLUSIVE_TASKS) task.idle.run();
            return;
        }
        quiesce.run();
        exclusive = true;
        try {
            for (Task task : EXCLUSIVE_TASKS) (task.due.getAsBoolean() ? task.run : task.idle).run();
        } finally {
            exclusive = false;
        }
    }

    private static final class Host {
        static final boolean PRESENT;
        private static final MethodHandle REGIONS_ENABLED, PARALLEL_CONFIGURED, QUIESCE;
        private static final MethodHandle IS_REGION_THREAD, OWNS_CURRENT, ON_REGION, ON_MAIN, ON_MAIN_LEASED;
        private static final MethodHandle INDEX_OF, LEASE_CHUNK, REGIONIZER, REGION_FOR_CHUNK;

        static {
            Class<?> api, config, tracker, index, regionizer;
            ClassLoader loader = Regions.class.getClassLoader();
            try {
                api = Class.forName("org.texboobcat.tessellate.api.TessellateApi", false, loader);
            } catch (ClassNotFoundException e) {
                api = null;
            }
            PRESENT = api != null;
            if (!PRESENT) {
                REGIONS_ENABLED = PARALLEL_CONFIGURED = QUIESCE = null;
                IS_REGION_THREAD = OWNS_CURRENT = ON_REGION = ON_MAIN = ON_MAIN_LEASED = null;
                INDEX_OF = LEASE_CHUNK = REGIONIZER = REGION_FOR_CHUNK = null;
            } else {
                try {
                    config = Class.forName("org.texboobcat.tessellate.Config", false, loader);
                    tracker = Class.forName("org.texboobcat.tessellate.region.RegionTracker", false, loader);
                    index = Class.forName("org.texboobcat.tessellate.region.LevelRegionIndex", false, loader);
                    regionizer = Class.forName("org.texboobcat.tessellate.region.Regionizer", false, loader);
                    MethodHandles.Lookup l = MethodHandles.publicLookup();
                    MethodType bool = MethodType.methodType(boolean.class);
                    MethodType run = MethodType.methodType(void.class, Runnable.class);
                    MethodType level = MethodType.methodType(boolean.class, ServerLevel.class, BlockPos.class);
                    REGIONS_ENABLED = l.findStaticGetter(config, "regionsEnabled", boolean.class);
                    PARALLEL_CONFIGURED = l.findStatic(config, "parallelTickingConfigured", bool);
                    QUIESCE = l.findStatic(tracker, "quiesceAndDrain", MethodType.methodType(void.class));
                    IS_REGION_THREAD = l.findStatic(api, "isRegionThread", bool);
                    OWNS_CURRENT = l.findStatic(api, "ownsCurrentRegion", level);
                    ON_REGION = l.findStatic(api, "executeOnRegion",
                            MethodType.methodType(void.class, ServerLevel.class, BlockPos.class, Runnable.class));
                    ON_MAIN = l.findStatic(api, "executeOnMainThread", run);
                    ON_MAIN_LEASED = l.findStatic(api, "executeOnMainThread",
                            MethodType.methodType(void.class, ServerLevel.class, BlockPos.class, Runnable.class));
                    INDEX_OF = l.findStatic(tracker, "index", MethodType.methodType(index, ServerLevel.class))
                            .asType(MethodType.methodType(Object.class, ServerLevel.class));
                    LEASE_CHUNK = l.findVirtual(index, "leaseChunk", MethodType.methodType(void.class, long.class))
                            .asType(MethodType.methodType(void.class, Object.class, long.class));
                    REGIONIZER = l.findVirtual(index, "regionizer", MethodType.methodType(regionizer))
                            .asType(MethodType.methodType(Object.class, Object.class));
                    REGION_FOR_CHUNK = l.findVirtual(regionizer, "regionForChunk",
                                    MethodType.methodType(Class.forName("org.texboobcat.tessellate.region.Region", false, loader), int.class, int.class))
                            .asType(MethodType.methodType(Object.class, Object.class, int.class, int.class));
                } catch (ReflectiveOperationException e) {
                    throw new ExceptionInInitializerError(new IllegalStateException("Tessellate is installed but lacks "
                            + e.getMessage() + " (" + e.getClass().getSimpleName() + "): this Golem Core build supports"
                            + " a different Tessellate version", e));
                }
            }
        }

        /** Loading this class resolves every handle. */
        static void resolve() {}

        static boolean configured() {
            try {
                return (boolean) REGIONS_ENABLED.invokeExact()
                        && (boolean) PARALLEL_CONFIGURED.invokeExact();
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static boolean isRegionThread() {
            try {
                return (boolean) IS_REGION_THREAD.invokeExact();
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static boolean ownsCurrentRegion(ServerLevel level, BlockPos pos) {
            try {
                return (boolean) OWNS_CURRENT.invokeExact(level, pos);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static boolean regionOwned(ServerLevel level, BlockPos pos) {
            try {
                Object index = (Object) INDEX_OF.invokeExact(level);
                if (index == null) return false;
                Object regionizer = (Object) REGIONIZER.invokeExact(index);
                return (Object) REGION_FOR_CHUNK.invokeExact(regionizer, pos.getX() >> 4, pos.getZ() >> 4) != null;
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static void lease(ServerLevel level, BlockPos pos) {
            try {
                Object index = (Object) INDEX_OF.invokeExact(level);
                if (index != null) LEASE_CHUNK.invokeExact(index, (pos.getX() >> 4 & 0xFFFFFFFFL) | ((long) (pos.getZ() >> 4) << 32));
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static void executeOnRegion(ServerLevel level, BlockPos pos, Runnable work) {
            try {
                ON_REGION.invokeExact(level, pos, work);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static void executeOnMainThread(Runnable work) {
            try {
                ON_MAIN.invokeExact(work);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static void executeOnMainThread(ServerLevel level, BlockPos lease, Runnable work) {
            try {
                ON_MAIN_LEASED.invokeExact(level, lease, work);
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        static void quiesce() {
            try {
                QUIESCE.invokeExact();
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        private static RuntimeException rethrow(Throwable t) {
            if (t instanceof RuntimeException e) throw e;
            if (t instanceof Error e) throw e;
            return new IllegalStateException(t);
        }
    }
}
