package dev.golem.core.client;

import dev.golem.core.hook.Hook;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Appends lines to an item's tooltip.
 *
 * <p>The callback's own arity changed with data components: from 1.20.5 fabric-api passes a tooltip
 * <em>context</em> and a display type alongside the stack, before that only the stack and a flag.
 * None of the extra arguments are needed to append a line, so the neutral hook takes the two things
 * every era agrees on.
 *
 * <p>Client-only: never call this from common initialization.
 */
public final class Tooltips {

    private Tooltips() {}

    /** A contribution to one item's tooltip. */
    @FunctionalInterface
    public interface Source {
        void addLines(ItemStack stack, List<Component> lines);
    }

    /** A contribution that also sees whether advanced tooltips are on; lines go to {@code out}. */
    @FunctionalInterface
    public interface SourceWithFlag {
        void addLines(ItemStack stack, TooltipFlag flag, Consumer<Component> out);
    }

    /**
     * Where a contribution lands among the item's own lines: before or after what {@code Item.appendHoverText}
     * adds, or at the very end (where loader events run, after attributes, durability and the like).
     */
    public enum Placement {
        BEFORE_ITEM,
        AFTER_ITEM,
        END
    }

    private static final Hook<SourceWithFlag> BEFORE_HOOK = Hook.notifying();
    private static final Hook<SourceWithFlag> AFTER_HOOK = Hook.notifying();

    /** Called by the placement mixin at {@code Item.appendHoverText}. */
    public static void beforeItem(ItemStack stack, TooltipFlag flag, Consumer<Component> out) {
        for (SourceWithFlag source : BEFORE_HOOK) source.addLines(stack, flag, out);
    }

    /** Called by the placement mixin after {@code Item.appendHoverText}. */
    public static void afterItem(ItemStack stack, TooltipFlag flag, Consumer<Component> out) {
        for (SourceWithFlag source : AFTER_HOOK) source.addLines(stack, flag, out);
    }

    /** Registers a flag-aware tooltip contributor for every item at {@code placement}. */
    public static void onItemTooltip(SourceWithFlag source, Placement placement) {
        switch (placement) {
            case BEFORE_ITEM -> BEFORE_HOOK.register(source);
            case AFTER_ITEM -> AFTER_HOOK.register(source);
            case END -> {
                //? if fabric && >=1.20.5 {
                /*net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
                        (stack, tooltipContext, tooltipType, lines) -> source.addLines(stack, tooltipType, lines::add));
                *///?} elif fabric {
                /*net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
                        (stack, flag, lines) -> source.addLines(stack, flag, lines::add));
                *///?} elif neoforge {
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                        (net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) ->
                                source.addLines(event.getItemStack(), event.getFlags(), event.getToolTip()::add));
                //?} elif forge {
                /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                        (net.minecraftforge.event.entity.player.ItemTooltipEvent event) ->
                                source.addLines(event.getItemStack(), event.getFlags(), event.getToolTip()::add));
                *///?}
            }
        }
    }

    /** Registers a tooltip contributor for every item. */
    public static void onItemTooltip(Source source) {
        //? if fabric && >=1.20.5 {
        /*net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
                (stack, tooltipContext, tooltipType, lines) -> source.addLines(stack, lines));
        *///?} elif fabric {
        /*net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
                (stack, tooltipContext, lines) -> source.addLines(stack, lines));
        *///?} elif neoforge {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) ->
                        source.addLines(event.getItemStack(), event.getToolTip()));
        //?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.ItemTooltipEvent event) ->
                        source.addLines(event.getItemStack(), event.getToolTip()));
        *///?}
    }
}
