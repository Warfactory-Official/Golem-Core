package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import org.jspecify.annotations.Nullable;

/**
 * Block callbacks for a block whose vanilla parent is not {@link CompatBlock} ({@code IceBlock}, a
 * {@link CompatFallingBlock}), answered by {@code MixinBlockHooks} after the block's own vanilla method.
 * {@link CompatBlock} subclasses use its {@code on*} hooks instead and must not implement this.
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
    default @Nullable Boolean pathfindable(BlockState state, PathComputationType type) {
        return null;
    }
}
