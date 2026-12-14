package dev.golem.core.client;

import dev.golem.core.hook.Hook;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;

/**
 * Rewrites the title-screen splash pool. Before 1.21.11 splashes are plain strings: a rewriter's components are
 * flattened back with {@code getString()}, so styling survives only as the text it renders to.
 */
public final class Splashes {

    private Splashes() {}

    private static final Hook<UnaryOperator<List<Component>>> POOLS = Hook.notifying();

    /**
     * Adds a pool rewriter. It receives the previous rewriter's list (vanilla's first), may return it unchanged,
     * and is asked on every splash pick, so it should cache by identity of its input.
     */
    public static void register(UnaryOperator<List<Component>> pool) {
        POOLS.register(pool);
    }

    //? if >=1.21.11 {
    /** Called by the splash mixin where vanilla reads its list. */
    public static List<Component> pool(List<Component> vanilla) {
        var pool = vanilla;
        for (var rewriter : POOLS) pool = rewriter.apply(pool);
        return pool;
    }
    //?} else {
    /*private static List<String> wrappedSource;
    private static List<Component> wrapped;
    private static List<Component> flatSource;
    private static List<String> flat;

    /^* Called by the splash mixin where vanilla reads its list. ^/
    public static synchronized List<String> pool(List<String> vanilla) {
        if (POOLS.isEmpty()) return vanilla;
        if (wrappedSource != vanilla) {
            wrappedSource = vanilla;
            wrapped = vanilla.stream().<Component>map(Component::literal).toList();
        }
        var pool = wrapped;
        for (var rewriter : POOLS) pool = rewriter.apply(pool);
        if (pool == wrapped) return vanilla;
        if (flatSource != pool) {
            flatSource = pool;
            flat = pool.stream().map(Component::getString).toList();
        }
        return flat;
    }
    *///?}
}
