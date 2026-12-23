package dev.golem.core.render;

//? if <1.21.11 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.ProgramManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.golem.core.Ids;
import dev.golem.core.client.ClientResourceReloads;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;

/^*
 * Quads of a {@link GuiShapes.Batch} as one instance each, a third of {@link QuadBuffer}'s bytes, for quads upright on
 * screen and for shapes. The buffers are pooled and stream through one ring on the GPU. Render thread only.
 ^/
final class QuadInstances {

    /^* Rectangle 4f, parameters 4f (texture corners, or two packed ints and a direction), two colours, z and kind. ^/
    private static final int STRIDE = 48;
    private static final int INITIAL = 256 * STRIDE, RING = 1 << 20;
    private static final int MAPPED = 256 << 10;
    private static final ArrayDeque<QuadInstances> SPARE = new ArrayDeque<>();

    private static @Nullable Boolean supported;
    private static final Program PLAIN = new Program(false), MASKED = new Program(true);
    private static int ring, ringSize, cursor;
    private static boolean core, reloadRegistered;

    private long memory = MemoryUtil.nmemAllocChecked(INITIAL);
    private int capacity = INITIAL, size;
    /^* Null in a batch without masks, whose instances are the shorter. ^/
    private @Nullable Mask mask;

    private QuadInstances() {}

    /^* Instanced attributes are GL 3.3, so an extension to the 3.2 context the game asks for. ^/
    static boolean supported() {
        if (supported == null) {
            GLCapabilities capabilities = GL.getCapabilities();
            core = capabilities.glVertexAttribDivisor != 0L;
            supported = core || capabilities.GL_ARB_instanced_arrays;
        }
        return supported;
    }

    /^* {@code mask} null for a batch that will have none. ^/
    static QuadInstances take(@Nullable Mask mask) {
        QuadInstances instances = SPARE.isEmpty() ? new QuadInstances() : SPARE.pop();
        instances.size = 0;
        instances.mask = mask;
        return instances;
    }

    void mask(Mask mask) {
        this.mask = mask;
    }

    int count() {
        return size / (mask == null ? STRIDE : STRIDE + Mask.BYTES);
    }

    private long next() {
        if (size + STRIDE + Mask.BYTES > capacity) {
            capacity *= 2;
            memory = MemoryUtil.nmemReallocChecked(memory, capacity);
        }
        long at = memory + size;
        size += STRIDE;
        if (mask != null) {
            mask.write(at + STRIDE);
            size += Mask.BYTES;
        }
        return at;
    }

    /^* A quad between two opposite corners; {@code top} colours the first one's edge. ^/
    void rect(float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int top,
              int bottom, int kind) {
        long at = next();
        MemoryUtil.memPutFloat(at, x0);
        MemoryUtil.memPutFloat(at + 4, y0);
        MemoryUtil.memPutFloat(at + 8, x1);
        MemoryUtil.memPutFloat(at + 12, y1);
        MemoryUtil.memPutFloat(at + 16, u0);
        MemoryUtil.memPutFloat(at + 20, v0);
        MemoryUtil.memPutFloat(at + 24, u1);
        MemoryUtil.memPutFloat(at + 28, v1);
        MemoryUtil.memPutInt(at + 32, top);
        MemoryUtil.memPutInt(at + 36, bottom);
        MemoryUtil.memPutFloat(at + 40, z);
        MemoryUtil.memPutInt(at + 44, kind);
    }

    /^* A shape around a centre: half size, x axis on screen (scale included) and {@code GuiShapes}' parameters. ^/
    void shape(float cx, float cy, float z, float hw, float hh, float axisX, float axisY, int overlay, int light,
               int top, int bottom, int kind) {
        long at = next();
        MemoryUtil.memPutFloat(at, cx);
        MemoryUtil.memPutFloat(at + 4, cy);
        MemoryUtil.memPutFloat(at + 8, hw);
        MemoryUtil.memPutFloat(at + 12, hh);
        MemoryUtil.memPutInt(at + 16, overlay);
        MemoryUtil.memPutInt(at + 20, light);
        MemoryUtil.memPutFloat(at + 24, axisX);
        MemoryUtil.memPutFloat(at + 28, axisY);
        MemoryUtil.memPutInt(at + 32, top);
        MemoryUtil.memPutInt(at + 36, bottom);
        MemoryUtil.memPutFloat(at + 40, z);
        MemoryUtil.memPutInt(at + 44, kind);
    }

    private Program program() {
        return mask == null ? PLAIN : MASKED;
    }

    /^* Before the caller binds its textures and {@link #draw}s. ^/
    void begin() {
        ShaderInstance shader = program().shader();
        ProgramManager.glUseProgram(shader.getId());
        shader.MODEL_VIEW_MATRIX.set(RenderSystem.getModelViewMatrix());
        shader.MODEL_VIEW_MATRIX.upload();
        shader.PROJECTION_MATRIX.set(RenderSystem.getProjectionMatrix());
        shader.PROJECTION_MATRIX.upload();
        shader.COLOR_MODULATOR.set(RenderSystem.getShaderColor());
        shader.COLOR_MODULATOR.upload();
    }

    void draw() {
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(program().vao);
        GlStateManager._glBindBuffer(GL15C.GL_ARRAY_BUFFER, ring);
        if (cursor + size > ringSize) {
            ringSize = Math.max(Math.max(ringSize, RING), size * 4);
            GlStateManager._glBufferData(GL15C.GL_ARRAY_BUFFER, (long) ringSize, GL15C.GL_STREAM_DRAW);
            cursor = 0;
        }
        // Nothing before the cursor is written again until the ring is replaced, so the GPU need not be waited for.
        // Mapping makes a threaded driver wait for its own thread, which only a large upload earns back.
        long mapped = size < MAPPED ? 0L : GL30C.nglMapBufferRange(GL15C.GL_ARRAY_BUFFER, cursor, size,
                GL30C.GL_MAP_WRITE_BIT | GL30C.GL_MAP_UNSYNCHRONIZED_BIT | GL30C.GL_MAP_INVALIDATE_RANGE_BIT);
        if (mapped != 0L) {
            MemoryUtil.memCopy(memory, mapped, size);
            GL15C.glUnmapBuffer(GL15C.GL_ARRAY_BUFFER);
        } else {
            GL15C.nglBufferSubData(GL15C.GL_ARRAY_BUFFER, cursor, size, memory);
        }
        program().attributes(cursor);
        GL31C.glDrawArraysInstanced(GL11C.GL_TRIANGLE_STRIP, 0, 4, count());
        cursor += size;
        GlStateManager._glBindVertexArray(0);
        ProgramManager.glUseProgram(0);
        SPARE.push(this);
    }

    private static void reload() {
        PLAIN.close();
        MASKED.close();
        GlStateManager._glDeleteBuffers(ring);
        ring = ringSize = cursor = 0;
    }

    /^* The shader and the vertex array for its attributes; masked, the same source with {@code MASKED} defined. ^/
    private static final class Program {

        private static final String NAME = "gui_shapes_instanced_legacy";
        private static final String MASKED_NAME = "gui_shapes_instanced_masked_legacy";

        private final boolean masked;
        private final int stride;
        private final int[] at;
        private @Nullable ShaderInstance shader;
        int vao;

        Program(boolean masked) {
            this.masked = masked;
            stride = masked ? STRIDE + Mask.BYTES : STRIDE;
            at = new int[masked ? 9 : 7];
        }

        void attributes(long base) {
            GL20C.glVertexAttribPointer(at[0], 4, GL11C.GL_FLOAT, false, stride, base);
            GL20C.glVertexAttribPointer(at[1], 4, GL11C.GL_FLOAT, false, stride, base + 16);
            GL30C.glVertexAttribIPointer(at[2], 2, GL11C.GL_INT, stride, base + 16);
            GL20C.glVertexAttribPointer(at[3], 4, GL11C.GL_UNSIGNED_BYTE, true, stride, base + 32);
            GL20C.glVertexAttribPointer(at[4], 4, GL11C.GL_UNSIGNED_BYTE, true, stride, base + 36);
            GL20C.glVertexAttribPointer(at[5], 1, GL11C.GL_FLOAT, false, stride, base + 40);
            GL30C.glVertexAttribIPointer(at[6], 4, GL11C.GL_UNSIGNED_BYTE, stride, base + 44);
            if (!masked) return;
            GL20C.glVertexAttribPointer(at[7], 4, GL11C.GL_FLOAT, false, stride, base + STRIDE);
            GL20C.glVertexAttribPointer(at[8], 4, GL11C.GL_FLOAT, false, stride, base + STRIDE + 16);
        }

        /^* Compiled on first use, its samplers set once: vanilla's {@code apply} looks each up per draw. ^/
        ShaderInstance shader() {
            if (shader != null) return shader;
            if (!reloadRegistered) {
                reloadRegistered = true;
                ClientResourceReloads.register("golemcore", "quad_instances", QuadInstances::reload);
            }
            ResourceProvider resources = Minecraft.getInstance().getResourceManager();
            try {
                shader = ShaderLoader.load(masked ? location -> define(resources, location) : resources,
                        "golemcore:" + (masked ? MASKED_NAME : NAME), DefaultVertexFormat.POSITION);
            } catch (IOException exception) {
                throw new IllegalStateException("Could not load the instanced GUI shape shader", exception);
            }
            int program = shader.getId();
            ProgramManager.glUseProgram(program);
            for (int unit = 0; unit < 8; unit++) {
                GL20C.glUniform1i(GL20C.glGetUniformLocation(program, "Sampler" + unit), unit);
            }
            vao = GlStateManager._glGenVertexArrays();
            if (ring == 0) ring = GlStateManager._glGenBuffers();
            BufferUploader.invalidate();
            GlStateManager._glBindVertexArray(vao);
            String[] names = {"Rect", "Params", "Packed", "Top", "Bottom", "Depth", "Kind", "MaskFrame", "MaskShape"};
            for (int i = 0; i < at.length; i++) {
                at[i] = GL20C.glGetAttribLocation(program, names[i]);
                GL20C.glEnableVertexAttribArray(at[i]);
                if (core) GL33C.glVertexAttribDivisor(at[i], 1);
                else ARBInstancedArrays.glVertexAttribDivisorARB(at[i], 1);
            }
            GlStateManager._glBindVertexArray(0);
            return shader;
        }

        /^* The plain program's files under the masked one's names, the sources with the define after their version. ^/
        private static Optional<Resource> define(ResourceProvider resources, ResourceLocation location) {
            if (!location.getPath().contains(MASKED_NAME)) return resources.getResource(location);
            return resources.getResource(Ids.of(location.getNamespace(), location.getPath().replace(MASKED_NAME, NAME)))
                    .map(plain -> new Resource(Minecraft.getInstance().getVanillaPackResources(), () -> {
                        try (InputStream in = plain.open()) {
                            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                            text = location.getPath().endsWith(".json") ? text.replace(NAME, MASKED_NAME)
                                    : text.replaceFirst("(#version [^\\n]*\\n)", "$1#define MASKED\n");
                            return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
                        }
                    }));
        }

        void close() {
            if (shader == null) return;
            shader.close();
            shader = null;
            GlStateManager._glDeleteVertexArrays(vao);
        }
    }
}
*///?}
