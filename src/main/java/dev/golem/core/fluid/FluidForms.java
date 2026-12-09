package dev.golem.core.fluid;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Vanilla water and lava in either form, and a fluid's bucket, spelled once for every node. From 26.4 a flowing
 * fluid is a state of its source fluid, not a second fluid.
 */
public final class FluidForms {

    private FluidForms() {}

    public static boolean isVanillaWater(FluidState state) {
        //? if >=26.4 {
        /*return state.is(Fluids.WATER);
        *///?} else {
        return state.is(Fluids.WATER) || state.is(Fluids.FLOWING_WATER);
        //?}
    }

    public static boolean isVanillaWater(Fluid fluid) {
        //? if >=26.4 {
        /*return fluid == Fluids.WATER;
        *///?} else {
        return fluid == Fluids.WATER || fluid == Fluids.FLOWING_WATER;
        //?}
    }

    public static boolean isVanillaLava(FluidState state) {
        //? if >=26.4 {
        /*return state.is(Fluids.LAVA);
        *///?} else {
        return state.getType().isSame(Fluids.LAVA);
        //?}
    }

    /** A water source, the only water a waterlogged block holds. */
    public static boolean isWaterSource(FluidState state) {
        return state.is(Fluids.WATER) && state.isSource();
    }

    public static FluidState waterSource() {
        //? if >=26.4 {
        /*return Fluids.WATER.getSource();
        *///?} else {
        return Fluids.WATER.getSource(false);
        //?}
    }

    /** Flowing water holding {@code amount} eighths of a block. */
    public static FluidState flowingWater(int amount) {
        //? if >=26.4 {
        /*return Fluids.WATER.getFlowing(amount);
        *///?} else {
        return Fluids.WATER.getFlowing(amount, false);
        //?}
    }

    public static boolean isFalling(FluidState state) {
        //? if >=26.4 {
        /*return state.isFalling();
        *///?} else {
        return state.hasProperty(FlowingFluid.FALLING) && state.getValue(FlowingFluid.FALLING);
        //?}
    }

    /** The still form; the fluid itself from 26.4. */
    public static Fluid still(Fluid fluid) {
        //? if >=26.4 {
        /*return fluid;
        *///?} else {
        return fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
        //?}
    }

    /** The bucket item, or AIR. */
    public static Item bucket(Fluid fluid) {
        //? if >=26.4 {
        /*return BuiltInRegistries.ITEM.getValue(fluid.getBucket());
        *///?} else {
        return fluid.getBucket();
        //?}
    }
}
