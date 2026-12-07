package dev.golem.core.client;

import dev.golem.core.hook.Hook;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;

/**
 * Takes the use key from vanilla while a guard holds, as {@link AttackInput} does attack: each click runs the guard's
 * handler instead of using an item, block or entity, and a held key repeats nothing. Clicks are consumed before each
 * tick; NeoForge and Forge cancel {@code InteractionKeyMappingTriggered}, Fabric fails its client-side use callbacks.
 */
public final class UseInput {

    private record Capture(BooleanSupplier guard, Runnable click) {}

    private static final Hook<Capture> CAPTURES = Hook.notifying();
    private static boolean installed;
    private static long consumed;

    private UseInput() {}

    /** While {@code guard} answers {@code true}, a use click runs {@code click} and reaches nothing else. */
    public static void takeWhile(BooleanSupplier guard, Runnable click) {
        CAPTURES.register(new Capture(guard, click));
        install();
    }

    /** How many use clicks were taken from vanilla since the game started (the harness's positive signal). */
    public static long consumedClicks() {
        return consumed;
    }

    private static Capture active() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) return null;
        for (Capture capture : CAPTURES) {
            if (capture.guard().getAsBoolean()) return capture;
        }
        return null;
    }

    private static void beforeTick() {
        Capture capture = active();
        if (capture == null) return;
        while (Minecraft.getInstance().options.keyUse.consumeClick()) {
            consumed++;
            capture.click().run();
        }
    }

    private static void install() {
        if (installed) return;
        installed = true;
        ClientTicks.onStartTick(UseInput::beforeTick);
        //? if fabric {
        /*net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                level.isClientSide() && active() != null ? net.minecraft.world.InteractionResult.FAIL
                        : net.minecraft.world.InteractionResult.PASS);
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                level.isClientSide() && active() != null ? net.minecraft.world.InteractionResult.FAIL
                        : net.minecraft.world.InteractionResult.PASS);
        //? if >=1.21.11 {
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) ->
                level.isClientSide() && active() != null ? net.minecraft.world.InteractionResult.FAIL
                        : net.minecraft.world.InteractionResult.PASS);
        //?} else {
        /^net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) ->
                level.isClientSide() && active() != null
                        ? net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand))
                        : net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand)));
        ^///?}
        *///?} elif neoforge {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) -> {
                    if (event.isUseItem() && active() != null) {
                        event.setCanceled(true);
                        event.setSwingHand(false);
                    }
                });
        //?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) -> {
                    if (event.isUseItem() && active() != null) {
                        event.setCanceled(true);
                        event.setSwingHand(false);
                    }
                });
        *///?}
    }
}
