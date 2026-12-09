package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.golem.core.Ids;
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Util;
//?} else {
/*import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Quads for a flat panel in the world drawn like a screen: sprites and text glyphs, depth-tested against the world,
 * unculled, never writing depth and never sorted, so later quads paint over earlier ones as in a GUI. Separate render
 * types draw in order only through {@link SubmitSink#order}. Rounded shapes are {@link GuiShapes#world}. Full-bright.
 */
public final class PanelQuads {

    public static final int FULL_BRIGHT = 0xF000F0;

    //? if >=26.2 {
    /*private static final RenderPipeline GLYPHS = glyphPipeline("golem_panel_text", false, VanillaPipelines.TEXT);
    private static final RenderPipeline INTENSITY_GLYPHS = glyphPipeline("golem_panel_text_grayscale", true,
            VanillaPipelines.TEXT_GRAYSCALE);

    /^* 26.2 draws all text with one program, grayscale sheets by a define, from the world text snippet. ^/
    private static RenderPipeline glyphPipeline(String name, boolean grayscale, RenderPipeline drawnLike) {
        RenderPipeline.Builder builder = RenderPipeline.builder(VanillaPipelines.WORLD_TEXT_SNIPPET)
                .withLocation("pipeline/" + name).withVertexShader("core/text").withFragmentShader("core/text");
        if (grayscale) builder.withShaderDefine("IS_GRAYSCALE");
        return WorldPipelines.add(PipelineStates.depth(PipelineStates.blend(builder, BlendFunction.TRANSLUCENT),
                PipelineStates.Depth.LESS_OR_EQUAL, false).withCull(false).build(), drawnLike);
    }
    *///?} elif >=1.21.11 {
    private static final RenderPipeline GLYPHS = glyphPipeline("golem_panel_text", "core/rendertype_text", RenderPipelines.TEXT);
    private static final RenderPipeline INTENSITY_GLYPHS = glyphPipeline("golem_panel_text_intensity",
            "core/rendertype_text_intensity", RenderPipelines.TEXT_INTENSITY);

    private static RenderPipeline glyphPipeline(String name, String shader, RenderPipeline drawnLike) {
        return WorldPipelines.add(PipelineStates.depth(PipelineStates.vertices(PipelineStates.blend(
                RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.FOG_SNIPPET)
                        .withLocation("pipeline/" + name)
                        .withVertexShader(shader)
                        .withFragmentShader(shader)
                        .withSampler("Sampler0")
                        .withSampler("Sampler2"), BlendFunction.TRANSLUCENT),
                DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS),
                PipelineStates.Depth.LESS_OR_EQUAL, false).withCull(false).build(), drawnLike);
    }
    //?}

    //? if >=1.21.11 {
    private static final Function<String, Layer> GLYPHS_BY_SHEET = Util.memoize(texture ->
            new Layer(RenderType.create("golem_panel_text", RenderSetup.builder(GLYPHS)
                    .withTexture("Sampler0", Ids.parse(texture)).useLightmap().createRenderSetup())));
    private static final Function<String, Layer> INTENSITY_BY_SHEET = Util.memoize(texture ->
            new Layer(RenderType.create("golem_panel_text_intensity", RenderSetup.builder(INTENSITY_GLYPHS)
                    .withTexture("Sampler0", Ids.parse(texture)).useLightmap().createRenderSetup())));
    //?} else {
    /*private static final Function<String, Layer> GLYPHS_BY_SHEET = Util.memoize(texture -> new Layer(Glyphs.create(texture, false)));
    private static final Function<String, Layer> INTENSITY_BY_SHEET = Util.memoize(texture -> new Layer(Glyphs.create(texture, true)));

    /^* The state shards are protected on {@code RenderType}, hence the subclass. ^/
    private static final class Glyphs extends RenderType {
        private Glyphs() { super(null, null, null, 0, false, false, null, null); }

        static RenderType create(String texture, boolean intensity) {
            return RenderType.create(intensity ? "golem_panel_text_intensity" : "golem_panel_text",
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 256, false, false,
                    CompositeState.builder()
                            .setShaderState(intensity ? RENDERTYPE_TEXT_INTENSITY_SHADER : RENDERTYPE_TEXT_SHADER)
                            .setTextureState(new TextureStateShard(Ids.parse(texture), false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }
    }
    *///?}

    /** A render type for panel geometry, held without naming {@code RenderType}, whose package moved at 1.21.11. */
    public record Layer(RenderType type) {}

    private static final Layer SHAPES = new Layer(null);

    private PanelQuads() {}

    public static void submit(SubmitSink sink, PoseStack pose, Layer layer, SubmitSink.CustomGeometry geometry) {
        sink.submitCustomGeometry(pose, layer == SHAPES ? GuiShapes.worldType() : layer.type(), geometry);
    }

    /** Entity-format quads sampling {@code texture} (a full path such as {@code ns:textures/gui/x.png}). */
    public static Layer sprites(String texture) {
        return SPRITES_BY_TEXTURE.apply(texture);
    }

    private static final Function<String, Layer> SPRITES_BY_TEXTURE = Util.memoize(texture ->
            new Layer(FlatCutoutRenderType.ordered(Ids.parse(texture))));

    /** {@link #sprite} quads that write depth and no colour, sealing a drawn panel against later translucent geometry. */
    public static Layer seal(String texture) {
        return SEALS_BY_TEXTURE.apply(texture);
    }

    private static final Function<String, Layer> SEALS_BY_TEXTURE = Util.memoize(texture ->
            new Layer(FlatCutoutRenderType.depthOnly(Ids.parse(texture))));

    public static Layer shapes() {
        return SHAPES;
    }

    /** One corner of a {@link #sprites} quad in panel pixels, +Y down. */
    public static void sprite(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v, int argb) {
        Vertexes.vertex(buffer, pose, x, y, 0F, argb, u, v, OverlayTexture.NO_OVERLAY, FULL_BRIGHT, 0F, 1F, 0F);
    }

    /** Text quads sampling a glyph sheet from {@link TextQuads}. */
    public static Layer glyphs(String texture, boolean intensity) {
        return intensity ? INTENSITY_BY_SHEET.apply(texture) : GLYPHS_BY_SHEET.apply(texture);
    }

    /** One corner of a {@link #glyphs} quad in panel pixels, +Y down. */
    public static void glyph(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float u, float v, int argb) {
        //? if >=1.21 {
        buffer.addVertex(pose, x, y, 0F).setColor(argb).setUv(u, v).setLight(FULL_BRIGHT);
        //?} else {
        /*buffer.vertex(pose.pose(), x, y, 0F).color(argb).uv(u, v).uv2(FULL_BRIGHT).endVertex();
        *///?}
    }
}
