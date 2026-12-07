package dev.golem.core.mixin;

// Listed from 1.21.11 only (offscreen_gui_mixins): the GUI renderer and the fog buffer it takes are private, and an
// access widener would need a different line per node for the same two fields. OffscreenGui uses them.
//? if >=1.21.11 {
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccess {

    @Accessor("guiRenderer")
    GuiRenderer golem$guiRenderer();

    //? if <26.2 {
    @Accessor("fogRenderer")
    net.minecraft.client.renderer.fog.FogRenderer golem$fogRenderer();
    //?}

    //? if <26.1 {
    /*@Accessor("guiRenderState")
    GuiRenderState golem$guiRenderState();
    *///?}
}
//?}
