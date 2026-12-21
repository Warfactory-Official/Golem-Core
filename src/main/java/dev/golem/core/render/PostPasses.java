package dev.golem.core.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.golem.core.Ids;
import dev.golem.core.harness.HarnessQueryRegistry;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;
//? if >=1.21.11 {
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.golem.core.render.PipelineStates.Factor;
import java.nio.ByteBuffer;
import java.util.Locale;
import net.minecraft.resources.Identifier;
//?} else {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.ProgramManager;
import com.mojang.blaze3d.shaders.Uniform;
import dev.golem.core.client.ClientResourceReloads;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
*///?}

/**
 * Full-frame fragment passes over the finished frame: a mod's fragment shader drawn over the whole of the main target
 * or of an offscreen {@link Target}, sampling one input, from an {@link #afterFrame} callback.
 *
 * <p>The shader is {@code <namespace>:shaders/core/<name>.fsh}, one file for every node, in GLSL 1.50:
 *
 * <pre>
 * #version 150
 * #moj_import &lt;golemcore:post_pass.glsl&gt;
 * void main() { fragColor = texture(Sampler0, texCoord + vec2(PARAM(0), PARAM(1))); }
 * </pre>
 * <p>
 * The include declares {@code Sampler0} (the run's {@link Source}), {@code in vec2 texCoord} (0..1 over the target,
 * origin bottom-left), {@code out vec4 fragColor} and {@code PARAM(0..7)} (the run's parameters). The vertex half is
 * Golem's {@code golemcore:core/screen_fullscreen}, the screen-effect triangle. 26.3 compiles to SPIR-V: a mod ships a
 * copy through {@code gradle/mod/shaders-26.3.gradle.kts} that begins {@code #version 330},
 * {@code #extension GL_ARB_separate_shader_objects : require}, {@code #include <golemcore:post_pass.glsl>}; Golem's 26.3
 * include puts {@code texCoord} and {@code fragColor} at location 0.
 *
 * <ul>
 *   <li>1.21.11 and newer: one pipeline per shader and blend (no depth state, every channel written, shader define
 *       {@code GOLEM_POST_UBO}), drawn into the output's colour texture; the parameters are the uniform block
 *       {@code GolemPostPass} ({@code vec4 GolemPostParams[2]}) from a ring of slices written before each run.</li>
 *   <li>1.21.1 / 1.20.1: one {@code ShaderInstance} per shader, its program JSON written here, loaded through
 *       {@code ShaderLoader} and dropped on resource reload; a run binds the program, its input and the output
 *       framebuffer directly and uploads {@code uniform vec4 GolemPostParams[2]}. The callbacks run inside one
 *       {@code ScreenEffects.SavedState}, so vanilla's GL state is as it left it once they return.</li>
 * </ul>
 * <p>
 * {@code MixinFrameEnd} runs the callbacks right after {@code GameRenderer.render} returns, before any other frame-end
 * listener, so those (and the harness's screenshots) see the passes.
 */
public final class PostPasses {

    private static final int PARAMS = 8;
    private static final List<AfterFrame> AFTER_FRAME = new CopyOnWriteArrayList<>();
    /** Runs per pass id since client start, and the size of the last run's output (the harness query's state). */
    private static final Map<String, long[]> RUNS = new TreeMap<>();

    static {
        HarnessQueryRegistry.register("golem_post_passes", (mc, params) -> query());
        //? if <1.21.11 {
        /*ClientResourceReloads.register("golemcore", "post_passes", PostPasses::resetPrograms);
        *///?}
    }

    private PostPasses() {}

    /** How a pass's output combines with what the output target already holds. */
    public enum Blend {
        /** No blending. */
        REPLACE,
        /** {@code SRC_ALPHA, ONE_MINUS_SRC_ALPHA}. */
        ALPHA,
        /** {@code ONE, ONE}. */
        ADDITIVE,
        /** {@code SRC_ALPHA, ONE} (vanilla's {@code BlendFunction.LIGHTNING}). */
        LIGHTNING
    }

    /**
     * A full-frame fragment pass: {@code <namespace>:shaders/core/<name>.fsh}, written once for every node against the
     * include {@code golemcore:post_pass.glsl}, sampling {@code Sampler0} (the input) and reading {@code PARAM(0..7)}.
     */
    public static final class Pass {
        private final String namespace;
        private final String name;
        private final Blend blend;
        private final String id;

        private Pass(String namespace, String name, Blend blend) {
            this.namespace = namespace;
            this.name = name;
            this.blend = blend;
            this.id = namespace + ":" + name;
        }

        public static Pass of(String namespace, String name, Blend blend) {
            return new Pass(namespace, name, blend);
        }
    }

    /** An offscreen RGBA8 colour target that always has the main target's size (Golem resizes and frees it). */
    public static final class Target {
        private final String label;
        private @Nullable TextureTarget target;

        private Target(String label) {
            this.label = label;
        }

        public static Target of(String label) {
            return new Target(label);
        }

        /** The target at the main target's size; after a resize the old one is freed and a cleared one allocated. */
        private TextureTarget ensure() {
            RenderTarget main = main();
            if (target == null || target.width != main.width || target.height != main.height) {
                if (target != null) target.destroyBuffers();
                //? if >=1.21.11 {
                target = ScreenEffects.newTarget(label, main.width, main.height);
                //?} else {
                /*target = ScreenEffects.newTarget(main.width, main.height, GL11.GL_NEAREST);
                *///?}
            }
            return target;
        }
    }

    /** What a pass samples as {@code Sampler0}. */
    public static final class Source {
        private static final Source FRAME = new Source(null, null, false, false);

        private final @Nullable Target target;
        //? if >=1.21.11 {
        private final @Nullable Identifier texture;
        //?} else {
        /*private final @Nullable ResourceLocation texture;
        *///?}
        private final boolean linear;
        private final boolean repeat;

        //? if >=1.21.11 {
        private Source(@Nullable Target target, @Nullable Identifier texture, boolean linear, boolean repeat) {
        //?} else {
        /*private Source(@Nullable Target target, @Nullable ResourceLocation texture, boolean linear, boolean repeat) {
        *///?}
            this.target = target;
            this.texture = texture;
            this.linear = linear;
            this.repeat = repeat;
        }

        /** The main target's colour, nearest, clamped. */
        public static Source frame() {
            return FRAME;
        }

        /** {@code target}'s colour, nearest, clamped. */
        public static Source of(Target target) {
            return new Source(target, null, false, false);
        }

        /** A texture-manager texture, filtered linearly or nearest, repeated or clamped. */
        //? if >=1.21.11 {
        public static Source texture(Identifier texture, boolean linear, boolean repeat) {
        //?} else {
        /*public static Source texture(ResourceLocation texture, boolean linear, boolean repeat) {
        *///?}
            return new Source(null, texture, linear, repeat);
        }

        /** Whether this samples what {@code output} (null: the main target) holds. */
        private boolean samples(@Nullable Target output) {
            return texture == null && target == output;
        }
    }

    private record AfterFrame(String owner, Runnable callback) {}

    /**
     * Draws the screen triangle with {@code pass} into {@code output} (null = the main target), {@code Sampler0} =
     * {@code input}, {@code PARAM(i)} = {@code params[i]} (at most 8, missing ones 0). Colour only: no depth test or
     * write; alpha written as the blend gives it. Must run on the render thread inside an {@link #afterFrame} callback
     * (or any point where the main target is complete). A pass may not sample the target it writes: the frame into a
     * {@link Target}, then that target into the frame ({@link Blend#REPLACE}) is the copy-back idiom.
     */
    public static void run(Pass pass, Source input, @Nullable Target output, float... params) {
        if (params.length > PARAMS) {
            throw new IllegalArgumentException("a post pass takes at most " + PARAMS + " parameters, not " + params.length);
        }
        if (input.samples(output)) throw new IllegalArgumentException("post pass " + pass.id + " samples the target it writes");
        RenderTarget out = output == null ? main() : output.ensure();
        draw(pass, input, out, Arrays.copyOf(params, PARAMS));
        long[] state = RUNS.computeIfAbsent(pass.id, key -> new long[3]);
        state[0]++;
        state[1] = out.width;
        state[2] = out.height;
    }

    /**
     * Runs {@code callback} every frame after the game renderer has finished the frame in the main target (world, hand
     * and GUI), before it is presented to the window; callbacks run in registration order. Register during client
     * initialisation.
     */
    public static void afterFrame(String owner, Runnable callback) {
        AFTER_FRAME.add(new AfterFrame(owner, callback));
    }

    /** Runs the {@link #afterFrame} callbacks; called by {@code MixinFrameEnd}. */
    public static void endFrame() {
        if (AFTER_FRAME.isEmpty()) return;
        //? if >=1.21.11 {
        for (AfterFrame entry : AFTER_FRAME) entry.callback().run();
        //?} else {
        /*saved = true;
        try (ScreenEffects.SavedState ignored = new ScreenEffects.SavedState()) {
            for (AfterFrame entry : AFTER_FRAME) entry.callback().run();
        }
        saved = false;
        *///?}
    }

    private static RenderTarget main() {
        return Minecraft.getInstance().getMainRenderTarget();
    }

    /**
     * Harness query {@code golem_post_passes}: per pass id ({@code namespace:name}) the runs since client start and the
     * last output's size, and {@code after_frame}, the owners of the callbacks in order. Read-only.
     */
    private static JsonObject query() {
        JsonObject json = new JsonObject();
        json.addProperty("ok", true);
        for (Map.Entry<String, long[]> entry : RUNS.entrySet()) {
            JsonObject pass = new JsonObject();
            pass.addProperty("runs", entry.getValue()[0]);
            pass.addProperty("width", entry.getValue()[1]);
            pass.addProperty("height", entry.getValue()[2]);
            json.add(entry.getKey(), pass);
        }
        JsonArray owners = new JsonArray();
        for (AfterFrame entry : AFTER_FRAME) owners.add(entry.owner());
        json.add("after_frame", owners);
        return json;
    }

    //? if >=1.21.11 {
    private static final Map<String, RenderPipeline> PIPELINES = new HashMap<>();
    private static final int BLOCK_BYTES = PARAMS * 4;
    private static final int RING_SLOTS = 256;
    private static final ByteBuffer BLOCK = org.lwjgl.system.MemoryUtil.memAlloc(BLOCK_BYTES);
    private static @Nullable GpuBuffer ring;
    private static int slotBytes;
    private static int slot;

    private static RenderPipeline pipeline(Pass pass) {
        return PIPELINES.computeIfAbsent(pass.id + "|" + pass.blend, key -> {
            RenderPipeline.Builder builder = RenderPipeline.builder()
                    .withLocation(Ids.of(pass.namespace, "pipeline/golem_post/" + pass.name + "_"
                            + pass.blend.name().toLowerCase(Locale.ROOT)))
                    .withVertexShader(Ids.of("golemcore", "core/screen_fullscreen"))
                    .withFragmentShader(Ids.of(pass.namespace, "core/" + pass.name))
                    .withShaderDefine("GOLEM_POST_UBO")
                    .withUniform("GolemPostPass", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0");
            PipelineStates.vertices(builder, DefaultVertexFormat.POSITION, VertexFormat.Mode.TRIANGLES);
            PipelineStates.noDepth(builder);
            return PipelineStates.color(builder, blendFunction(pass.blend), true, true).withCull(false).build();
        });
    }

    private static @Nullable BlendFunction blendFunction(Blend blend) {
        return switch (blend) {
            case REPLACE -> null;
            case ALPHA -> PipelineStates.blendFunction(Factor.SRC_ALPHA, Factor.ONE_MINUS_SRC_ALPHA, Factor.SRC_ALPHA,
                    Factor.ONE_MINUS_SRC_ALPHA);
            case ADDITIVE -> PipelineStates.blendFunction(Factor.ONE, Factor.ONE, Factor.ONE, Factor.ONE);
            case LIGHTNING -> PipelineStates.blendFunction(Factor.SRC_ALPHA, Factor.ONE, Factor.SRC_ALPHA, Factor.ONE);
        };
    }

    private static GpuBufferSlice block(float[] params) {
        var device = RenderSystem.getDevice();
        if (ring == null) {
            int alignment = Math.max(1, device.getUniformOffsetAlignment());
            slotBytes = (BLOCK_BYTES + alignment - 1) / alignment * alignment;
            ring = device.createBuffer(() -> "Golem post pass parameters", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    (long) slotBytes * RING_SLOTS);
        }
        BLOCK.clear();
        Std140Builder.intoBuffer(BLOCK).putVec4(params[0], params[1], params[2], params[3])
                .putVec4(params[4], params[5], params[6], params[7]);
        BLOCK.rewind();
        GpuBufferSlice slice = ring.slice((long) slot * slotBytes, BLOCK_BYTES);
        slot = (slot + 1) % RING_SLOTS;
        device.createCommandEncoder().writeToBuffer(slice, BLOCK);
        return slice;
    }

    /** Everything the command encoder writes (texture loads, a resized target, the parameters) precedes the pass. */
    private static void draw(Pass pass, Source input, RenderTarget out, float[] params) {
        GpuTextureView view;
        GpuSampler sampler;
        if (input.texture != null) {
            view = TextureHandles.view(input.texture);
            FilterMode filter = input.linear ? FilterMode.LINEAR : FilterMode.NEAREST;
            sampler = input.repeat ? RenderSystem.getSamplerCache().getRepeat(filter)
                    : RenderSystem.getSamplerCache().getClampToEdge(filter);
        } else {
            view = (input.target == null ? main() : input.target.ensure()).getColorTextureView();
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
        GpuBufferSlice parameters = block(params);
        ScreenEffects.fullscreen("Golem post pass " + pass.id, pipeline(pass), out.getColorTextureView(), 0F, renderPass -> {
            renderPass.setUniform("GolemPostPass", parameters);
            Passes.texture(renderPass, "Sampler0", view, sampler);
        });
    }
    //?} else {
    /*private record Program(ShaderInstance shader, int sampler, int params) {}

    private static final Map<String, Program> PROGRAMS = new HashMap<>();
    /^* Whether a {@link ScreenEffects.SavedState} is open around the current runs. ^/
    private static boolean saved;

    /^* The program JSON {@code ShaderInstance} reads; samplers and uniforms are bound by {@link #draw}, not declared. ^/
    private static Program program(Pass pass) {
        return PROGRAMS.computeIfAbsent(pass.id, id -> {
            ResourceLocation jsonId = Ids.of(pass.namespace, "shaders/core/golem_post/" + pass.name + ".json");
            byte[] json = ("{\"vertex\":\"golemcore:screen_fullscreen\",\"fragment\":\"" + id
                    + "\",\"attributes\":[\"Position\"],\"samplers\":[],\"uniforms\":[]}")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            ResourceProvider resources = Minecraft.getInstance().getResourceManager();
            ResourceProvider provider = location -> location.equals(jsonId)
                    ? java.util.Optional.of(new Resource(Minecraft.getInstance().getVanillaPackResources(),
                            () -> new java.io.ByteArrayInputStream(json)))
                    : resources.getResource(location);
            ShaderInstance shader;
            try {
                shader = ShaderLoader.load(provider, pass.namespace + ":golem_post/" + pass.name, DefaultVertexFormat.POSITION);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Could not load post pass " + id, e);
            }
            return new Program(shader, Uniform.glGetUniformLocation(shader.getId(), "Sampler0"),
                    Uniform.glGetUniformLocation(shader.getId(), "GolemPostParams"));
        });
    }

    private static void resetPrograms() {
        for (Program program : PROGRAMS.values()) program.shader().close();
        PROGRAMS.clear();
    }

    private static void draw(Pass pass, Source input, RenderTarget out, float[] params) {
        if (saved) {
            drawSaved(pass, input, out, params);
            return;
        }
        saved = true;
        try (ScreenEffects.SavedState ignored = new ScreenEffects.SavedState()) {
            drawSaved(pass, input, out, params);
        }
        saved = false;
    }

    private static void drawSaved(Pass pass, Source input, RenderTarget out, float[] params) {
        Program program = program(pass);
        AbstractTexture texture = input.texture == null ? null : Minecraft.getInstance().getTextureManager().getTexture(input.texture);
        int source = input.texture != null ? texture.getId()
                : (input.target == null ? main() : input.target.ensure()).getColorTextureId();
        out.bindWrite(true);
        RenderSystem.colorMask(true, true, true, true);
        switch (pass.blend) {
            case REPLACE -> RenderSystem.disableBlend();
            case ALPHA -> blend(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            case ADDITIVE -> blend(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
            case LIGHTNING -> blend(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        }
        ProgramManager.glUseProgram(program.shader().getId());
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        RenderSystem.bindTexture(source);
        if (texture != null) {
            texture.setFilter(input.linear, false);
            int wrap = input.repeat ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE;
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrap);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrap);
        }
        Uniform.uploadInteger(program.sampler(), 0);
        GL20.glUniform4fv(program.params(), params);
        ScreenEffects.screenTriangle(0F);
    }

    private static void blend(GlStateManager.SourceFactor source, GlStateManager.DestFactor destination) {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(source, destination);
    }
    *///?}
}
