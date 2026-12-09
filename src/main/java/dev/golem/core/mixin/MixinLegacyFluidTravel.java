package dev.golem.core.mixin;

//? if neoforge && >=1.21.11 && <26.1 {
/*import dev.golem.core.fluid.WorldFluids;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * NeoForge 1.21.11: an entity in a Core world fluid moves once per tick, as on 26.1 NeoForge. 21.11's
 * {@code travelInFluid} runs vanilla lava travel after a fluid type's {@code move} returns true, so Core lava and
 * no-physics fluids moved twice.
 *
 * <p>Why a mixin (§7). Rung 1: vanilla has no hook. Rung 2: returning true from {@code FluidType.move} is the hook, and
 * it is what falls through; returning false runs water or lava travel instead. Rung 3: not a visibility problem.
 ^/
@Mixin(LivingEntity.class)
public abstract class MixinLegacyFluidTravel {

    @Shadow
    protected abstract double getEffectiveGravity();

    @Inject(method = "travelInFluid(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/material/FluidState;)V",
            at = @At("HEAD"), cancellable = true)
    private void golem$travelInWorldFluid(Vec3 input, FluidState state, CallbackInfo ci) {
        if (WorldFluids.travel((LivingEntity) (Object) this, input, getEffectiveGravity())) ci.cancel();
    }
}
*///?}
