package dev.golem.core.mixin;

import dev.golem.core.world.DamageEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
//? if >=1.21.11 {
import net.minecraft.server.level.ServerLevel;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Notifies {@link DamageEvents#onAccepted} when {@code LivingEntity}'s hurt method returns true.
 *
 * <p>Why a mixin: (1) vanilla has no callback for the accepted result; (2) loader damage events precede the
 * invulnerability and cooldown checks that decide acceptance; (3) widening cannot help, the result is only known at the
 * method's returns. Players are skipped here: {@code Player} overrides the method and is hooked in
 * {@link MixinAcceptedPlayerDamage} with its own, unscaled, amount.
 */
@Mixin(LivingEntity.class)
public abstract class MixinAcceptedDamage {

    //? if >=1.21.11 {
    @Inject(method = "hurtServer", at = @At("RETURN"))
    private void golem$acceptedHit(ServerLevel level, DamageSource source, float amount,
                                   CallbackInfoReturnable<Boolean> cir) {
    //?} else {
    /*@Inject(method = "hurt", at = @At("RETURN"))
    private void golem$acceptedHit(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
    *///?}
        var entity = (LivingEntity) (Object) this;
        if (cir.getReturnValueZ() && !(entity instanceof Player)) DamageEvents.accepted(entity, source, amount);
    }
}
