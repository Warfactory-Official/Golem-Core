package dev.golem.core.world;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.level.Level;

/**
 * Where a level keeps its blocks. Code that reads chunk sections directly goes through {@code Level} on the server
 * thread where {@link #inSections} is false: Earth Platform keeps its Earth world in cubes behind 16-block carrier
 * chunks (reached through its public {@code CubicLevel} API, not a dependency).
 */
public final class BlockStorage {

    private static final MethodHandle CUBES_AT;
    private static final int CUBIC_MIN_Y;
    private static final int CUBIC_MAX_Y;

    static {
        MethodHandle cubesAt = null;
        int minY = 0;
        int maxY = 0;
        try {
            Class<?> level = Class.forName("io.earthplatform.minecraft.cubic.CubicLevel");
            Class<?> world = Class.forName("io.earthplatform.minecraft.cubic.CubeWorld");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            cubesAt = lookup.findStatic(level, "at", MethodType.methodType(world, Level.class, int.class, int.class));
            minY = (int) lookup.findStaticGetter(world, "MIN_Y", int.class).invoke();
            maxY = (int) lookup.findStaticGetter(world, "MAX_Y", int.class).invoke();
        } catch (Throwable absent) {
            // a getter's invoke() declares Throwable; in practice Earth Platform is absent or changed its API
            cubesAt = null;
        }
        CUBES_AT = cubesAt;
        CUBIC_MIN_Y = minY;
        CUBIC_MAX_Y = maxY;
    }

    private BlockStorage() {}

    /** Whether the column at block {@code x, z} keeps its blocks in the level's own chunk sections. */
    public static boolean inSections(Level level, int x, int z) {
        if (CUBES_AT == null) return true;
        try {
            return CUBES_AT.invoke(level, x, z) == null;
        } catch (Throwable unexpected) {
            throw new IllegalStateException("Earth Platform's CubicLevel.at failed", unexpected);
        }
    }

    /** The lowest y that can hold a block in the column at {@code x, z}. */
    public static int minY(Level level, int x, int z) {
        return inSections(level, x, z) ? Chunks.minY(level) : CUBIC_MIN_Y;
    }

    /** The highest y that can hold a block in the column at {@code x, z}. */
    public static int maxY(Level level, int x, int z) {
        return inSections(level, x, z) ? Chunks.minY(level) + level.getHeight() - 1 : CUBIC_MAX_Y;
    }
}
