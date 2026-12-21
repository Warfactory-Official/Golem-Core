package dev.golem.core.mixin;

import dev.golem.core.client.Frames;
import dev.golem.core.render.PostPasses;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Right after the game renderer has drawn the world and the GUI, while the frame is still in the main target;
 * no loader event fires at that point. The post passes run first, so every later listener sees the finished frame.
 */
@Mixin(Minecraft.class)
public abstract class MixinFrameEnd {

    //? if >=26.3 {
    /*@Inject(method = "renderFrame(Z)V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/GameRenderer;render()V", shift = At.Shift.AFTER))
    *///?} elif >=26.1 {
    @Inject(method = "renderFrame(Z)V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V",
            shift = At.Shift.AFTER))
    //?} elif >=1.21 {
    /*@Inject(method = "runTick(Z)V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V",
            shift = At.Shift.AFTER))
    *///?} else {
    /*@Inject(method = "runTick(Z)V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/GameRenderer;render(FJZ)V", shift = At.Shift.AFTER))
    *///?}
    private void golem$afterRender(CallbackInfo callback) {
        PostPasses.endFrame();
        Frames.afterRender();
    }
}
