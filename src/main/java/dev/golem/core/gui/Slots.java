package dev.golem.core.gui;

import net.minecraft.world.inventory.Slot;

/**
 * Places a menu slot where a screen laid it out. Vanilla's slot position is fixed at construction, but container
 * screens use it for drawing, hit testing and recipe viewers, so a screen whose layout is computed at run time moves
 * the real slots rather than drawing copies. Client side; the server never reads slot positions.
 */
public final class Slots {

    private Slots() {}

    /** {@code x, y} are relative to the screen's {@code leftPos, topPos}, as vanilla's slot coordinates are. */
    public static void move(Slot slot, int x, int y) {
        slot.x = x;
        slot.y = y;
    }
}
