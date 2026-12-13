package dev.golem.core.world;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.jspecify.annotations.Nullable;

//? if >=1.20.5 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BlockItemStateProperties;
//?}

/**
 * Block-state properties an item stack carries, across the 1.20.5 component split: the {@code BLOCK_STATE}
 * component from 1.20.5, the {@code BlockStateTag} compound (string values) below it.
 *
 * <p>Unlike {@link dev.golem.core.data.CarriedState}, which keeps one boolean in the {@code BlockEntityTag}
 * below 1.21.1, this is the vanilla block-item state channel that {@code BlockItem} applies on placement.
 */
public final class ItemBlockStates {

    private ItemBlockStates() {}

    /** Replaces the carried properties with {@code property=value}. */
    public static <T extends Comparable<T>> void set(ItemStack stack, Property<T> property, T value) {
        //? if >=1.20.5 {
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(property, value));
        //?} else {
        /*var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString(property.getName(), property.getName(value));
        stack.getOrCreateTag().put("BlockStateTag", tag);
        *///?}
    }

    /** Replaces the carried properties with every property of {@code state}; a property-less state writes nothing. */
    public static void setAll(ItemStack stack, BlockState state) {
        if (state.getProperties().isEmpty()) return;
        //? if >=1.20.5 {
        var properties = new java.util.HashMap<String, String>();
        for (var property : state.getProperties()) properties.put(property.getName(), name(state, property));
        stack.set(DataComponents.BLOCK_STATE, new BlockItemStateProperties(properties));
        //?} else {
        /*var tag = new net.minecraft.nbt.CompoundTag();
        for (var property : state.getProperties()) tag.putString(property.getName(), name(state, property));
        stack.getOrCreateTag().put("BlockStateTag", tag);
        *///?}
    }

    /** The carried value of {@code property}, or null when the stack does not carry it. */
    public static <T extends Comparable<T>> @Nullable T get(ItemStack stack, Property<T> property) {
        //? if >=1.20.5 {
        return stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(property);
        //?} else {
        /*String value = raw(stack, property.getName());
        return value == null ? null : property.getValue(value).orElse(null);
        *///?}
    }

    /** The carried property named {@code name} as its serialized string, or null when absent. */
    public static @Nullable String raw(ItemStack stack, String name) {
        //? if >=1.20.5 {
        return stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).properties().get(name);
        //?} else {
        /*var tag = stack.getTagElement("BlockStateTag");
        return tag != null && tag.contains(name, 8) ? tag.getString(name) : null;
        *///?}
    }

    /** {@code state} with every carried property applied that the state's block defines. */
    public static BlockState apply(ItemStack stack, BlockState state) {
        //? if >=1.20.5 {
        return stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).apply(state);
        //?} else {
        /*var tag = stack.getTagElement("BlockStateTag");
        if (tag == null) return state;
        for (String name : tag.getAllKeys()) {
            var property = state.getBlock().getStateDefinition().getProperty(name);
            if (property != null) state = with(state, property, tag.getString(name));
        }
        return state;
        *///?}
    }

    /**
     * Item properties whose stacks carry {@code property=value} by default. Below 1.20.5 there is no default
     * component, and an absent tag already reads as the block's default state, so the properties are unchanged.
     */
    public static <T extends Comparable<T>> Item.Properties withDefault(Item.Properties properties, Property<T> property,
                                                                         T value) {
        //? if >=1.20.5 {
        return properties.component(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(property, value));
        //?} else {
        /*return properties;
        *///?}
    }

    private static <T extends Comparable<T>> String name(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    //? if <1.20.5 {
    /*private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
    }
    *///?}
}
