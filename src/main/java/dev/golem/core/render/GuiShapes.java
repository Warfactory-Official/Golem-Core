package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.golem.core.Ids;
import java.util.concurrent.atomic.AtomicLong;
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
//?} else {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
*///?}

/**
 * Anti-aliased shapes for screens, drawn by a signed-distance fragment shader: a rectangle with a radius per corner,
 * a vertical fill gradient and an inside stroke. The quad carries its parameters in vanilla's entity vertex format
 * (local position in UV0, radii in UV1, stroke colour in UV2, stroke width in the normal), so from 1.21.11 many shapes
 * batch into one GUI draw and keep the GUI's paint order. 1.21.1 and 1.20.1 draw each shape at once.
 *
 * <p>{@link #world} writes the same shapes for a panel in the world, cropped to a clip rectangle: there the half size
 * travels in UV2 and the stroke is a second pass, so a cropped quad keeps the exact distance field.
 */
public final class GuiShapes {

    /** Pixels added around the quad so the anti-aliased edge is not cut off. */
    private static final float MARGIN = 1F;
    private static final float MAX_STROKE = 16F;
    private static final AtomicLong DRAWS = new AtomicLong();

    //? if >=1.21.11 {
    private static final RenderPipeline PIPELINE = PipelineStates.depthOf(PipelineStates.vertices(
            PipelineStates.blend(RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Ids.of("golemcore", "pipeline/gui_rounded_rect"))
                    .withVertexShader(Ids.parse("golemcore:core/golem_gui_rounded_rect"))
                    .withFragmentShader(Ids.parse("golemcore:core/golem_gui_rounded_rect")), BlendFunction.TRANSLUCENT),
            DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS), RenderPipelines.GUI).withCull(false).build();
    private static final RenderPipeline WORLD_PIPELINE = WorldPipelines.add(PipelineStates.depth(PipelineStates.vertices(
            PipelineStates.blend(RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Ids.of("golemcore", "pipeline/ui_rounded_rect"))
                    .withVertexShader(Ids.parse("golemcore:core/golem_ui_rounded_rect"))
                    .withFragmentShader(Ids.parse("golemcore:core/golem_ui_rounded_rect")), BlendFunction.TRANSLUCENT),
            DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS), PipelineStates.Depth.LESS_OR_EQUAL, false)
            .withCull(false).build());
    private static final RenderType WORLD_TYPE = RenderType.create("golem_ui_rounded_rect",
            RenderSetup.builder(WORLD_PIPELINE).createRenderSetup());
    //?} else {
    /*private static ShaderInstance legacyShader;
    private static ShaderInstance worldShader;
    private static boolean reloadRegistered;
    private static RenderType worldType;
    *///?}

    private GuiShapes() {}

    /**
     * Fills {@code (x0, y0)}-{@code (x1, y1)} in GUI pixels under the current pose and clip. Radii run top-left,
     * top-right, bottom-right, bottom-left (0 to 255, clamped to half the shorter side); the fill runs from {@code top}
     * to {@code bottom} ARGB; the stroke, up to 16 pixels, lies inside the edge.
     */
    public static void roundedRect(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float[] radii,
                                   int top, int bottom, float strokeWidth, int strokeColor) {
        if (x1 <= x0 || y1 <= y0) return;
        if ((top >>> 24) == 0 && (bottom >>> 24) == 0 && ((strokeColor >>> 24) == 0 || strokeWidth <= 0F)) return;
        DRAWS.incrementAndGet();
        int packedRadii = radius(radii[0]) | radius(radii[1]) << 8 | radius(radii[2]) << 16 | radius(radii[3]) << 24;
        // The normal is stored as a byte by truncation; half a step up makes that the nearest step.
        float width = Math.max(0F, Math.min(MAX_STROKE, strokeWidth));
        float normal = Math.min(1F, (Math.round(width / MAX_STROKE * 127F) + 0.5F) / 127F);
        float height = y1 - y0;
        Corner[] vertices = vertices((x1 - x0) / 2F, height / 2F, top, bottom);
        //? if >=1.21.11 {
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        //? if neoforge {
        ScreenRectangle scissor = graphics.peekScissorStack();
        //?} else {
        /*ScreenRectangle scissor = graphics.scissorStack.peek();
        *///?}
        ScreenRectangle area = new ScreenRectangle((int) Math.floor(x0 - MARGIN), (int) Math.floor(y0 - MARGIN),
                (int) Math.ceil(x1 - x0 + 2 * MARGIN) + 1, (int) Math.ceil(height + 2 * MARGIN) + 1).transformMaxBounds(pose);
        ScreenRectangle bounds = scissor != null ? scissor.intersection(area) : area;
        State state = new State(pose, (x0 + x1) / 2F, (y0 + y1) / 2F, vertices, packedRadii, strokeColor, normal, scissor, bounds);
        //? if neoforge {
        graphics.submitGuiElementRenderState(state);
        //?} else {
        /*//? if >=26.1 {
        graphics.guiRenderState.addGuiElement(state);
        //?} else {
        /^graphics.guiRenderState.submitGuiElement(state);
        ^///?}
        *///?}
        //?} else {
        /*graphics.flush();
        ShaderInstance shader = legacyShader();
        RenderSystem.setShader(() -> shader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        Matrix4f pose = graphics.pose().last().pose();
        float cx = (x0 + x1) / 2F, cy = (y0 + y1) / 2F;
        //? if >=1.21 {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.ENTITY);
        for (Corner c : vertices) {
            builder.addVertex(pose, cx + c.dx(), cy + c.dy(), 0F).setColor(c.color()).setUv(c.dx(), c.dy())
                    .setOverlay(packedRadii).setLight(strokeColor).setNormal(normal, c.margin(), 0F);
        }
        com.mojang.blaze3d.vertex.MeshData mesh = builder.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        //?} else {
        /^BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.ENTITY);
        for (Corner c : vertices) {
            builder.vertex(pose, cx + c.dx(), cy + c.dy(), 0F).color(c.color()).uv(c.dx(), c.dy())
                    .overlayCoords(packedRadii).uv2(strokeColor).normal(normal, c.margin(), 0F).endVertex();
        }
        BufferUploader.drawWithShader(builder.end());
        ^///?}
        RenderSystem.disableBlend();
        *///?}
    }

    /**
     * Depth-tested, unculled, unsorted and not writing depth, so shapes and the layers over them keep the order they
     * are written in.
     */
    public static RenderType worldType() {
        //? if >=1.21.11 {
        return WORLD_TYPE;
        //?} else {
        /*if (worldType == null) worldType = WorldType.create();
        return worldType;
        *///?}
    }

    /**
     * Writes {@link #roundedRect}'s shape in panel pixels under {@code pose} for {@link #worldType}, cropped to
     * {@code clip} (x0, y0, x1, y1), with the same radii, gradient and stroke. Half sizes up to 4095 pixels.
     */
    public static void world(VertexConsumer buffer, PoseStack.Pose pose, float x0, float y0, float x1, float y1,
                             float[] radii, int top, int bottom, float strokeWidth, int strokeColor, float[] clip) {
        if (x1 <= x0 || y1 <= y0) return;
        float width = Math.max(0F, Math.min(MAX_STROKE, strokeWidth));
        boolean fill = (top >>> 24) != 0 || (bottom >>> 24) != 0;
        boolean stroke = (strokeColor >>> 24) != 0 && width > 0F;
        if (!fill && !stroke) return;
        DRAWS.incrementAndGet();
        int packedRadii = radius(radii[0]) | radius(radii[1]) << 8 | radius(radii[2]) << 16 | radius(radii[3]) << 24;
        float cx = (x0 + x1) / 2F, cy = (y0 + y1) / 2F, hw = (x1 - x0) / 2F, hh = (y1 - y0) / 2F;
        int half = Math.min(0xFFFF, Math.round(hw * 16F)) | Math.min(0xFFFF, Math.round(hh * 16F)) << 16;
        float normal = Math.min(1F, (Math.round(width / MAX_STROKE * 127F) + 0.5F) / 127F);
        float left = Math.max(x0 - MARGIN, clip[0]), right = Math.min(x1 + MARGIN, clip[2]);
        if (left >= right) return;
        if (fill) {
            band(buffer, pose, cx, cy, left, right, y0 - MARGIN, y0, top, top, packedRadii, half, normal, 0F, clip);
            band(buffer, pose, cx, cy, left, right, y0, y1, top, bottom, packedRadii, half, normal, 0F, clip);
            band(buffer, pose, cx, cy, left, right, y1, y1 + MARGIN, bottom, bottom, packedRadii, half, normal, 0F, clip);
        }
        if (stroke) {
            band(buffer, pose, cx, cy, left, right, y0 - MARGIN, y1 + MARGIN, strokeColor, strokeColor, packedRadii, half,
                    normal, 1F, clip);
        }
    }

    /** One horizontal band, its colour running from {@code ca} at {@code ya} to {@code cb} at {@code yb}, cropped. */
    private static void band(VertexConsumer buffer, PoseStack.Pose pose, float cx, float cy, float left, float right,
                             float ya, float yb, int ca, int cb, int radii, int half, float normal, float ring, float[] clip) {
        float top = Math.max(ya, clip[1]), bottom = Math.min(yb, clip[3]);
        if (top >= bottom) return;
        int topColor = lerp(ca, cb, (top - ya) / (yb - ya)), bottomColor = lerp(ca, cb, (bottom - ya) / (yb - ya));
        worldVertex(buffer, pose, left, top, cx, cy, topColor, radii, half, normal, ring);
        worldVertex(buffer, pose, left, bottom, cx, cy, bottomColor, radii, half, normal, ring);
        worldVertex(buffer, pose, right, bottom, cx, cy, bottomColor, radii, half, normal, ring);
        worldVertex(buffer, pose, right, top, cx, cy, topColor, radii, half, normal, ring);
    }

    private static int lerp(int a, int b, float t) {
        if (a == b) return a;
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            float ca = a >>> shift & 0xFF, cb = b >>> shift & 0xFF;
            out |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return out;
    }

    /** The normal is written raw: its x carries the stroke width and its y the pass, which a pose must not turn. */
    private static void worldVertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float cx, float cy,
                                    int color, int radii, int half, float normal, float ring) {
        //? if >=1.21 {
        buffer.addVertex(pose, x, y, 0F).setColor(color).setUv(x - cx, y - cy).setOverlay(radii).setLight(half)
                .setNormal(normal, ring, 0F);
        //?} else {
        /*buffer.vertex(pose.pose(), x, y, 0F).color(color).uv(x - cx, y - cy).overlayCoords(radii).uv2(half)
                .normal(normal, ring, 0F).endVertex();
        *///?}
    }

    public static long draws() {
        return DRAWS.get();
    }

    private static int radius(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }

    /** A quad corner from the centre; {@code margin} is 1 on the vertical anti-aliasing margin. */
    private record Corner(float dx, float dy, int color, float margin) {}

    /**
     * Quads around the centre. A gradient runs
     * exactly from {@code y0} to {@code y1} with a strip of each end colour over the anti-aliasing margin; the margin
     * flag (Normal.y) lets the shader recover the half-size from any vertex.
     */
    private static Corner[] vertices(float halfWidth, float halfHeight, int top, int bottom) {
        float hw = halfWidth + MARGIN, outer = halfHeight + MARGIN;
        if (top == bottom) return quad(hw, -outer, 1F, top, outer, 1F, top);
        Corner[] out = new Corner[12];
        System.arraycopy(quad(hw, -outer, 1F, top, -halfHeight, 0F, top), 0, out, 0, 4);
        System.arraycopy(quad(hw, -halfHeight, 0F, top, halfHeight, 0F, bottom), 0, out, 4, 4);
        System.arraycopy(quad(hw, halfHeight, 0F, bottom, outer, 1F, bottom), 0, out, 8, 4);
        return out;
    }

    private static Corner[] quad(float hw, float ya, float ma, int ca, float yb, float mb, int cb) {
        return new Corner[] {new Corner(-hw, ya, ca, ma), new Corner(-hw, yb, cb, mb), new Corner(hw, yb, cb, mb),
                new Corner(hw, ya, ca, ma)};
    }

    //? if >=1.21.11 {
    private record State(Matrix3x2f pose, float cx, float cy, Corner[] vertices, int radii, int stroke,
                         float strokeNormal, ScreenRectangle scissorArea, ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer consumer) {
            for (Corner v : vertices) {
                consumer.addVertexWith2DPose(pose, cx + v.dx(), cy + v.dy()).setColor(v.color()).setUv(v.dx(), v.dy())
                        .setOverlay(radii).setLight(stroke).setNormal(strokeNormal, v.margin(), 0F);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }
    //?} else {
    /*private static ShaderInstance legacyShader() {
        if (!reloadRegistered) {
            reloadRegistered = true;
            dev.golem.core.client.ClientResourceReloads.register("golemcore", "gui_shapes", () -> {
                if (legacyShader != null) legacyShader.close();
                if (worldShader != null) worldShader.close();
                legacyShader = null;
                worldShader = null;
            });
        }
        if (legacyShader == null) {
            try {
                legacyShader = ShaderLoader.load(Minecraft.getInstance().getResourceManager(),
                        "golemcore:gui_rounded_rect_legacy", DefaultVertexFormat.ENTITY);
            } catch (java.io.IOException exception) {
                throw new IllegalStateException("Could not load the GUI rounded-rectangle shader", exception);
            }
        }
        return legacyShader;
    }

    private static ShaderInstance worldShader() {
        legacyShader();
        if (worldShader == null) {
            try {
                worldShader = ShaderLoader.load(Minecraft.getInstance().getResourceManager(),
                        "golemcore:ui_rounded_rect_legacy", DefaultVertexFormat.ENTITY);
            } catch (java.io.IOException exception) {
                throw new IllegalStateException("Could not load the world rounded-rectangle shader", exception);
            }
        }
        return worldShader;
    }

    /^* The state shards are protected on {@code RenderType}, hence the subclass. ^/
    private static final class WorldType extends RenderType {
        private WorldType() { super(null, null, null, 0, false, false, null, null); }

        static RenderType create() {
            return RenderType.create("golem_ui_rounded_rect", DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS, 256,
                    false, false, CompositeState.builder()
                            .setShaderState(new ShaderStateShard(GuiShapes::worldShader))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }
    }
    *///?}
}
