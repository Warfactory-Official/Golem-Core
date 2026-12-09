package dev.golem.core.client;

import dev.golem.core.render.CompatBERProvider;
import dev.golem.core.render.CompatRenderState;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
import java.util.Map;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.RegisterEvent;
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
    }

    /** Providers whose particles resolve their own sprites rather than a particle JSON texture list. */
    public interface ParticleFactories {
        <T extends ParticleOptions> void register(ParticleType<T> type, ParticleProvider<T> provider);
    }

    private static final List<Consumer<Screens>> SCREENS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<Renderers>> RENDERERS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<ParticleFactories>> PARTICLES = new CopyOnWriteArrayList<>();
    private static boolean hooked;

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
                //? if >=26.4 {
                /^Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
                ^///?} else {
                net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(type, provider);
                //?}
            }
        });
        *///?} else {
        RENDERERS.add(declarations);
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

    //? if neoforge && >=26.4 {
    /*private static Map<Identifier, BlockEntityRendererProvider<?, ?>> blockEntityRenderers;
    private static Map<Identifier, EntityRendererProvider<?>> entityRenderers;

    private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        // 26.4 keeps screens, particle providers and renderers in client registries filled by RegisterEvent.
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
        };
        for (Consumer<Renderers> declarations : RENDERERS) declarations.accept(sink);
        return blockEntityRenderers;
    }
    *///?} elif neoforge {
    private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        var bus = dev.golem.core.platform.NeoForgeEntrypoint.modBus();
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) -> {
            for (Consumer<Screens> declarations : SCREENS) declarations.accept(event::register);
        });
        bus.addListener((net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) -> {
            for (var declarations : PARTICLES) declarations.accept(event::registerSpecial);
        });
        bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> {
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
            };
            for (Consumer<Renderers> declarations : RENDERERS) declarations.accept(sink);
        });
    }
    //?} elif forge {
    /*private static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        var bus = dev.golem.core.platform.ForgeEntrypoint.modBus();
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            for (Consumer<Screens> declarations : SCREENS) declarations.accept(MenuScreens::register);
        }));
        bus.addListener((net.minecraftforge.client.event.RegisterParticleProvidersEvent event) -> {
            for (var declarations : PARTICLES) declarations.accept(event::registerSpecial);
        });
        bus.addListener((net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> {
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
            };
            for (Consumer<Renderers> declarations : RENDERERS) declarations.accept(sink);
        });
    }
    *///?}
}
