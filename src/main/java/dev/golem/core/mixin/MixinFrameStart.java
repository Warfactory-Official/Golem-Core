package dev.golem.core.mixin;

// Rung 2: Fabric has no frame-start event, and from 26.1 NeoForge's RenderFrameEvent.Pre fires after extract has already
// collected the frame's GUI. A HEAD inject on the method that begins each frame stands in: extract from 26.1, render on
// Fabric before it. Listed for Fabric, and for NeoForge from 26.1 (frame_start_mixins).
//? if fabric || >=26.1 {

import dev.golem.core.client.FrameStart;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class MixinFrameStart {

    //? if >=26.1 {
    @Inject(method = "extract", at = @At("HEAD"))
    //?} else {
    /*@Inject(method = "render", at = @At("HEAD"))
    *///?}
    private void golem$frameStart(CallbackInfo callback) {
        FrameStart.fire();
    }
}
//?}
