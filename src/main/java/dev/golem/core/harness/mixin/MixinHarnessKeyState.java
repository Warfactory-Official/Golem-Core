package dev.golem.core.harness.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.golem.core.harness.HarnessHooks;
import dev.golem.core.harness.HarnessWindowHints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//? if >=1.21.11 && <26.3 {
import com.mojang.blaze3d.platform.Window;
//?}

/** Harness: a poll of the keyboard's state (a screen asking for Shift) sees the keys the harness holds, not the user's. */
@Mixin(InputConstants.class)
public class MixinHarnessKeyState {

    @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
    //? if >=26.3 {
    /*private static void golem$harnessKeyDown(int key, CallbackInfoReturnable<Boolean> callback) {
    *///?} elif >=1.21.11 {
    private static void golem$harnessKeyDown(Window window, int key, CallbackInfoReturnable<Boolean> callback) {
    //?} else {
    /*private static void golem$harnessKeyDown(long window, int key, CallbackInfoReturnable<Boolean> callback) {
    *///?}
        if (HarnessWindowHints.blockPhysicalInput()) callback.setReturnValue(HarnessHooks.keyHeld(key));
    }
}
