package dev.golem.core.render.gem;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.golem.core.render.CompatVertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * A {@link Geometry}'s faces as its authors wrote them, for a baked block model.
 *
 * <p>{@link Geometry#vertices} splits every quad into two triangles and so loses which triangles were one face, while
 * {@link Geometry#draw} keeps them: it writes four corners per face for a quads-mode render type, an authored quad as
 * itself and a triangle repeating its last corner. The faces are read back from that pass, so a quad bakes as one quad
 * and a triangle as one degenerate quad, exactly as the vanilla pass draws the same geometry.
 */
public final class GeometryFaces {

    private static final int STRIDE = Geometry.FLOATS_PER_VERTEX;
    /** How far inside a grid line a texture coordinate may lie and still count as on it. */
    private static final float UV_EPS = 1.0E-4F;
    /** The most unit squares one tiled face may span. */
    private static final int MAX_TILES = 64;
    /** Each of the four lines crosses a quad's outline at most four times, adding at most two corners. */
    private static final int CLIP_MAX = 12;

    private GeometryFaces() {}

    /** Each face, four corners of {@code x, y, z, u, v, nx, ny, nz} in a row, in the order {@link Geometry#draw} writes them. */
    public static List<float[]> faces(Geometry geometry) {
        var recorder = new Recorder();
        geometry.draw(new PoseStack().last(), recorder, 0, 0, -1);
        return recorder.faces;
    }

    private static final class Recorder extends CompatVertexConsumer {
        final List<float[]> faces = new ArrayList<>();
        private float[] face;
        private int corner = 4;

        @Override
        protected void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                              float nx, float ny, float nz) {
            if (corner == 4) {
                face = new float[4 * STRIDE];
                faces.add(face);
                corner = 0;
            }
            int at = corner++ * STRIDE;
            face[at] = x;
            face[at + 1] = y;
            face[at + 2] = z;
            face[at + 3] = u;
            face[at + 4] = v;
            face[at + 5] = nx;
            face[at + 6] = ny;
            face[at + 7] = nz;
        }
    }

    /**
     * The texture coordinate of {@code corner} on {@code axis} (0 for u, 1 for v) as a fraction of a sprite
     * {@code texels} wide along that axis.
     *
     * <p>A face that holds the coordinate constant samples a single texel line, and at the sprite's edge that line
     * belongs to the neighbouring sprite in the atlas, which 1.7 avoided by insetting every sprite by a fraction of a
     * texel. Such a coordinate is kept half a texel inside the sprite.
     */
    public static float uv(float[] face, int corner, int axis, int texels) {
        return uv(face, corner, axis, texels, 1.0F);
    }

    /** {@link #uv(float[], int, int, int)} for art filling only {@code scale} of its sprite along the axis. */
    public static float uv(float[] face, int corner, int axis, int texels, float scale) {
        float value = face[corner * STRIDE + 3 + axis];
        for (int other = 0; other < 4; other++) {
            if (face[other * STRIDE + 3 + axis] != value) return value * scale;
        }
        float half = 0.5F / texels;
        return Math.max(half, Math.min(value * scale, scale - half));
    }

    /**
     * Hands {@code pieces} the face cut along the integer lines of its texture coordinates, each piece moved back into
     * the unit square, or the face itself when it already lies inside that square. A sheet bound on its own repeats
     * across such a face, and an atlas sprite cannot, so the repeat becomes geometry: every derived corner interpolates
     * position, texture coordinate and normal alike. Each piece is a quad or a triangle that repeats its last corner.
     */
    public static void tile(float[] face, Consumer<float[]> pieces) {
        float minU = Float.MAX_VALUE, maxU = -Float.MAX_VALUE, minV = Float.MAX_VALUE, maxV = -Float.MAX_VALUE;
        for (int c = 0; c < 4; c++) {
            minU = Math.min(minU, face[c * STRIDE + 3]);
            maxU = Math.max(maxU, face[c * STRIDE + 3]);
            minV = Math.min(minV, face[c * STRIDE + 4]);
            maxV = Math.max(maxV, face[c * STRIDE + 4]);
        }
        int u0 = (int) Math.floor(minU + UV_EPS), u1 = Math.max((int) Math.ceil(maxU - UV_EPS), u0 + 1);
        int v0 = (int) Math.floor(minV + UV_EPS), v1 = Math.max((int) Math.ceil(maxV - UV_EPS), v0 + 1);
        if (u0 == 0 && u1 == 1 && v0 == 0 && v1 == 1) {
            pieces.accept(face);
            return;
        }
        int cells = (u1 - u0) * (v1 - v0);
        if (cells > MAX_TILES) {
            throw new IllegalArgumentException("A tiled face repeats its sprite " + cells + " times, past the " + MAX_TILES
                    + " one face may be cut into: u [" + minU + ", " + maxU + "], v [" + minV + ", " + maxV + "]");
        }
        float[] polygon = new float[CLIP_MAX * STRIDE];
        float[] scratch = new float[CLIP_MAX * STRIDE];
        // a triangle repeats its last corner, which would clip into a zero-length edge
        int corners = Arrays.equals(face, 2 * STRIDE, 3 * STRIDE, face, 3 * STRIDE, 4 * STRIDE) ? 3 : 4;
        for (int cu = u0; cu < u1; cu++) {
            for (int cv = v0; cv < v1; cv++) {
                System.arraycopy(face, 0, polygon, 0, 4 * STRIDE);
                int n = clip(polygon, corners, scratch, 3, cu, true);
                if (n >= 3) n = clip(polygon, n, scratch, 3, cu + 1, false);
                if (n >= 3) n = clip(polygon, n, scratch, 4, cv, true);
                if (n >= 3) n = clip(polygon, n, scratch, 4, cv + 1, false);
                if (n < 3) continue;
                for (int i = 0; i < n; i++) {
                    polygon[i * STRIDE + 3] -= cu;
                    polygon[i * STRIDE + 4] -= cv;
                }
                for (int i = 1; i + 1 < n; i += 2) {
                    float[] piece = new float[4 * STRIDE];
                    System.arraycopy(polygon, 0, piece, 0, STRIDE);
                    System.arraycopy(polygon, i * STRIDE, piece, STRIDE, STRIDE);
                    System.arraycopy(polygon, (i + 1) * STRIDE, piece, 2 * STRIDE, STRIDE);
                    System.arraycopy(polygon, (i + 2 < n ? i + 2 : i + 1) * STRIDE, piece, 3 * STRIDE, STRIDE);
                    pieces.accept(piece);
                }
            }
        }
    }

    /** Clips the polygon's {@code n} corners to one side of {@code axis = bound}, in place; returns the corners left. */
    private static int clip(float[] polygon, int n, float[] scratch, int axis, float bound, boolean keepAbove) {
        int m = 0;
        for (int i = 0; i < n; i++) {
            int a = i * STRIDE, b = (i + 1) % n * STRIDE;
            float da = keepAbove ? polygon[a + axis] - bound : bound - polygon[a + axis];
            float db = keepAbove ? polygon[b + axis] - bound : bound - polygon[b + axis];
            if (da >= 0) {
                System.arraycopy(polygon, a, scratch, m * STRIDE, STRIDE);
                m++;
            }
            // a corner on the line is kept as itself; only a strict crossing adds one
            if (da > 0 && db < 0 || da < 0 && db > 0) {
                float t = da / (da - db);
                for (int k = 0; k < STRIDE; k++) scratch[m * STRIDE + k] = polygon[a + k] + (polygon[b + k] - polygon[a + k]) * t;
                m++;
            }
        }
        System.arraycopy(scratch, 0, polygon, 0, m * STRIDE);
        return m;
    }
}
