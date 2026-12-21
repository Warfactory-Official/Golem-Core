package dev.golem.core.world;

import dev.golem.core.hook.Hook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * Notification for {@code ServerLevel.updateNeighborsAt} and {@code updateNeighborsAtExceptFromFacing}, the same on
 * every version.
 *
 * <p>26.1 added a redstone {@code Orientation} parameter and a {@code CollectingNeighborUpdater}; the notification
 * does not carry it. Loaders may cancel the update after the request ({@code NeighborNotifyEvent}); a listener that
 * must see every changed position takes the request, one that reacts to the actual update takes the dispatch.
 */
public final class NeighborUpdates {

    /** {@code dispatched} is false when the update is requested, true when it is handed to the neighbor updater. */
    @FunctionalInterface
    public interface Listener {
        void updated(ServerLevel level, BlockPos pos, @Nullable Direction excluded, boolean dispatched);
    }

    //movblock: DO NOT CHANGE - ASK ME FIRST
    /** Every listener, in phase order; register through {@link #register} or directly, with a phase. */
    public static final Hook<Listener> LISTENERS = Hook.notifying();

    private NeighborUpdates() {}

    public static void register(Listener listener) {
        LISTENERS.register(listener);
    }

    /** Called from the update methods; {@code excluded} is null for an update of every face. */
    public static void fire(ServerLevel level, BlockPos pos, @Nullable Direction excluded, boolean dispatched) {
        for (var listener : LISTENERS) listener.updated(level, pos, excluded, dispatched);
    }
}
