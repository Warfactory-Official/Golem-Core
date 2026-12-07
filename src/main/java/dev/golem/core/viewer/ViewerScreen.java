package dev.golem.core.viewer;

import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * A screen that tells JEI, REI and EMI, each time they ask, what to keep clear, what takes a dragged ingredient, what
 * opens recipes on a click and whether its own text input has focus. Absolute GUI pixels. JEI takes recipe areas only
 * from {@code CompatContainerScreen}s and EMI none; text focus reaches the viewers only from Core's screen bases.
 */
public interface ViewerScreen {

    default void exclusionAreas(Areas out) {}

    default void dropTargets(DropTargets out) {}

    default void recipeAreas(RecipeAreas out) {}

    default boolean textFocused() {
        return false;
    }

    /** A viewer took the keyboard, for its own search field: the screen's text input gives up focus. */
    default void releaseTextFocus() {}

    @FunctionalInterface
    interface Areas {
        void add(int x, int y, int width, int height);
    }

    interface DropTargets {
        /** A target for a dragged item stack, such as a filter slot. */
        void item(int x, int y, int width, int height, Consumer<ItemStack> accept);

        /** A target for a dragged fluid, such as a tank's filter. */
        void fluid(int x, int y, int width, int height, Consumer<Fluid> accept);
    }

    @FunctionalInterface
    interface RecipeAreas {
        void add(int x, int y, int width, int height, ViewerType<?>... types);
    }
}
