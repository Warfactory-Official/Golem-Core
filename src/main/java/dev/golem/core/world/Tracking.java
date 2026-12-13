package dev.golem.core.world;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Initial state sent when an observer starts tracking an entity. */
public final class Tracking {
    private Tracking() {
    }

    public static void onStart(BiConsumer<Entity, ServerPlayer> handler) {
        //? if fabric {
        /*net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents.START_TRACKING.register(handler::accept);
         *///?} elif neoforge {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking event) ->
                        handler.accept(event.getTarget(), (ServerPlayer) event.getEntity()));
        //?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.entity.player.PlayerEvent.StartTracking event) ->
                        handler.accept(event.getTarget(), (ServerPlayer) event.getEntity()));
        *///?}
    }

    /**
     * Calls {@code action} for every entity {@code player} currently has tracked (their client has been sent it).
     * 1.21.11 has {@code ChunkMap.forEachEntityTrackedBy}; before it each tracker's {@code seenBy} set is read, which
     * the access widener exposes.
     */
    public static void forEachTrackedBy(ServerPlayer player, Consumer<Entity> action) {
        var chunkMap = ((ServerLevel) player.level()).getChunkSource().chunkMap;
        //? if >=1.21.11 {
        chunkMap.forEachEntityTrackedBy(player, action);
        //?} else {
        /*for (var tracked : chunkMap.entityMap.values()) {
            if (tracked.seenBy.contains(player.connection)) action.accept(tracked.entity);
        }
        *///?}
    }
}
