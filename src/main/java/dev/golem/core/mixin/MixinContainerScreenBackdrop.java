package dev.golem.core.mixin;

// 26.1 draws a screen's backdrop (the in-game dim, deferred subtitles) in Screen.extractBackground, which a container
// screen overrides to draw its panel and is expected to call super from. CompatContainerScreen.extractBackground is
// also the backported hook of the older nodes, where vanilla draws the backdrop elsewhere and screens never call
// super, so on 26.1 the backdrop is drawn ahead of the override instead. Rung 1: extractRenderStateWithTooltipAndSubtitles
// is final. Rung 2: NeoForge's ScreenEvent.Render.Background fires after the panel, Fabric has no event in between.
// Empty below 26.1, and on 26.4, whose CompatContainerScreen overrides the one-argument extractBackground itself.
@org.spongepowered.asm.mixin.Mixin(net.minecraft.client.gui.screens.Screen.class)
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
