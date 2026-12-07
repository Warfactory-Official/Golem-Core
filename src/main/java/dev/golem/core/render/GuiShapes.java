package dev.golem.core.render;

import dev.golem.core.Ids;
import java.util.concurrent.atomic.AtomicLong;
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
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
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
*///?}

/**
 * Anti-aliased shapes for screens, drawn by a signed-distance fragment shader: a rectangle with a radius per corner,
 * a vertical fill gradient and an inside stroke. The quad carries its parameters in vanilla's entity vertex format
 * (local position in UV0, radii in UV1, stroke colour in UV2, stroke width in the normal), so from 1.21.11 many shapes
 * batch into one GUI draw and keep the GUI's paint order. 1.21.1 and 1.20.1 draw each shape at once.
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
    //?} else {
    /*private static ShaderInstance legacyShader;
    private static boolean reloadRegistered;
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
                legacyShader = null;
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
    *///?}
}
