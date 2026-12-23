package dev.golem.core.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.util.ArrayDeque;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
//? if >=1.21 {
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
//?}
//? if >=1.21.11 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.golem.core.client.FrameStart;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
//?} else {
/*import com.mojang.blaze3d.vertex.VertexFormat;
//? if >=1.21 {
import com.mojang.blaze3d.vertex.MeshData;
//?}
*///?}

/**
 * Quads in vanilla's entity vertex format, written packed into a vanilla vertex buffer's memory with the bytes
 * {@code BufferBuilder} would write. Buffers are pooled: until the draw before 1.21.11, for the frame after, as the GUI
 * draws later there. Render thread only.
 */
final class QuadBuffer {

    /** Position 3f, colour RGBA8, UV0 2f, UV1 2s, UV2 2s, normal 3b and a byte of padding. */
    static final int VERTEX = 36, QUAD = 4 * VERTEX;
    private static final int INITIAL = 256 * QUAD;
    private static final ArrayDeque<QuadBuffer> SPARE = new ArrayDeque<>();
    //? if >=1.21.11 {
    private static final List<QuadBuffer> ALL = new ArrayList<>();
    //?}

    //? if >=1.21 {
    private final ByteBufferBuilder memory = new ByteBufferBuilder(INITIAL);
    //?} else {
    /*private final BufferBuilder memory = new BufferBuilder(INITIAL);
    *///?}
    private int quads;

    private QuadBuffer() {}

    static QuadBuffer take() {
        QuadBuffer buffer = SPARE.isEmpty() ? create() : SPARE.pop();
        buffer.quads = 0;
        //? if <1.21 {
        /*buffer.memory.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.ENTITY);
        *///?}
        return buffer;
    }

    private static QuadBuffer create() {
        QuadBuffer buffer = new QuadBuffer();
        //? if >=1.21.11 {
        if (ALL.isEmpty()) {
            FrameStart.onFrameStart(() -> {
                for (int i = 0; i < ALL.size(); i++) ALL.get(i).memory.discard();
            });
        }
        ALL.add(buffer);
        //?}
        return buffer;
    }

    /** Where the next quad's four vertices go; valid until the next call. All of it must be written. */
    long quad() {
        quads++;
        //? if >=1.21 {
        return memory.reserve(QUAD);
        //?} else {
        /*// Vanilla keeps room for one vertex past the last.
        memory.ensureCapacity(QUAD + VERTEX);
        long at = MemoryUtil.memAddress0(memory.buffer) + memory.nextElementByte;
        memory.nextElementByte += QUAD;
        memory.vertices += 4;
        return at;
        *///?}
    }

    int count() {
        return quads;
    }

    static void vertex(long at, float x, float y, float z, int abgr, float u, float v, int overlay, int light,
                       int normal) {
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4, y);
        MemoryUtil.memPutFloat(at + 8, z);
        MemoryUtil.memPutInt(at + 12, abgr);
        MemoryUtil.memPutFloat(at + 16, u);
        MemoryUtil.memPutFloat(at + 20, v);
        MemoryUtil.memPutInt(at + 24, overlay);
        MemoryUtil.memPutInt(at + 28, light);
        MemoryUtil.memPutInt(at + 32, normal);
    }

    static int abgr(int argb) {
        return argb & 0xFF00FF00 | argb >>> 16 & 0xFF | (argb & 0xFF) << 16;
    }

    /** A normal component as vanilla stores it: truncated to a signed byte. */
    static int normalByte(float value) {
        return (int) (value * 127F) & 0xFF;
    }

    //? if >=1.21.11 {
    /** What was written, readable until the next frame starts; the buffer goes back to the pool. */
    Slice end() {
        Slice slice = new Slice(memory.build(), quads * 4);
        SPARE.push(this);
        return slice;
    }

    record Slice(ByteBufferBuilder.Result bytes, int vertices) {

        /** Copies the vertices into vanilla's builder whole; any other consumer gets them one by one, unmasked. */
        void write(VertexConsumer consumer, Mask.@Nullable Runs masks) {
            ByteBuffer from = bytes.byteBuffer();
            long at = MemoryUtil.memAddress(from);
            int size = vertices * VERTEX;
            if (consumer.getClass() == BufferBuilder.class) {
                BufferBuilder builder = (BufferBuilder) consumer;
                if (masks != null) {
                    long to = builder.buffer.reserve(vertices * (VERTEX + Mask.BYTES));
                    int run = 0, last = masks.starts().length - 1;
                    for (int i = 0; i < vertices; i++, at += VERTEX, to += VERTEX + Mask.BYTES) {
                        while (run < last && masks.starts()[run + 1] * 4 <= i) run++;
                        MemoryUtil.memCopy(at, to, VERTEX);
                        masks.masks()[run].write(to + VERTEX);
                    }
                    builder.vertices += vertices;
                    return;
                }
                MemoryUtil.memCopy(at, builder.buffer.reserve(size), size);
                builder.vertices += vertices;
                return;
            }
            for (long end = at + size; at < end; at += VERTEX) {
                int normal = MemoryUtil.memGetInt(at + 32);
                consumer.addVertex(MemoryUtil.memGetFloat(at), MemoryUtil.memGetFloat(at + 4),
                        MemoryUtil.memGetFloat(at + 8), abgr(MemoryUtil.memGetInt(at + 12)),
                        MemoryUtil.memGetFloat(at + 16), MemoryUtil.memGetFloat(at + 20),
                        MemoryUtil.memGetInt(at + 24), MemoryUtil.memGetInt(at + 28), normal((byte) normal),
                        normal((byte) (normal >> 8)), normal((byte) (normal >> 16)));
            }
        }

        // Half a step up, as storing it truncates.
        private static float normal(byte stored) {
            return stored == 0 ? 0F : Math.max(-1F, Math.min(1F, (stored + Math.signum(stored) * 0.5F) / 127F));
        }
    }
    //?} elif >=1.21 {
    /*/^* The mesh to draw; hand the buffer back with {@link #release} after. ^/
    MeshData end() {
        int vertices = quads * 4;
        return new MeshData(memory.build(), new MeshData.DrawState(DefaultVertexFormat.ENTITY, vertices,
                VertexFormat.Mode.QUADS.indexCount(vertices), VertexFormat.Mode.QUADS,
                VertexFormat.IndexType.least(vertices)));
    }

    void release() {
        SPARE.push(this);
    }
    *///?} else {
    /*/^* The mesh to draw; hand the buffer back with {@link #release} after. ^/
    BufferBuilder.RenderedBuffer end() {
        return memory.end();
    }

    void release() {
        SPARE.push(this);
    }
    *///?}
}
