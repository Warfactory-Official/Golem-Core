package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Call when what Golem's exposures answer at a position changed (a machine forms, retires or moves its ports), so
 * cached handlers are dropped. Fabric caches nothing. On Forge only the capabilities Golem issued for the block entity
 * there are invalidated, not another mod's.
 */
public final class Capabilities {

    private Capabilities() {}

    /** Call on the server thread once the change is in place. */
    public static void invalidate(ServerLevel level, BlockPos pos) {
        //? if neoforge {
        level.invalidateCapabilities(pos);
        //?} elif forge {
        /*var chunk = Chunks.loaded(level, pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        // clearRemoved can invalidate capabilities before the chunk inserts the new block entity.
        var entity = chunk.getBlockEntities().get(pos);
        if (entity != null) dev.golem.core.platform.ForgeIssuedCapabilities.invalidate(entity);
        *///?}
    }
}
