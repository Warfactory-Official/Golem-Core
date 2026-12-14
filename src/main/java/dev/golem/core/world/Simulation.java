package dev.golem.core.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Server simulation state whose accessor changed across the supported range. */
public final class Simulation {

    private Simulation() {}

    /**
     * Whether simulation runs normally (not frozen by tick-rate control). Below 1.20.5 there is no freeze, so this
     * is always true.
     */
    public static boolean runsNormally(MinecraftServer server) {
        //? if >=1.20.5 {
        return server.tickRateManager().runsNormally();
        //?} else {
        /*return true;
        *///?}
    }

    /** Whether tick-rate control has frozen the level. Always false below 1.20.5. */
    public static boolean frozen(Level level) {
        //? if >=1.20.5 {
        return level.tickRateManager().isFrozen();
        //?} else {
        /*return false;
        *///?}
    }

    /** Whether tick-rate control freezes this entity. Always false below 1.20.5. */
    public static boolean entityFrozen(Level level, Entity entity) {
        //? if >=1.20.5 {
        return level.tickRateManager().isEntityFrozen(entity);
        //?} else {
        /*return false;
        *///?}
    }
}
