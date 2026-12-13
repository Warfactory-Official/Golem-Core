package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;

/**
 * Version-neutral block callbacks for a block whose vanilla parent is not {@link CompatBlock}
 * ({@code IceBlock}, {@code AirBlock}, {@code RotatedPillarBlock}, a {@link CompatFallingBlock}).
 *
 * <p>The hooks are spelled differently per era (26.1 adds an {@code Orientation} to neighbour updates, an effect
 * applier to {@code entityInside} and replaces {@code onRemove} with {@code affectNeighborsAfterRemoval};
 * 1.20.1 passes the level and position to {@code isPathfindable}), so they are answered by
 * {@code MixinBlockHooks} on the block state rather than by an override. Each runs after the block's own
 * vanilla method. {@link CompatBlock} subclasses use its own {@code on*} hooks instead and must not implement this.
 */
public interface BlockHooks {

    /** A neighbouring block notified this one. */
    default void onNeighborChanged(BlockState state, Level level, BlockPos pos, Block neighbourBlock,
                                   boolean movedByPiston) {}

    /** An entity is inside this block's cell. */
    default void onEntityInside(BlockState state, Level level, BlockPos pos, Entity entity) {}

    /** This block left the cell (not a state change that keeps the block). {@code state} is the removed state. */
    default void onRemoved(BlockState state, Level level, BlockPos pos, boolean movedByPiston) {}

    /** Whether a mob of this movement type may path through; {@code null} keeps vanilla's answer. */
    default @org.jspecify.annotations.Nullable Boolean pathfindable(BlockState state, PathComputationType type) {
        return null;
    }
}
