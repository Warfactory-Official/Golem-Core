package dev.golem.core.harness.mixin;

import dev.golem.core.harness.HarnessCommandResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Harness: every way a command fails ends in this call, even when command feedback is switched off. */
@Mixin(CommandSourceStack.class)
public class MixinHarnessCommandErrors {

    @Inject(method = "sendFailure(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
    private void golem$harnessFailure(Component message, CallbackInfo callback) {
        HarnessCommandResults.failure(message);
    }
}
