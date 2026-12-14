package dev.golem.core.world;

import dev.golem.core.hook.Hook;
import net.minecraft.world.item.ItemStack;

/**
 * Notification for a stack being written over another through a slot setter: {@code Inventory.setItem} (plus
 * {@code setSelectedItem} from 1.21.11) and the {@code setItemSlot} of players, mobs and armor stands (through
 * {@code EntityEquipment.set} from 1.21.11). Inventory's own pickup, removal, pick-block and {@code dropAll} paths
 * write its lists directly and are not reported, nor are in-place count changes.
 */
public final class Equipment {

    /** A slot is about to hold {@code replacement} where {@code previous} is now; listeners may read both. */
    @FunctionalInterface
    public interface Replacement {
        void replaced(ItemStack previous, ItemStack replacement);
    }

    private static final Hook<Replacement> REPLACED = Hook.notifying();

    private Equipment() {}

    /** Registers a listener, called before the write happens. */
    public static void onReplace(Replacement handler) {
        REPLACED.register(handler);
    }

    /** Called from the slot writers' heads. */
    public static void replaced(ItemStack previous, ItemStack replacement) {
        for (var handler : REPLACED.listeners()) handler.replaced(previous, replacement);
    }
}
