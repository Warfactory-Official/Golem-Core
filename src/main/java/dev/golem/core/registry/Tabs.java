package dev.golem.core.registry;

//? if neoforge {
import dev.golem.core.platform.NeoForgeEntrypoint;
//?}
//? if neoforge {
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
//?}

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import dev.golem.core.world.ItemStacks;

/**
 * Adds entries to a creative tab without naming the loader's event.
 *
 * <p>Vanilla makes {@code CreativeModeTab.Output} and {@code TabVisibility} protected, so tab contents
 * cannot be written from loader-neutral code at all: every consumer would need a per-loader lambda.
 * fabric-api's hook is also named differently in the 26.1 line ({@code ItemGroupEvents.modifyEntriesEvent}
 * below, {@code CreativeModeTabEvents.modifyOutputEvent} from 26.1); same event, same accept overloads.
 *
 * <p>{@link Entries} is the neutral seam: consumers accept stacks through it and never touch vanilla's
 * protected types.
 */
public final class Tabs {

    private Tabs() {}

    /** Somewhere to put items, without exposing vanilla's protected {@code Output}. */
    @FunctionalInterface
    public interface Entries {
        void accept(ItemStack stack);
    }

    /** Registers a callback that contributes entries to one tab. */
    public static void modifyEntries(ResourceKey<CreativeModeTab> tab, Consumer<Entries> contents) {
        //? if fabric && >=26.1 {
        /*net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(tab)
                .register(output -> contents.accept(output::accept));
        *///?} elif fabric {
        /*// Same event under its older name; the entries object exposes the same accept overloads.
        net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(tab)
                .register(output -> contents.accept(output::accept));
        *///?} elif neoforge {
        // Golem Core's own mod bus, the same one Tints subscribes to. The event is dispatched to every
        // container and carries the tab key, so listening from here reaches all tabs; only the
        // attribution differs, and nothing reads that.
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) -> {
                    if (event.getTabKey().equals(tab)) contents.accept(event::accept);
                });
        //?} elif forge {
        /*dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) -> {
                    if (event.getTabKey().equals(tab)) contents.accept(event::accept);
                });
        *///?}
    }

    /**
     * Registers a callback that inserts stacks right before the anchor stack in one tab (1.7 addons slotting
     * vanilla-tab entries at authored positions). Handles resolve when the tab builds, not here. Copies of the
     * stacks already in the tab are moved, not duplicated.
     */
    public static void insertBefore(ResourceKey<CreativeModeTab> tab, Supplier<ItemStack> anchor,
            Supplier<List<ItemStack>> stacks) {
        //? if neoforge {
        // Golem Core's own mod bus, the same one Tints subscribes to.
        NeoForgeEntrypoint.modBus().addListener(
                (BuildCreativeModeTabContentsEvent event) -> {
                    if (!event.getTabKey().equals(tab)) return;
                    ItemStack before = anchor.get();
                    for (ItemStack stack : stacks.get()) {
                        // The tab pre-populates spawn eggs and the like: take the existing copy out first,
                        // or the positional insert refuses the duplicate.
                        event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                        event.insertBefore(before, stack,
                                CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                    }
                });
        //?} elif fabric && >=26.1 {
        /*net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(tab)
                .register(output -> {
                    var moved = stacks.get();
                    removeCopies(output.getDisplayStacks(), moved);
                    removeCopies(output.getSearchTabStacks(), moved);
                    output.insertBefore(anchor.get(), moved);
                });
        *///?} elif forge {
        /*dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) -> {
                    if (!event.getTabKey().equals(tab)) return;
                    var entries = event.getEntries();
                    var before = anchor.get();
                    for (var stack : stacks.get()) {
                        entries.remove(stack);
                        entries.putBefore(before, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                    }
        });
        *///?} else {
        /*net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(tab)
                .register(output -> {
                    var moved = stacks.get();
                    removeCopies(output.getDisplayStacks(), moved);
                    removeCopies(output.getSearchTabStacks(), moved);
                    output.addBefore(anchor.get(), moved);
        });
        *///?}
    }

    /** A tab's entries: what it lists itself, and what the search tab lists from it. */
    public record Contents(List<ItemStack> display, List<ItemStack> search) {}

    /**
     * The entries {@code tab} lists for {@code parameters}, built the way the tab builds them (its own generator, then
     * every loader contents event) but without replacing what the tab last built. Unlike the tab's own contents this
     * also works on a dedicated server, where creative tabs never build.
     */
    public static Contents snapshot(CreativeModeTab tab, CreativeModeTab.ItemDisplayParameters parameters) {
        CreativeModeTab.DisplayItemsGenerator generator = tab.getType() == CreativeModeTab.Type.SEARCH ? Tabs::search
                : ((dev.golem.core.mixin.CreativeModeTabAccess) tab).golem$displayItemsGenerator();
        var output = new Snapshot(tab, parameters.enabledFeatures());
        //? if neoforge && >=26.1 {
        net.neoforged.neoforge.event.EventHooks.onCreativeModeTabBuildContents(tab, generator, parameters, output);
        //?} elif neoforge {
        /*net.neoforged.neoforge.event.EventHooks.onCreativeModeTabBuildContents(tab, key(tab), generator, parameters,
                output);
        *///?} elif forge {
        /*net.minecraftforge.common.ForgeHooks.onCreativeModeTabBuildContents(tab, key(tab), generator, parameters, output);
        *///?} else {
        /*generator.accept(parameters, output);
        fabricEvents(tab, parameters, output);
        *///?}
        return new Contents(List.copyOf(output.display), List.copyOf(output.search));
    }

    /** Vanilla's search tab generator over fresh snapshots; vanilla's reads what each tab last built. */
    private static void search(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        //? if >=1.20.5 {
        var stacks = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndComponentsSet();
        //?} else {
        /*var stacks = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndTagSet();
        *///?}
        for (var other : net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB) {
            if (other.getType() != CreativeModeTab.Type.SEARCH) stacks.addAll(snapshot(other, parameters).search());
        }
        output.acceptAll(stacks);
    }

    // fabric-api runs its events from a mixin at the end of buildContents, on what the generator built; these are that
    // mixin's steps.
    //? if fabric && >=26.1 {
    /*private static void fabricEvents(CreativeModeTab tab, CreativeModeTab.ItemDisplayParameters parameters,
                                     Snapshot output) {
        var key = key(tab);
        if (tab.isAlignedRight() && key != net.minecraft.world.item.CreativeModeTabs.OP_BLOCKS) return;
        var display = new java.util.LinkedList<>(output.display);
        var search = new java.util.LinkedList<>(output.search);
        var entries = new net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTabOutput(parameters, display, search);
        if (key != net.minecraft.world.item.CreativeModeTabs.OP_BLOCKS || parameters.hasPermissions()) {
            net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(key).invoker()
                    .modifyOutput(entries);
            net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.MODIFY_OUTPUT_ALL.invoker()
                    .modifyOutput(tab, entries);
        }
        output.replace(display, search);
    }
    *///?} elif fabric {
    /*private static void fabricEvents(CreativeModeTab tab, CreativeModeTab.ItemDisplayParameters parameters,
                                     Snapshot output) {
        var key = key(tab);
        if (tab.isAlignedRight() && key != net.minecraft.world.item.CreativeModeTabs.OP_BLOCKS) return;
        var display = new java.util.LinkedList<>(output.display);
        var search = new java.util.LinkedList<>(output.search);
        var entries = new net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroupEntries(parameters, display, search);
        boolean permitted = key != net.minecraft.world.item.CreativeModeTabs.OP_BLOCKS || parameters.hasPermissions();
        // Before 1.20.5 the tab's own event ran without the operator check.
        //? if >=1.20.5 {
        if (permitted) {
            net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(key).invoker().modifyEntries(entries);
        }
        //?} else {
        /^net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(key).invoker().modifyEntries(entries);
        ^///?}
        if (permitted) {
            net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.MODIFY_ENTRIES_ALL.invoker().modifyEntries(tab, entries);
        }
        output.replace(display, search);
    }
    *///?}

    private static ResourceKey<CreativeModeTab> key(CreativeModeTab tab) {
        return net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey(tab).orElseThrow();
    }

    /** Vanilla's {@code ItemDisplayBuilder}, which is private. */
    private static final class Snapshot implements CreativeModeTab.Output {
        //? if >=1.20.5 {
        final java.util.Set<ItemStack> display = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndComponentsSet();
        final java.util.Set<ItemStack> search = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndComponentsSet();
        //?} else {
        /*final java.util.Set<ItemStack> display = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndTagSet();
        final java.util.Set<ItemStack> search = net.minecraft.world.item.ItemStackLinkedSet.createTypeAndTagSet();
        *///?}
        private final CreativeModeTab tab;
        private final net.minecraft.world.flag.FeatureFlagSet features;

        Snapshot(CreativeModeTab tab, net.minecraft.world.flag.FeatureFlagSet features) {
            this.tab = tab;
            this.features = features;
        }

        void replace(List<ItemStack> display, List<ItemStack> search) {
            this.display.clear();
            this.display.addAll(display);
            this.search.clear();
            this.search.addAll(search);
        }

        @Override
        public void accept(ItemStack stack, CreativeModeTab.TabVisibility visibility) {
            if (stack.getCount() != 1) throw new IllegalArgumentException("Stack size must be exactly 1");
            if (display.contains(stack) && visibility != CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY) {
                throw new IllegalStateException("Accidentally adding the same item stack twice "
                        + stack.getDisplayName().getString() + " to a Creative Mode Tab: " + tab.getDisplayName().getString());
            }
            if (!stack.getItem().isEnabled(features)) return;
            switch (visibility) {
                case PARENT_AND_SEARCH_TABS -> {
                    display.add(stack);
                    search.add(stack);
                }
                case PARENT_TAB_ONLY -> display.add(stack);
                case SEARCH_TAB_ONLY -> search.add(stack);
            }
        }
    }

    private static void removeCopies(List<ItemStack> entries, List<ItemStack> moved) {
        for (var iterator = entries.iterator(); iterator.hasNext(); ) {
            var entry = iterator.next();
            for (var stack : moved)
                if (ItemStacks.sameItemAndData(entry, stack)) {
                    iterator.remove();
                    break;
                }
        }
    }
}
