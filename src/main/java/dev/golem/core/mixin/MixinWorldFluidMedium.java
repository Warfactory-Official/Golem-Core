package dev.golem.core.mixin;

// WorldFluids.entityMedium: NeoForge and Forge key an entity's fluid state by FluidType (26.1's per-type trackers, 26.3's
// per-fluid trackers whose type every query reads, the older fluid type heights and eye type), and their
// isInWater/isInLava, current and lava burning read vanilla water's and lava's types, so a WATER or LAVA world fluid with
// its own type gave entities none of those. Rung 1: vanilla reads the fluid tags, which the loaders replaced. Rung 2:
// neither loader lets a type stand for another. Rung 3: an access widener cannot change which type is read. So the one
// read that files a cell under a type is redirected; Fabric reads the tags and needs nothing (empty there).
//? if neoforge && >=26.1 {
@org.spongepowered.asm.mixin.Mixin(net.minecraft.world.entity.EntityFluidInteraction.class)
//?} else {
/*@org.spongepowered.asm.mixin.Mixin(net.minecraft.world.entity.Entity.class)
*///?}
public abstract class MixinWorldFluidMedium {
    //? if neoforge && >=26.3 && <26.4 {
    /*@com.llamalad7.mixinextras.injector.ModifyExpressionValue(
            method = "update(Lnet/minecraft/world/entity/Entity;Ljava/util/function/Predicate;)Z",
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;typeHolder()Lnet/minecraft/core/Holder;"))
    private net.minecraft.core.Holder<net.minecraft.world.level.material.Fluid> golem$medium(
            net.minecraft.core.Holder<net.minecraft.world.level.material.Fluid> fluid) {
        return dev.golem.core.fluid.WorldFluids.entityMedium(fluid);
    }
    *///?} elif neoforge && >=26.1 && <26.3 {
    @org.spongepowered.asm.mixin.injection.ModifyVariable(
            method = "getTrackerFor(Lnet/neoforged/neoforge/fluids/FluidType;)Lnet/minecraft/world/entity/EntityFluidInteraction$Tracker;",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"), argsOnly = true)
    private net.neoforged.neoforge.fluids.FluidType golem$medium(net.neoforged.neoforge.fluids.FluidType type) {
        return dev.golem.core.fluid.WorldFluids.entityMedium(type);
    }
    //?} elif neoforge && <26.1 {
    /*@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
            method = {
                    //? if >=1.21.11 {
                    "updateFluidHeightAndDoFluidPushing(Z)V",
                    //?} else {
                    /^"updateFluidHeightAndDoFluidPushing()V",
                    ^///?}
                    "updateFluidOnEyes"},
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private net.neoforged.neoforge.fluids.FluidType golem$medium(net.minecraft.world.level.material.FluidState state,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.neoforged.neoforge.fluids.FluidType> original) {
        return dev.golem.core.fluid.WorldFluids.entityMedium(original.call(state));
    }
    *///?} elif forge {
    /*// The fluid pushing method and getFluidType are Forge's own and have no obfuscated names; updateFluidOnEyes does.
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
            method = "updateFluidHeightAndDoFluidPushing(Ljava/util/function/Predicate;)V", remap = false,
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/minecraftforge/fluids/FluidType;"))
    private net.minecraftforge.fluids.FluidType golem$medium(net.minecraft.world.level.material.FluidState state,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraftforge.fluids.FluidType> original) {
        return dev.golem.core.fluid.WorldFluids.entityMedium(original.call(state));
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "updateFluidOnEyes",
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE", remap = false,
                    target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/minecraftforge/fluids/FluidType;"))
    private net.minecraftforge.fluids.FluidType golem$eyeMedium(net.minecraft.world.level.material.FluidState state,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<net.minecraftforge.fluids.FluidType> original) {
        return dev.golem.core.fluid.WorldFluids.entityMedium(original.call(state));
    }
    *///?}
}
