package dev.golem.core.mixin;

// Listed from 1.21.11 only (offscreen_gui_mixins). Rung 1: the GUI renderer draws only into the main target. Rung 2:
// no loader event reaches it. Rung 3: a widener cannot swap the target it fetches inside draw. So OffscreenGui points
// that one fetch at its own target while it draws, and on 1.21.11, which reads the window directly, the window size.
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.golem.core.render.OffscreenGui;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiRenderer.class)
public class MixinOffscreenGui {

    //? if >=26.2 {
    /*@Redirect(method = "draw", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;mainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget golem$target(net.minecraft.client.renderer.GameRenderer renderer) {
        return OffscreenGui.target(renderer.mainRenderTarget());
    }
    *///?} else {
    @Redirect(method = "draw", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    private RenderTarget golem$target(net.minecraft.client.Minecraft minecraft) {
        return OffscreenGui.target(minecraft.getMainRenderTarget());
    }
    //?}

    //? if <26.1 {
    /*@Redirect(method = "draw", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;getWidth()I"))
    private int golem$width(com.mojang.blaze3d.platform.Window window) {
        return OffscreenGui.width(window.getWidth());
    }

    @Redirect(method = {"draw", "enableScissor"}, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;getHeight()I"))
    private int golem$height(com.mojang.blaze3d.platform.Window window) {
        return OffscreenGui.height(window.getHeight());
    }
    *///?}
}
//?}
