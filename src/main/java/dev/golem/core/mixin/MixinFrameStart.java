package dev.golem.core.mixin;

// Fabric has no frame-start event (rung 2); a HEAD inject on the method that begins each frame stands in for NeoForge's
// RenderFrameEvent.Pre. 26.1 begins with extract, which collects the GUI before the level draws; older nodes with render.
//? if fabric {

/*import dev.golem.core.client.FrameStart;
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
    /^@Inject(method = "render", at = @At("HEAD"))
    ^///?}
    private void golem$frameStart(CallbackInfo callback) {
        FrameStart.fire();
    }
}
*///?}
