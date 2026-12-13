package dev.golem.core.client;

import dev.golem.core.hook.Hook;

//? if >=1.21.11 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}

/**
 * Replaces the vanilla crosshair only when a registered renderer claims the current frame; the first claimant in
 * {@link #RENDERERS} order wins and later ones are not asked.
 */
public final class Crosshairs {

    private Crosshairs() {}

    @FunctionalInterface
    public interface Renderer {
        boolean render(
                //? if >=1.21.11 {
                GuiGraphicsExtractor graphics
                //?} else {
                /*GuiGraphicsExtractor graphics
                *///?}
        );
    }

    public static final Hook<Renderer> RENDERERS = Hook.of(listeners -> graphics -> {
        for (Renderer renderer : listeners) if (renderer.render(graphics)) return true;
        return false;
    });

    static {
        //? if fabric && >=26.1 {
        /*net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CROSSHAIR,
                vanilla -> (graphics, deltaTracker) -> {
                    if (!render(graphics)) vanilla.extractRenderState(graphics, deltaTracker);
                });
        *///?} elif neoforge {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) -> {
                    if (event.getName().equals(
                            net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR)
                            && render(event.getGuiGraphics())) {
                        event.setCanceled(true);
                    }
                });
        //?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre event) -> {
                    if (event.getOverlay().equals(
                            net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.type())
                            && render(event.getGuiGraphics())) {
                        event.setCanceled(true);
                    }
                });
        *///?}
        // Legacy Fabric is handled by MixinLegacyCrosshair because HudRenderCallback is post-HUD.
    }

    /** Adds a claimant; client start-up only, since the loader binding is made when this class first loads. */
    public static void register(Renderer renderer) {
        RENDERERS.register(renderer);
    }

    /** Called by loader events and the legacy Fabric mixin. */
    public static boolean render(
            //? if >=1.21.11 {
            GuiGraphicsExtractor graphics
            //?} else {
            /*GuiGraphicsExtractor graphics
            *///?}
    ) {
        return RENDERERS.invoker().render(graphics);
    }
}
