package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * A player's interaction reach. 1.20.5 made it an attribute ({@code blockInteractionRange}) with
 * {@code isWithin*InteractionRange} checks from 1.21.2; Forge 1.20.1 exposes it through its reach attributes, and
 * Fabric 1.20.1 has only vanilla's creative/survival constants.
 */
public final class Reach {

    private Reach() {}

    /** The distance, in blocks, at which the player can interact with a block. */
    public static double block(Player player) {
        //? if >=1.20.5 {
        return player.blockInteractionRange();
        //?} elif forge {
        /*return player.getBlockReach();
        *///?} else {
        /*return player.isCreative() ? 5.0 : 4.5;
        *///?}
    }

    /** The distance, in blocks, at which the player can interact with an entity. */
    public static double entity(Player player) {
        //? if >=1.20.5 {
        return player.entityInteractionRange();
        //?} elif forge {
        /*return player.getEntityReach();
        *///?} else {
        /*return player.isCreative() ? 5.0 : 3.0;
        *///?}
    }

    /** Whether the block at {@code pos} is within reach plus {@code buffer}. */
    public static boolean withinBlock(Player player, BlockPos pos, double buffer) {
        //? if >=1.21.2 {
        return player.isWithinBlockInteractionRange(pos, buffer);
        //?} elif >=1.20.5 {
        /*return player.canInteractWithBlock(pos, buffer);
        *///?} else {
        /*double reach = block(player) + buffer;
        return new AABB(pos).distanceToSqr(player.getEyePosition()) < reach * reach;
        *///?}
    }

    /** Whether {@code box} is within entity reach plus {@code buffer}. */
    public static boolean withinEntity(Player player, AABB box, double buffer) {
        //? if >=1.21.2 {
        return player.isWithinEntityInteractionRange(box, buffer);
        //?} elif >=1.20.5 {
        /*return player.canInteractWithEntity(box, buffer);
        *///?} else {
        /*double reach = entity(player) + buffer;
        return box.distanceToSqr(player.getEyePosition()) < reach * reach;
        *///?}
    }
}
