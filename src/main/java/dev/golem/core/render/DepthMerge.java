package dev.golem.core.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
//? if <26.2 {
import com.mojang.blaze3d.vertex.Tesselator;
//?}
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.golem.core.GolemCore;

/** Combines split world targets into an independent, nearest-surface depth snapshot. */
final class DepthMerge {
    private static boolean reported;
    private DepthMerge() {}

    //? if >=1.21.11 {
    private static final com.mojang.blaze3d.pipeline.RenderPipeline PIPELINE =
            PipelineStates.color(PipelineStates.depth(PipelineStates.vertices(com.mojang.blaze3d.pipeline.RenderPipeline.builder()
                    .withLocation(dev.golem.core.Ids.of("golemcore", "pipeline/depth_merge"))
                    .withVertexShader(dev.golem.core.Ids.of("golemcore", "core/depth_merge"))
                    .withFragmentShader(dev.golem.core.Ids.of("golemcore", "core/depth_merge"))
                    .withSampler("Sampler0").withSampler("Sampler1").withSampler("Sampler2")
                    , DefaultVertexFormat.POSITION, VertexFormat.Mode.TRIANGLES),
                    PipelineStates.Depth.ALWAYS, true), null, false, false)
                    .withCull(false).build();
    //?} else {
    /*private static net.minecraft.client.renderer.ShaderInstance shader;
    *///?}

    static void close() {
        reported = false;
        //? if <1.21.11 {
        /*if (shader != null) shader.close();
        shader = null;
        *///?}
    }

    /**
     * A colour target of {@code main}'s size whose depth attachment has {@code main}'s format, stencil included, so depth
     * copies between the two are valid.
     */
    static TextureTarget output(String label, RenderTarget main) {
        //? if >=26.3 {
        /*return new TextureTarget(label, main.width, main.height, com.mojang.blaze3d.GpuFormat.RGBA8_UNORM,
                main.getDepthTexture().getFormat());
        *///?} elif >=26.2 && neoforge {
        /*return new TextureTarget(label, main.width, main.height, true, main.useStencil,
                com.mojang.blaze3d.GpuFormat.RGBA8_UNORM);
        *///?} elif >=1.21.11 && neoforge {
        return new TextureTarget(label, main.width, main.height, true, main.useStencil);
        //?} elif >=1.21.11 {
        /*return Passes.target(label, main.width, main.height, true);
        *///?} else {
        /*TextureTarget target = new TextureTarget(main.width, main.height, true, net.minecraft.client.Minecraft.ON_OSX);
        if (Stencil.enabled(main)) Stencil.enable(target);
        return target;
        *///?}
    }

    /** Whether {@code target}, made by {@link #output}, still has {@code main}'s size and depth format. */
    static boolean matches(RenderTarget target, RenderTarget main) {
        //? if >=1.21.11 {
        // The main target's depth format is fixed when it is made.
        return target.width == main.width && target.height == main.height;
        //?} else {
        /*// The main target can be given a stencil at any time.
        return target.width == main.width && target.height == main.height
                && Stencil.enabled(target) == Stencil.enabled(main);
        *///?}
    }

    static void merge(RenderTarget output, RenderTarget main, RenderTarget terrain, RenderTarget entities) {
        if (!Passes.hasDepth(output)) throw new IllegalArgumentException("Depth merge output requires a depth attachment");
        if (terrain == null) terrain = main;
        if (entities == null) entities = main;
        if (output == main || output == terrain || output == entities)
            throw new IllegalArgumentException("Depth merge cannot sample its output attachment");
        for (RenderTarget input : new RenderTarget[] {main, terrain, entities}) {
            if (!Passes.hasDepth(input) || input.width != output.width || input.height != output.height)
                throw new IllegalArgumentException("Depth merge requires matching depth-capable targets");
        }
        if (terrain == main && entities == main) {
            output.copyDepthFrom(main);
            return;
        }
        //? if >=1.21.11 {
        var builder = CompatTesselator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
        builder.addVertex(-1F, -1F, 0F);
        builder.addVertex(3F, -1F, 0F);
        builder.addVertex(-1F, 3F, 0F);
        try (var mesh = builder.buildOrThrow()) {
            var vertices = Passes.upload(DefaultVertexFormat.POSITION, mesh.vertexBuffer());
            var sampler = RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST);
            try (var pass = Passes.open(
                    () -> "World effect nearest depth", output.getColorTextureView(), output.getDepthTextureView())) {
                Passes.pipeline(pass, PIPELINE);
                Passes.texture(pass, "Sampler0", main.getDepthTextureView(), sampler);
                Passes.texture(pass, "Sampler1", terrain.getDepthTextureView(), sampler);
                Passes.texture(pass, "Sampler2", entities.getDepthTextureView(), sampler);
                Passes.vertices(pass, vertices);
                Passes.draw(pass, 3);
            }
        }
        //?} else {
        /*mergeLegacy(output, main, terrain, entities);
        *///?}
        if (!reported) {
            reported = true;
            GolemCore.LOG.debug("World depth merge active: main + terrain + entities ({}x{})", output.width, output.height);
        }
    }

    //? if <1.21.11 {
    /*private static void mergeLegacy(RenderTarget output, RenderTarget main, RenderTarget terrain, RenderTarget entities) {
        try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
            var viewport = stack.mallocInt(4);
            var colorMask = stack.malloc(4);
            org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT, viewport);
            org.lwjgl.opengl.GL11.glGetBooleanv(org.lwjgl.opengl.GL11.GL_COLOR_WRITEMASK, colorMask);
            boolean depthTest = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
            boolean depthWrite = org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK);
            boolean cull = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE);
            boolean scissor = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
            int depthFunc = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_DEPTH_FUNC);
            int program = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);
            int activeTexture = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE);
            int[] textures = new int[3];
            for (int i = 0; i < textures.length; i++) {
                RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0 + i);
                textures[i] = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
            }
            RenderSystem.activeTexture(activeTexture);
            try {
                if (shader == null) shader = ShaderLoader.load(net.minecraft.client.Minecraft.getInstance().getResourceManager(),
                        "golemcore:depth_merge", DefaultVertexFormat.POSITION);
                output.bindWrite(true);
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_ALWAYS);
                RenderSystem.depthMask(true);
                RenderSystem.colorMask(false, false, false, false);
                RenderSystem.disableCull();
                RenderSystem.disableScissor();
                // This depth-only program has no vanilla matrix/color uniforms. Bind it directly through
                // the public shader API and restore the old program below, leaving ShaderInstance's
                // program/blend caches and every texture unit above our three inputs untouched.
                com.mojang.blaze3d.shaders.ProgramManager.glUseProgram(shader.getId());
                int[] depths = {main.getDepthTextureId(), terrain.getDepthTextureId(), entities.getDepthTextureId()};
                for (int i = 0; i < depths.length; i++) {
                    RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0 + i);
                    RenderSystem.bindTexture(depths[i]);
                    int location = com.mojang.blaze3d.shaders.Uniform.glGetUniformLocation(shader.getId(), "Sampler" + i);
                    com.mojang.blaze3d.shaders.Uniform.uploadInteger(location, i);
                }
                //? if >=1.21 {
                var builder = CompatTesselator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
                builder.addVertex(-1F, -1F, 0F);
                builder.addVertex(3F, -1F, 0F);
                builder.addVertex(-1F, 3F, 0F);
                com.mojang.blaze3d.vertex.BufferUploader.draw(builder.buildOrThrow());
                //?} else {
                /^var builder = Tesselator.getInstance().getBuilder();
                builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
                builder.vertex(-1F, -1F, 0F).endVertex();
                builder.vertex(3F, -1F, 0F).endVertex();
                builder.vertex(-1F, 3F, 0F).endVertex();
                com.mojang.blaze3d.vertex.BufferUploader.draw(builder.end());
                ^///?}
            } catch (java.io.IOException exception) {
                throw new IllegalStateException("Could not load world depth merge shader", exception);
            } finally {
                com.mojang.blaze3d.platform.GlStateManager._glUseProgram(program);
                for (int i = 0; i < textures.length; i++) {
                    RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0 + i);
                    RenderSystem.bindTexture(textures[i]);
                }
                RenderSystem.activeTexture(activeTexture);
                RenderSystem.viewport(viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3));
                RenderSystem.colorMask(colorMask.get(0) != 0, colorMask.get(1) != 0, colorMask.get(2) != 0, colorMask.get(3) != 0);
                RenderSystem.depthMask(depthWrite);
                RenderSystem.depthFunc(depthFunc);
                if (depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
                if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
                if (scissor) com.mojang.blaze3d.platform.GlStateManager._enableScissorTest();
            }
        }
    }
    *///?}
}
