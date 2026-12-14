package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.golem.core.client.Precipitation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * {@link Precipitation#onRainSplash}: wraps the {@code addParticle} that shows a rain splash (or smoke) under a raindrop.
 * Why a mixin: vanilla spawns it inline in the weather tick with the block as a local, no loader has an event for it,
 * and widening cannot change what is spawned. The block is the second {@code BlockPos} local on every node; only
 * {@code ParticleTypes.RAIN} is offered to listeners.
 */
//? if >=26.2 {
/*@Mixin(ClientLevel.class)
*///?} elif >=1.21.11 {
@Mixin(net.minecraft.client.renderer.WeatherEffectRenderer.class)
//?} else {
/*@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
*///?}
public abstract class MixinRainSplash {

    //? if >=26.2 {
    /*@WrapOperation(method = "tickWeatherEffects",
    *///?} elif >=1.21.11 {
    @WrapOperation(method = "tickRainParticles",
    //?} else {
    /*@WrapOperation(method = "tickRain",
    *///?}
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void golem$rainSplash(ClientLevel level, ParticleOptions type, double x, double y, double z, double dx,
                                  double dy, double dz, Operation<Void> original,
                                  @Local(ordinal = 1) BlockPos down) {
        if (type == ParticleTypes.RAIN && Precipitation.rainSplash(level, down, x, y, z)) return;
        original.call(level, type, x, y, z, dx, dy, dz);
    }
}
