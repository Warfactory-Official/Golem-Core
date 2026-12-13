package dev.golem.core.mixin;

import dev.golem.core.world.NeighborUpdates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
//? if >=1.21.11 {
import net.minecraft.world.level.redstone.Orientation;
//?}
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reports {@code ServerLevel}'s neighbor update requests, at the head and again where they are handed to the neighbor
 * updater ({@link NeighborUpdates}).
 *
 * <p>Why a mixin: (1) vanilla has no callback for a requested update; (2) {@code NeighborNotifyEvent} exists only on
 * the Forge-like loaders and only for updates that survive its cancellation; (3) widening does not help, bulk section
 * writers call these methods and nothing else. Four injections; the 1.21.11 targets carry the extra {@code Orientation}.
 */
@Mixin(ServerLevel.class)
public abstract class MixinNeighborUpdates {

    //? if >=1.21.11 {
    @Inject(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V", at = @At("HEAD"))
    private void golem$requestAll(BlockPos pos, Block block, @Nullable Orientation orientation, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, null, false);
    }

    @Inject(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/redstone/CollectingNeighborUpdater;updateNeighborsAtExceptFromFacing(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/redstone/Orientation;)V"))
    private void golem$dispatchAll(BlockPos pos, Block block, @Nullable Orientation orientation, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, null, true);
    }

    @Inject(method = "updateNeighborsAtExceptFromFacing", at = @At("HEAD"))
    private void golem$requestExcept(BlockPos pos, Block block, @Nullable Direction excluded,
                                     @Nullable Orientation orientation, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, excluded, false);
    }

    @Inject(method = "updateNeighborsAtExceptFromFacing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/redstone/CollectingNeighborUpdater;updateNeighborsAtExceptFromFacing(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/redstone/Orientation;)V"))
    private void golem$dispatchExcept(BlockPos pos, Block block, @Nullable Direction excluded,
                                      @Nullable Orientation orientation, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, excluded, true);
    }
    //?} else {
    /*@Inject(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V", at = @At("HEAD"))
    private void golem$requestAll(BlockPos pos, Block block, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, null, false);
    }

    @Inject(method = "updateNeighborsAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/redstone/NeighborUpdater;updateNeighborsAtExceptFromFacing(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/Direction;)V"))
    private void golem$dispatchAll(BlockPos pos, Block block, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, null, true);
    }

    @Inject(method = "updateNeighborsAtExceptFromFacing", at = @At("HEAD"))
    private void golem$requestExcept(BlockPos pos, Block block, @Nullable Direction excluded, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, excluded, false);
    }

    @Inject(method = "updateNeighborsAtExceptFromFacing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/redstone/NeighborUpdater;updateNeighborsAtExceptFromFacing(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/core/Direction;)V"))
    private void golem$dispatchExcept(BlockPos pos, Block block, @Nullable Direction excluded, CallbackInfo ci) {
        NeighborUpdates.fire((ServerLevel) (Object) this, pos, excluded, true);
    }
    *///?}
}
