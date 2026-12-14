package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.golem.core.world.CompatFallingBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Routes a falling block's timeout item drop to {@link CompatFallingBlock#onTimeoutDrop}. Rung 1: the drop is a
 * {@code spawnAtLocation} call inside {@code FallingBlockEntity.tick} with no seam on the block; rung 2: no loader event;
 * rung 3: visibility is not the problem. All three such calls in {@code tick} drop the carried block.
 */
@Mixin(FallingBlockEntity.class)
public abstract class MixinFallingBlockTimeoutDrop {

    //? if >=1.21.11 {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity golem$timeoutDrop(FallingBlockEntity entity, ServerLevel level, ItemLike item,
                                         Operation<ItemEntity> original) {
        if (entity.getBlockState().getBlock() instanceof CompatFallingBlock block)
            return block.onTimeoutDrop(entity, level);
        return original.call(entity, level, item);
    }
    //?} else {
    /*@WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity golem$timeoutDrop(FallingBlockEntity entity, ItemLike item, Operation<ItemEntity> original) {
        if (entity.getBlockState().getBlock() instanceof CompatFallingBlock block)
            return block.onTimeoutDrop(entity, (ServerLevel) entity.level());
        return original.call(entity, item);
    }
    *///?}
}
