package dev.golem.core.harness;

import com.mojang.blaze3d.platform.Window;

/** Public entry points for the harness mixins (mixin classes live in another package). */
public final class HarnessWindowHints {

    private HarnessWindowHints() {}

    public static void apply() {
        HarnessWindow.applyCreationHints();
    }

    public static boolean blockMouseGrab() {
        return HarnessWindow.blockMouseGrab();
    }

    /** Whether this is a harness client, already during boot. */
    public static boolean requested() {
        return Harness.port() > 0;
    }

    public static boolean blockPhysicalInput() {
        return HarnessWindow.blockPhysicalInput();
    }

    public static long creationFlags(long flags) {
        return HarnessWindow.creationFlags(flags);
    }

    public static void created(Window window) {
        HarnessWindow.created(window);
    }
}
