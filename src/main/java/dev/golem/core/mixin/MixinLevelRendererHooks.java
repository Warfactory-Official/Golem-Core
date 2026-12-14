package dev.golem.core.mixin;

import dev.golem.core.client.LevelRendererHooks;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla and the loaders have no callback for the level renderer releasing and rebuilding its resources. */
@Mixin(LevelRenderer.class)
public abstract class MixinLevelRendererHooks {

    @Inject(method = "close", at = @At("HEAD"))
    private void golem$close(CallbackInfo callback) {
        LevelRendererHooks.closed();
    }

    // From 26.2 LevelExtractor.allChanged only requests the rebuild, which runs here on the next extraction.
    //? if >=26.2 {
    /*@Inject(method = "invalidateCompiledGeometry", at = @At("TAIL"))
    *///?} else {
    @Inject(method = "allChanged", at = @At("TAIL"))
    //?}
    private void golem$allChanged(CallbackInfo callback) {
        LevelRendererHooks.allChanged();
    }
}
