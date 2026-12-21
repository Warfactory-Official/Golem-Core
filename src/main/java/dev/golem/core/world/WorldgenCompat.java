package dev.golem.core.world;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

//movblock: DO NOT CHANGE - ASK ME FIRST
/** World generation accessors that were renamed or added between 1.20.1 and 26.1. */
public final class WorldgenCompat {

    private WorldgenCompat() {}

    /**
     * The router's preliminary surface level; below 1.21.2 it is {@code initialDensityWithoutJaggedness}, from 26.3
     * {@code chunkSurfaceLevel}, which the material system takes as its preliminary surface.
     */
    public static DensityFunction preliminarySurface(NoiseRouter router) {
        //? if >=26.3 {
        /*return router.chunkSurfaceLevel();
        *///?} elif >=1.21.2 {
        return router.preliminarySurfaceLevel();
        //?} else {
        /*return router.initialDensityWithoutJaggedness();
        *///?}
    }

    /**
     * Makes template placement leave existing waterlogging alone ({@code LiquidSettings.IGNORE_WATERLOGGING}, 1.21+);
     * 1.20.1 has no liquid settings, so its templates always apply their own waterlogging.
     */
    public static StructurePlaceSettings ignoreWaterlogging(StructurePlaceSettings settings) {
        //? if >=1.21 {
        return settings.setLiquidSettings(net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings.IGNORE_WATERLOGGING);
        //?} else {
        /*return settings;
        *///?}
    }
}
