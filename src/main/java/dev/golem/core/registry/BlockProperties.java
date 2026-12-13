package dev.golem.core.registry;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Hook on the properties of every block a {@link DeferredRegister.Blocks} builds. Handlers run once the register's
 * own property chain is applied (including 26.1's {@code setId}) and before the block constructor reads them, so a
 * handler can still set values the constructor and the state cache copy, such as resistance and destroy time.
 * Below 26.1 properties carry no id; the handler is given the key the register is building.
 */
public final class BlockProperties {

    private static final List<BiConsumer<ResourceKey<Block>, BlockBehaviour.Properties>> HANDLERS =
            new CopyOnWriteArrayList<>();

    private BlockProperties() {}

    /** Registers a handler; call before the first block of the affected registers is built. */
    public static void onCreate(BiConsumer<ResourceKey<Block>, BlockBehaviour.Properties> handler) {
        HANDLERS.add(handler);
    }

    static BlockBehaviour.Properties created(ResourceKey<Block> key, BlockBehaviour.Properties properties) {
        for (var handler : HANDLERS) handler.accept(key, properties);
        return properties;
    }
}
