package dev.golem.core.client;

import dev.golem.core.hook.Hook;

/**
 * The level renderer's lifetime: its GPU resources are released in {@code close} and rebuilt by {@code allChanged}
 * (resource reload, render-distance or graphics change), which later nodes name {@code invalidateCompiledGeometry}.
 */
public final class LevelRendererHooks {

    private LevelRendererHooks() {}

    private static final Hook<Runnable> CLOSE = Hook.notifying();
    private static final Hook<Runnable> ALL_CHANGED = Hook.notifying();

    /** Runs at the start of {@code LevelRenderer.close}. */
    public static void onClose(Runnable action) {
        CLOSE.register(action);
    }

    /** Runs at the end of {@code LevelRenderer.allChanged} (or {@code invalidateCompiledGeometry}). */
    public static void onAllChanged(Runnable action) {
        ALL_CHANGED.register(action);
    }

    /** Called by the level renderer mixin. */
    public static void closed() {
        for (Runnable action : CLOSE) action.run();
    }

    /** Called by the level renderer mixin. */
    public static void allChanged() {
        for (Runnable action : ALL_CHANGED) action.run();
    }
}
