package dev.golem.core.client;

import dev.golem.core.hook.Hook;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;

/**
 * Takes the mouse wheel away from the hotbar while a mod needs it in the world, such as a panel under the crosshair.
 * While a registered guard answers {@code true} and no screen is open, each wheel movement runs that guard's handler
 * with the vertical amount (positive up, in notches) and the hotbar does not change. NeoForge and Forge cancel
 * {@code MouseScrollingEvent}; Fabric has no such event, so {@code MixinMouseInput} asks {@link #scrolled}.
 */
public final class ScrollInput {

    private record Capture(BooleanSupplier guard, DoubleConsumer scroll) {}

    private static final Hook<Capture> CAPTURES = Hook.notifying();
    private static boolean installed;

    private ScrollInput() {}

    public static void takeWhile(BooleanSupplier guard, DoubleConsumer scroll) {
        CAPTURES.register(new Capture(guard, scroll));
        install();
    }

    /** Runs the active capture for a wheel movement; true when it took it. */
    public static boolean scrolled(double amount) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null || amount == 0) return false;
        for (Capture capture : CAPTURES) {
            if (capture.guard().getAsBoolean()) {
                capture.scroll().accept(amount);
                return true;
            }
        }
        return false;
    }

    private static void install() {
        if (installed) return;
        installed = true;
        //? if neoforge {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent event) -> {
                    if (scrolled(event.getScrollDeltaY())) event.setCanceled(true);
                });
        //?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.InputEvent.MouseScrollingEvent event) -> {
                    if (scrolled(event.getScrollDelta())) event.setCanceled(true);
                });
        *///?}
    }
}
