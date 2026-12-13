package dev.golem.core.world;

import net.minecraft.world.item.ItemStack;

/**
 * An item whose crafting leftover depends on the stack consumed (1.7's {@code getContainerItem(ItemStack)}): a tool worn
 * one step further, a tank keeping what the recipe left in it. Every crafting remainder hook asks it, the loader's
 * per-stack one, which vanilla's recipes use, and {@link Compat#craftingRemainder}.
 */
public interface StackRemainder {

    /** What stays in the grid after one {@code consumed} (non-empty, not to be changed) is used, or empty for nothing. */
    ItemStack craftingRemainder(ItemStack consumed);
}
