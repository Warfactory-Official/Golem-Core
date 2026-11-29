package dev.golem.core.render.gem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

final class CutsTest {

    private static final float EPSILON = 1.0E-4F;

    /** A 4 x 12 x 4 box from y 0 to 12, the shape of a vanilla arm cube. */
    private static Geometry box() {
        Quads.Builder b = Quads.named("box");
        float[][] c = new float[8][];
        for (int i = 0; i < 8; i++) c[i] = new float[] {(i & 1) * 4F, (i >> 1 & 1) * 12F, (i >> 2 & 1) * 4F};
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] face : faces) {
            for (int k = 0; k < 4; k++) {
                float[] p = c[face[k]];
                b.vertex(p[0], p[1], p[2], p[1] / 12F, k / 4F);
            }
        }
        return b.build();
    }

    private static float area(Geometry g) {
        float[] v = g.vertices();
        float sum = 0;
        for (int t = 0; t < g.indices().length; t += 3) {
            Vector3f a = point(v, t), b = point(v, t + 1), c = point(v, t + 2);
            sum += b.sub(a, new Vector3f()).cross(c.sub(a, new Vector3f())).length() / 2F;
        }
        return sum;
    }

    private static Vector3f point(float[] v, int i) {
        int o = i * Geometry.FLOATS_PER_VERTEX;
        return new Vector3f(v[o], v[o + 1], v[o + 2]);
    }

    @Test
    void halvesKeepTheWholeSurfaceAndMeetOnThePlane() {
        Geometry whole = box();
        Cuts.Halves halves = Cuts.at(whole, 6F);
        assertNotNull(halves.above());
        assertNotNull(halves.below());
        assertEquals(area(whole), area(halves.above()) + area(halves.below()), EPSILON);
        assertEquals(6F, halves.above().bounds()[1][1], EPSILON);
        assertEquals(6F, halves.below().bounds()[0][1], EPSILON);
        assertEquals(0F, halves.above().bounds()[0][1], EPSILON);
        assertEquals(12F, halves.below().bounds()[1][1], EPSILON);
    }

    @Test
    void sharedEdgesAreCutAtTheSamePoint() {
        Cuts.Halves halves = Cuts.at(box(), 5F);
        Set<String> above = onPlane(halves.above(), 5F), below = onPlane(halves.below(), 5F);
        assertTrue(above.size() >= 4);
        assertEquals(above, below);
    }

    @Test
    void textureCoordinatesAreInterpolated() {
        float[] v = Cuts.at(box(), 3F).above().vertices();
        for (int o = 0; o < v.length; o += Geometry.FLOATS_PER_VERTEX) {
            if (Math.abs(v[o + 1] - 3F) < EPSILON) assertEquals(0.25F, v[o + 3], EPSILON);
        }
    }

    @Test
    void aMeshWhollyOnOneSideHasNoOtherHalf() {
        Cuts.Halves halves = Cuts.at(box(), 20F);
        assertNotNull(halves.above());
        assertNull(halves.below());
    }

    private static Set<String> onPlane(Geometry g, float y) {
        Set<String> points = new HashSet<>();
        float[] v = g.vertices();
        for (int o = 0; o < v.length; o += Geometry.FLOATS_PER_VERTEX) {
            if (v[o + 1] == y) points.add(v[o] + "," + v[o + 2]);
        }
        return points;
    }
}
