package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.golem.core.world.CompatFallingBlock;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Routes a falling block's timeout item drop to {@link CompatFallingBlock#golem$timeoutDrop}.
 *
 * <p>Why a mixin. Rung 1, vanilla: the drop is a {@code spawnAtLocation} call inside {@code FallingBlockEntity.tick}
 * with no overridable seam on the block. Rung 2, loaders: none fires an event for it. Rung 3, wideners: visibility is
 * not the problem. {@code tick} makes this call at three sites, all item drops of the carried block; 1.21.11 has the
 * level parameter.
 */
@Mixin(FallingBlockEntity.class)
public abstract class MixinFallingBlockTimeoutDrop {

    //? if >=1.21.11 {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity golem$timeoutDrop(FallingBlockEntity entity, net.minecraft.server.level.ServerLevel level,
                                         ItemLike item, Operation<ItemEntity> original) {
        if (entity.getBlockState().getBlock() instanceof CompatFallingBlock block)
            return block.golem$timeoutDrop(entity, level);
        return original.call(entity, level, item);
    }
    //?} else {
    /*@WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity golem$timeoutDrop(FallingBlockEntity entity, ItemLike item, Operation<ItemEntity> original) {
        if (entity.getBlockState().getBlock() instanceof CompatFallingBlock block)
            return block.golem$timeoutDrop(entity, (net.minecraft.server.level.ServerLevel) entity.level());
        return original.call(entity, item);
    }
    *///?}
}
