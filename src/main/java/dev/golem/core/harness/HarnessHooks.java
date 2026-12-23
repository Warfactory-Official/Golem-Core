package dev.golem.core.harness;

import java.util.function.IntPredicate;

/**
 * Keys and mouse buttons the test harness holds. Its presses go through vanilla's handlers, which a physical poll never
 * sees, so the physical polls in {@code KeyMappings} and {@code MouseInput} ask here too. Ships in release jars, where
 * nothing installs a source and both answer false; the harness itself is stripped from them.
 */
public final class HarnessHooks {

    private static IntPredicate keys = key -> false;
    private static IntPredicate buttons = button -> false;
    private static boolean synthetic;

    private HarnessHooks() {}

    static void install(IntPredicate heldKeys, IntPredicate heldButtons, boolean only) {
        keys = heldKeys;
        buttons = heldButtons;
        synthetic = only;
    }

    /** Whether the harness is the only input, so a physical poll must not be asked at all. */
    public static boolean synthetic() {
        return synthetic;
    }

    public static boolean keyHeld(int glfwKey) {
        return keys.test(glfwKey);
    }

    public static boolean mouseHeld(int button) {
        return buttons.test(button);
    }
}
