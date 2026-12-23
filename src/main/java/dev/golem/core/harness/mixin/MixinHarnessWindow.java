package dev.golem.core.harness.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.golem.core.harness.HarnessWindowHints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Harness: a client under test must never take keyboard focus from the desktop. GLFW gives a new
 * window focus at creation and again when shown unless told otherwise, so the hints are set after
 * vanilla's own defaults and before the window exists. A no-op unless the harness port is set.
 */
@Mixin(Window.class)
public class MixinHarnessWindow {

    /**
     * Iconified windows report a 0x0 window size, and vanilla divides the cursor position by it for
     * every screen hit-test, so a minimized client cannot hover or click anything. The framebuffer keeps
     * its size (resize callbacks ignore 0x0), so answer with it while the window is minimized.
     */
    @Inject(method = "getScreenWidth", at = @At("RETURN"), cancellable = true)
    private void golem$harnessScreenWidth(CallbackInfoReturnable<Integer> callback) {
        if (callback.getReturnValueI() == 0 && HarnessWindowHints.requested()) {
            callback.setReturnValue(((Window) (Object) this).getWidth());
        }
    }

    @Inject(method = "getScreenHeight", at = @At("RETURN"), cancellable = true)
    private void golem$harnessScreenHeight(CallbackInfoReturnable<Integer> callback) {
        if (callback.getReturnValueI() == 0 && HarnessWindowHints.requested()) {
            callback.setReturnValue(((Window) (Object) this).getHeight());
        }
    }

    //? if fabric && >=26.3 && <26.4 {
    /*@org.spongepowered.asm.mixin.injection.ModifyArg(method = "createWindow", index = 3, at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"))
    private long golem$harnessHidden(long flags) {
        return HarnessWindowHints.creationFlags(flags);
    }
    *///?}

    //? if >=26.1 {
    @Shadow
    private boolean focused;
    //?}

    @Inject(method = "<init>", at = @At("RETURN"))
    private void golem$harnessWindowCreated(CallbackInfo callback) {
        if (!HarnessWindowHints.requested()) return;
        HarnessWindowHints.created((Window) (Object) this);
        //? if >=26.1 {
        // Vanilla assumes focus until the first focus event, and a window that never had it gets none.
        focused = false;
        //?}
    }

    //? if >=26.3 {
    /*@Inject(method = "createWindow", at = @At("HEAD"))
    private void golem$harnessWindowHints(CallbackInfoReturnable<Long> callback) {
        dev.golem.core.harness.HarnessWindowHints.apply();
    }
    *///?} elif >=26.1 {
    @Inject(method = "createGlfwWindow", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/glfw/GLFW;glfwCreateWindow(IILjava/lang/CharSequence;JJ)J"))
    private static void golem$harnessWindowHints(CallbackInfoReturnable<Long> callback) {
        dev.golem.core.harness.HarnessWindowHints.apply();
    }
    //?} else {
    /*// A call wrapper rather than an @Inject: Forge 1.20.1 ships Mixin 0.8.5, which refuses @Inject at a
    // non-RETURN point inside a constructor, while wrapping a call is legal there on every version. A MixinExtras
    // @WrapOperation, not a @Redirect, because this class ships to players and window mods hook the same call.
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/glfw/GLFW;glfwDefaultWindowHints()V", remap = false))
    private void golem$harnessWindowHints(com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
        original.call();
        dev.golem.core.harness.HarnessWindowHints.apply();
    }
    *///?}
}
