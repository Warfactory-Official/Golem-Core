package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.golem.core.Ids;
import dev.golem.core.gui.GuiDraw;
import dev.golem.core.gui.GuiPipelines;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
//? if >=26.2 {
/*import com.mojang.blaze3d.GpuFormat;
*///?} else {
import com.mojang.blaze3d.vertex.VertexFormatElement;
//?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
//?} else {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL13C;
*///?}

/**
 * Anti-aliased rounded boxes, lines and arcs from a signed-distance shader, which also draws vanilla's fills and text
 * hard-edged, so a {@link Batch} draws a run of all of them at once. Parameters ride in vanilla's entity vertex format.
 * The {@code world} methods cut shapes to a clip rectangle for a panel in the world; a box's half size travels in UV2
 * there and its stroke is a second pass, so a cut quad keeps the exact distance field.
 */
public final class GuiShapes {

    /** Pixels added around the quad so the anti-aliased edge is not cut off. */
    private static final float MARGIN = 1F;
    private static final float MAX_STROKE = 16F;
    /** Quads a batch with masks takes after its last one before the rest go without. */
    private static final int UNMASKED_RUN = 64;
    private static final float TAU = (float) (Math.PI * 2);
    /** Every corner radius at 255, which the shader clamps to half the shorter side: round line caps. */
    private static final int ROUND = 0xFFFFFFFF;
    /** Normal.z per kind. The normal is stored as a byte, so the shader reads them with thresholds between. */
    private static final float BOX = 0F, ARC = 0.5F, WHOLE = 1F, SPRITE = -0.25F, PLAIN = -0.5F, GLYPH = -1F;
    /** Those kinds, and Normal.y at 1, in a packed normal. */
    private static final int BOX_BITS = kind(BOX), ARC_BITS = kind(ARC), WHOLE_BITS = kind(WHOLE),
            SPRITE_BITS = kind(SPRITE), PLAIN_BITS = kind(PLAIN), GLYPH_BITS = kind(GLYPH),
            Y_BITS = QuadBuffer.normalByte(1F) << 8;
    //? if >=1.21.11 {
    /** Textures a batch samples: Sampler0 and Sampler1 (Sampler2 holds the lightmap before 26.2). */
    private static final int SLOTS = 2;
    private static final Map<String, Identifier> IDS = new HashMap<>();
    //?} else {
    /*/^* Sampler units a batch binds its textures to: 0, 1 and 3 to 7, as 2 is the lightmap. ^/
    private static final int[] UNITS = {0, 1, 3, 4, 5, 6, 7};
    private static final int SLOTS = UNITS.length;
    private static final Map<String, ResourceLocation> IDS = new HashMap<>();
    /^* The kinds as {@link QuadInstances} numbers them, in the low byte before slot, red and stroke width. ^/
    private static final int BOX_KIND = 0, ARC_KIND = 1, WHOLE_KIND = 2, PLAIN_KIND = 3, GLYPH_KIND = 4,
            SPRITE_KIND = 5, FREE_KIND = 6;
    *///?}
    private static final AtomicLong DRAWS = new AtomicLong(), BATCHES = new AtomicLong();

    //? if >=1.21.11 {
    private static final RenderPipeline PIPELINE = guiPipeline("pipeline/gui_rounded_rect", 0, false);
    private static final RenderPipeline GLYPH_PIPELINE = guiPipeline("pipeline/gui_shapes_glyphs", 1, false);
    private static final RenderPipeline TWO_SLOT_PIPELINE = guiPipeline("pipeline/gui_shapes_two_slots", 2, false);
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

    //? if >=1.21.11 {
    /** The pipelines again with a {@link Mask} on every vertex, made when a mask is first drawn, by slot count. */
    private static final class Masked {
        //? if >=26.2 {
        /*static final VertexFormat FORMAT = VertexFormat.builder(0)
                .addAttribute("Position", GpuFormat.RGB32_FLOAT).addAttribute("Color", GpuFormat.RGBA8_UNORM)
                .addAttribute("UV0", GpuFormat.RG32_FLOAT).addAttribute("UV1", GpuFormat.RG16_SINT)
                .addAttribute("UV2", GpuFormat.RG16_SINT).addAttribute("Normal", GpuFormat.RGBA8_SNORM)
                .addAttribute("MaskFrame", GpuFormat.RGBA32_FLOAT).addAttribute("MaskShape", GpuFormat.RGBA32_FLOAT)
                .build();
        *///?} else {
        static final VertexFormat FORMAT = VertexFormat.builder()
                .add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR)
                .add("UV0", VertexFormatElement.UV0).add("UV1", VertexFormatElement.UV1)
                .add("UV2", VertexFormatElement.UV2).add("Normal", VertexFormatElement.NORMAL).padding(1)
                .add("MaskFrame", element()).add("MaskShape", element()).build();

        /** Four plain floats under the highest free id. */
        private static VertexFormatElement element() {
            int id = VertexFormatElement.MAX_COUNT - 1;
            while (VertexFormatElement.byId(id) != null) id--;
            //? if >=26.1 {
            return VertexFormatElement.register(id, 0, VertexFormatElement.Type.FLOAT, false, 4);
            //?} else {
            /*return VertexFormatElement.register(id, 0, VertexFormatElement.Type.FLOAT, VertexFormatElement.Usage.UV, 4);
            *///?}
        }
        //?}
        static final RenderPipeline[] PIPELINES = {guiPipeline("pipeline/gui_rounded_rect_masked", 0, true),
                guiPipeline("pipeline/gui_shapes_glyphs_masked", 1, true),
                guiPipeline("pipeline/gui_shapes_two_slots_masked", 2, true)};
    }

    /** {@code slots} adds Sampler0 (and Sampler1 when 2) plus, before 26.2, the lightmap on Sampler2. */
    private static RenderPipeline guiPipeline(String location, int slots, boolean masked) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                .withLocation(Ids.of("golemcore", location))
                .withVertexShader(Ids.parse("golemcore:core/golem_gui_rounded_rect"))
                .withFragmentShader(Ids.parse("golemcore:core/golem_gui_rounded_rect"));
        if (masked) builder.withShaderDefine("MASKED");
        if (slots >= 1) {
            builder.withShaderDefine("GLYPHS").withSampler("Sampler0");
            if (slots >= 2) builder.withShaderDefine("TWO_SLOTS").withSampler("Sampler1");
            //? if <26.2 {
            builder.withShaderDefine("GLYPH_LIGHTMAP").withSampler("Sampler2");
            //?}
        }
        return PipelineStates.depthOf(PipelineStates.vertices(PipelineStates.blend(builder, BlendFunction.TRANSLUCENT),
                masked ? Masked.FORMAT : DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS), VanillaPipelines.GUI)
                .withCull(false).build();
    }

    /** Binds the batch's 0, 1 or 2 textures; glyph sheets use clamped point sampling, sprites keep their own. */
    private static TextureSetup textureSetup(String[] slots, boolean[] sheets, int count) {
        if (count == 0) return TextureSetup.noTexture();
        GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        Identifier id0 = IDS.computeIfAbsent(slots[0], Ids::parse);
        GpuTextureView v0 = TextureHandles.view(id0);
        GpuSampler s0 = sheets[0] ? nearest : TextureHandles.sampler(id0);
        if (count == 1) {
            //? if >=26.2 {
            /*return TextureSetup.singleTexture(v0, s0);
            *///?} else {
            return TextureSetup.singleTextureWithLightmap(v0, s0);
            //?}
        }
        Identifier id1 = IDS.computeIfAbsent(slots[1], Ids::parse);
        GpuTextureView v1 = TextureHandles.view(id1);
        GpuSampler s1 = sheets[1] ? nearest : TextureHandles.sampler(id1);
        //? if >=26.2 {
        /*return TextureSetup.doubleTexture(v0, s0, v1, s1);
        *///?} else {
        return new TextureSetup(v0, v1, Minecraft.getInstance().gameRenderer.lightmap(), s0, s1,
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        //?}
    }
    //?}

    /** Records shapes for {@code graphics} to draw together; see {@link Batch}. */
    public static Batch batch(GuiGraphicsExtractor graphics) {
        return new Batch(graphics);
    }

    /** {@link Batch#roundedRect}, drawn at once. */
    public static void roundedRect(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float[] radii,
                                   int top, int bottom, float strokeWidth, int strokeColor) {
        batch(graphics).roundedRect(x0, y0, x1, y1, radii, top, bottom, strokeWidth, strokeColor).end();
    }

    /** {@link Batch#line}, drawn at once. */
    public static void line(GuiGraphicsExtractor graphics, float x0, float y0, float x1, float y1, float width,
                            boolean round, int argb) {
        batch(graphics).line(x0, y0, x1, y1, width, round, argb).end();
    }

    /** {@link Batch#arc}, drawn at once. */
    public static void arc(GuiGraphicsExtractor graphics, float cx, float cy, float outer, float inner, float start,
                           float sweep, int argb) {
        batch(graphics).arc(cx, cy, outer, inner, start, sweep, argb).end();
    }

    /**
     * Shapes drawn together at {@link #end}: one GUI element from 1.21.11, one draw call before. The pose may change
     * between shapes; nothing else may draw and the clip must hold until {@link #end}. Render thread only.
     */
    public static final class Batch {

        /** One text's vertices (x, y, z, u, v), colours and per-quad sheets, held until every sheet is known. */
        private static float[] glyphs = new float[5 * 256];
        private static int[] glyphColors = new int[256];
        private static String[] glyphSheets = new String[64];
        private static boolean[] glyphReds = new boolean[64];

        private final GuiGraphicsExtractor graphics;
        private @Nullable QuadBuffer quads;
        private int drawn;
        private boolean shifted;
        private float shiftX, shiftY;
        //? if >=1.21.11 {
        private Matrix3x2f pose;
        private float minX, minY, maxX, maxY;
        //?} else {
        /*private Matrix4f pose;
        private float shiftZ;
        /^* What the pose keeps: rectangles upright, or shapes' proportions (a turn and one scale). ^/
        private boolean flat, upright, similar;
        private @Nullable QuadInstances instances;
        *///?}
        private float cx, cy, cos, sin;
        private int overlay, light, normal;
        /** The textures this batch samples, by slot; which of them are glyph sheets. */
        private final String[] slots = new String[SLOTS];
        private final boolean[] sheets = new boolean[SLOTS];
        private int slotCount;
        private final Vector2f planar = new Vector2f();
        private final Vector3f spatial = new Vector3f();
        private int glyphVertices;
        private boolean unknownSheet;
        private final TextQuads.Sink glyphSink = this::glyph;
        private final TextGlyphs.QuadSink quadSink = this::replayedQuad;
        /** The sheet replayed text last used and its slot, until the batch ends. */
        private @Nullable String replaySheet;
        private int replaySlot;
        private boolean touched;
        private @Nullable Mask mask;
        private final List<@Nullable Mask> outer = new ArrayList<>(0);
        /** Whether this batch has had a mask, and how many quads it had when the last one ended. */
        private boolean masked;
        private int unmaskedFrom;
        //? if >=1.21.11 {
        private Mask[] masks = new Mask[4];
        private int[] maskStarts = new int[4];
        private int maskRuns;
        //?}

        private Batch(GuiGraphicsExtractor graphics) {
            this.graphics = graphics;
        }

        /**
         * Fills {@code (x0, y0)}-{@code (x1, y1)} in GUI pixels. Radii run top-left, top-right, bottom-right,
         * bottom-left (0 to 255, clamped to half the shorter side); the fill runs from {@code top} to {@code bottom}
         * ARGB; the stroke, up to 16 pixels, lies inside the edge.
         */
        public Batch roundedRect(float x0, float y0, float x1, float y1, float[] radii, int top, int bottom,
                                 float strokeWidth, int strokeColor) {
            if (x1 <= x0 || y1 <= y0) return this;
            boolean fill = (top >>> 24) != 0 || (bottom >>> 24) != 0;
            if (!fill && ((strokeColor >>> 24) == 0 || strokeWidth <= 0F)) return this;
            shape((x0 + x1) / 2F, (y0 + y1) / 2F, 1F, 0F, packRadii(radii), strokeColor,
                    (strokeWidth > 0F ? QuadBuffer.normalByte(strokeNormal(strokeWidth)) : 0) | BOX_BITS);
            float hw = (x1 - x0) / 2F + MARGIN, hh = (y1 - y0) / 2F, outer = hh + MARGIN;
            //? if <1.21.11 {
            /*if (instanced(similar)) {
                whole((x1 - x0) / 2F, hh, top, bottom, BOX_KIND | normal << 24);
                return this;
            }
            *///?}
            if (top == bottom) {
                quad(hw, -outer, Y_BITS, top, outer, Y_BITS, top);
            } else {
                // The gradient runs exactly from y0 to y1, with a strip of each end colour over the margin.
                quad(hw, -outer, Y_BITS, top, -hh, 0, top);
                quad(hw, -hh, 0, top, hh, 0, bottom);
                quad(hw, hh, 0, bottom, outer, Y_BITS, bottom);
            }
            return this;
        }

        /** An anti-aliased line in GUI pixels; round caps reach half the width past each end. */
        public Batch line(float x0, float y0, float x1, float y1, float width, boolean round, int argb) {
            Line line = Line.of(x0, y0, x1, y1, width, round);
            if (line == null || (argb >>> 24) == 0) return this;
            shape(line.cx(), line.cy(), line.cos(), line.sin(), round ? ROUND : 0, 0, BOX_BITS);
            //? if <1.21.11 {
            /*if (instanced(similar)) {
                whole(line.along(), line.across(), argb, argb, BOX_KIND);
                return this;
            }
            *///?}
            float across = line.across() + MARGIN;
            quad(line.along() + MARGIN, -across, Y_BITS, argb, across, Y_BITS, argb);
            return this;
        }

        /**
         * The ring between radii {@code inner} (0 fills to the centre) and {@code outer}, up to 4095 GUI pixels, from
         * {@code start} through {@code sweep} radians: 0 along +X, clockwise on screen, a full turn the whole ring.
         */
        public Batch arc(float cx, float cy, float outer, float inner, float start, float sweep, int argb) {
            if ((argb >>> 24) == 0 || !(outer > 0F) || inner >= outer || sweep == 0F) return this;
            shape(cx, cy, 1F, 0F, ring(outer, inner), angles(start, sweep),
                    arcShape(sweep) == WHOLE ? WHOLE_BITS : ARC_BITS);
            //? if <1.21.11 {
            /*if (instanced(similar)) {
                whole(outer, outer, argb, argb, normal == WHOLE_BITS ? WHOLE_KIND : ARC_KIND);
                return this;
            }
            *///?}
            float extent = outer + MARGIN;
            quad(extent, -extent, Y_BITS, argb, extent, Y_BITS, argb);
            return this;
        }

        /** Vanilla's {@code fill}: hard edges, corners in vanilla's order, so it covers exactly vanilla's pixels. */
        public Batch fill(int x0, int y0, int x1, int y1, int argb) {
            if ((argb >>> 24) == 0) return this;
            plain(Math.max(x0, x1), Math.max(y0, y1), Math.min(x0, x1), Math.min(y0, y1), argb, argb);
            return this;
        }

        /** Vanilla's {@code fillGradient}: {@code top} along {@code y0}, {@code bottom} along {@code y1}. */
        public Batch gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
            if ((top >>> 24) == 0 && (bottom >>> 24) == 0) return this;
            plain(x0, y0, x1, y1, top, bottom);
            return this;
        }

        /**
         * A plain quad of any corners in turn around it, hard-edged as a fill is; two equal corners in a row make it a
         * triangle.
         */
        public Batch quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
            if ((argb >>> 24) == 0) return this;
            float area = (x2 - x0) * (y3 - y1) - (y2 - y0) * (x3 - x1);
            if (area == 0F) return this;
            drawn++;
            pose();
            // Before 1.21.11 the GUI culls, so corners go the way vanilla's do.
            if (area < 0F) corners(x0, y0, x1, y1, x2, y2, x3, y3, argb, argb);
            else corners(x0, y0, x3, y3, x2, y2, x1, y1, argb, argb);
            return this;
        }

        /**
         * Cuts what is drawn until {@link #unmask} to a rounded box, smooth along its edge, in place of the mask around
         * it. Shapes under different masks stay in one batch. False, with the mask as it was, under a pose that skews
         * or stretches; {@link #unmask} follows either way.
         */
        public boolean mask(float x0, float y0, float x1, float y1, float[] radii) {
            outer.add(mask);
            pose();
            float mx = (x0 + x1) / 2F, my = (y0 + y1) / 2F;
            float hw = Math.max(0F, x1 - x0) / 2F, hh = Math.max(0F, y1 - y0) / 2F;
            //? if >=1.21.11 {
            if (pose.m00 != pose.m11 || pose.m01 != -pose.m10) return false;
            pose.transformPosition(mx, my, planar);
            mask(new Mask(planar.x, planar.y, pose.m00, pose.m01, hw, hh, packRadii(radii)));
            //?} else {
            /*if (!similar) return false;
            pose.transformPosition(mx, my, 0F, spatial);
            mask(new Mask(spatial.x, spatial.y, pose.m00(), pose.m01(), hw, hh, packRadii(radii)));
            *///?}
            return true;
        }

        /** Goes back to the mask before the last. */
        public void unmask() {
            mask(outer.remove(outer.size() - 1));
        }

        /** Ends the batch and clips to the rectangle around the mask in force, for what no mask reaches. */
        public void pushMaskClip() {
            end();
            GuiDraw.pushMatrix(graphics);
            //? if >=1.21.11 {
            graphics.pose().identity();
            //?} else {
            /*graphics.pose().setIdentity();
            *///?}
            float ex = Math.abs(mask.axisX()) * mask.hw() + Math.abs(mask.axisY()) * mask.hh();
            float ey = Math.abs(mask.axisY()) * mask.hw() + Math.abs(mask.axisX()) * mask.hh();
            GuiDraw.pushClip(graphics, (int) Math.floor(mask.cx() - ex), (int) Math.floor(mask.cy() - ey),
                    (int) Math.ceil(mask.cx() + ex), (int) Math.ceil(mask.cy() + ey));
            GuiDraw.popMatrix(graphics);
        }

        private void mask(@Nullable Mask next) {
            // What came before without masks keeps its shorter vertices.
            if (next != null && !masked) end();
            //? if <1.21.11 {
            /*if (quads != null) end();
            if (instances != null) instances.mask(next == null ? Mask.NONE : next);
            *///?}
            mask = next;
            masked |= next != null;
            unmaskedFrom = count();
            //? if >=1.21.11 {
            if (masked) maskRun();
            //?}
        }

        //? if >=1.21.11 {
        /** Notes that the quads from here on are under {@link #mask}. */
        private void maskRun() {
            int from = count();
            if (maskRuns > 0 && maskStarts[maskRuns - 1] == from) maskRuns--;
            if (maskRuns == masks.length) {
                masks = Arrays.copyOf(masks, maskRuns * 2);
                maskStarts = Arrays.copyOf(maskStarts, maskRuns * 2);
            }
            masks[maskRuns] = mask == null ? Mask.NONE : mask;
            maskStarts[maskRuns++] = from;
        }
        //?}

        /** Ends a batch long past its last mask. Texts and textures ask, before they take a slot, to keep shapes lean. */
        private void settle() {
            if (mask == null && count() - unmaskedFrom > UNMASKED_RUN) end();
        }

        private int count() {
            //? if <1.21.11 {
            /*if (instances != null) return instances.count();
            *///?}
            return quads == null ? 0 : quads.count();
        }

        /**
         * Vanilla's {@code drawString}: vanilla's layout and glyph bitmaps, point-sampled, so the pixels are the same.
         * A sheet takes a texture slot; a sheet no glyph render type named sends the text through vanilla.
         */
        public Batch text(Font font, FormattedCharSequence text, int x, int y, int argb, boolean shadow) {
            int color = GuiDraw.textColor(argb);
            if (masked) settle();
            pose();
            touch(font);
            if (TextGlyphs.replayQuads(font, text, x, y, color, shadow, quadSink)) {
                drawn++;
                return this;
            }
            glyphVertices = 0;
            unknownSheet = false;
            TextQuads.vanilla(font, text, x, y, color, shadow, true, glyphSink);
            if (unknownSheet) {
                end();
                GuiDraw.text(graphics, font, text, x, y, argb, shadow);
                return this;
            }
            if (glyphVertices > 0) drawn++;
            //? if <1.21.11 {
            /*if (glyphVertices > 0) instanced(false);
            *///?}
            for (int quad = 0; quad < glyphVertices / 4; quad++) {
                int normal = slotBits(slot(glyphSheets[quad], true)) | (glyphReds[quad] ? Y_BITS : 0) | GLYPH_BITS;
                long at = next();
                for (int i = quad * 4; i < quad * 4 + 4; i++, at += QuadBuffer.VERTEX) {
                    put(at, glyphs[i * 5], glyphs[i * 5 + 1], glyphs[i * 5 + 2], glyphs[i * 5 + 3], glyphs[i * 5 + 4],
                            QuadBuffer.abgr(glyphColors[i]), 0, PanelQuads.FULL_BRIGHT, normal);
                }
            }
            return this;
        }

        /** {@link #text} for a plain single-style {@link CharSequence} slice, skipping {@link FormattedCharSequence}. */
        public Batch text(Font font, CharSequence text, int start, int end, Style style, int x, int y, int argb,
                          boolean shadow) {
            if (start >= end) return this;
            int color = GuiDraw.textColor(argb);
            if (masked) settle();
            pose();
            touch(font);
            if (TextGlyphs.replayQuads(font, text, start, end, style, x, y, color, shadow, quadSink)) {
                drawn++;
                return this;
            }
            return text(font, FormattedCharSequence.forward(text.subSequence(start, end).toString(), style), x, y,
                    argb, shadow);
        }

        /** Looks for a font reload at a batch's first text: none can happen before the batch ends. */
        private void touch(Font font) {
            if (touched) return;
            touched = true;
            TextGlyphs.touch(font);
        }

        /** {@link GuiDraw#blitUv} batched in the shape pass as vanilla's blit draws it. */
        public Batch texture(String texture, int x, int y, int width, int height, float u0, float v0, float u1,
                             float v1, int textureWidth, int textureHeight, int color) {
            if ((color >>> 24) == 0 || width <= 0 || height <= 0) return this;
            int sourceWidth = Math.max(1, Math.round((u1 - u0) * textureWidth));
            int sourceHeight = Math.max(1, Math.round((v1 - v0) * textureHeight));
            float uOffset = u0 * textureWidth, vOffset = v0 * textureHeight;
            float minU = (uOffset + 0.0F) / (float) textureWidth;
            float maxU = (uOffset + (float) sourceWidth) / (float) textureWidth;
            float minV = (vOffset + 0.0F) / (float) textureHeight;
            float maxV = (vOffset + (float) sourceHeight) / (float) textureHeight;
            int abgr = QuadBuffer.abgr(color);
            drawn++;
            if (masked) settle();
            pose();
            //? if <1.21.11 {
            /*if (instanced(upright)) {
                int slot = slot(texture, false);
                rect(x, y, x + width, y + height, 0F, minU, minV, maxU, maxV, abgr, abgr, SPRITE_KIND | slot << 8);
                return this;
            }
            *///?}
            int normal = slotBits(slot(texture, false)) | SPRITE_BITS;
            long at = next();
            put(at, x, y, 0F, minU, minV, abgr, 0, 0, normal);
            put(at + QuadBuffer.VERTEX, x, y + height, 0F, minU, maxV, abgr, 0, 0, normal);
            put(at + 2 * QuadBuffer.VERTEX, x + width, y + height, 0F, maxU, maxV, abgr, 0, 0, normal);
            put(at + 3 * QuadBuffer.VERTEX, x + width, y, 0F, maxU, minV, abgr, 0, 0, normal);
            return this;
        }

        /** The slot holding {@code texture}, ending the batch first when every slot holds another. */
        private int slot(String texture, boolean sheet) {
            for (int i = 0; i < slotCount; i++) {
                if (slots[i].equals(texture) && sheets[i] == sheet) return i;
            }
            if (slotCount == SLOTS) end();
            slots[slotCount] = texture;
            sheets[slotCount] = sheet;
            return slotCount++;
        }

        private void replayed(String sheet) {
            replaySlot = slot(sheet, true);
            replaySheet = sheet;
        }

        private void replayedQuad(TextGlyphs.Glyph glyph, float[] corners, float x, float y, int argb) {
            int abgr = QuadBuffer.abgr(argb);
            //? if <1.21.11 {
            /*if (instanced(upright && glyph.upright)) {
                if (glyph.sheet != replaySheet) replayed(glyph.sheet);
                int kind = GLYPH_KIND | replaySlot << 8 | (glyph.intensity ? 1 << 16 : 0);
                int across = 2 * TextGlyphs.QUAD_STRIDE;
                for (int i = 0; i < corners.length; i += 2 * across) {
                    int j = i + across;
                    rect(x + corners[i], y + corners[i + 1], x + corners[j], y + corners[j + 1], corners[i + 2],
                            corners[i + 3], corners[i + 4], corners[j + 3], corners[j + 4], abgr, abgr, kind);
                }
                return;
            }
            *///?}
            if (glyph.sheet != replaySheet) replayed(glyph.sheet);
            int normal = slotBits(replaySlot) | (glyph.intensity ? Y_BITS : 0) | GLYPH_BITS;
            for (int i = 0; i < corners.length; ) {
                long at = next();
                for (int corner = 0; corner < 4; corner++, i += TextGlyphs.QUAD_STRIDE, at += QuadBuffer.VERTEX) {
                    float px = x + corners[i], py = y + corners[i + 1];
                    if (glyph.thick) {
                        if (corners[i + 5] != 0F) px += corners[i + 5];
                        if (corners[i + 6] != 0F) py += corners[i + 6];
                    }
                    put(at, px, py, corners[i + 2], corners[i + 3], corners[i + 4], abgr, 0,
                            PanelQuads.FULL_BRIGHT, normal);
                }
            }
        }

        private void glyph(@Nullable String texture, boolean intensity, float x, float y, float z, float u, float v,
                           int argb) {
            if (texture == null) {
                unknownSheet = true;
                return;
            }
            int i = glyphVertices++;
            if (i * 5 + 5 > glyphs.length) {
                glyphs = Arrays.copyOf(glyphs, glyphs.length * 2);
                glyphColors = Arrays.copyOf(glyphColors, glyphColors.length * 2);
                glyphSheets = Arrays.copyOf(glyphSheets, glyphSheets.length * 2);
                glyphReds = Arrays.copyOf(glyphReds, glyphReds.length * 2);
            }
            glyphs[i * 5] = x;
            glyphs[i * 5 + 1] = y;
            glyphs[i * 5 + 2] = z;
            glyphs[i * 5 + 3] = u;
            glyphs[i * 5 + 4] = v;
            glyphColors[i] = argb;
            glyphSheets[i / 4] = texture;
            glyphReds[i / 4] = intensity;
        }

        /** Draws what was recorded, in order, and empties the batch. */
        public void end() {
            if (count() == 0) {
                masked = mask != null;
                return;
            }
            BATCHES.incrementAndGet();
            DRAWS.addAndGet(drawn);
            drawn = 0;
            //? if >=1.21.11 {
            //? if neoforge {
            ScreenRectangle scissor = graphics.peekScissorStack();
            //?} else {
            /*ScreenRectangle scissor = graphics.scissorStack.peek();
            *///?}
            int left = (int) Math.floor(minX), top = (int) Math.floor(minY);
            ScreenRectangle area = new ScreenRectangle(left, top, (int) Math.ceil(maxX) - left + 1,
                    (int) Math.ceil(maxY) - top + 1);
            Mask.Runs runs = !masked ? null
                    : new Mask.Runs(Arrays.copyOf(masks, maskRuns), Arrays.copyOf(maskStarts, maskRuns));
            RenderPipeline pipeline = masked ? Masked.PIPELINES[slotCount]
                    : slotCount == 0 ? PIPELINE : (slotCount == 1 ? GLYPH_PIPELINE : TWO_SLOT_PIPELINE);
            State state = new State(quads.end(), runs, pipeline, textureSetup(slots, sheets, slotCount), scissor,
                    scissor != null ? scissor.intersection(area) : area);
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
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            boolean glyphs = false;
            for (int i = 0; i < slotCount; i++) {
                ResourceLocation id = IDS.computeIfAbsent(slots[i], Ids::parse);
                // As vanilla's text render type binds a sheet: unblurred and unmipped. A blit keeps its filter.
                if (sheets[i]) {
                    Minecraft.getInstance().getTextureManager().getTexture(id).setFilter(false, false);
                }
                RenderSystem.setShaderTexture(UNITS[i], id);
                glyphs |= sheets[i];
            }
            if (glyphs) Minecraft.getInstance().gameRenderer.lightTexture().turnOnLightLayer();
            if (instances != null) {
                // Last, as a filter change and the light layer above bind to whichever unit is active.
                instances.begin();
                int active = GlStateManager._getActiveTexture();
                for (int i = 0; i < slotCount; i++) bind(UNITS[i]);
                if (glyphs) bind(2);
                GlStateManager._activeTexture(active);
                instances.draw();
                instances = null;
            } else {
                ShaderInstance shader = legacyShader();
                RenderSystem.setShader(() -> shader);
                Mask.uniforms(shader, mask);
                BufferUploader.drawWithShader(quads.end());
                quads.release();
            }
            RenderSystem.disableBlend();
            if (glyphs) Minecraft.getInstance().gameRenderer.lightTexture().turnOffLightLayer();
            *///?}
            quads = null;
            slotCount = 0;
            replaySheet = null;
            touched = false;
            masked = mask != null;
            unmaskedFrom = 0;
            //? if >=1.21.11 {
            maskRuns = 0;
            if (masked) maskRun();
            //?}
        }

        //? if <1.21.11 {
        /*private static void bind(int unit) {
            RenderSystem.activeTexture(GL13C.GL_TEXTURE0 + unit);
            RenderSystem.bindTexture(RenderSystem.getShaderTexture(unit));
        }
        *///?}

        /** Starts a shape around {@code (cx, cy)}, turned by the angle with this cosine and sine. */
        private void shape(float cx, float cy, float cos, float sin, int overlay, int light, int normal) {
            drawn++;
            pose();
            this.cx = cx;
            this.cy = cy;
            this.cos = cos;
            this.sin = sin;
            this.overlay = overlay;
            this.light = light;
            this.normal = normal;
        }

        /** Normal.y ({@code ma}, {@code mb}) is 1 on the AA margin, which gives the shader a box's half size. */
        private void quad(float hw, float ya, int ma, int ca, float yb, int mb, int cb) {
            long at = next();
            int a = QuadBuffer.abgr(ca), b = QuadBuffer.abgr(cb);
            corner(at, -hw, ya, a, ma);
            corner(at + QuadBuffer.VERTEX, -hw, yb, b, mb);
            corner(at + 2 * QuadBuffer.VERTEX, hw, yb, b, mb);
            corner(at + 3 * QuadBuffer.VERTEX, hw, ya, a, ma);
        }

        private void corner(long at, float dx, float dy, int abgr, int margin) {
            put(at, cx + dx * cos - dy * sin, cy + dx * sin + dy * cos, 0F, dx, dy, abgr, overlay, light,
                    normal | margin);
        }

        private void plain(float xa, float ya, float xb, float yb, int ca, int cb) {
            drawn++;
            pose();
            //? if <1.21.11 {
            /*if (upright && instanced(true)) {
                rect(xa, ya, xb, yb, 0F, 0F, 0F, 0F, 0F, QuadBuffer.abgr(ca), QuadBuffer.abgr(cb), PLAIN_KIND);
                return;
            }
            *///?}
            corners(xa, ya, xa, yb, xb, yb, xb, ya, ca, cb);
        }

        /** A plain quad, its first and last corner in {@code ca} and the others in {@code cb}. */
        private void corners(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int ca,
                             int cb) {
            int a = QuadBuffer.abgr(ca), b = QuadBuffer.abgr(cb);
            //? if <1.21.11 {
            /*if (instanced(flat)) {
                pose.transformPosition(x0, y0, 0F, spatial);
                float ax = spatial.x, ay = spatial.y;
                pose.transformPosition(x1, y1, 0F, spatial);
                float bx = spatial.x, by = spatial.y;
                pose.transformPosition(x2, y2, 0F, spatial);
                float cx = spatial.x, cy = spatial.y;
                pose.transformPosition(x3, y3, 0F, spatial);
                instances().rect(ax, ay, bx, by, spatial.z, cx, cy, spatial.x, spatial.y, a, b, FREE_KIND);
                return;
            }
            *///?}
            long at = next();
            put(at, x0, y0, 0F, 0F, 0F, a, 0, 0, PLAIN_BITS);
            put(at + QuadBuffer.VERTEX, x1, y1, 0F, 0F, 0F, b, 0, 0, PLAIN_BITS);
            put(at + 2 * QuadBuffer.VERTEX, x2, y2, 0F, 0F, 0F, b, 0, 0, PLAIN_BITS);
            put(at + 3 * QuadBuffer.VERTEX, x3, y3, 0F, 0F, 0F, a, 0, 0, PLAIN_BITS);
        }

        /** Room for one quad; {@link #slot} first, as it may end the batch. */
        private long next() {
            if (quads == null) {
                quads = QuadBuffer.take();
                //? if >=1.21.11 {
                minX = minY = Float.POSITIVE_INFINITY;
                maxX = maxY = Float.NEGATIVE_INFINITY;
                //?}
            }
            return quads.quad();
        }

        //? if <1.21.11 {
        /*/^* Whether the next quad is an instance: a first that does not fit makes the rest of the batch plain quads. ^/
        private boolean instanced(boolean fits) {
            if (quads != null || !QuadInstances.supported()) return false;
            if (!fits && instances != null) end();
            return fits;
        }

        private QuadInstances instances() {
            if (instances == null) instances = QuadInstances.take(mask != null ? mask : masked ? Mask.NONE : null);
            return instances;
        }

        /^* An upright quad between two opposite corners, posed as {@link #put} poses its vertices. ^/
        private void rect(float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1,
                          int top, int bottom, int kind) {
            if (shifted) {
                instances().rect(x0 + shiftX, y0 + shiftY, x1 + shiftX, y1 + shiftY, z + shiftZ, u0, v0, u1, v1, top,
                        bottom, kind);
                return;
            }
            pose.transformPosition(x0, y0, z, spatial);
            float ax = spatial.x, ay = spatial.y;
            pose.transformPosition(x1, y1, z, spatial);
            instances().rect(ax, ay, spatial.x, spatial.y, spatial.z, u0, v0, u1, v1, top, bottom, kind);
        }

        /^* The shape {@link #shape} started, whole: the shader adds the margin and runs the gradient. ^/
        private void whole(float hw, float hh, int top, int bottom, int kind) {
            float x = cx + shiftX, y = cy + shiftY, z = shiftZ, axisX = cos, axisY = sin;
            if (!shifted) {
                pose.transformPosition(cx, cy, 0F, spatial);
                x = spatial.x;
                y = spatial.y;
                z = spatial.z;
                axisX = pose.m00() * cos + pose.m10() * sin;
                axisY = pose.m01() * cos + pose.m11() * sin;
            }
            instances().shape(x, y, z, hw, hh, axisX, axisY, overlay, light, QuadBuffer.abgr(top),
                    QuadBuffer.abgr(bottom), kind);
        }
        *///?}

        private void pose() {
            //? if >=1.21.11 {
            Matrix3x2f pose = graphics.pose();
            shifted = pose.m00 == 1F && pose.m01 == 0F && pose.m10 == 0F && pose.m11 == 1F;
            shiftX = pose.m20;
            shiftY = pose.m21;
            //?} else {
            /*Matrix4f pose = graphics.pose().last().pose();
            flat = pose.m02() == 0F && pose.m12() == 0F && pose.m20() == 0F && pose.m21() == 0F;
            upright = flat && pose.m01() == 0F && pose.m10() == 0F;
            similar = flat && pose.m00() == pose.m11() && pose.m01() == -pose.m10();
            shifted = upright && pose.m00() == 1F && pose.m11() == 1F && pose.m22() == 1F;
            shiftX = pose.m30();
            shiftY = pose.m31();
            shiftZ = pose.m32();
            *///?}
            this.pose = pose;
        }

        /** One vertex in GUI space; a pose that does more than shift goes through JOML, to round as vanilla's do. */
        private void put(long at, float x, float y, float z, float u, float v, int abgr, int overlay, int light,
                         int normal) {
            float px = x + shiftX, py = y + shiftY;
            //? if >=1.21.11 {
            if (!shifted) {
                pose.transformPosition(x, y, planar);
                px = planar.x;
                py = planar.y;
            }
            if (px < minX) minX = px;
            if (px > maxX) maxX = px;
            if (py < minY) minY = py;
            if (py > maxY) maxY = py;
            QuadBuffer.vertex(at, px, py, 0F, abgr, u, v, overlay, light, normal);
            //?} else {
            /*float pz = z + shiftZ;
            if (!shifted) {
                pose.transformPosition(x, y, z, spatial);
                px = spatial.x;
                py = spatial.y;
                pz = spatial.z;
            }
            QuadBuffer.vertex(at, px, py, pz, abgr, u, v, overlay, light, normal);
            *///?}
        }
    }

    /** A texture slot as Normal.x carries it: over 16, half a step up so the stored byte floors to the slot. */
    private static int slotBits(int slot) {
        return QuadBuffer.normalByte((slot + 0.5F) / 16F);
    }

    private static int kind(float normalZ) {
        return QuadBuffer.normalByte(normalZ) << 16;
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
     * {@code clip} (x0, y0, x1, y1, then optionally a convex polygon's corners clockwise on screen), with the same
     * radii, gradient and stroke. Half sizes up to 4095 pixels.
     */
    public static void world(VertexConsumer buffer, PoseStack.Pose pose, float x0, float y0, float x1, float y1,
                             float[] radii, int top, int bottom, float strokeWidth, int strokeColor, float[] clip) {
        if (x1 <= x0 || y1 <= y0) return;
        float width = Math.max(0F, Math.min(MAX_STROKE, strokeWidth));
        boolean fill = (top >>> 24) != 0 || (bottom >>> 24) != 0;
        boolean stroke = (strokeColor >>> 24) != 0 && width > 0F;
        if (!fill && !stroke) return;
        DRAWS.incrementAndGet();
        int packedRadii = packRadii(radii);
        float cx = (x0 + x1) / 2F, cy = (y0 + y1) / 2F;
        int half = sixteenths((x1 - x0) / 2F) | sixteenths((y1 - y0) / 2F) << 16;
        float normal = strokeNormal(strokeWidth);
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

    /** Writes {@link #line}'s shape in panel pixels under {@code pose} for {@link #worldType}, cut to {@code clip}. */
    public static void worldLine(VertexConsumer buffer, PoseStack.Pose pose, float x0, float y0, float x1, float y1,
                                 float width, boolean round, int argb, float[] clip) {
        Line line = Line.of(x0, y0, x1, y1, width, round);
        if (line == null || (argb >>> 24) == 0) return;
        DRAWS.incrementAndGet();
        int half = sixteenths(line.along()) | sixteenths(line.across()) << 16;
        cropped(buffer, pose, line.cx(), line.cy(), line.cos(), line.sin(), line.along() + MARGIN,
                line.across() + MARGIN, argb, round ? ROUND : 0, half, BOX, clip);
    }

    /** Writes {@link #arc}'s shape in panel pixels under {@code pose} for {@link #worldType}, cut to {@code clip}. */
    public static void worldArc(VertexConsumer buffer, PoseStack.Pose pose, float cx, float cy, float outer,
                                float inner, float start, float sweep, int argb, float[] clip) {
        if ((argb >>> 24) == 0 || !(outer > 0F) || inner >= outer || sweep == 0F) return;
        DRAWS.incrementAndGet();
        cropped(buffer, pose, cx, cy, 1F, 0F, outer + MARGIN, outer + MARGIN, argb, ring(outer, inner),
                angles(start, sweep), arcShape(sweep), clip);
    }

    /** One horizontal band, its colour running from {@code ca} at {@code ya} to {@code cb} at {@code yb}, cropped. */
    private static void band(VertexConsumer buffer, PoseStack.Pose pose, float cx, float cy, float left, float right,
                             float ya, float yb, int ca, int cb, int radii, int half, float normal, float ring, float[] clip) {
        float top = Math.max(ya, clip[1]), bottom = Math.min(yb, clip[3]);
        if (top >= bottom) return;
        if (clip.length > 4) {
            float[] polygon = new float[16];
            corner(polygon, 0, left, top, left - cx, top - cy);
            corner(polygon, 1, left, bottom, left - cx, bottom - cy);
            corner(polygon, 2, right, bottom, right - cx, bottom - cy);
            corner(polygon, 3, right, top, right - cx, top - cy);
            fan(cut(polygon, clip), k -> worldVertex(buffer, pose, k[0], k[1], k[2], k[3],
                    lerp(ca, cb, (k[1] - ya) / (yb - ya)), radii, half, normal, ring, BOX));
            return;
        }
        int topColor = lerp(ca, cb, (top - ya) / (yb - ya)), bottomColor = lerp(ca, cb, (bottom - ya) / (yb - ya));
        worldVertex(buffer, pose, left, top, left - cx, top - cy, topColor, radii, half, normal, ring, BOX);
        worldVertex(buffer, pose, left, bottom, left - cx, bottom - cy, bottomColor, radii, half, normal, ring, BOX);
        worldVertex(buffer, pose, right, bottom, right - cx, bottom - cy, bottomColor, radii, half, normal, ring, BOX);
        worldVertex(buffer, pose, right, top, right - cx, top - cy, topColor, radii, half, normal, ring, BOX);
    }

    /** Writes the turned box of half size {@code (hx, hy)} cut to {@code clip}, local positions kept, as a quad fan. */
    private static void cropped(VertexConsumer buffer, PoseStack.Pose pose, float cx, float cy, float cos, float sin,
                                float hx, float hy, int color, int overlay, int light, float shape, float[] clip) {
        float[] polygon = new float[16];
        for (int i = 0; i < 4; i++) {
            float u = i < 2 ? -hx : hx, v = i == 0 || i == 3 ? -hy : hy;
            corner(polygon, i, cx + u * cos - v * sin, cy + u * sin + v * cos, u, v);
        }
        polygon = cut(polygon, clip);
        fan(polygon, k -> worldVertex(buffer, pose, k[0], k[1], k[2], k[3], color, overlay, light, 0F, 0F, shape));
    }

    @FunctionalInterface
    private interface Corner {
        void write(float[] xyuv);
    }

    /** Hands a convex polygon's corners out as quads, the last one repeated where a triangle is left. */
    private static void fan(float[] polygon, Corner out) {
        int count = polygon.length / 4;
        for (int i = 1; i + 1 < count; i += 2) {
            for (int k : new int[]{0, i, i + 1, Math.min(i + 2, count - 1)}) {
                out.write(Arrays.copyOfRange(polygon, k * 4, k * 4 + 4));
            }
        }
    }

    private static void corner(float[] polygon, int i, float x, float y, float u, float v) {
        polygon[i * 4] = x;
        polygon[i * 4 + 1] = y;
        polygon[i * 4 + 2] = u;
        polygon[i * 4 + 3] = v;
    }

    /**
     * The part of a convex polygon (x, y, u, v a corner) inside {@code clip}: a rectangle x0, y0, x1, y1 and, when
     * longer, the corners of a convex polygon clockwise on screen. Empty when nothing is left.
     */
    private static float[] cut(float[] polygon, float[] clip) {
        int edges = 4 + (clip.length - 4) / 2;
        for (int edge = 0; edge < edges; edge++) {
            int count = polygon.length / 4, out = 0;
            boolean whole = true;
            for (int i = 0; i < count; i++) whole &= inside(polygon, i, edge, clip) >= 0F;
            if (whole) continue;
            float[] next = new float[(count + 1) * 4];
            for (int i = 0; i < count; i++) {
                int j = (i + 1) % count;
                float da = inside(polygon, i, edge, clip), db = inside(polygon, j, edge, clip);
                if (da >= 0F) System.arraycopy(polygon, i * 4, next, out++ * 4, 4);
                if ((da >= 0F) != (db >= 0F)) {
                    float t = da / (da - db);
                    for (int k = 0; k < 4; k++) {
                        next[out * 4 + k] = polygon[i * 4 + k] + (polygon[j * 4 + k] - polygon[i * 4 + k]) * t;
                    }
                    out++;
                }
            }
            if (out < 3) return new float[0];
            polygon = Arrays.copyOf(next, out * 4);
        }
        return polygon;
    }

    /** Signed distance of a corner inside one clip edge: 0 left, 1 top, 2 right, 3 bottom, then the polygon's. */
    private static float inside(float[] polygon, int vertex, int edge, float[] clip) {
        float x = polygon[vertex * 4], y = polygon[vertex * 4 + 1];
        return switch (edge) {
            case 0 -> x - clip[0];
            case 1 -> y - clip[1];
            case 2 -> clip[2] - x;
            case 3 -> clip[3] - y;
            default -> {
                int a = edge * 2 - 4, b = a + 2 == clip.length ? 4 : a + 2;
                yield (clip[b] - clip[a]) * (y - clip[a + 1]) - (clip[b + 1] - clip[a + 1]) * (x - clip[a]);
            }
        };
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

    /** The normal is written raw: it carries parameters, which a pose must not turn. */
    private static void worldVertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v,
                                    int color, int overlay, int light, float normalX, float normalY, float shape) {
        //? if >=1.21 {
        buffer.addVertex(pose, x, y, 0F).setColor(color).setUv(u, v).setOverlay(overlay).setLight(light)
                .setNormal(normalX, normalY, shape);
        //?} else {
        /*buffer.vertex(pose.pose(), x, y, 0F).color(color).uv(u, v).overlayCoords(overlay).uv2(light)
                .normal(normalX, normalY, shape).endVertex();
        *///?}
    }

    public static long draws() {
        return DRAWS.get();
    }

    /** Screen batches drawn: one per {@link Batch#end} that had shapes, one per shape drawn on its own. */
    public static long batches() {
        return BATCHES.get();
    }

    private static int packRadii(float[] radii) {
        return radius(radii[0]) | radius(radii[1]) << 8 | radius(radii[2]) << 16 | radius(radii[3]) << 24;
    }

    private static int radius(float value) {
        return value >= 255F ? 255 : value > 0F ? (int) (value + 0.5F) : 0;
    }

    /** The stroke width over 16. The normal is a truncated byte, so half a step up makes that the nearest. */
    private static float strokeNormal(float strokeWidth) {
        float width = Math.max(0F, Math.min(MAX_STROKE, strokeWidth));
        return Math.min(1F, (Math.round(width / MAX_STROKE * 127F) + 0.5F) / 127F);
    }

    private static int sixteenths(float pixels) {
        return Math.max(0, Math.min(0xFFFF, Math.round(pixels * 16F)));
    }

    /** Outer and inner radius in sixteenths of a pixel, in the low and high half. */
    private static int ring(float outer, float inner) {
        return sixteenths(outer) | sixteenths(inner) << 16;
    }

    /** Start and sweep in 65536ths of a turn, in the low and high half; a negative sweep starts from its far end. */
    private static int angles(float start, float sweep) {
        float from = sweep < 0F ? start + sweep : start;
        float turns = from / TAU;
        int first = Math.round((turns - (float) Math.floor(turns)) * 65536F) & 0xFFFF;
        return first | Math.min(0xFFFF, Math.round(Math.abs(sweep) / TAU * 65536F)) << 16;
    }

    private static float arcShape(float sweep) {
        return Math.abs(sweep) >= TAU ? WHOLE : ARC;
    }

    /** A line as a box: centre, direction, half length (caps included) and half width; null when nothing draws. */
    private record Line(float cx, float cy, float cos, float sin, float along, float across) {
        static @Nullable Line of(float x0, float y0, float x1, float y1, float width, boolean round) {
            float dx = x1 - x0, dy = y1 - y0, length = (float) Math.sqrt(dx * dx + dy * dy);
            boolean dot = length < 1e-4F;
            if (!(width > 0F) || dot && !round) return null;
            float half = width / 2F;
            return new Line((x0 + x1) / 2F, (y0 + y1) / 2F, dot ? 1F : dx / length, dot ? 0F : dy / length,
                    length / 2F + (round ? half : 0F), half);
        }
    }

    //? if >=1.21.11 {
    private record State(QuadBuffer.Slice quads, Mask.@Nullable Runs masks, RenderPipeline renderPipeline,
                         TextureSetup textureSetup, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
        //? if >=26.4 {
        /*@Override
        public net.minecraft.client.gui.GuiPipeline pipeline() {
            return GuiPipelines.of(renderPipeline);
        }
        *///?} else {
        @Override
        public RenderPipeline pipeline() {
            return renderPipeline;
        }
        //?}

        @Override
        public void buildVertices(VertexConsumer consumer) {
            quads.write(consumer, masks);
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
