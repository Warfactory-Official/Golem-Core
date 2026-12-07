package dev.golem.core.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.golem.core.Ids;
import dev.golem.core.client.FrameStart;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.AbstractTexture;
//? if >=1.21.11 {
import dev.golem.core.mixin.GameRendererAccess;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
//?}

/**
 * GUI drawing rendered into a texture instead of the screen, for a surface that is not a screen: a panel in the world
 * showing a canvas or a 3D scene. A request made during a frame is drawn at the start of the next one, by vanilla's
 * own GUI renderer from 1.21.11 (so picture-in-picture content such as {@link dev.golem.core.gui.GuiScenes} works) and
 * by a {@code GuiGraphics} bound to the texture before; the texture shows the last finished drawing. Its pixels are
 * GUI pixels at the window's GUI scale. Client-only, render thread.
 */
public final class OffscreenGui {

    private record Request(int width, int height, Consumer<GuiGraphicsExtractor> drawing) {}

    private static final class Surface {
        final String texture;
        RenderTarget target;
        int frame;
        boolean drawn;

        Surface(String texture) {
            this.texture = texture;
        }
    }

    /** Frames a surface may go unrequested before its texture is freed. */
    private static final int KEEP_FRAMES = 120;
    private static final Map<String, Request> PENDING = new LinkedHashMap<>();
    private static final Map<String, Surface> SURFACES = new HashMap<>();
    private static boolean installed;
    private static int frame;
    private static long drawn;
    private static RenderTarget drawingInto;
    private static int drawingWidth, drawingHeight;

    private OffscreenGui() {}

    /**
     * Asks for {@code drawing}, {@code width} by {@code height} GUI pixels, under the key {@code key}, and returns the id
     * of the texture holding the last finished drawing for that key, or null before the first one is done.
     */
    public static String draw(String key, int width, int height, Consumer<GuiGraphicsExtractor> drawing) {
        install();
        PENDING.put(key, new Request(width, height, drawing));
        Surface surface = SURFACES.computeIfAbsent(key, k -> new Surface("golemcore:offscreen/" + Integer.toHexString(k.hashCode())));
        surface.frame = frame;
        return surface.drawn ? surface.texture : null;
    }

    /** Drawings finished since the game started (the harness's positive signal). */
    public static long drawn() {
        return drawn;
    }

    /** {@code MixinOffscreenGui}: the target, and on 1.21.11 the window size, the GUI renderer sees. */
    public static RenderTarget target(RenderTarget main) {
        return drawingInto != null ? drawingInto : main;
    }

    public static int width(int window) {
        return drawingInto != null ? drawingWidth : window;
    }

    public static int height(int window) {
        return drawingInto != null ? drawingHeight : window;
    }

    private static void install() {
        if (installed) return;
        installed = true;
        FrameStart.onFrameStart(OffscreenGui::frameStart);
    }

    private static void frameStart() {
        frame++;
        for (Map.Entry<String, Request> entry : PENDING.entrySet()) {
            Surface surface = SURFACES.get(entry.getKey());
            if (surface != null) render(surface, entry.getValue());
        }
        PENDING.clear();
        for (Iterator<Surface> it = SURFACES.values().iterator(); it.hasNext(); ) {
            Surface surface = it.next();
            if (frame - surface.frame <= KEEP_FRAMES) continue;
            if (surface.target != null) {
                Minecraft.getInstance().getTextureManager().release(Ids.parse(surface.texture));
                surface.target.destroyBuffers();
            }
            it.remove();
        }
    }

    private static int guiScale() {
        //? if >=26.1 {
        return Minecraft.getInstance().gameRenderer.getGameRenderState().windowRenderState.guiScale;
        //?} else {
        /*return (int) Minecraft.getInstance().getWindow().getGuiScale();
        *///?}
    }

    private static void render(Surface surface, Request request) {
        Minecraft minecraft = Minecraft.getInstance();
        int scale = guiScale(), width = request.width() * scale, height = request.height() * scale;
        if (width <= 0 || height <= 0) return;
        if (surface.target == null || surface.target.width != width || surface.target.height != height) {
            if (surface.target != null) {
                minecraft.getTextureManager().release(Ids.parse(surface.texture));
                surface.target.destroyBuffers();
            }
            //? if >=1.21.11 {
            surface.target = Passes.target(surface.texture, width, height, false);
            //?} else {
            /*surface.target = new com.mojang.blaze3d.pipeline.TextureTarget(width, height, false, Minecraft.ON_OSX);
            *///?}
            minecraft.getTextureManager().register(Ids.parse(surface.texture), new TargetTexture(surface.target));
        }
        //? if >=1.21.11 {
        RenderTarget target = surface.target;
        var colour = target.getColorTexture();
        // Transparent: JOML's no-argument Vector4f is opaque black.
        //? if >=26.2 {
        /*com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearColorTexture(colour, new org.joml.Vector4f(0F));
        *///?} else {
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().clearColorTexture(colour, 0);
        //?}
        GuiRenderState state;
        //? if >=26.1 {
        state = minecraft.gameRenderer.getGameRenderState().guiRenderState;
        net.minecraft.client.renderer.state.WindowRenderState window = minecraft.gameRenderer.getGameRenderState().windowRenderState;
        int savedWidth = window.width, savedHeight = window.height;
        window.width = width;
        window.height = height;
        //?} else {
        /*state = ((GameRendererAccess) minecraft.gameRenderer).golem$guiRenderState();
        *///?}
        request.drawing().accept(new GuiGraphicsExtractor(minecraft, state, -1000, -1000));
        drawingInto = target;
        drawingWidth = width;
        drawingHeight = height;
        try {
            GameRendererAccess renderer = (GameRendererAccess) minecraft.gameRenderer;
            //? if >=26.2 {
            /*renderer.golem$guiRenderer().render();
            *///?} else {
            renderer.golem$guiRenderer().render(renderer.golem$fogRenderer()
                    .getBuffer(net.minecraft.client.renderer.fog.FogRenderer.FogMode.NONE));
            //?}
        } finally {
            drawingInto = null;
            //? if >=26.1 {
            window.width = savedWidth;
            window.height = savedHeight;
            //?}
        }
        //?} else {
        /*RenderTarget target = surface.target;
        target.setClearColor(0F, 0F, 0F, 0F);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        org.joml.Matrix4f projection = com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix();
        com.mojang.blaze3d.vertex.VertexSorting sorting = com.mojang.blaze3d.systems.RenderSystem.getVertexSorting();
        com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(new org.joml.Matrix4f().setOrtho(0F,
                request.width(), request.height(), 0F, 1000F, 21000F), com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
        //? if >=1.21 {
        org.joml.Matrix4fStack view = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.translation(0F, 0F, -11000F);
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        //?} else {
        /^com.mojang.blaze3d.vertex.PoseStack view = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        view.translate(0F, 0F, -11000F);
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        ^///?}
        try {
            GuiGraphicsExtractor graphics = new TargetGraphics(minecraft, scale, height);
            request.drawing().accept(graphics);
            graphics.flush();
        } finally {
            //? if >=1.21 {
            view.popMatrix();
            //?} else {
            /^view.popPose();
            ^///?}
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(projection, sorting);
            minecraft.getMainRenderTarget().bindWrite(true);
        }
        *///?}
        surface.drawn = true;
        drawn++;
    }

    //? if <1.21.11 {
    /*/^* GUI graphics whose clips are cut in the target's pixels: vanilla's take the window's size and miss it. ^/
    private static final class TargetGraphics extends GuiGraphicsExtractor {
        private final int scale, height;
        private final java.util.ArrayDeque<int[]> clips = new java.util.ArrayDeque<>();

        TargetGraphics(Minecraft minecraft, int scale, int height) {
            super(minecraft, minecraft.renderBuffers().bufferSource());
            this.scale = scale;
            this.height = height;
        }

        @Override
        public void enableScissor(int x0, int y0, int x1, int y1) {
            int[] clip = {x0, y0, x1, y1};
            int[] outer = clips.peek();
            if (outer != null) {
                clip = new int[]{Math.max(x0, outer[0]), Math.max(y0, outer[1]), Math.min(x1, outer[2]), Math.min(y1, outer[3])};
            }
            clips.push(clip);
            apply();
        }

        @Override
        public void disableScissor() {
            clips.poll();
            apply();
        }

        private void apply() {
            flush();
            int[] clip = clips.peek();
            if (clip == null) {
                com.mojang.blaze3d.systems.RenderSystem.disableScissor();
                return;
            }
            com.mojang.blaze3d.systems.RenderSystem.enableScissor(clip[0] * scale, height - clip[3] * scale,
                    Math.max(0, clip[2] - clip[0]) * scale, Math.max(0, clip[3] - clip[1]) * scale);
        }
    }
    *///?}

    /** The target's colour texture under a texture id; the target owns it, so releasing the id frees nothing. */
    private static final class TargetTexture extends AbstractTexture {

        TargetTexture(RenderTarget target) {
            //? if >=1.21.11 {
            this.texture = target.getColorTexture();
            this.textureView = target.getColorTextureView();
            //?} else {
            /*this.id = target.getColorTextureId();
            *///?}
        }

        //? if >=1.21.11 {
        @Override
        public void close() {
            texture = null;
            textureView = null;
        }
        //?} else {
        /*@Override
        public void load(net.minecraft.server.packs.resources.ResourceManager manager) {}

        @Override
        public void releaseId() {
            id = -1;
        }
        *///?}
    }
}
