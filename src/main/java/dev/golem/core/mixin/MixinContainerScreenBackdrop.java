package dev.golem.core.mixin;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;

// 26.1 draws a screen's backdrop (in-game dim, deferred subtitles) in Screen.extractBackground, which
// CompatContainerScreen overrides without calling super, as on the older nodes, so the backdrop is drawn ahead of it.
// Rung 1: extractRenderStateWithTooltipAndSubtitles is final. Rung 2: NeoForge's ScreenEvent.Render.Background fires
// after the panel, Fabric has none. Empty below 26.1 and on 26.4, whose CompatContainerScreen overrides it itself.
@Mixin(Screen.class)
public abstract class MixinContainerScreenBackdrop {
    //? if >=26.1 && <26.4 {
    @org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderStateWithTooltipAndSubtitles",
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
    private void golem$backdrop(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY,
            float partialTick, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if ((Object) this instanceof dev.golem.core.gui.CompatContainerScreen<?> screen) {
            screen.extractBackdrop(graphics, mouseX, mouseY, partialTick);
        }
    }
    //?}
}
