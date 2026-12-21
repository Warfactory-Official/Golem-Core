package dev.golem.core.platform;

import dev.golem.core.client.UnbakedModels;
import dev.golem.core.net.Configurations;
import dev.golem.core.profiler.ProfilerCommands;
//? if neoforge {
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
//?}

//? if neoforge {
import dev.golem.core.GolemCore;
import dev.golem.core.registry.ComponentPatches;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(GolemCore.MOD_ID)
public class NeoForgeEntrypoint {

    /**
     * Golem Core's own mod event bus. Kept because some of what this library emulates is delivered by
     * NeoForge as a mod-bus event rather than a callable registry (item colours, for one) and the
     * emulation has to be able to subscribe from shared code that knows nothing about buses.
     */
    private static IEventBus modBus;

    public NeoForgeEntrypoint(IEventBus modBus) {
        NeoForgeEntrypoint.modBus = modBus;
        GolemCore.LOG.info("Golem Core loaded on {} for MC {}", GolemCore.loader(), GolemCore.MC_VERSION);
        dev.golem.core.registry.RegistryDump.install(); // dev only: GOLEM_REGISTRY_DUMP=<file>
        dev.golem.core.world.Physics.init();
        dev.golem.core.world.RecipeTables.init();
        dev.golem.core.world.LootCounts.init();
        dev.golem.core.world.Regions.init();
        dev.golem.core.world.ShieldDecorations.init();
        dev.golem.core.data.DataFiles.init();
        ProfilerCommands.init();
        if (Platform.isClient()) ProfilerCommands.initClient();
        if (Platform.isClient()) UnbakedModels.initialize();
        if (Platform.isClient()) dev.golem.core.client.WornModels.install();
        if (Platform.isClient()) dev.golem.core.data.DataFiles.initClient();
        if (Platform.isClient()) dev.golem.core.world.RecipeTables.initClient();
        // The GUI scene renderer must be registered before the game renderer builds its PiP list.
        if (Platform.isClient()) dev.golem.core.gui.GuiScenes.bootstrap();
        // Every Golem-based mod's registers and payloads, filled once by Golem Core (see ModEntries).
        modBus.addListener(NeoForgeEntrypoint::fillRegistry);
        modBus.addListener(dev.golem.core.net.GolemNetwork::flushRegistrations);
        modBus.addListener(NeoForgeEntrypoint::modifyComponents);
        //? if >=1.20.5 {
        modBus.addListener(Configurations::registerTasks);
        //?}
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(ModEntries::runRegistered));
    }

    private static void fillRegistry(net.neoforged.neoforge.registries.RegisterEvent event) {
        dev.golem.core.registry.DeferredRegister.flushRegistry(event.getRegistryKey(),
                new dev.golem.core.registry.RegistrationSink() {
            @Override
            @SuppressWarnings({"unchecked", "rawtypes"})
            public void accept(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<?>> registryKey,
                    net.minecraft.resources.ResourceKey<?> entryKey, java.util.function.Supplier<?> value) {
                event.register((net.minecraft.resources.ResourceKey) registryKey, dev.golem.core.Ids.keyId(entryKey),
                        (java.util.function.Supplier) value);
            }

            //? if >=26.4 {
            /*@Override
            public void alias(net.minecraft.resources.ResourceKey<?> from, net.minecraft.resources.ResourceKey<?> to) {
                event.getRegistry().addAlias(dev.golem.core.Ids.keyId(from), dev.golem.core.Ids.keyId(to));
            }
            *///?}
        });
    }

    /** Applies queued {@link ComponentPatches} when the loader builds item components. */
    private static void modifyComponents(
            ModifyDefaultComponentsEvent event) {
        for (var patch : ComponentPatches.all()) {
            //? if >=26.1 {
            event.modify(patch.getKey().get(), (components, context, item) -> patch.getValue().accept(components));
            //?} else {
            /*event.modify(patch.getKey().get(), patchBuilder -> {
                DataComponentMap.Builder builder = DataComponentMap.builder();
                patch.getValue().accept(builder);
                DataComponentMap built = builder.build();
                for (var type : built.keySet()) copyComponent(built, patchBuilder, type);
            });
            *///?}
        }
    }

    //? if >=26.1 {
    //?} else {
    /*// Copies one set entry into a patch builder (1.21.1 takes patches, not maps);
    // set-only, which is all a default-component patch needs.
    private static <T> void copyComponent(DataComponentMap map,
            DataComponentPatch.Builder builder,
            DataComponentType<T> type) {
        T value = map.get(type);
        if (value != null) builder.set(type, value);
    }
    *///?}

    /** @throws IllegalStateException if called before the mod is constructed. */
    public static IEventBus modBus() {
        if (modBus == null) throw new IllegalStateException("Golem Core's mod bus is not available yet");
        return modBus;
    }
}
//?}
