package dev.golem.core.world;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** A menu slot with 26.4's section (its screen group and keyboard order); nodes before 26.4 ignore it. */
public class CompatSlot extends Slot {

    /** 26.4's {@code Slot.Section}, constant for constant. */
    public enum Section { EQUIPMENT, CONTAINER, INPUT, SECOND_INPUT, FUEL, RESULT, INVENTORY, HOTBAR, DESTROY_ITEM }

    public CompatSlot(Container container, int index, int x, int y, Section section) {
        //? if >=26.4 {
        /*super(container, index, x, y, Slot.Section.valueOf(section.name()));
        *///?} else {
        super(container, index, x, y);
        //?}
    }
}
