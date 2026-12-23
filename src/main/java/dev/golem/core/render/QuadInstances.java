package dev.golem.core.render;

//? if <1.21.11 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.ProgramManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.golem.core.client.ClientResourceReloads;
import java.io.IOException;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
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
    private static @Nullable ShaderInstance shader;
    private static final int[] ATTRIBUTES = new int[7];
    private static int vao, ring, ringSize, cursor;
    private static boolean core, reloadRegistered;

    private long memory = MemoryUtil.nmemAllocChecked(INITIAL);
    private int capacity = INITIAL, size;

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

    static QuadInstances take() {
        QuadInstances instances = SPARE.isEmpty() ? new QuadInstances() : SPARE.pop();
        instances.size = 0;
        return instances;
    }

    private long next() {
        if (size == capacity) {
            capacity *= 2;
            memory = MemoryUtil.nmemReallocChecked(memory, capacity);
        }
        long at = memory + size;
        size += STRIDE;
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

    /^* Before the caller binds its textures and {@link #draw}s. ^/
    static void begin() {
        ShaderInstance shader = shader();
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
        GlStateManager._glBindVertexArray(vao);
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
        attributes(cursor);
        GL31C.glDrawArraysInstanced(GL11C.GL_TRIANGLE_STRIP, 0, 4, size / STRIDE);
        cursor += size;
        GlStateManager._glBindVertexArray(0);
        ProgramManager.glUseProgram(0);
        SPARE.push(this);
    }

    private static void attributes(long base) {
        GL20C.glVertexAttribPointer(ATTRIBUTES[0], 4, GL11C.GL_FLOAT, false, STRIDE, base);
        GL20C.glVertexAttribPointer(ATTRIBUTES[1], 4, GL11C.GL_FLOAT, false, STRIDE, base + 16);
        GL30C.glVertexAttribIPointer(ATTRIBUTES[2], 2, GL11C.GL_INT, STRIDE, base + 16);
        GL20C.glVertexAttribPointer(ATTRIBUTES[3], 4, GL11C.GL_UNSIGNED_BYTE, true, STRIDE, base + 32);
        GL20C.glVertexAttribPointer(ATTRIBUTES[4], 4, GL11C.GL_UNSIGNED_BYTE, true, STRIDE, base + 36);
        GL20C.glVertexAttribPointer(ATTRIBUTES[5], 1, GL11C.GL_FLOAT, false, STRIDE, base + 40);
        GL30C.glVertexAttribIPointer(ATTRIBUTES[6], 4, GL11C.GL_UNSIGNED_BYTE, STRIDE, base + 44);
    }

    /^* Compiled on first use after a reload, its samplers set once: vanilla's {@code apply} looks each up per draw. ^/
    private static ShaderInstance shader() {
        if (shader != null) return shader;
        if (!reloadRegistered) {
            reloadRegistered = true;
            ClientResourceReloads.register("golemcore", "quad_instances", QuadInstances::reload);
        }
        try {
            shader = ShaderLoader.load(Minecraft.getInstance().getResourceManager(),
                    "golemcore:gui_shapes_instanced_legacy", DefaultVertexFormat.POSITION);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load the instanced GUI shape shader", exception);
        }
        int program = shader.getId();
        ProgramManager.glUseProgram(program);
        for (int unit = 0; unit < 8; unit++) {
            GL20C.glUniform1i(GL20C.glGetUniformLocation(program, "Sampler" + unit), unit);
        }
        if (vao == 0) {
            vao = GlStateManager._glGenVertexArrays();
            ring = GlStateManager._glGenBuffers();
        }
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(vao);
        String[] names = {"Rect", "Params", "Packed", "Top", "Bottom", "Depth", "Kind"};
        for (int i = 0; i < names.length; i++) {
            ATTRIBUTES[i] = GL20C.glGetAttribLocation(program, names[i]);
            GL20C.glEnableVertexAttribArray(ATTRIBUTES[i]);
            if (core) GL33C.glVertexAttribDivisor(ATTRIBUTES[i], 1);
            else ARBInstancedArrays.glVertexAttribDivisorARB(ATTRIBUTES[i], 1);
        }
        GlStateManager._glBindVertexArray(0);
        return shader;
    }

    private static void reload() {
        if (shader == null) return;
        shader.close();
        shader = null;
        GlStateManager._glDeleteVertexArrays(vao);
        GlStateManager._glDeleteBuffers(ring);
        vao = ring = ringSize = cursor = 0;
    }
}
*///?}
