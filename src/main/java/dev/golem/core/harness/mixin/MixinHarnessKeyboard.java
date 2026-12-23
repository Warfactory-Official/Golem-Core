package dev.golem.core.harness.mixin;

import dev.golem.core.harness.HarnessWindowHints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.3 {
/*import com.mojang.blaze3d.platform.SDLEventHandler;
*///?} else {
import net.minecraft.client.KeyboardHandler;
//?}

/**
 * Harness: the real keyboard never reaches a client under test; harness keys call the handler directly. No loader event
 * covers every key and character. From 26.3 one SDL event handler feeds both devices, so it is stopped for both.
 */
//? if >=26.3 {
/*@Mixin(SDLEventHandler.class)
*///?} else {
@Mixin(KeyboardHandler.class)
//?}
public class MixinHarnessKeyboard {

    //? if >=26.3 {
    /*@Inject(method = {"handleKeyEvent", "handleTextInputEvent", "handleTextEditingEvent", "handleMouseMotionEvent",
            "handleMouseButtonEvent", "handleMouseWheelEvent", "handleDropFileEvent"}, at = @At("HEAD"), cancellable = true)
    *///?} else {
    @Inject(method = "setup", at = @At("HEAD"), cancellable = true)
    //?}
    private void golem$harnessNoKeyboard(CallbackInfo callback) {
        if (HarnessWindowHints.blockPhysicalInput()) callback.cancel();
    }
}
