package dev.golem.core.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.golem.core.world.Fires;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * {@link Fires#onBurnAttempt}: vanilla's burn-out roll, renamed {@code tryCatchFire} by Forge 1.20.1. Why a mixin:
 * {@code checkBurnOut} is private with no callback, no loader fires an event for it, and widening adds none.
 */
@Mixin(FireBlock.class)
public abstract class MixinFireBurnAttempt {
    //? if forge {
    /*@Inject(method = "tryCatchFire", at = @At("HEAD"), remap = false)
    *///?} else {
    @Inject(method = "checkBurnOut", at = @At("HEAD"))
    //?}
    private void golem$burnAttempt(CallbackInfo ci, @Local(argsOnly = true) Level level,
                                   @Local(argsOnly = true) BlockPos pos) {
        if (level instanceof ServerLevel server) Fires.burnAttempted(server, pos);
    }
}
