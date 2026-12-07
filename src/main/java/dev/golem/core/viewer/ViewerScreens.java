package dev.golem.core.viewer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;

/** Tells Core's viewer adapters when a {@link ViewerScreen} opens, for viewers that register per screen class. */
public final class ViewerScreens {

    private static final List<Consumer<Screen>> LISTENERS = new CopyOnWriteArrayList<>();

    private ViewerScreens() {}

    public static void onOpen(Consumer<Screen> listener) {
        LISTENERS.add(listener);
    }

    public static void opened(Screen screen) {
        if (!(screen instanceof ViewerScreen)) return;
        for (Consumer<Screen> listener : LISTENERS) listener.accept(screen);
    }
}
