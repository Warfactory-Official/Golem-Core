package dev.golem.core.mixin;

import dev.golem.core.world.DamageEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
//? if >=1.21.11 {
import net.minecraft.server.level.ServerLevel;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The {@code Player} half of {@link MixinAcceptedDamage}: {@code Player} overrides the hurt method and scales its
 * argument by difficulty before calling the superclass, so only here is the unscaled amount visible.
 */
@Mixin(Player.class)
public abstract class MixinAcceptedPlayerDamage {

    //? if >=1.21.11 {
    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void golem$acceptedHit(ServerLevel level, DamageSource source, float amount,
                                   CallbackInfoReturnable<Boolean> cir) {
    //?} else {
    /*@Inject(method = "hurt", at = @At("RETURN"))
    private void golem$acceptedHit(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
    *///?}
        if (cir.getReturnValueZ()) DamageEvents.accepted((Player) (Object) this, source, amount);
    }
}
