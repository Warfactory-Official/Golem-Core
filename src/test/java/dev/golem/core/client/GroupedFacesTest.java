package dev.golem.core.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.golem.core.render.gem.Geometry;
import java.util.Arrays;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

final class GroupedFacesTest {

    private static final int STRIDE = Geometry.FLOATS_PER_VERTEX;

    private static float[] corner(float[] face, int corner) {
        return Arrays.copyOfRange(face, corner * STRIDE, corner * STRIDE + STRIDE);
    }

    @Test
    void bakesABoxFaceInVanillasCornerOrderWithItsDefaultUvs() {
        float[] face = GroupedFaces.boxFace(new float[]{0, 0, 0}, new float[]{16, 8, 16}, Direction.NORTH, null);
        // FaceInfo.NORTH: (max x, max y, min z), (max x, min y, min z), (min x, min y, min z), (min x, max y, min z);
        // default UVs (16 - to.x, 16 - to.y, 16 - from.x, 16 - from.y) = (0, 8, 16, 16), corners u0v0 u0v1 u1v1 u1v0.
        assertArrayEquals(new float[]{1, 0.5F, 0, 0, 0.5F, 0, 0, -1}, corner(face, 0));
        assertArrayEquals(new float[]{1, 0, 0, 0, 1, 0, 0, -1}, corner(face, 1));
        assertArrayEquals(new float[]{0, 0, 0, 1, 1, 0, 0, -1}, corner(face, 2));
        assertArrayEquals(new float[]{0, 0.5F, 0, 1, 0.5F, 0, 0, -1}, corner(face, 3));
    }

    @Test
    void takesAStatedBoxUv() {
        float[] face = GroupedFaces.boxFace(new float[]{0, 0, 0}, new float[]{16, 16, 16}, Direction.UP,
                new float[]{4, 2, 12, 10});
        assertEquals(0.25F, face[3]);
        assertEquals(0.125F, face[4]);
        assertEquals(0.75F, face[2 * STRIDE + 3]);
        assertEquals(0.625F, face[2 * STRIDE + 4]);
    }

    @Test
    void movesPositionsAndTurnsNormalsByTheMatrix() {
        float[] face = new float[4 * STRIDE];
        for (int i = 0; i < 4; i++) {
            face[i * STRIDE + 1] = 0.25F;
            face[i * STRIDE + 6] = 1F;
        }
        float[] turned = GroupedFaces.transformed(face, new Matrix4f().rotateX((float) Math.PI).translate(0.5F, 0, 0));
        assertEquals(0.5F, turned[0], 1.0E-6F);
        assertEquals(-0.25F, turned[1], 1.0E-6F);
        assertEquals(-1F, turned[6], 1.0E-6F);
    }

    @Test
    void shadesFlatWithTheLastCornersNormal() {
        float[] face = new float[4 * STRIDE];
        for (int i = 0; i < 4; i++) face[i * STRIDE + 5] = i;
        float[] flat = GroupedFaces.flat(face);
        for (int i = 0; i < 4; i++) assertEquals(3F, flat[i * STRIDE + 5]);
    }
}
