package dev.golem.core.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** Quarters are 0 top left, 1 top right, 2 bottom left, 3 bottom right, as seen looking at the face. */
final class ConnectedTextureCutTest {

    /** A box's face in vanilla's vertex order. */
    private static float[][] face(Direction side, float x0, float y0, float z0, float x1, float y1, float z1) {
        float[] min = {x0, y0, z0};
        float[] max = {x1, y1, z1};
        int axis = side.getAxis().ordinal();
        float plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? max[axis] : min[axis];
        min[axis] = max[axis] = plane;
        float[][] corners = new float[4][3];
        for (int i = 0; i < 4; i++) {
            for (int a = 0; a < 3; a++) {
                corners[i][a] = ConnectedTextures.VANILLA_ORDER[side.get3DDataValue()][i][a] ? min[a] : max[a];
            }
        }
        return corners;
    }

    private static List<ConnectedTextures.Piece> cut(Direction side, float[][] corners) {
        return ConnectedTextures.cut(side.get3DDataValue(), corners);
    }

    private static int[] quarters(List<ConnectedTextures.Piece> pieces) {
        assertNotNull(pieces);
        return pieces.stream().mapToInt(ConnectedTextures.Piece::quarter).toArray();
    }

    @Test
    void aWholeFaceGivesItsFourQuarters() {
        for (Direction side : Direction.values()) {
            float[][] whole = face(side, 0, 0, 0, 1, 1, 1);
            assertTrue(ConnectedTextures.coversFace(side.get3DDataValue(), whole));
            List<ConnectedTextures.Piece> pieces = cut(side, whole);
            assertArrayEquals(new int[]{0, 1, 2, 3}, quarters(pieces));
            for (ConnectedTextures.Piece piece : pieces) {
                float area = 0;
                for (float[] place : piece.within()) {
                    for (float v : place) assertTrue(v == 0F || v == 1F, side + " " + v);
                    area += place[0] + place[1];
                }
                assertEquals(4F, area);
            }
        }
    }

    @Test
    void slabSidesTakeTheHalfTheyStandIn() {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            assertArrayEquals(new int[]{2, 3}, quarters(cut(side, face(side, 0, 0, 0, 1, 0.5F, 1))));
            assertArrayEquals(new int[]{0, 1}, quarters(cut(side, face(side, 0, 0.5F, 0, 1, 1, 1))));
            assertFalse(ConnectedTextures.coversFace(side.get3DDataValue(), face(side, 0, 0, 0, 1, 0.5F, 1)));
        }
    }

    @Test
    void innerFacesKeepTheirDepth() {
        float[][] tread = face(Direction.UP, 0, 0, 0, 1, 0.5F, 0.5F);
        assertFalse(ConnectedTextures.coversFace(Direction.UP.get3DDataValue(), tread));
        List<ConnectedTextures.Piece> pieces = cut(Direction.UP, tread);
        assertArrayEquals(new int[]{0, 1}, quarters(pieces));
        for (ConnectedTextures.Piece piece : pieces) {
            for (float[] position : piece.positions()) assertEquals(0.5F, position[1]);
        }
    }

    @Test
    void verticalStairSidesTakeTheColumnTheyStandIn() {
        // Seen from the west, north is on the left.
        assertArrayEquals(new int[]{0, 2}, quarters(cut(Direction.WEST, face(Direction.WEST, 0, 0, 0, 1, 1, 0.5F))));
        assertArrayEquals(new int[]{1, 3}, quarters(cut(Direction.EAST, face(Direction.EAST, 0, 0, 0, 1, 1, 0.5F))));
    }

    @Test
    void aFaceOffTheHalfLineShowsOnlyItsPartOfAQuarter() {
        List<ConnectedTextures.Piece> pieces = cut(Direction.SOUTH, face(Direction.SOUTH, 0.25F, 0, 0, 1, 0.25F, 1));
        assertArrayEquals(new int[]{2, 3}, quarters(pieces));
        float left = 1F;
        float top = 1F;
        for (float[] place : pieces.get(0).within()) {
            left = Math.min(left, place[0]);
            top = Math.min(top, place[1]);
        }
        assertEquals(0.5F, left);
        assertEquals(0.5F, top);
    }

    @Test
    void slantedAndOversizedFacesAreLeftAlone() {
        float[][] slanted = face(Direction.UP, 0, 0, 0, 1, 1, 1);
        slanted[0][1] = 0.5F;
        assertNull(cut(Direction.UP, slanted));
        assertNull(cut(Direction.UP, face(Direction.UP, -0.5F, 0, 0, 1, 1, 1)));
        float[][] skewed = face(Direction.UP, 0, 0, 0, 1, 1, 1);
        skewed[1][0] = 0.3F;
        assertNull(cut(Direction.UP, skewed));
    }
}
