package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.golem.core.client.EntityRenderHooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// EntityRenderHooks.HIDDEN for the local player's mounts, which the world frame admits past the dispatcher's culling
// check (MixinEntityRenderHidden) through its own passenger test, the one hasIndirectPassenger call of the method.
//? if >=26.2 {
/*@Mixin(net.minecraft.client.renderer.extract.LevelExtractor.class)
*///?} else {
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
//?}
public abstract class MixinEntityRenderHiddenMount {

    //? if >=26.2 {
    /*@WrapOperation(method = "isEntityVisible", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hasIndirectPassenger(Lnet/minecraft/world/entity/Entity;)Z"))
    *///?} elif >=1.21.11 {
    @WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hasIndirectPassenger(Lnet/minecraft/world/entity/Entity;)Z"))
    //?} else {
    /*@WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hasIndirectPassenger(Lnet/minecraft/world/entity/Entity;)Z"))
    *///?}
    private boolean golem$hiddenMount(Entity entity, Entity passenger, Operation<Boolean> original) {
        return original.call(entity, passenger) && !EntityRenderHooks.HIDDEN.invoker().test(entity);
    }
}
