package dev.golem.core.mixin;

//? if >=26.4 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.golem.core.fluid.WorldFluids;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 26.4 tracks every fluid an entity touches and isInLiquid counts any of them; 26.3 never saw a no-physics fluid.
// Fluid.Properties, FabricFluid and NeoForge's push predicate cannot keep a fluid out of tracking, and widening is no help.
@Mixin(EntityFluidInteraction.class)
public class MixinEntityFluidAir {
    //? if fabric {
    /^private static final String UPDATE = "update(Lnet/minecraft/world/entity/Entity;Z)Z";
    ^///?} else {
    private static final String UPDATE = "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Z";
    //?}

    @WrapOperation(method = UPDATE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;isEmpty()Z"))
    private boolean golem$noPhysicsIsAir(FluidState state, Operation<Boolean> original) {
        return original.call(state) || WorldFluids.isAirToEntities(state);
    }
}
*///?}
