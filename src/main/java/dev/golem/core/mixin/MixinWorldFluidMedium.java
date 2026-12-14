package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.golem.core.fluid.WorldFluids;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// WorldFluids.entityMedium: NeoForge and Forge file an entity's fluid state under a FluidType, and their isInWater,
// isInLava, current and lava burning read vanilla water's and lava's types, so a WATER or LAVA world fluid with its own
// type got none of those. The loaders replace vanilla's fluid tag reads, neither lets one type stand for another, and a
// widener cannot change which type is read. Fabric reads the tags and needs nothing (empty there).
//? if neoforge && >=26.1 {
@Mixin(net.minecraft.world.entity.EntityFluidInteraction.class)
//?} else {
/*@Mixin(Entity.class)
*///?}
public abstract class MixinWorldFluidMedium {
    //? if neoforge && >=26.3 && <26.4 {
    /*@ModifyExpressionValue(
            method = "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;typeHolder()Lnet/minecraft/core/Holder;"))
    private Holder<Fluid> golem$medium(Holder<Fluid> fluid) {
        return WorldFluids.entityMedium(fluid);
    }
    *///?} elif neoforge && >=26.1 && <26.3 {
    @ModifyVariable(
            method = "getTrackerFor(Lnet/neoforged/neoforge/fluids/FluidType;)Lnet/minecraft/world/entity/EntityFluidInteraction$Tracker;",
            at = @At("HEAD"), argsOnly = true)
    private net.neoforged.neoforge.fluids.FluidType golem$medium(net.neoforged.neoforge.fluids.FluidType type) {
        return WorldFluids.entityMedium(type);
    }
    //?} elif neoforge && <26.1 {
    /*@WrapOperation(
            method = {
                    //? if >=1.21.11 {
                    "updateFluidHeightAndDoFluidPushing(Z)V",
                    //?} else {
                    /^"updateFluidHeightAndDoFluidPushing()V",
                    ^///?}
                    "updateFluidOnEyes"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private net.neoforged.neoforge.fluids.FluidType golem$medium(FluidState state,
            Operation<net.neoforged.neoforge.fluids.FluidType> original) {
        return WorldFluids.entityMedium(original.call(state));
    }
    *///?} elif forge {
    /*@WrapOperation(
            // The pushing method and getFluidType are Forge's own and have no obfuscated names; updateFluidOnEyes does.
            method = "updateFluidHeightAndDoFluidPushing(Ljava/util/function/Predicate;)V", remap = false,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/minecraftforge/fluids/FluidType;"))
    private net.minecraftforge.fluids.FluidType golem$medium(FluidState state,
            Operation<net.minecraftforge.fluids.FluidType> original) {
        return WorldFluids.entityMedium(original.call(state));
    }

    @WrapOperation(method = "updateFluidOnEyes",
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/minecraftforge/fluids/FluidType;"))
    private net.minecraftforge.fluids.FluidType golem$eyeMedium(FluidState state,
            Operation<net.minecraftforge.fluids.FluidType> original) {
        return WorldFluids.entityMedium(original.call(state));
    }
    *///?}
}
