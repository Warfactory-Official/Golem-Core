package dev.golem.core.client;

import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;

/** The client's copy of the server's tags. */
public final class ClientTags {

    private ClientTags() {}

    /**
     * Runs on the client once it has applied the tags a server sent it, on joining a world and after every
     * {@code /reload}, with the registries those tags are bound in. Caches built from tags are cleared here.
     */
    public static void onReceived(Consumer<RegistryAccess> handler) {
        //? if fabric {
        /*net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
            if (client) handler.accept(registries);
        });
        *///?} elif neoforge && >=26.1 {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.TagsUpdatedEvent.ClientPacketReceived event) ->
                        handler.accept(event.getRegistries()));
        //?} elif neoforge && >=1.21.11 {
        /*net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.TagsUpdatedEvent event) -> {
                    // A client update carries the client's own registry access.
                    if (event.getUpdateCause() == net.neoforged.neoforge.event.TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
                        handler.accept((RegistryAccess) event.getLookupProvider());
                    }
                });
        *///?} elif neoforge {
        /*net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.TagsUpdatedEvent event) -> {
                    if (event.getUpdateCause() == net.neoforged.neoforge.event.TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
                        handler.accept(event.getRegistryAccess());
                    }
                });
        *///?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TagsUpdatedEvent event) -> {
                    if (event.getUpdateCause() == net.minecraftforge.event.TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
                        handler.accept(event.getRegistryAccess());
                    }
                });
        *///?}
    }
}
