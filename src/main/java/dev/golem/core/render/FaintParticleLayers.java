package dev.golem.core.render;

import com.mojang.blaze3d.vertex.VertexFormat;
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
//?} else {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureAtlas;
*///?}

/**
 * The particle layers drawn by Core's own particle programs: those of {@link CompatParticle#keepFaintFragments()} and
 * {@link ParticleLayer#PREMULTIPLIED}. All blend over the particle atlas, depth tested but never depth written.
 *
 * <p>The faint layers draw <b>every fragment whose alpha is above zero</b> - a 1.7 particle that called
 * {@code glAlphaFunc(GL_GREATER, 0)} (or disabled {@code GL_ALPHA_TEST}) and {@code glDepthMask(false)} before it drew.
 *
 * <p>Vanilla's particle fragment shader discards {@code texture * vertex colour} below alpha 0.1 on every node, so a
 * particle whose whole alpha is below that (1.7's white-phosphorus haze peaks at 0.025) is not drawn at all. The only
 * difference here is that test: {@code golemcore:particle_faint} is vanilla's particle program with the discard moved to
 * alpha 0, over vanilla's own particle vertex shader. Without the depth write a faint quad cannot hide what is drawn
 * after it, which is why the two go together. {@link #FOGLESS_ADDITIVE} also leaves out the fog, for a 1.7 particle
 * drawn inside {@code glDisable(GL_FOG)}.
 *
 * <p>{@link #PREMULTIPLIED} blends {@code ONE, ONE_MINUS_SRC_ALPHA} through {@code golemcore:particle_premultiplied}, which
 * premultiplies the sprite, discards only empty texels (a quad at alpha 0 still adds its colour), and fogs in
 * premultiplied form: the added colour fades out as the covered part takes the fog colour.
 *
 * <p>Where these are {@code ShaderInstance}s a shader pack replaces only vanilla's own programs, so under one they draw
 * with vanilla's particle program, which the pack swaps for its own.
 */
final class FaintParticleLayers {

    private FaintParticleLayers() {}

    //? if >=1.21.11 {
    private static final RenderPipeline TRANSLUCENT_PIPELINE = WorldPipelines.add(PipelineStates.depth(PipelineStates.blend(RenderPipeline.builder(VanillaPipelines.PARTICLE_SNIPPET)
            .withLocation("pipeline/golem_particle_faint")
            .withFragmentShader(dev.golem.core.Ids.parse("golemcore:core/particle_faint")), BlendFunction.TRANSLUCENT),
            PipelineStates.Depth.LESS_OR_EQUAL, false)
            .build(), VanillaPipelines.TRANSLUCENT_PARTICLE);
    private static final RenderPipeline ADDITIVE_PIPELINE = WorldPipelines.add(PipelineStates.depth(PipelineStates.blend(RenderPipeline.builder(VanillaPipelines.PARTICLE_SNIPPET)
            .withLocation("pipeline/golem_particle_faint_additive")
            .withFragmentShader(dev.golem.core.Ids.parse("golemcore:core/particle_faint")), BlendFunction.ADDITIVE),
            PipelineStates.Depth.LESS_OR_EQUAL, false)
            .build(), VanillaPipelines.TRANSLUCENT_PARTICLE);

    private static final RenderPipeline FOGLESS_ADDITIVE_PIPELINE = WorldPipelines.add(PipelineStates.depth(PipelineStates.blend(RenderPipeline.builder(VanillaPipelines.PARTICLE_SNIPPET)
            .withLocation("pipeline/golem_particle_fogless_additive")
            .withFragmentShader(dev.golem.core.Ids.parse("golemcore:core/particle_fogless")), BlendFunction.ADDITIVE),
            PipelineStates.Depth.LESS_OR_EQUAL, false)
            .build(), VanillaPipelines.TRANSLUCENT_PARTICLE);

    private static final RenderPipeline PREMULTIPLIED_PIPELINE = WorldPipelines.add(PipelineStates.depth(PipelineStates.blend(RenderPipeline.builder(VanillaPipelines.PARTICLE_SNIPPET)
            .withLocation("pipeline/golem_particle_premultiplied")
            .withFragmentShader(dev.golem.core.Ids.parse("golemcore:core/particle_premultiplied")),
            PipelineStates.blendFunction(PipelineStates.Factor.ONE, PipelineStates.Factor.ONE_MINUS_SRC_ALPHA,
                    PipelineStates.Factor.ONE, PipelineStates.Factor.ONE_MINUS_SRC_ALPHA)),
            PipelineStates.Depth.LESS_OR_EQUAL, false)
            .build(), VanillaPipelines.TRANSLUCENT_PARTICLE);

    static final SingleQuadParticle.Layer TRANSLUCENT =
            CompatParticle.layer(TRANSLUCENT_PIPELINE);
    static final SingleQuadParticle.Layer ADDITIVE =
            CompatParticle.layer(ADDITIVE_PIPELINE);
    static final SingleQuadParticle.Layer FOGLESS_ADDITIVE =
            CompatParticle.layer(FOGLESS_ADDITIVE_PIPELINE);
    static final SingleQuadParticle.Layer PREMULTIPLIED =
            CompatParticle.layer(PREMULTIPLIED_PIPELINE);
    //?} else {
    /*private static final String[] SHADERS = {"golemcore:particle_faint", "golemcore:particle_faint",
            "golemcore:particle_fogless", "golemcore:particle_premultiplied"};
    private static final ShaderInstance[] LOADED = new ShaderInstance[SHADERS.length];
    private static boolean reloadRegistered;

    // One program per blend: the program's apply() resets the blend (on 1.20.1 from its JSON, which states none on
    // purpose), and the hook run after it sets this layer's own again. See NoiseDisplacedRenderType for the 1.20.1 trap.
    // Variant 0 is translucent, 1 additive, 2 additive without fog, 3 premultiplied.
    private static ShaderInstance shader(int variant) {
        if (!reloadRegistered) {
            reloadRegistered = true;
            dev.golem.core.client.ClientResourceReloads.register("golemcore", "particle_faint", () -> {
                for (int i = 0; i < LOADED.length; i++) {
                    if (LOADED[i] != null) LOADED[i].close();
                    LOADED[i] = null;
                }
            });
        }
        if (LOADED[variant] != null) return LOADED[variant];
        try {
            LOADED[variant] = ShaderLoader.load(Minecraft.getInstance().getResourceManager(), SHADERS[variant],
                    DefaultVertexFormat.PARTICLE, () -> blend(variant));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not load shader " + SHADERS[variant], e);
        }
        return LOADED[variant];
    }

    private static void blend(int variant) {
        RenderSystem.enableBlend();
        switch (variant) {
            case 0 -> RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            case 3 -> RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            default -> RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        }
    }

    // Vanilla's item pickup particle (CUSTOM, drawn before every mod layer) draws an item entity whose render type
    // unbinds the lightmap when it ends, so a later layer would sample black for that frame.
    static void bindLightmap() {
        Minecraft.getInstance().gameRenderer.lightTexture().turnOnLightLayer();
    }

    static final ParticleRenderType TRANSLUCENT = layer(0);
    static final ParticleRenderType ADDITIVE = layer(1);
    static final ParticleRenderType FOGLESS_ADDITIVE = layer(2);
    static final ParticleRenderType PREMULTIPLIED = layer(3);

    private static ParticleRenderType layer(int variant) {
        return new ParticleRenderType() {
            //? if >=1.21 {
            @Override
            public com.mojang.blaze3d.vertex.BufferBuilder begin(com.mojang.blaze3d.vertex.Tesselator tesselator,
                    net.minecraft.client.renderer.texture.TextureManager textureManager) {
                setup();
                return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            }
            //?} else {
            /^@Override
            public void begin(com.mojang.blaze3d.vertex.BufferBuilder buffer,
                    net.minecraft.client.renderer.texture.TextureManager textureManager) {
                setup();
                buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            }

            @Override
            public void end(com.mojang.blaze3d.vertex.Tesselator tesselator) {
                tesselator.end();
                RenderSystem.defaultBlendFunc();
                RenderSystem.depthMask(true);
                RenderSystem.disableBlend();
            }
            ^///?}

            private void setup() {
                if (dev.golem.core.client.ShaderPacks.inUse()) {
                    RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getParticleShader);
                } else {
                    ShaderInstance shader = shader(variant);
                    RenderSystem.setShader(() -> shader);
                }
                RenderSystem.depthMask(false);
                RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
                bindLightmap();
                blend(variant);
            }

            @Override
            public String toString() {
                return variant == 3 ? "GOLEM_PARTICLE_PREMULTIPLIED" : variant == 2 ? "GOLEM_PARTICLE_FOGLESS_ADDITIVE"
                        : variant == 1 ? "GOLEM_PARTICLE_FAINT_ADDITIVE" : "GOLEM_PARTICLE_FAINT";
            }
        };
    }
    *///?}
}
