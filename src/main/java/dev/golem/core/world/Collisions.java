package dev.golem.core.world;

import dev.golem.core.hook.Hook;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Lets mods add shapes to what {@code EntityGetter.getEntityCollisions} returns, the same on every version.
 *
 * <p>From 26.1 the method is mixed into where it is declared. Before 26.1 mixins cannot inject into an interface
 * default method, and no class overrides it, so the injection point is a copy of the default on {@code Level}.
 */
public final class Collisions {

    /** Adds shapes colliding with {@code source} inside {@code area}; {@code source} is null for a pure query. */
    @FunctionalInterface
    public interface Contributor {
        void collect(@Nullable Entity source, EntityGetter level, AABB area, Consumer<VoxelShape> out);
    }

    /** Every contributor, in phase order; register through {@link #register} or directly, with a phase. */
    public static final Hook<Contributor> CONTRIBUTORS = Hook.notifying();

    private Collisions() {}

    /** Registers a contributor, called for every non-degenerate collision query. */
    public static void register(Contributor contributor) {
        CONTRIBUTORS.register(contributor);
    }

    /**
     * Called from the method's return with its result: {@code vanilla} itself when nothing was added, otherwise a copy
     * with the contributed shapes appended.
     */
    public static List<VoxelShape> extend(List<VoxelShape> vanilla, @Nullable Entity source, EntityGetter level,
                                          AABB area) {
        if (CONTRIBUTORS.isEmpty() || area.getSize() < 1.0E-7) return vanilla;
        var sink = new Sink(vanilla);
        for (var contributor : CONTRIBUTORS) contributor.collect(source, level, area, sink);
        return sink.added == null ? vanilla : List.copyOf(sink.added);
    }

    private static final class Sink implements Consumer<VoxelShape> {
        private final List<VoxelShape> vanilla;
        private ArrayList<VoxelShape> added;

        private Sink(List<VoxelShape> vanilla) {
            this.vanilla = vanilla;
        }

        @Override
        public void accept(VoxelShape shape) {
            if (added == null) added = new ArrayList<>(vanilla);
            added.add(shape);
        }
    }
}
