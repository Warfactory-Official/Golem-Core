package dev.golem.core.harness;

import com.mojang.blaze3d.platform.Window;
import dev.golem.core.GolemCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;

/**
 * Window policy for a harness client: never take focus, never grab the cursor, ignore the real keyboard and mouse (unless
 * {@code -Dgolem.harness.interactive=true}), never pause because focus is elsewhere, and sit minimized unless
 * {@code -Dgolem.harness.minimize=false}.
 *
 * <p>Rendering continues into the main render target while the window is iconified on every supported
 * version (the framebuffer-resize callback ignores a zero size, and 26.1 skips only the final blit),
 * so screenshots taken from the render target stay valid.
 */
final class HarnessWindow {

    private static boolean applied;
    static boolean autoUnpause = true;
    static boolean minimize = Harness.flag("minimize", true);
    static final boolean interactive = Harness.flag("interactive", false);

    private HarnessWindow() {}

    /** Called from the Window mixin between the default hints and window creation. */
    static void applyCreationHints() {
        if (Harness.port() <= 0) return;
        //? if >=26.3 {
        /*org.lwjgl.sdl.SDLHints.SDL_SetHint(org.lwjgl.sdl.SDLHints.SDL_HINT_WINDOW_ACTIVATE_WHEN_SHOWN, "0");
        *///?} else {
        org.lwjgl.glfw.GLFW.glfwWindowHint(org.lwjgl.glfw.GLFW.GLFW_FOCUSED, org.lwjgl.glfw.GLFW.GLFW_FALSE);
        org.lwjgl.glfw.GLFW.glfwWindowHint(org.lwjgl.glfw.GLFW.GLFW_FOCUS_ON_SHOW, org.lwjgl.glfw.GLFW.GLFW_FALSE);
        // Never visible: Windows replaces a visible window whose thread is busy loading with a ghost that takes focus.
        // Hidden, not minimized, until the constructor ends: it would read a 0x0 framebuffer.
        if (minimize) org.lwjgl.glfw.GLFW.glfwWindowHint(org.lwjgl.glfw.GLFW.GLFW_VISIBLE, org.lwjgl.glfw.GLFW.GLFW_FALSE);
        //?}
    }

    /** Called at the end of the Window constructor. A hidden SDL window keeps the request until vanilla shows it. */
    static void created(Window window) {
        if (minimize) setMinimized(handle(window), true);
    }

    /** True from the start of a harness client, so the input callbacks installed during boot are covered. */
    static boolean blockPhysicalInput() {
        return Harness.port() > 0 && !interactive;
    }

    /** True while the harness is active: MouseHandler.grabMouse is turned into a no-op. */
    static boolean blockMouseGrab() {
        return Harness.isActive();
    }

    static long handle(Minecraft minecraft) {
        return handle(minecraft.getWindow());
    }

    private static long handle(Window window) {
        //? if >=1.21.11 {
        return window.handle();
        //?} else {
        /*return window.getWindow();
        *///?}
    }

    static void tick(Minecraft minecraft) {
        if (!applied && minecraft.options != null && minecraft.getWindow() != null && shown(minecraft)) {
            applied = true;
            minecraft.options.pauseOnLostFocus = false;
            //? if <26.1 {
            /*// Vanilla assumes focus until the first focus event, and a window that never had it gets none.
            minecraft.setWindowActive(false);
            *///?}
            // SDL can still activate the window despite the creation hint; an unfocusable one never takes the keyboard.
            //? if >=26.3 {
            /*org.lwjgl.sdl.SDLVideo.SDL_SetWindowFocusable(handle(minecraft), false);
            *///?}
            //? if >=1.21.11 {
            // "minimized" would drop the loop to 10 fps for a client that is always minimized.
            minecraft.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.AFK);
            //?}
            if (minimize) setMinimized(minecraft, true);
            GolemCore.LOG.info("[harness] window policy applied (minimize={})", minimize);
        }
        if (autoUnpause && minecraft.screen instanceof PauseScreen && minecraft.level != null) {
            minecraft.setScreen(null);
        }
    }

    /** The creation flags of an SDL window: hidden, where vanilla would show it at once. */
    static long creationFlags(long flags) {
        //? if >=26.3 {
        /*if (Harness.port() > 0 && minimize) return flags | org.lwjgl.sdl.SDLVideo.SDL_WINDOW_HIDDEN;
        *///?}
        return flags;
    }

    /** 26.3+ creates the window hidden and shows it later, which would undo an earlier minimize. */
    static boolean shown(Minecraft minecraft) {
        //? if fabric && >=26.3 && <26.4 {
        /*// Vanilla never shows it here: it was visible from the start before creationFlags hid it.
        if (minimize) org.lwjgl.sdl.SDLVideo.SDL_ShowWindow(handle(minecraft));
        *///?}
        //? if >=26.3 {
        /*return (org.lwjgl.sdl.SDLVideo.SDL_GetWindowFlags(handle(minecraft)) & org.lwjgl.sdl.SDLVideo.SDL_WINDOW_HIDDEN) == 0;
        *///?} else {
        return true;
        //?}
    }

    static void setMinimized(Minecraft minecraft, boolean minimized) {
        setMinimized(handle(minecraft), minimized);
    }

    private static void setMinimized(long handle, boolean minimized) {
        //? if >=26.3 {
        /*if (minimized) org.lwjgl.sdl.SDLVideo.SDL_MinimizeWindow(handle);
        else org.lwjgl.sdl.SDLVideo.SDL_RestoreWindow(handle);
        *///?} else {
        if (minimized) org.lwjgl.glfw.GLFW.glfwIconifyWindow(handle);
        else org.lwjgl.glfw.GLFW.glfwRestoreWindow(handle);
        //?}
    }
}
