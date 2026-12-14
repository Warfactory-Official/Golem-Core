package dev.golem.core.mixin;

import dev.golem.core.client.Frames;
import dev.golem.core.render.PostPasses;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Right after the game renderer has drawn the world and the GUI, while the frame is still in the main target.
 * Fabric has no event here; NeoForge RenderFrameEvent.Post and Forge RenderTickEvent END come next, but their
 * listeners run in no set order, so one inject runs the post passes before any of them reads the frame.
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
