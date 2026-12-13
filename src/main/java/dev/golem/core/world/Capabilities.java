package dev.golem.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Tells the loader that what Golem's exposures ({@code FluidExposure}, {@link EnergyExposure}, {@link ItemExposure})
 * answer at a position changed, as when a machine forms, retires or moves its ports, so that holders of a cached
 * handler drop it and ask again. A handler that outlives the face it was made for only refuses.
 *
 * <p>NeoForge invalidates the position's capability caches. 1.20.1 Forge invalidates the capabilities Golem issued for
 * the block entity there, which tells every holder of one; another mod's capabilities and a position without a block
 * entity are left alone. Fabric looks a position up on every query, so there is nothing to invalidate.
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
