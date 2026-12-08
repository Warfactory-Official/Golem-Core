package dev.golem.core.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Runs at the start of every rendered frame, before the game extracts or draws anything: a safe point for render work
 * between frames, such as drawing into offscreen textures. NeoForge before 26.1 fires {@code RenderFrameEvent.Pre}, Forge
 * the render tick's start; elsewhere {@code MixinFrameStart} calls {@link #fire} (from 26.1 NeoForge's event comes after
 * the GUI was extracted, which is too late). Client-only.
 */
public final class FrameStart {

    private static final List<Runnable> CALLBACKS = new CopyOnWriteArrayList<>();
    private static boolean installed;

    private FrameStart() {}

    public static void onFrameStart(Runnable callback) {
        CALLBACKS.add(callback);
        if (installed) return;
        installed = true;
        //? if neoforge && <26.1 {
        /*net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) -> fire());
        *///?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.RenderTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.START) fire();
                });
        *///?}
    }

    public static void fire() {
        for (Runnable callback : CALLBACKS) callback.run();
    }
}
