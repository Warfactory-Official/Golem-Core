package dev.golem.core.client;

import dev.golem.core.render.CompatBERProvider;
import dev.golem.core.render.CompatRenderState;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
//? if fabric && >=26.4 {
/*import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
*///?}
//? if neoforge && >=26.4 {
/*import dev.golem.core.platform.NeoForgeEntrypoint;
import java.util.LinkedHashMap;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
*///?}
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
//? if <1.21.2 {
/*import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
*///?}
//? if neoforge && <1.21.2 {
/*import net.minecraft.client.resources.model.ModelResourceLocation;
*///?}

/**
 * Menu screens and block-entity / entity renderers, declared once from a mod's client start-up and bound at each
 * loader's own moment: NeoForge's {@code RegisterMenuScreensEvent} and {@code EntityRenderersEvent.RegisterRenderers}
 * (on 26.4 the client registries' {@code RegisterEvent}, so declare from the mod constructor there), Forge's client
 * setup and {@code RegisterRenderers}, Fabric at once (its client entrypoints run after every registry is filled).
 * The declarations run inside that moment, so they may resolve registry objects ({@code .get()}).
 *
 * <pre>{@code
 * ClientRegistrations.screens(screens -> screens.register(MyMenus.FURNACE.get(), FurnaceScreen::new));
 * ClientRegistrations.renderers(renderers -> renderers.blockEntity(MyBlocks.FURNACE_BE.get(), FurnaceRenderer::new));
 * }</pre>
 */
public final class ClientRegistrations {

    private ClientRegistrations() {}

    /** Where screens are bound to menu types. */
    public interface Screens {
        <M extends AbstractContainerMenu, U extends AbstractContainerScreen<M>> void register(
                MenuType<M> menu, MenuScreens.ScreenConstructor<M, U> factory);
    }

    /** Where renderers are bound to block-entity and entity types. */
    public interface Renderers {
        <T extends BlockEntity, S extends CompatRenderState> void blockEntity(
                BlockEntityType<? extends T> type, CompatBERProvider<T, S> provider);

        <T extends Entity> void entity(EntityType<? extends T> type, EntityRendererProvider<T> provider);

        /**
         * Replaces another mod's renderer for {@code type}: wins over every {@link #entity} registration for it,
         * whichever mod registered first, on every loader. A mod registering through its loader directly, after
         * Golem's registrations, still wins over it.
         */
        <T extends Entity> void overrideEntity(EntityType<? extends T> type, EntityRendererProvider<T> provider);
    }

    /** Providers whose particles resolve their own sprites rather than a particle JSON texture list. */
    public interface ParticleFactories {
        <T extends ParticleOptions> void register(ParticleType<T> type, ParticleProvider<T> provider);
    }

    private static final List<Map.Entry<ModelLayerLocation, Supplier<LayerDefinition>>> MODEL_LAYERS =
            new CopyOnWriteArrayList<>();
    private static final List<Consumer<Screens>> SCREENS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Renderers>> RENDERERS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<ParticleFactories>> PARTICLES = new CopyOnWriteArrayList<>();
    private static boolean hooked;
    //? if neoforge && <1.21.2 {
    /*private static final Map<ResourceLocation, ModelResourceLocation> STANDALONE_ITEM_MODELS = new ConcurrentHashMap<>();
    private static boolean standaloneHooked;
    *///?} elif <1.21.2 {
    /*private static final Map<ResourceLocation, ResourceLocation> STANDALONE_ITEM_MODELS = new ConcurrentHashMap<>();
    private static boolean standaloneHooked;
    *///?}

    /** Declares screens; {@code declarations} runs at the loader's screen-registration moment. */
    public static void screens(Consumer<Screens> declarations) {
        //? if fabric && >=26.4 {
        /*// 26.4 keeps screens in a client registry, keyed by menu type.
        declarations.accept(new Screens() {
            @Override
            public <M extends AbstractContainerMenu, U extends AbstractContainerScreen<M>> void register(
                    MenuType<M> menu, MenuScreens.ScreenConstructor<M, U> factory) {
                Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(menu), factory);
            }
        });
        *///?} elif fabric {
        /*declarations.accept(MenuScreens::register);
        *///?} else {
        SCREENS.add(declarations);
        hook();
        //?}
    }

    /** Declares renderers; {@code declarations} runs at the loader's renderer-registration moment. */
    public static void renderers(Consumer<Renderers> declarations) {
        //? if fabric {
        /*declarations.accept(new Renderers() {
            @Override
            public <T extends BlockEntity, S extends CompatRenderState> void blockEntity(
                    BlockEntityType<? extends T> type, CompatBERProvider<T, S> provider) {
                //? if >=26.4 {
                /^Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type),
                        dev.golem.core.render.Renderers.toVanilla(provider));
                ^///?} else {
                net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry.register(type,
                        dev.golem.core.render.Renderers.toVanilla(provider));
                //?}
            }

            @Override
            public <T extends Entity> void entity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
                register(type, provider, false);
            }

            @Override
            public <T extends Entity> void overrideEntity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
                register(type, provider, true);
            }
        });
        *///?} else {
        RENDERERS.add(declarations);
        hook();
        //?}
    }

    //? if fabric {
    /*// Fabric binds a renderer when it is registered, in client entrypoint order, so the registry gets a provider that
    // picks an override, if any, when the renderer is built.
    private static final Map<EntityType<?>, EntityRendererProvider<?>> ENTITY_RENDERERS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<EntityType<?>, EntityRendererProvider<?>> ENTITY_OVERRIDES =
            new java.util.concurrent.ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    private static <T extends Entity> void register(EntityType<? extends T> type, EntityRendererProvider<T> provider,
                                                    boolean override) {
        boolean first = !ENTITY_OVERRIDES.containsKey(type) && !ENTITY_RENDERERS.containsKey(type);
        (override ? ENTITY_OVERRIDES : ENTITY_RENDERERS).put(type, provider);
        if (!first) return;
        EntityRendererProvider<T> chooser = context -> {
            EntityRendererProvider<?> chosen = ENTITY_OVERRIDES.getOrDefault(type, ENTITY_RENDERERS.get(type));
            return ((EntityRendererProvider<T>) chosen).create(context);
        };
        //? if >=26.4 {
        /^Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), chooser);
        ^///?} else {
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(type, chooser);
        //?}
    }
    *///?}

    /**
     * Binds a model layer to its definition at the loader's layer-registration moment; {@code definition} runs
     * once per model (re)bake.
     */
    public static void modelLayer(ModelLayerLocation layer, Supplier<LayerDefinition> definition) {
        //? if fabric && >=26.1 {
        /*net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(layer, definition::get);
         *///?} elif fabric {
        /*net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(layer, definition::get);
         *///?} else {
        MODEL_LAYERS.add(Map.entry(layer, definition));
        hook();
        //?}
    }

    /** Declares non-JSON particle providers at the loader's particle registration moment. */
    public static void particles(Consumer<ParticleFactories> declarations) {
        //? if fabric && >=26.1 {
        /*declarations.accept(net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance()::register);
         *///?} elif fabric {
        /*declarations.accept(net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()::register);
         *///?} else {
        PARTICLES.add(declarations);
        hook();
        //?}
    }

    /**
     * Makes {@code model} usable with {@link dev.golem.core.world.ItemModels#setModel} when no item is registered
     * under it. From 1.21.2 vanilla loads the item definition {@code assets/<ns>/items/<path>.json} itself; below it
     * the model {@code <ns>:item/<path>} is baked standalone at NeoForge's or Forge's
     * {@code ModelEvent.RegisterAdditional}, or by a Fabric model-loading plugin.
     */
    public static void standaloneItemModel(
            //? if >=1.21.11 {
            Identifier
            //?} else {
            /*ResourceLocation
            *///?}
            model) {
        //? if neoforge && <1.21.2 {
        /*STANDALONE_ITEM_MODELS.put(model, ModelResourceLocation.standalone(model.withPrefix("item/")));
        hookStandalone();
        *///?} elif <1.21.2 {
        /*STANDALONE_ITEM_MODELS.put(model, model.withPrefix("item/"));
        hookStandalone();
        *///?}
    }

    //? if forgelike && <1.21.2 {
    /*/^* The model {@link #standaloneItemModel} baked for {@code model}, or the missing model. ^/
    public static BakedModel bakedStandaloneItemModel(ModelManager models, ResourceLocation model) {
        var location = STANDALONE_ITEM_MODELS.get(model);
        return location == null ? models.getMissingModel() : models.getModel(location);
    }
    *///?} elif fabric && <1.21.2 {
    /*/^* The model {@link #standaloneItemModel} baked for {@code model}, or the missing model. ^/
    public static BakedModel bakedStandaloneItemModel(ModelManager models, ResourceLocation model) {
        var location = STANDALONE_ITEM_MODELS.get(model);
        var baked = location == null ? null
                : ((net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager) models).getModel(location);
        return baked == null ? models.getMissingModel() : baked;
    }
    *///?}

    //? if neoforge && <1.21.2 {
    /*private static synchronized void hookStandalone() {
        if (standaloneHooked) return;
        standaloneHooked = true;
        dev.golem.core.platform.NeoForgeEntrypoint.modBus().addListener(
                (net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) ->
                        STANDALONE_ITEM_MODELS.values().forEach(event::register));
    }
    *///?} elif forge {
    /*private static synchronized void hookStandalone() {
        if (standaloneHooked) return;
        standaloneHooked = true;
        dev.golem.core.platform.ForgeEntrypoint.modBus().addListener(
                (net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) ->
                        STANDALONE_ITEM_MODELS.values().forEach(event::register));
    }
    *///?} elif fabric && <1.21.2 {
    /*private static synchronized void hookStandalone() {
        if (standaloneHooked) return;
        standaloneHooked = true;
        net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.register(context ->
                context.addModels(STANDALONE_ITEM_MODELS.values()));
    }
    *///?}

    //? if neoforge && >=26.4 {
    /*private static Map<Identifier, BlockEntityRendererProvider<?, ?>> blockEntityRenderers;
    private static Map<Identifier, EntityRendererProvider<?>> entityRenderers;

    private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        // 26.4 keeps screens, particle providers and renderers in client registries filled by RegisterEvent.
        NeoForgeEntrypoint.modBus().addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            for (var layer : MODEL_LAYERS) event.registerLayerDefinition(layer.getKey(), layer.getValue());
        });
        NeoForgeEntrypoint.modBus().addListener((RegisterEvent event) -> {
            event.register(ClientRegistries.MENU_SCREEN, helper -> {
                for (Consumer<Screens> declarations : SCREENS) declarations.accept(new Screens() {
                    @Override
                    public <M extends AbstractContainerMenu, U extends AbstractContainerScreen<M>> void register(
                            MenuType<M> menu, MenuScreens.ScreenConstructor<M, U> factory) {
                        helper.register(BuiltInRegistries.MENU.getKey(menu), factory);
                    }
                });
            });
            event.register(ClientRegistries.PARTICLE_PROVIDER, helper -> {
                for (var declarations : PARTICLES) declarations.accept(new ParticleFactories() {
                    @Override
                    public <T extends ParticleOptions> void register(
                            ParticleType<T> type, ParticleProvider<T> provider) {
                        helper.register(BuiltInRegistries.PARTICLE_TYPE.getKey(type), provider);
                    }
                });
            });
            event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                    helper -> collectRenderers().forEach(helper::register));
            event.register(ClientRegistries.ENTITY_RENDERER, helper -> {
                collectRenderers();
                entityRenderers.forEach(helper::register);
            });
        });
    }

    /^* Runs the renderer declarations once for both registries; a type declared twice keeps its last renderer. ^/
    private static Map<Identifier, BlockEntityRendererProvider<?, ?>> collectRenderers() {
        if (blockEntityRenderers != null) return blockEntityRenderers;
        blockEntityRenderers = new LinkedHashMap<>();
        entityRenderers = new LinkedHashMap<>();
        Map<Identifier, EntityRendererProvider<?>> overrides = new LinkedHashMap<>();
        Renderers sink = new Renderers() {
            @Override
            public <T extends BlockEntity, S extends CompatRenderState> void blockEntity(
                    BlockEntityType<? extends T> type, CompatBERProvider<T, S> provider) {
                blockEntityRenderers.put(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type),
                        dev.golem.core.render.Renderers.toVanilla(provider));
            }

            @Override
            public <T extends Entity> void entity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
                entityRenderers.put(BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
            }

            @Override
            public <T extends Entity> void overrideEntity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
                overrides.put(BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
            }
        };
        for (Consumer<Renderers> declarations : RENDERERS) declarations.accept(sink);
        // Overrides win over every mod's own renderer.
        entityRenderers.putAll(overrides);
        return blockEntityRenderers;
    }
    *///?} elif neoforge {
    private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        var bus = dev.golem.core.platform.NeoForgeEntrypoint.modBus();
        bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            for (var layer : MODEL_LAYERS) event.registerLayerDefinition(layer.getKey(), layer.getValue());
        });
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) -> {
            for (Consumer<Screens> declarations : SCREENS) declarations.accept(event::register);
        });
        bus.addListener((net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) -> {
            for (var declarations : PARTICLES) declarations.accept(event::registerSpecial);
        });
        bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> {
            List<Runnable> overrides = new java.util.ArrayList<>();
            Renderers sink = new Renderers() {
                @Override
                public <T extends BlockEntity, S extends CompatRenderState> void blockEntity(
                        BlockEntityType<? extends T> type, CompatBERProvider<T, S> provider) {
                    event.registerBlockEntityRenderer(type, dev.golem.core.render.Renderers.toVanilla(provider));
                }

                @Override
                public <T extends Entity> void entity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
                    event.registerEntityRenderer(type, provider);
                }

                @Override
                public <T extends Entity> void overrideEntity(EntityType<? extends T> type,
                                                              EntityRendererProvider<T> provider) {
                    overrides.add(() -> event.registerEntityRenderer(type, provider));
                }
            };
            for (Consumer<Renderers> declarations : RENDERERS) declarations.accept(sink);
            // Last registration wins, so overrides go after every mod's own renderers.
            overrides.forEach(Runnable::run);
        });
    }
    //?} elif forge {
    /*private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        var bus = dev.golem.core.platform.ForgeEntrypoint.modBus();
        bus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            for (var layer : MODEL_LAYERS) event.registerLayerDefinition(layer.getKey(), layer.getValue());
        });
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            for (Consumer<Screens> declarations : SCREENS) declarations.accept(MenuScreens::register);
        }));
        bus.addListener((net.minecraftforge.client.event.RegisterParticleProvidersEvent event) -> {
            for (var declarations : PARTICLES) declarations.accept(event::registerSpecial);
        });
        bus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> {
            List<Runnable> overrides = new java.util.ArrayList<>();
            Renderers sink = new Renderers() {
                @Override
                public <T extends BlockEntity, S extends CompatRenderState> void blockEntity(
                        BlockEntityType<? extends T> type, CompatBERProvider<T, S> provider) {
                    event.registerBlockEntityRenderer(type, dev.golem.core.render.Renderers.toVanilla(provider));
                }

                @Override
                public <T extends Entity> void entity(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
                    event.registerEntityRenderer(type, provider);
                }

                @Override
                public <T extends Entity> void overrideEntity(EntityType<? extends T> type,
                                                              EntityRendererProvider<T> provider) {
                    overrides.add(() -> event.registerEntityRenderer(type, provider));
                }
            };
            for (Consumer<Renderers> declarations : RENDERERS) declarations.accept(sink);
            // Last registration wins, so overrides go after every mod's own renderers.
            overrides.forEach(Runnable::run);
        });
    }
    *///?}
}
