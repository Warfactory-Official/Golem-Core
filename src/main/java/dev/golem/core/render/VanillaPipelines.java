package dev.golem.core.render;

//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
//? if <26.1 {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import dev.golem.core.Ids;
*///?}
//? if >=26.4 {
/*import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.GuiRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.LineRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.TextRenderPipelineVariant;
*///?}

/**
 * Vanilla pipelines and snippets by their 26.1 meaning. 26.1 renamed the entity pipelines with the culling swapped:
 * its {@code ENTITY_CUTOUT} is 1.21.11's {@code ENTITY_CUTOUT_NO_CULL}, so the same spelling draws differently there.
 * 26.4 makes pipelines from variant parameters and drops the fixed constants; they are built here from its factories,
 * and its snippets from their 26.3 definitions.
 */
public final class VanillaPipelines {

    //? if >=26.4 {
    /*static final RenderPipeline.Snippet MATRICES_FOG = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .buildSnippet();
    public static final RenderPipeline.Snippet MATRICES_FOG_LIGHT_DIR_SNIPPET = RenderPipeline.builder(MATRICES_FOG)
            .withBindGroupLayout(BindGroupLayouts.LIGHTING)
            .buildSnippet();
    public static final RenderPipeline.Snippet PARTICLE_SNIPPET = RenderPipeline.builder(MATRICES_FOG)
            .withVertexShader("core/particle")
            .withFragmentShader("core/particle")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
            .withVertexBinding(0, DefaultVertexFormat.PARTICLE)
            .withPrimitiveTopology(VertexFormat.Mode.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .buildSnippet();
    public static final RenderPipeline.Snippet ENTITY_EMISSIVE_SNIPPET = RenderPipeline.builder(MATRICES_FOG_LIGHT_DIR_SNIPPET)
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(VertexFormat.Mode.QUADS)
            .withShaderDefine("EMISSIVE")
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .buildSnippet();
    public static final RenderPipeline.Snippet LINES_SNIPPET = RenderPipeline.builder(MATRICES_FOG)
            .withVertexShader("core/rendertype_lines")
            .withFragmentShader("core/rendertype_lines")
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH)
            .withPrimitiveTopology(VertexFormat.Mode.LINES)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .buildSnippet();
    public static final RenderPipeline.Snippet GUI_TEXTURED_SNIPPET = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withColorTargetState(GuiRenderPipelineVariant.TEXTURED.colorTargetState())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(VertexFormat.Mode.QUADS)
            .buildSnippet();
    // The text shader takes fog and the lightmap only with this define.
    public static final RenderPipeline.Snippet WORLD_TEXT_SNIPPET = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexShader("core/text")
            .withFragmentShader("core/text")
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
            .withShaderDefine("AFFECTED_BY_FOG_AND_LIGHT")
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR)
            .withPrimitiveTopology(VertexFormat.Mode.QUADS)
            .buildSnippet();

    public static final RenderPipeline ENTITY_CUTOUT_CULL = entity(EntityRenderPipelineVariant.CUTOUT_CULL);
    public static final RenderPipeline ENTITY_CUTOUT_NO_CULL = entity(EntityRenderPipelineVariant.CUTOUT);
    // 26.4 offsets in the render type (LayeringTransform), not the pipeline.
    public static final RenderPipeline ENTITY_CUTOUT_NO_CULL_Z_OFFSET = ENTITY_CUTOUT_NO_CULL;
    public static final RenderPipeline ENTITY_TRANSLUCENT_CULL = entity(EntityRenderPipelineVariant.TRANSLUCENT_CULL);
    public static final RenderPipeline ENTITY_TRANSLUCENT = entity(EntityRenderPipelineVariant.TRANSLUCENT);
    public static final RenderPipeline ENTITY_TRANSLUCENT_EMISSIVE = entity(EntityRenderPipelineVariant.TRANSLUCENT_EMISSIVE);
    public static final RenderPipeline TRANSLUCENT_PARTICLE = RenderPipelines.particle(
            new RenderPipelines.ParticleParameters(ParticleRenderPipelineVariant.TRANSLUCENT, null));
    public static final RenderPipeline LIGHTNING = RenderPipelines.additiveVisualEffect(
            new RenderPipelines.AdditiveVisualEffectParameters(VertexFormat.Mode.QUADS, null));
    public static final RenderPipeline LINES = RenderPipelines.lines(new RenderPipelines.LinesParameters(LineRenderPipelineVariant.SOLID, null));
    public static final RenderPipeline TEXT = RenderPipelines.text(new RenderPipelines.TextParameters(TextRenderPipelineVariant.WORLD, null));
    public static final RenderPipeline TEXT_GRAYSCALE = RenderPipelines.text(
            new RenderPipelines.TextParameters(TextRenderPipelineVariant.WORLD_GRAYSCALE, null));
    public static final RenderPipeline GUI = RenderPipelines.gui(new RenderPipelines.GuiParameters(GuiRenderPipelineVariant.DEFAULT));
    public static final RenderPipeline GUI_TEXTURED = RenderPipelines.gui(new RenderPipelines.GuiParameters(GuiRenderPipelineVariant.TEXTURED));
    public static final RenderPipeline CROSSHAIR = RenderPipelines.gui(new RenderPipelines.GuiParameters(GuiRenderPipelineVariant.CROSSHAIR));
    public static final RenderPipeline CELESTIAL = RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.CELESTIAL));
    public static final RenderPipeline SUNRISE_SUNSET = RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.SUNRISE_SUNSET));
    *///?} else {
    public static final RenderPipeline.Snippet MATRICES_FOG_LIGHT_DIR_SNIPPET = RenderPipelines.MATRICES_FOG_LIGHT_DIR_SNIPPET;
    public static final RenderPipeline.Snippet PARTICLE_SNIPPET = RenderPipelines.PARTICLE_SNIPPET;
    public static final RenderPipeline.Snippet ENTITY_EMISSIVE_SNIPPET = RenderPipelines.ENTITY_EMISSIVE_SNIPPET;
    public static final RenderPipeline.Snippet LINES_SNIPPET = RenderPipelines.LINES_SNIPPET;
    public static final RenderPipeline.Snippet GUI_TEXTURED_SNIPPET = RenderPipelines.GUI_TEXTURED_SNIPPET;
    public static final RenderPipeline ENTITY_TRANSLUCENT = RenderPipelines.ENTITY_TRANSLUCENT;
    public static final RenderPipeline ENTITY_TRANSLUCENT_EMISSIVE = RenderPipelines.ENTITY_TRANSLUCENT_EMISSIVE;
    public static final RenderPipeline TRANSLUCENT_PARTICLE = RenderPipelines.TRANSLUCENT_PARTICLE;
    public static final RenderPipeline LIGHTNING = RenderPipelines.LIGHTNING;
    public static final RenderPipeline LINES = RenderPipelines.LINES;
    public static final RenderPipeline GUI = RenderPipelines.GUI;
    public static final RenderPipeline GUI_TEXTURED = RenderPipelines.GUI_TEXTURED;
    public static final RenderPipeline CROSSHAIR = RenderPipelines.CROSSHAIR;
    public static final RenderPipeline CELESTIAL = RenderPipelines.CELESTIAL;
    public static final RenderPipeline SUNRISE_SUNSET = RenderPipelines.SUNRISE_SUNSET;
    //?}
    //? if >=26.2 && <26.4 {
    /*public static final RenderPipeline.Snippet WORLD_TEXT_SNIPPET = RenderPipelines.WORLD_TEXT_SNIPPET;
    public static final RenderPipeline TEXT = RenderPipelines.TEXT;
    public static final RenderPipeline TEXT_GRAYSCALE = RenderPipelines.TEXT_GRAYSCALE;
    *///?}
    //? if >=26.1 && <26.4 {
    public static final RenderPipeline ENTITY_CUTOUT_CULL = RenderPipelines.ENTITY_CUTOUT_CULL;
    public static final RenderPipeline ENTITY_CUTOUT_NO_CULL = RenderPipelines.ENTITY_CUTOUT;
    public static final RenderPipeline ENTITY_CUTOUT_NO_CULL_Z_OFFSET = RenderPipelines.ENTITY_CUTOUT_Z_OFFSET;
    public static final RenderPipeline ENTITY_TRANSLUCENT_CULL = RenderPipelines.ENTITY_TRANSLUCENT_CULL;
    //?} elif <26.1 {
    /*public static final RenderPipeline ENTITY_CUTOUT_CULL = RenderPipelines.ENTITY_CUTOUT;
    public static final RenderPipeline ENTITY_CUTOUT_NO_CULL = RenderPipelines.ENTITY_CUTOUT_NO_CULL;
    public static final RenderPipeline ENTITY_CUTOUT_NO_CULL_Z_OFFSET = RenderPipelines.ENTITY_CUTOUT_NO_CULL_Z_OFFSET;
    public static final RenderPipeline ENTITY_TRANSLUCENT_CULL = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(Ids.of("golemcore", "pipeline/entity_translucent_cull"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withSampler("Sampler1")
            .withBlend(BlendFunction.TRANSLUCENT)
            .build();
    *///?}

    private VanillaPipelines() {}

    //? if >=26.4 {
    /*private static RenderPipeline entity(EntityRenderPipelineVariant variant) {
        return RenderPipelines.entity(new RenderPipelines.EntityParameters(variant, null));
    }
    *///?}
}
//?} else {
/*/^* Below 1.21.11 render types name their GL state directly. ^/
public final class VanillaPipelines {
    private VanillaPipelines() {}
}
*///?}
