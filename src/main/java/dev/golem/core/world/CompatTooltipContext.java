package dev.golem.core.world;

import java.util.AbstractList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

/**
 * Version-neutral tooltip context.
 *
 * <p>The vanilla context changed from a nullable {@code Level} to {@code Item.TooltipContext}; no
 * stable context data is shared by all supported versions yet, so this marker keeps consumer tooltip
 * overrides source-stable while leaving room for an API-once context later.
 */
public final class CompatTooltipContext {
    static final CompatTooltipContext INSTANCE = new CompatTooltipContext();

    private CompatTooltipContext() {
    }

    /** An add-only list that hands each line to {@code sink}, for the list-shaped tooltip hooks over 1.21.11's consumer. */
    static List<Component> sink(Consumer<Component> sink) {
        return new AbstractList<>() {
            @Override public Component get(int index) { throw new UnsupportedOperationException(); }
            @Override public int size() { return 0; }
            @Override public void add(int index, Component component) { sink.accept(component); }
        };
    }
}
