package dev.golem.core.client;

import dev.golem.core.render.gem.Geometry;
import net.minecraft.core.Direction;
import org.joml.Matrix3f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The face geometry both model eras bake a grouped model from, four corners of {@link Geometry}'s layout each. */
final class GroupedFaces {
    static final int BLACK = 0xFF000000;
    static final int[] FRONT = {0, 1, 2, 3};
    /** A {@code double_sided} part's second copy, wound the other way. */
    static final int[] BACK = {2, 1, 0, 3};
    private static final int STRIDE = Geometry.FLOATS_PER_VERTEX;
    /** Vanilla's corner order per face ({@code FaceInfo}): whether each corner lies at the box's max x, y and z. */
    private static final boolean[][][] CORNERS = {
            {{false, false, true}, {false, false, false}, {true, false, false}, {true, false, true}},
            {{false, true, false}, {false, true, true}, {true, true, true}, {true, true, false}},
            {{true, true, false}, {true, false, false}, {false, false, false}, {false, true, false}},
            {{false, true, true}, {false, false, true}, {true, false, true}, {true, true, true}},
            {{false, true, false}, {false, false, false}, {false, false, true}, {false, true, true}},
            {{true, true, true}, {true, false, true}, {true, false, false}, {true, true, false}}};

    private GroupedFaces() {}

    /** The face with {@code matrix} applied to its positions and its normal matrix to its normals. */
    static float[] transformed(float[] face, Matrix4fc matrix) {
        float[] result = face.clone();
        Matrix3f normals = matrix.normal(new Matrix3f());
        Vector3f vector = new Vector3f();
        for (int at = 0; at < 4 * STRIDE; at += STRIDE) {
            matrix.transformPosition(vector.set(face[at], face[at + 1], face[at + 2]));
            result[at] = vector.x;
            result[at + 1] = vector.y;
            result[at + 2] = vector.z;
            normals.transform(vector.set(face[at + 5], face[at + 6], face[at + 7]));
            if (vector.lengthSquared() > 0F) vector.normalize();
            result[at + 5] = vector.x;
            result[at + 6] = vector.y;
            result[at + 7] = vector.z;
        }
        return result;
    }

    /** 1.7's flat shading: every corner takes the face's last normal, the one {@code GL_FLAT} picks. */
    static float[] flat(float[] face) {
        float[] result = face.clone();
        for (int at = 0; at < 3 * STRIDE; at += STRIDE) System.arraycopy(face, 3 * STRIDE + 5, result, at + 5, 3);
        return result;
    }

    /**
     * One face of a box as vanilla's {@code FaceBakery} bakes it, positions in blocks; {@code uvs} is
     * {@code u0, v0, u1, v1} in pixels, or null for vanilla's default for the box.
     */
    static float[] boxFace(float[] from, float[] to, Direction direction, float @Nullable [] uvs) {
        float[] uv = uvs != null ? uvs : defaultUv(from, to, direction);
        float[] face = new float[4 * STRIDE];
        boolean[][] corners = CORNERS[direction.get3DDataValue()];
        for (int i = 0; i < 4; i++) {
            int at = i * STRIDE;
            face[at] = (corners[i][0] ? to[0] : from[0]) / 16F;
            face[at + 1] = (corners[i][1] ? to[1] : from[1]) / 16F;
            face[at + 2] = (corners[i][2] ? to[2] : from[2]) / 16F;
            face[at + 3] = (i < 2 ? uv[0] : uv[2]) / 16F;
            face[at + 4] = (i == 0 || i == 3 ? uv[1] : uv[3]) / 16F;
            face[at + 5] = direction.getStepX();
            face[at + 6] = direction.getStepY();
            face[at + 7] = direction.getStepZ();
        }
        return face;
    }

    /** Vanilla's texture coordinates for a box face that states none ({@code FaceBakery.defaultFaceUV}). */
    private static float[] defaultUv(float[] from, float[] to, Direction direction) {
        return switch (direction) {
            case DOWN -> new float[]{from[0], 16F - to[2], to[0], 16F - from[2]};
            case UP -> new float[]{from[0], from[2], to[0], to[2]};
            case NORTH -> new float[]{16F - to[0], 16F - to[1], 16F - from[0], 16F - from[1]};
            case SOUTH -> new float[]{from[0], 16F - to[1], to[0], 16F - from[1]};
            case WEST -> new float[]{from[2], 16F - to[1], to[2], 16F - from[1]};
            case EAST -> new float[]{16F - to[2], 16F - to[1], 16F - from[2], 16F - from[1]};
        };
    }
}
