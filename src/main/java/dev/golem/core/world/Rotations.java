package dev.golem.core.world;

import com.mojang.math.OctahedralGroup;
import net.minecraft.core.Direction;

/**
 * Whole-turn rotations as {@link OctahedralGroup} elements. 26.1 renamed the group's rotation constants
 * ({@code BLOCK_ROT_<axis>_<degrees>}, the rotation by minus that angle); below it the same elements are spelled
 * {@code ROT_90_<axis>_NEG}, {@code ROT_180_FACE_*} and {@code ROT_90_<axis>_POS}.
 */
public final class Rotations {

    private static final OctahedralGroup[][] QUARTER_TURNS = {
            //? if >=26.1 {
            {OctahedralGroup.IDENTITY, OctahedralGroup.BLOCK_ROT_X_90,
                    OctahedralGroup.BLOCK_ROT_X_180, OctahedralGroup.BLOCK_ROT_X_270},
            {OctahedralGroup.IDENTITY, OctahedralGroup.BLOCK_ROT_Y_90,
                    OctahedralGroup.BLOCK_ROT_Y_180, OctahedralGroup.BLOCK_ROT_Y_270},
            {OctahedralGroup.IDENTITY, OctahedralGroup.BLOCK_ROT_Z_90,
                    OctahedralGroup.BLOCK_ROT_Z_180, OctahedralGroup.BLOCK_ROT_Z_270},
            //?} else {
            /*{OctahedralGroup.IDENTITY, OctahedralGroup.ROT_90_X_NEG,
                    OctahedralGroup.ROT_180_FACE_YZ, OctahedralGroup.ROT_90_X_POS},
            {OctahedralGroup.IDENTITY, OctahedralGroup.ROT_90_Y_NEG,
                    OctahedralGroup.ROT_180_FACE_XZ, OctahedralGroup.ROT_90_Y_POS},
            {OctahedralGroup.IDENTITY, OctahedralGroup.ROT_90_Z_NEG,
                    OctahedralGroup.ROT_180_FACE_XY, OctahedralGroup.ROT_90_Z_POS},
            *///?}
    };

    private Rotations() {}

    /**
     * The element in the group's own table at {@code turns} (mod 4) steps about {@code axis}: 1 is the 90 degree
     * entry ({@code BLOCK_ROT_<axis>_90} on 26.1), 3 the 270 degree one.
     */
    public static OctahedralGroup quarterTurns(Direction.Axis axis, int turns) {
        return QUARTER_TURNS[axis.ordinal()][Math.floorMod(turns, 4)];
    }
}
