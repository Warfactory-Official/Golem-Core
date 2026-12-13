package dev.golem.core.client;

import dev.golem.core.Ids;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
//? if >=1.21.11 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}

/** Client HUD layers share draw order and depth composition while leaving chat above screen effects. */
public final class Hud {

    private Hud() {}

    /** Whether the player hid the HUD (F1). 26.2 moved the flag from the options to the HUD itself. */
    public static boolean isHidden() {
        //? if >=26.2 {
        /*return net.minecraft.client.Minecraft.getInstance().gui.hud.isHidden();
        *///?} else {
        return net.minecraft.client.Minecraft.getInstance().options.hideGui;
        //?}
    }

    /**
     * Shows a client-only line in chat. 26.1 names it {@code addClientSystemMessage}; before that a plain
     * {@code addMessage} is local-only.
     */
    public static void systemMessage(Component message) {
        //? if >=26.1 {
        Minecraft.getInstance().gui.getChat().addClientSystemMessage(message);
        //?} else {
        /*Minecraft.getInstance().gui.getChat().addMessage(message);
        *///?}
    }

    //? if fabric && <1.21.11 {
    /*private static final List<Consumer<GuiGraphicsExtractor>> BEFORE_CHAT = new ArrayList<>();

    public static void drawBeforeChat(GuiGraphicsExtractor graphics) {
        for (var renderer : BEFORE_CHAT) draw(graphics, renderer);
    }
    *///?}
    //? if fabric && <1.21.11 {
    /*private static final List<Consumer<GuiGraphicsExtractor>> CAMERA = new ArrayList<>();

    public static void drawCameraOverlays(GuiGraphicsExtractor graphics) {
        for (var renderer : CAMERA) drawUnderHud(graphics, renderer);
    }
    *///?}

    //? if >=1.21.11 {

    /** Draws a fullscreen helmet overlay with vanilla's pumpkin blur, beneath the crosshair and hotbar. */
    public static void addCameraOverlay(String namespace, String path, Consumer<GuiGraphicsExtractor> renderer) {
        //?} else {
        /*public static void addCameraOverlay(String namespace, String path, Consumer<GuiGraphicsExtractor> renderer) {
         *///?}
        //? if fabric && >=1.21.11 {
        /*net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementAfter(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.MISC_OVERLAYS,
                Ids.of(namespace, path), (graphics, delta) -> renderer.accept(graphics));
        *///?} elif fabric {
        /*CAMERA.add(renderer);
         *///?} elif neoforge {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) ->
                        event.registerAbove(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CAMERA_OVERLAYS,
                                Ids.of(namespace, path), (graphics, deltaTracker) -> drawUnderHud(graphics, renderer)));
        //?} elif forge {
        /*dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
                        event.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.HELMET.id(),
                                namespace + "/" + path, (gui, graphics, partialTick, width, height) -> drawUnderHud(graphics, renderer)));
        *///?}
    }

    /**
     * Below 26.1 an overlay under the HUD neither tests nor writes depth, like vanilla's pumpkin: HUD layers are
     * lifted in z, and a mod drawing after them near z 0 (Jade) would fail against a fullscreen depth write.
     */
    //? if >=1.21.11 {
    private static void drawUnderHud(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> renderer) {
        renderer.accept(graphics);
    }
    //?} else {
    /*private static void drawUnderHud(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> renderer) {
        graphics.flush();
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
        renderer.accept(graphics);
        graphics.flush();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
    }
    *///?}

    //? if >=1.21.11 {

    /** Draws a screen effect over the HUD while keeping chat and its backdrop readable above it. */
    public static void addBeforeChat(String namespace, String path, Consumer<GuiGraphicsExtractor> renderer) {
        //?} else {
        /*public static void addBeforeChat(String namespace, String path, Consumer<GuiGraphicsExtractor> renderer) {
         *///?}
        //? if fabric && >=1.21.11 {
        /*net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementBefore(
                net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements.CHAT,
                Ids.of(namespace, path), (graphics, delta) -> renderer.accept(graphics));
        *///?} elif fabric {
        /*BEFORE_CHAT.add(renderer);
         *///?} elif neoforge {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) ->
                        event.registerBelow(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT,
                                Ids.of(namespace, path),
                                (graphics, deltaTracker) -> draw(graphics, renderer)));
        //?} elif forge {
        /*dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
                        event.registerBelow(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CHAT_PANEL.id(),
                                namespace + "/" + path, (gui, graphics, partialTick, width, height) -> draw(graphics, renderer)));
        *///?}
    }

    //? if >=1.21.11 {
    /** Registers an overlay drawn after the vanilla HUD. */
    public static void addLast(String namespace, String path, Consumer<GuiGraphicsExtractor> renderer) {
    //?} else {
    /*/^* Registers an overlay drawn after the vanilla HUD. ^/
    public static void addLast(String namespace, String path, Consumer<GuiGraphicsExtractor> renderer) {
    *///?}
        //? if fabric && >=1.21.11 {
        /*net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
                Ids.of(namespace, path), (graphics, deltaTracker) -> renderer.accept(graphics));
        *///?} elif fabric {
        /*// Pre-26.1 fabric-api has one unnamed callback; the id is accepted and ignored.
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(
                (graphics, deltaTracker) -> draw(graphics, renderer));
        *///?} elif neoforge {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) ->
                        event.registerAboveAll(Ids.of(namespace, path),
                                (graphics, deltaTracker) -> renderer.accept(graphics)));
        //?} elif forge {
        /*// One named layer above every vanilla overlay. (RenderGuiOverlayEvent.Post, used here before, fires
        // once after EACH vanilla overlay, so a layer drew a dozen times a frame.) Registered from Golem Core's
        // own bus, so the path carries the caller's namespace to keep two mods' ids apart.
        dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
                        event.registerAboveAll(namespace + "/" + path,
                                (gui, graphics, partialTick, width, height) -> draw(graphics, renderer)));
        *///?}
    }

    /**
     * Draws one registered layer with 26.1's composition rule: a later layer is on top of everything drawn
     * before it, whatever depth that was drawn at.
     *
     * <p>26.1 composes the GUI by submission order, and 1.20.5+ separates every HUD layer by
     * {@code LayeredDraw.Z_SEPARATION}. 1.20.1 has neither: the whole HUD shares one depth buffer at raw z, and
     * every chat line is translated to z 50, so an overlay drawn afterwards at z 0 fails the depth test wherever
     * chat is (power-armour charge bars vanish while chat is visible). Flushing and clearing depth before the
     * layer reproduces "later is on top".
     */
    //? if >=1.21.11 {
    public static void draw(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> renderer) {
        renderer.accept(graphics);
    }
    //?} elif >=1.20.5 {
    /*public static void draw(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> renderer) {
        renderer.accept(graphics);
    }
    *///?} else {
    /*public static void draw(GuiGraphicsExtractor graphics, Consumer<GuiGraphicsExtractor> renderer) {
        graphics.flush();
        com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT,
                net.minecraft.client.Minecraft.ON_OSX);
        renderer.accept(graphics);
    }
    *///?}
}
