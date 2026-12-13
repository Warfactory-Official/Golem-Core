package dev.golem.core.mixin;

import dev.golem.core.world.BlockHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Answers {@link BlockHooks} for blocks that cannot extend {@code CompatBlock}.
 *
 * <p>Why a mixin. Rung 1, vanilla: the callbacks are per-block methods whose signatures change every era, so a
 * block with a vanilla parent would need a branch per node. Rung 2, loaders: none expose them version-neutrally.
 * Rung 3, wideners: visibility is not the problem. The block state is the single funnel every caller goes
 * through, so one inject per method dispatches on the block's interface (as {@code MixinHeldItemState} does for
 * items).
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class MixinBlockHooks {

    @Shadow
    public abstract Block getBlock();

    //? if >=1.21.11 {
    @Inject(method = "handleNeighborChanged", at = @At("TAIL"))
    private void golem$neighborChanged(Level level, BlockPos pos, Block block,
                                       net.minecraft.world.level.redstone.Orientation orientation, boolean moved,
                                       CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onNeighborChanged(golem$state(), level, pos, block, moved);
    }

    @Inject(method = "affectNeighborsAfterRemoval", at = @At("TAIL"))
    private void golem$removed(net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean moved,
                               CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onRemoved(golem$state(), level, pos, moved);
    }

    @Inject(method = "entityInside", at = @At("TAIL"))
    private void golem$entityInside(Level level, BlockPos pos, Entity entity,
                                    net.minecraft.world.entity.InsideBlockEffectApplier applier, boolean precise,
                                    CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onEntityInside(golem$state(), level, pos, entity);
    }

    @Inject(method = "isPathfindable", at = @At("HEAD"), cancellable = true)
    private void golem$pathfindable(PathComputationType type, CallbackInfoReturnable<Boolean> cir) {
        if (getBlock() instanceof BlockHooks hooks) {
            Boolean answer = hooks.pathfindable(golem$state(), type);
            if (answer != null) cir.setReturnValue(answer);
        }
    }
    //?} elif >=1.21.1 {
    /*@Inject(method = "handleNeighborChanged", at = @At("TAIL"))
    private void golem$neighborChanged(Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moved,
                                       CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onNeighborChanged(golem$state(), level, pos, block, moved);
    }

    @Inject(method = "onRemove", at = @At("TAIL"))
    private void golem$removed(Level level, BlockPos pos, BlockState newState, boolean moved, CallbackInfo ci) {
        BlockState state = golem$state();
        if (!state.is(newState.getBlock()) && getBlock() instanceof BlockHooks hooks)
            hooks.onRemoved(state, level, pos, moved);
    }

    @Inject(method = "entityInside", at = @At("TAIL"))
    private void golem$entityInside(Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onEntityInside(golem$state(), level, pos, entity);
    }

    @Inject(method = "isPathfindable", at = @At("HEAD"), cancellable = true)
    private void golem$pathfindable(PathComputationType type, CallbackInfoReturnable<Boolean> cir) {
        if (getBlock() instanceof BlockHooks hooks) {
            Boolean answer = hooks.pathfindable(golem$state(), type);
            if (answer != null) cir.setReturnValue(answer);
        }
    }
    *///?} else {
    /*@Inject(method = "neighborChanged", at = @At("TAIL"))
    private void golem$neighborChanged(Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moved,
                                       CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onNeighborChanged(golem$state(), level, pos, block, moved);
    }

    @Inject(method = "onRemove", at = @At("TAIL"))
    private void golem$removed(Level level, BlockPos pos, BlockState newState, boolean moved, CallbackInfo ci) {
        BlockState state = golem$state();
        if (!state.is(newState.getBlock()) && getBlock() instanceof BlockHooks hooks)
            hooks.onRemoved(state, level, pos, moved);
    }

    @Inject(method = "entityInside", at = @At("TAIL"))
    private void golem$entityInside(Level level, BlockPos pos, Entity entity, CallbackInfo ci) {
        if (getBlock() instanceof BlockHooks hooks) hooks.onEntityInside(golem$state(), level, pos, entity);
    }

    @Inject(method = "isPathfindable", at = @At("HEAD"), cancellable = true)
    private void golem$pathfindable(net.minecraft.world.level.BlockGetter level, BlockPos pos,
                                    PathComputationType type, CallbackInfoReturnable<Boolean> cir) {
        if (getBlock() instanceof BlockHooks hooks) {
            Boolean answer = hooks.pathfindable(golem$state(), type);
            if (answer != null) cir.setReturnValue(answer);
        }
    }
    *///?}

    @Unique
    private BlockState golem$state() {
        return (BlockState) (Object) this;
    }
}
