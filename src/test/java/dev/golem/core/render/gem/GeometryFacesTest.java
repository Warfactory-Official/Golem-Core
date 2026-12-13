package dev.golem.core.render.gem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.golem.core.render.Vertexes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class GeometryFacesTest {

    private static final int STRIDE = Geometry.FLOATS_PER_VERTEX;

    private static float[] quad(float[]... corners) {
        var face = new float[4 * STRIDE];
        for (int i = 0; i < 4; i++) System.arraycopy(corners[i], 0, face, i * STRIDE, 5);
        return face;
    }

    private static List<float[]> tiles(float[] face) {
        var pieces = new ArrayList<float[]>();
        GeometryFaces.tile(face, pieces::add);
        return pieces;
    }

    /** Draws its faces as given, each four corners of {@code x, y, z, u, v}. */
    private record Drawn(float[]... faces) implements Geometry {
        @Override
        public void draw(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
            for (float[] face : faces) {
                for (int c = 0; c < 4; c++) {
                    int at = c * STRIDE;
                    Vertexes.vertex(buffer, pose, face[at], face[at + 1], face[at + 2], color, face[at + 3],
                            face[at + 4], overlay, light, 0F, 0F, 1F);
                }
            }
        }

        @Override public float[] vertices() { throw new UnsupportedOperationException(); }
        @Override public int[] indices() { throw new UnsupportedOperationException(); }
        @Override public int vertexCount() { throw new UnsupportedOperationException(); }
        @Override public String name() { return "drawn"; }
    }

    private static void assertCorners(float[] expected, float[] face) {
        for (int c = 0; c < 4; c++) {
            for (int k = 0; k < 5; k++) assertEquals(expected[c * STRIDE + k], face[c * STRIDE + k], 1.0E-6F);
        }
    }

    @Test
    void readsOneFacePerQuadOfALump() {
        var cube = Quads.named("test_cube")
                .normal(0, 0, -1).vertex(0, 0, 0, 0, 0).vertex(0, 1, 0, 0, 1).vertex(1, 1, 0, 1, 1).vertex(1, 0, 0, 1, 0)
                .normal(0, 0, 1).vertex(0, 0, 1, 0, 0).vertex(1, 0, 1, 1, 0).vertex(1, 1, 1, 1, 1).vertex(0, 1, 1, 0, 1)
                .normal(0, -1, 0).vertex(0, 0, 0, 0, 0).vertex(1, 0, 0, 1, 0).vertex(1, 0, 1, 1, 1).vertex(0, 0, 1, 0, 1)
                .build();
        var faces = GeometryFaces.faces(cube);
        assertEquals(3, faces.size());
        assertCorners(quad(new float[]{0, 0, 1, 0, 0}, new float[]{1, 0, 1, 1, 0}, new float[]{1, 1, 1, 1, 1},
                new float[]{0, 1, 1, 0, 1}), faces.get(1));
    }

    @Test
    void keepsAuthoredTrianglesApartWhereTheyCouldFormAQuad() {
        // Two coplanar triangles sharing an edge, as a triangulated mesh authors them: they stay two faces.
        float[] a = {0, 0, 0, 0, 0}, b = {1, 0, 0, 1, 0}, c = {1, 1, 0, 1, 1}, d = {0, 1, 0, 0, 1};
        var first = quad(a, b, c, c);
        var second = quad(a, c, d, d);
        var faces = GeometryFaces.faces(new Drawn(first, second));
        assertEquals(2, faces.size());
        assertCorners(first, faces.get(0));
        assertCorners(second, faces.get(1));
    }

    @Test
    void keepsACoordinateTheFaceHoldsConstantHalfATexelInside() {
        var face = quad(new float[]{0, 0, 0, 0, 0}, new float[]{1, 0, 0, 1, 0}, new float[]{1, 1, 0, 1, 0},
                new float[]{0, 1, 0, 0, 0});
        assertEquals(0F, GeometryFaces.uv(face, 0, 0, 16));
        assertEquals(1F, GeometryFaces.uv(face, 1, 0, 16));
        assertEquals(1F / 32, GeometryFaces.uv(face, 0, 1, 16));
        var column = quad(new float[]{0, 0, 0, 0, 0}, new float[]{0, 1, 0, 0, 1}, new float[]{0, 1, 1, 0, 1},
                new float[]{0, 0, 1, 0, 0});
        assertEquals(1F / 64, GeometryFaces.uv(column, 0, 0, 32));
    }

    @Test
    void handsOnAFaceInsideTheUnitSquareWhole() {
        var face = quad(new float[]{0, 0, 0, 0, 0}, new float[]{1, 0, 0, 1, 0}, new float[]{1, 1, 0, 1, 1},
                new float[]{0, 1, 0, 0, 1});
        var pieces = tiles(face);
        assertEquals(1, pieces.size());
        assertSame(face, pieces.get(0));
    }

    @Test
    void cutsARepeatingFaceIntoOnePiecePerRepeat() {
        // Two blocks wide, the sprite repeated once per block along u.
        var pieces = tiles(quad(new float[]{0, 0, 0, 0, 0}, new float[]{2, 0, 0, 2, 0}, new float[]{2, 1, 0, 2, 1},
                new float[]{0, 1, 0, 0, 1}));
        assertEquals(2, pieces.size());
        var shifts = new ArrayList<Integer>();
        for (float[] piece : pieces) {
            int shift = Math.round(piece[0] - piece[3]);
            shifts.add(shift);
            for (int c = 0; c < 4; c++) {
                int at = c * Geometry.FLOATS_PER_VERTEX;
                assertTrue(piece[at + 3] >= 0 && piece[at + 3] <= 1, "u inside the sprite");
                assertTrue(piece[at + 4] >= 0 && piece[at + 4] <= 1, "v inside the sprite");
                assertEquals(shift, piece[at] - piece[at + 3], 1.0E-6F, "each piece keeps u following x");
            }
        }
        assertEquals(List.of(0, 1), shifts);
    }

    @Test
    void refusesAFaceThatRepeatsPastTheLimit() {
        assertThrows(IllegalArgumentException.class, () -> tiles(quad(new float[]{0, 0, 0, 0, 0},
                new float[]{9, 0, 0, 9, 0}, new float[]{9, 9, 0, 9, 9}, new float[]{0, 9, 0, 0, 9})));
    }
}
