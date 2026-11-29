package dev.golem.core.render.gem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.golem.core.render.Vertexes;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/**
 * A mesh cut in two by a plane of constant y, for geometry whose halves move apart (a sleeve cut at the elbow).
 * Triangles crossing the plane are split on it with every attribute interpolated, and an edge two triangles share is
 * cut at the same point from both, so the halves meet without a gap while they are not moved.
 */
public final class Cuts {

    private static final int STRIDE = Geometry.FLOATS_PER_VERTEX;

    private Cuts() {}

    /** The halves of a mesh: {@code above} holds y below the plane (vanilla model space points down). */
    public record Halves(@Nullable Geometry above, @Nullable Geometry below) {}

    public static Halves at(Geometry whole, float y) {
        return new Halves(side(whole, y, true), side(whole, y, false));
    }

    private static @Nullable Geometry side(Geometry whole, float y, boolean above) {
        float[] src = whole.vertices();
        int[] idx = whole.indices();
        float[] out = new float[Math.max(STRIDE, idx.length * STRIDE * 2)];
        int n = 0;
        float[][] poly = new float[4][];
        for (int t = 0; t + 2 < idx.length; t += 3) {
            int count = 0;
            for (int k = 0; k < 3; k++) {
                int a = idx[t + k], b = idx[t + (k + 1) % 3];
                boolean inA = src[a * STRIDE + 1] < y == above, inB = src[b * STRIDE + 1] < y == above;
                if (inA) poly[count++] = Arrays.copyOfRange(src, a * STRIDE, a * STRIDE + STRIDE);
                if (inA != inB) poly[count++] = crossing(src, a, b, y);
            }
            for (int k = 1; k + 1 < count; k++) {
                if (n + 3 * STRIDE > out.length) out = Arrays.copyOf(out, out.length * 2);
                for (float[] v : new float[][] {poly[0], poly[k], poly[k + 1]}) {
                    System.arraycopy(v, 0, out, n, STRIDE);
                    n += STRIDE;
                }
            }
        }
        return n == 0 ? null : new Mesh(whole.name() + (above ? "#above" : "#below") + y, Arrays.copyOf(out, n));
    }

    // Interpolated from the endpoint with the smaller y, so both triangles sharing the edge get the same point.
    private static float[] crossing(float[] src, int a, int b, float y) {
        if (src[a * STRIDE + 1] > src[b * STRIDE + 1]) {
            int swap = a;
            a = b;
            b = swap;
        }
        float t = (y - src[a * STRIDE + 1]) / (src[b * STRIDE + 1] - src[a * STRIDE + 1]);
        float[] v = new float[STRIDE];
        for (int i = 0; i < STRIDE; i++) v[i] = src[a * STRIDE + i] + (src[b * STRIDE + i] - src[a * STRIDE + i]) * t;
        v[1] = y;
        return v;
    }

    private static final class Mesh implements Geometry {

        private final String name;
        private final float[] vertices;
        private final int[] indices;

        private Mesh(String name, float[] vertices) {
            this.name = name;
            this.vertices = vertices;
            this.indices = new int[vertices.length / STRIDE];
            for (int i = 0; i < indices.length; i++) indices[i] = i;
        }

        // Each triangle as a quad with its last corner twice: Gem surfaces draw in quad mode.
        @Override
        public void draw(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
            for (int t = 0; t < indices.length; t += 3) {
                for (int corner : new int[] {t, t + 1, t + 2, t + 2}) {
                    int o = corner * STRIDE;
                    Vertexes.vertex(buffer, pose, vertices[o], vertices[o + 1], vertices[o + 2], color,
                            vertices[o + 3], vertices[o + 4], overlay, light, vertices[o + 5], vertices[o + 6],
                            vertices[o + 7]);
                }
            }
        }

        @Override
        public float[] vertices() {
            return vertices;
        }

        @Override
        public int[] indices() {
            return indices;
        }

        @Override
        public int vertexCount() {
            return indices.length;
        }

        @Override
        public String name() {
            return name;
        }
    }
}
