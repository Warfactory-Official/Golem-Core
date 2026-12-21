package dev.golem.core.world;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;

//? if <26.4 {
import net.minecraft.world.level.block.SoundType;
//?}

/**
 * Vanilla's door and trapdoor blocks, and the {@link BlockSetType} they take, spelled once.
 *
 * <p>1.20.1 orders the door constructors {@code (Properties, BlockSetType)} and its
 * {@link BlockSetType} record has eleven components; 1.21.1 and 26.1 order them
 * {@code (BlockSetType, Properties)} and add the wind-charge, arrow-button and pressure-plate
 * sensitivity components. A mod that only wants "a metal door that plays this sound" states that here
 * and gets the same block on every node.
 */
public final class BlockSets {

    private BlockSets() {}

    /**
     * A hand-openable block set with the given sound type and door/trapdoor sounds. The pressure-plate
     * and button sounds are vanilla's metal ones, since no HBM plate or button is built on it. From 26.4
     * the sound type is a sound-set key and the set has no name or registry, so {@code name} goes unused.
     */
    //? if >=26.4 {
    /*public static BlockSetType type(String name, net.minecraft.resources.ResourceKey<net.minecraft.world.level.block.sounds.BlockSoundSet> soundType,
                                    SoundEvent doorClose, SoundEvent doorOpen,
                                    SoundEvent trapdoorClose, SoundEvent trapdoorOpen) {
        return new BlockSetType(true, true, true, BlockSetType.PressurePlateSensitivity.EVERYTHING,
                soundType, doorClose, doorOpen, trapdoorClose, trapdoorOpen,
                SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
                SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON);
    }
    *///?} else {
    public static BlockSetType type(String name, SoundType soundType,
                                    SoundEvent doorClose, SoundEvent doorOpen,
                                    SoundEvent trapdoorClose, SoundEvent trapdoorOpen) {
        // Registered so the block codecs' by-name lookup can find it, as vanilla does for its own sets.
        //? if >=1.21.1 {
        return BlockSetType.register(new BlockSetType(name, true, true, true,
                BlockSetType.PressurePlateSensitivity.EVERYTHING,
                soundType, doorClose, doorOpen, trapdoorClose, trapdoorOpen,
                SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
                SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));
        //?} else {
        /*return BlockSetType.register(new BlockSetType(name, true, soundType, doorClose, doorOpen, trapdoorClose, trapdoorOpen,
                SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
                SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));
        *///?}
    }
    //?}

    /** A plain vanilla two-block door of the given set. */
    public static DoorBlock door(BlockSetType type, BlockBehaviour.Properties properties) {
        //? if >=1.21.1 {
        return new DoorBlock(type, properties);
        //?} else {
        /*return new DoorBlock(properties, type);
        *///?}
    }

    /** A plain vanilla trapdoor of the given set. */
    public static TrapDoorBlock trapdoor(BlockSetType type, BlockBehaviour.Properties properties) {
        //? if >=1.21.1 {
        return new TrapDoorBlock(type, properties);
        //?} else {
        /*return new TrapDoorBlock(properties, type);
        *///?}
    }

    /**
     * A vanilla glass-like block: transparent, full-brightness, skylight passing through, hidden faces against
     * the same block. 1.21.1 and 26.1 have {@code TransparentBlock}; 1.20.1 has no such class and its
     * {@code GlassBlock} carries the same visual shape, shade and skylight behavior.
     */
    public static net.minecraft.world.level.block.Block transparent(BlockBehaviour.Properties properties) {
        //? if >=1.21.1 {
        return new net.minecraft.world.level.block.TransparentBlock(properties);
        //?} else {
        /*return new net.minecraft.world.level.block.GlassBlock(properties);
        *///?}
    }

    /** Properties copied from {@code block}, every setting included: {@code ofFullCopy} from 1.20.5, {@code copy} before. */
    public static BlockBehaviour.Properties copyOf(BlockBehaviour block) {
        //? if >=1.21.1 {
        return BlockBehaviour.Properties.ofFullCopy(block);
        //?} else {
        /*return BlockBehaviour.Properties.copy(block);
        *///?}
    }
}
