package dev.golem.core.world;

import dev.golem.core.hook.Hook;
import net.minecraft.world.item.ItemStack;

/**
 * Notification for a stack being written over another in an inventory or equipment slot, on every loader and version.
 *
 * <p>26.1 moved equipment into {@code EntityEquipment}, which {@code Inventory} writes through; before 26.1 the
 * inventory's lists are written directly and only {@code Inventory.setItem} and {@code Player.setItemSlot} cover a
 * player. Mobs' and armor stands' slots are only reported from 26.1.
 */
public final class Equipment {

    /** A slot is about to hold {@code replacement} where {@code previous} is now; listeners may read both. */
    @FunctionalInterface
    public interface Replacement {
        void replaced(ItemStack previous, ItemStack replacement);
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    /** Every listener, in phase order; register through {@link #onReplace} or directly, with a phase. */
    public static final Hook<Replacement> REPLACED = Hook.notifying();

    private Equipment() {}

    /** Registers a listener, called before the write happens. */
    public static void onReplace(Replacement handler) {
        REPLACED.register(handler);
    }

    /** Called from the slot writers' heads. */
    public static void replaced(ItemStack previous, ItemStack replacement) {
        for (var handler : REPLACED) handler.replaced(previous, replacement);
    }
}
