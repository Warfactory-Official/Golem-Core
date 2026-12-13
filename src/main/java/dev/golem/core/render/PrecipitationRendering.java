package dev.golem.core.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import dev.golem.core.client.Precipitation;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
//?}

/**
 * Client half of {@link Precipitation}: installs each node's hook and draws a registered level's weather quads in
 * vanilla's weather pass with 1.7's weather state.
 *
 * <ul>
 *   <li>26.1: a copy of vanilla's {@code WEATHER_DEPTH_WRITE} / {@code WEATHER_NO_DEPTH_WRITE} pipelines (chosen as vanilla
 *       chooses them) whose fragment shader is {@code golemcore:core/weather_tint}, drawn into the weather target as
 *       {@code WeatherEffectRenderer.render} draws, one indexed draw per batch.</li>
 *   <li>1.21.1 / 1.20.1: vanilla's {@code particle} vertex shader with the fragment {@code golemcore:weather_tint_legacy}
 *       (program {@code golemcore:weather_tint}), set up as vanilla's {@code renderSnowAndRain} sets up its own draw.</li>
 * </ul>
 */
public final class PrecipitationRendering {

    private PrecipitationRendering() {}

    private static boolean hooked;
    private static final Set<ResourceKey<Level>> INSTALLED = new HashSet<>();

    /** Installs the node's hook (once) and, where the hook is per dimension, for {@code dimension}. */
    public static synchronized void install(ResourceKey<Level> dimension) {
        if (!INSTALLED.add(dimension)) return;
        //? if fabric && <1.21.11 {
        /*net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry.registerWeatherRenderer(dimension, context -> {
            var camera = context.camera().getPosition();
            renderLegacy(context.lightmapTextureManager(), dev.golem.core.client.FrameTime.partialTick(), camera.x, camera.y, camera.z);
        });
        *///?}
        if (hooked) return;
        hooked = true;
        //? if neoforge && >=26.4 {
        /*dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.registries.RegisterEvent event) -> event.register(
                        net.neoforged.neoforge.client.registries.NeoForgeClientRegistries.Keys.CUSTOM_WEATHER_EFFECT_RENDERER,
                        dev.golem.core.Ids.of(NAMESPACE, PATH),
                        () -> new net.neoforged.neoforge.client.CustomWeatherEffectRenderer() {
                            @Override
                            public void prepare(net.minecraft.client.renderer.state.level.LevelRenderState state,
                                                net.minecraft.client.renderer.state.level.WeatherRenderState weather, Vec3 camera) {
                                prepareFrame(camera);
                            }

                            @Override
                            public boolean renderSnowAndRain(net.minecraft.client.renderer.state.level.LevelRenderState state,
                                                             net.minecraft.client.renderer.state.level.WeatherRenderState weather,
                                                             Vec3 camera,
                                                             net.minecraft.client.renderer.oit.@org.jspecify.annotations.Nullable OitStage stage,
                                                             com.mojang.blaze3d.systems.RenderPass pass) {
                                return drawPending(pass, stage);
                            }
                        }));
        *///?} elif neoforge && >=1.21.11 {
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent event) ->
                        event.registerWeatherEffectRenderer(dev.golem.core.Ids.of(NAMESPACE, PATH),
                                new net.neoforged.neoforge.client.CustomWeatherEffectRenderer() {
                                    //? if >=26.3 {
                                    /*@Override
                                    public void prepare(net.minecraft.client.renderer.state.level.LevelRenderState state,
                                                        net.minecraft.client.renderer.state.level.WeatherRenderState weather,
                                                        Vec3 camera) {
                                        prepareFrame(camera);
                                    }

                                    @Override
                                    public boolean renderSnowAndRain(net.minecraft.client.renderer.state.level.LevelRenderState state,
                                                                     net.minecraft.client.renderer.state.level.WeatherRenderState weather,
                                                                     Vec3 camera, com.mojang.blaze3d.systems.RenderPass pass) {
                                        return drawPending(pass);
                                    }

                                    @Override
                                    public boolean renderSnowAndRainOit(net.minecraft.client.renderer.state.level.LevelRenderState state,
                                                                        net.minecraft.client.renderer.state.level.WeatherRenderState weather,
                                                                        Vec3 camera, net.minecraft.client.renderer.oit.OitStage stage,
                                                                        com.mojang.blaze3d.systems.RenderPass pass) {
                                        return drawPendingOit(stage, pass);
                                    }
                                    *///?} else {
                                    @Override
                                    public boolean renderSnowAndRain(net.minecraft.client.renderer.state.level.LevelRenderState state,
                                                                     net.minecraft.client.renderer.state.level.WeatherRenderState weather,
                                                                     //? if <26.2 {
                                                                     net.minecraft.client.renderer.MultiBufferSource buffers,
                                                                     //?}
                                                                     Vec3 camera) {
                                        return render(camera);
                                    }
                                    //?}
                                }));
        //?}
    }

    /** NeoForge 26.1's custom weather renderer id for Golem's ({@code golemcore:weather}). */
    public static final String NAMESPACE = "golemcore";
    public static final String PATH = "weather";

    //? if >=1.21.11 {
    private static final java.util.Map<Boolean, com.mojang.blaze3d.pipeline.RenderPipeline> PIPELINES = new java.util.HashMap<>();

    private static com.mojang.blaze3d.pipeline.RenderPipeline pipeline(boolean depthWrite) {
        return PIPELINES.computeIfAbsent(depthWrite, write -> {
            com.mojang.blaze3d.pipeline.RenderPipeline.Builder builder = PipelineStates.blend(com.mojang.blaze3d.pipeline.RenderPipeline
                    .builder(VanillaPipelines.PARTICLE_SNIPPET), BlendFunction.TRANSLUCENT)
                    // vanilla's WEATHER_SNIPPET (not visible on every loader): translucent blend, both faces
                    .withCull(false)
                    .withLocation(dev.golem.core.Ids.of("golemcore", write ? "pipeline/weather_tint_depth_write"
                            : "pipeline/weather_tint_no_depth_write"))
                    .withFragmentShader(dev.golem.core.Ids.of("golemcore", "core/weather_tint"));
            if (!write) {
                PipelineStates.depth(builder, PipelineStates.Depth.LESS_OR_EQUAL, false);
            }
            return WorldPipelines.add(builder.build());
        });
    }

    /**
     * 26.1: draws the client level's weather in place of vanilla's (inside vanilla's weather pass). False (vanilla draws)
     * when the level is not registered with {@link Precipitation}.
     */
    public static boolean render(Vec3 camera) {
        Prepared prepared = prepare(camera);
        if (prepared == null) return false;
        if (prepared != EMPTY) {
            com.mojang.blaze3d.pipeline.RenderTarget target = WorldTargets.weather();
            try (com.mojang.blaze3d.systems.RenderPass pass = Passes.open(() -> "Golem weather",
                    target.getColorTextureView(), target.getDepthTextureView())) {
                prepared.draw(pass);
            }
            Precipitation.countDrawn(prepared.quads());
        }
        return true;
    }

    /** A frame's weather, uploaded and ready to draw into an open pass with its own pipeline or another. */
    private record Prepared(int quads, com.mojang.blaze3d.pipeline.RenderPipeline pipeline,
                            java.util.function.BiConsumer<com.mojang.blaze3d.systems.RenderPass, com.mojang.blaze3d.pipeline.RenderPipeline> drawWith) {
        void draw(com.mojang.blaze3d.systems.RenderPass pass) {
            drawWith.accept(pass, pipeline);
        }
    }

    private static final Prepared EMPTY = new Prepared(0, null, (pass, pipeline) -> {});

    /**
     * Uploads the frame's weather; null when the level is not registered with {@link Precipitation}. Uploads and first
     * texture loads go through the command encoder, which blaze3d refuses while a render pass is open.
     */
    private static @org.jspecify.annotations.Nullable Prepared prepare(Vec3 camera) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!Precipitation.has(level)) return null;
        Precipitation.Frame frame = Precipitation.collect(level, dev.golem.core.client.FrameTime.partialTick(), camera);
        if (frame == null || frame.batches().isEmpty()) return EMPTY;
        int quads = 0;
        for (Precipitation.Batch batch : frame.batches()) quads += batch.vertices().length / 40;
        com.mojang.blaze3d.pipeline.RenderPipeline pipeline = pipeline(WorldTargets.fabulous());
        com.mojang.blaze3d.vertex.VertexFormat format = com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE;
        com.mojang.blaze3d.buffers.GpuBuffer vertexBuffer;
        int indexCount;
        try (com.mojang.blaze3d.vertex.ByteBufferBuilder bytes =
                     com.mojang.blaze3d.vertex.ByteBufferBuilder.exactlySized(quads * format.getVertexSize() * 4)) {
            com.mojang.blaze3d.vertex.BufferBuilder builder = new com.mojang.blaze3d.vertex.BufferBuilder(bytes,
                    VertexFormat.Mode.QUADS, format);
            for (Precipitation.Batch batch : frame.batches()) {
                float[] v = batch.vertices();
                for (int i = 0; i < v.length / 40 * 4; i++) {
                    int o = i * 10;
                    builder.addVertex(v[o], v[o + 1], v[o + 2])
                            .setUv(v[o + 3], v[o + 4]).setColor(v[o + 5], v[o + 6], v[o + 7], v[o + 8]).setLight((int) v[o + 9]);
                }
            }
            try (com.mojang.blaze3d.vertex.MeshData mesh = builder.buildOrThrow()) {
                vertexBuffer = Passes.upload(pipeline.getVertexFormat(), mesh.vertexBuffer());
                indexCount = mesh.drawState().indexCount();
                // Grows the shared buffer now: the draw below runs inside an open pass, where uploads are refused.
                com.mojang.blaze3d.systems.RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).getBuffer(indexCount);
            }
        }
        com.mojang.blaze3d.buffers.GpuBufferSlice transforms = com.mojang.blaze3d.systems.RenderSystem.getDynamicUniforms()
                .writeTransform(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix(), new org.joml.Vector4f(1.0F, 1.0F, 1.0F, 1.0F),
                        new org.joml.Vector3f(), new org.joml.Matrix4f());
        java.util.List<com.mojang.blaze3d.textures.GpuTextureView> views = new java.util.ArrayList<>();
        for (Precipitation.Batch batch : frame.batches()) views.add(TextureHandles.view(dev.golem.core.Ids.parse(batch.texture())));
        final var vertices = vertexBuffer;
        final int drawnIndices = indexCount;
        return new Prepared(quads, pipeline, (pass, drawn) -> {
            Passes.pipeline(pass, drawn);
            com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            Passes.texture(pass, "Sampler2", Minecraft.getInstance().gameRenderer.lightmap(),
                    com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR));
            // Fetched again here: growing the shared buffer between prepare and draw closes the one it held then.
            com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer indices =
                    com.mojang.blaze3d.systems.RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            pass.setIndexBuffer(indices.getBuffer(drawnIndices), indices.type());
            Passes.vertices(pass, vertices);
            int first = 0;
            int index = 0;
            for (Precipitation.Batch batch : frame.batches()) {
                int count = batch.vertices().length / 40;
                // 1.7's texture-manager state: GL_REPEAT, GL_NEAREST
                Passes.texture(pass, "Sampler0", views.get(index++),
                        com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getRepeat(com.mojang.blaze3d.textures.FilterMode.NEAREST));
                Passes.drawIndexed(pass, first * 6, count * 6);
                first += count;
            }
        });
    }

    //? if >=26.3 {
    /*private static @org.jspecify.annotations.Nullable Prepared pending;

    /^* 26.3 hands the renderer vanilla's open weather pass; the upload happens in its prepare step. ^/
    public static void prepareFrame(Vec3 camera) {
        pending = prepare(camera);
    }
    *///?}
    //? if >=26.4 {
    /*private static final java.util.Map<net.minecraft.client.renderer.oit.OitStage, com.mojang.blaze3d.pipeline.RenderPipeline> OIT =
            new java.util.EnumMap<>(net.minecraft.client.renderer.oit.OitStage.class);

    /^* Draws into vanilla's weather pass: once with a null stage, else once per OIT subpass. ^/
    public static boolean drawPending(com.mojang.blaze3d.systems.RenderPass pass,
                                      net.minecraft.client.renderer.oit.@org.jspecify.annotations.Nullable OitStage stage) {
        Prepared prepared = pending;
        if (prepared == null) return false;
        if (prepared != EMPTY) {
            prepared.drawWith().accept(pass, stage == null ? prepared.pipeline() : oitPipeline(stage));
            if (stage == null || stage == net.minecraft.client.renderer.oit.OitStage.ACCUMULATE) {
                Precipitation.countDrawn(prepared.quads());
            }
        }
        return true;
    }

    /^* Vanilla's weather particle pipeline for {@code stage} (RenderPipelines.particle), with Core's fragment shader. ^/
    private static com.mojang.blaze3d.pipeline.RenderPipeline oitPipeline(net.minecraft.client.renderer.oit.OitStage stage) {
        return OIT.computeIfAbsent(stage, s -> {
            com.mojang.blaze3d.pipeline.RenderPipeline.Builder builder = com.mojang.blaze3d.pipeline.RenderPipeline
                    .builder(VanillaPipelines.MATRICES_FOG)
                    .withVertexShader("core/particle")
                    .withFragmentShader(dev.golem.core.Ids.of("golemcore", "core/weather_tint"))
                    .withSampler("Sampler0")
                    .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE)
                    .withPrimitiveTopology(VertexFormat.Mode.QUADS)
                    .withCull(net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant.WEATHER.cull())
                    .withSnippet(switch (s) {
                        case DEPTH_BOUNDS -> net.minecraft.client.renderer.RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                        case TRANSMITTANCE -> net.minecraft.client.renderer.RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                        case ACCUMULATE -> net.minecraft.client.renderer.RenderPipelines.OIT_ACCUMULATE_SNIPPET;
                    });
            // Only the accumulate stage samples the light map; the alpha-only stages' shaders declare no Sampler2.
            if (s == net.minecraft.client.renderer.oit.OitStage.ACCUMULATE) {
                builder.withSampler("Sampler2");
            }
            builder.withLocation(dev.golem.core.Ids.of("golemcore",
                    "pipeline/oit_" + s.name().toLowerCase(java.util.Locale.ROOT) + "_weather_tint"));
            return WorldPipelines.add(builder.build());
        });
    }
    *///?} elif >=26.3 {
    /*public static boolean drawPending(com.mojang.blaze3d.systems.RenderPass pass) {
        Prepared prepared = pending;
        if (prepared == null) return false;
        if (prepared != EMPTY) {
            prepared.draw(pass);
            Precipitation.countDrawn(prepared.quads());
        }
        return true;
    }

    private static net.minecraft.client.renderer.oit.@org.jspecify.annotations.Nullable OitPipelineSet oit;

    /^* Order-independent transparency draws weather once per stage, each with that stage's copy of the pipeline. ^/
    public static boolean drawPendingOit(net.minecraft.client.renderer.oit.OitStage stage, com.mojang.blaze3d.systems.RenderPass pass) {
        Prepared prepared = pending;
        if (prepared == null) return false;
        if (prepared != EMPTY) {
            if (oit == null) {
                // Fabric's builder takes a suffix under the minecraft namespace; NeoForge adds an id overload.
                //? if neoforge {
                var suffix = dev.golem.core.Ids.of("golemcore", "weather_tint");
                //?} else {
                /^var suffix = "golemcore_weather_tint";
                ^///?}
                oit = net.minecraft.client.renderer.oit.OitPipelineSet.builder(suffix,
                        com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.OIT_PARTICLE_SNIPPET)
                                .withFragmentShader(dev.golem.core.Ids.of("golemcore", "core/weather_tint"))
                                .withCull(false)).build();
                for (var stages : net.minecraft.client.renderer.oit.OitStage.values()) WorldPipelines.add(oit.getPipeline(stages));
            }
            prepared.drawWith().accept(pass, oit.getPipeline(stage));
            if (stage == net.minecraft.client.renderer.oit.OitStage.ACCUMULATE) Precipitation.countDrawn(prepared.quads());
        }
        return true;
    }
    *///?}
    //?} else {
    /*private static net.minecraft.client.renderer.ShaderInstance shader;

    private static net.minecraft.client.renderer.ShaderInstance shader() {
        if (shader == null) {
            try {
                shader = ShaderLoader.load(Minecraft.getInstance().getResourceManager(), "golemcore:weather_tint",
                        com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE, PrecipitationRendering::blend);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Could not load shader golemcore:weather_tint", e);
            }
        }
        return shader;
    }

    /^* 1.7's {@code OpenGlHelper.glBlendFunc(770, 771, 1, 0)}, set again after every {@code apply()} (the 1.20.1 trap). ^/
    private static void blend() {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
    }

    /^*
     * 1.21.1 / 1.20.1: draws the client level's weather in place of vanilla's {@code renderSnowAndRain} (called where it
     * is, in its target and depth-mask state). False (vanilla draws) when the level is not registered.
     ^/
    public static boolean renderLegacy(net.minecraft.client.renderer.LightTexture lightTexture, float partialTick, double camX,
                                       double camY, double camZ) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!Precipitation.has(level)) return false;
        Precipitation.Frame frame = Precipitation.collect(level, partialTick, new Vec3(camX, camY, camZ));
        if (frame == null || frame.batches().isEmpty()) return true;
        lightTexture.turnOnLightLayer();
        com.mojang.blaze3d.systems.RenderSystem.disableCull();
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(Minecraft.useShaderTransparency());
        net.minecraft.client.renderer.ShaderInstance program = shader();
        com.mojang.blaze3d.systems.RenderSystem.setShader(() -> program);
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        blend();
        int quads = 0;
        for (Precipitation.Batch batch : frame.batches()) {
            float[] v = batch.vertices();
            int count = v.length / 40;
            com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, dev.golem.core.Ids.parse(batch.texture()));
            //? if >=1.21 {
            com.mojang.blaze3d.vertex.BufferBuilder builder = CompatTesselator.begin(
                    VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE);
            for (int i = 0; i < count * 4; i++) {
                int o = i * 10;
                builder.addVertex(v[o], v[o + 1], v[o + 2])
                        .setUv(v[o + 3], v[o + 4]).setColor(v[o + 5], v[o + 6], v[o + 7], v[o + 8]).setLight((int) v[o + 9]);
            }
            com.mojang.blaze3d.vertex.MeshData mesh = builder.build();
            if (mesh != null) com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(mesh);
            //?} else {
            /^com.mojang.blaze3d.vertex.BufferBuilder builder = com.mojang.blaze3d.vertex.Tesselator.getInstance().getBuilder();
            builder.begin(VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE);
            for (int i = 0; i < count * 4; i++) {
                int o = i * 10;
                builder.vertex(v[o], v[o + 1], v[o + 2]).uv(v[o + 3], v[o + 4])
                        .color(v[o + 5], v[o + 6], v[o + 7], v[o + 8]).uv2((int) v[o + 9]).endVertex();
            }
            com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(builder.end());
            ^///?}
            quads += count;
        }
        com.mojang.blaze3d.systems.RenderSystem.enableCull();
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        lightTexture.turnOffLightLayer();
        Precipitation.countDrawn(quads);
        return true;
    }
    *///?}
}
