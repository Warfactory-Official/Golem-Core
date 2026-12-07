package dev.golem.core.rei;

//? if rei {
import dev.architectury.fluid.FluidStack;
import dev.golem.core.viewer.ViewerPlugins;
import dev.golem.core.viewer.ViewerScreen;
import dev.golem.core.viewer.ViewerScreens;
import dev.golem.core.viewer.ViewerType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.gui.drag.DraggableStackVisitor;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.screen.ClickArea;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZonesProvider;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * Core's own REI plugin: it asks the open screen, if it is a {@link ViewerScreen}, for exclusion zones, drag targets
 * and recipe areas, and feeds REI the {@link ViewerPlugins} through one {@link ReiClientPlugin} each. REI keys click areas by exact screen class, so each class registers the first time one opens.
 * Found by its annotation on NeoForge and Forge and by the {@code rei_client} entrypoint on Fabric.
 */
//? if neoforge || forge {
@me.shedaniel.rei.forge.REIPluginClient
//?}
public final class ScreensReiPlugin implements REIClientPlugin {

    private static final Set<Class<?>> CLICK_AREAS = ConcurrentHashMap.newKeySet();
    private static boolean listening;
    private List<ReiClientPlugin> delegates;

    private List<ReiClientPlugin> delegates() {
        if (delegates == null) {
            delegates = new ArrayList<>();
            for (var plugin : ViewerPlugins.all()) delegates.add(new ReiClientPlugin(plugin, subtypes -> {}) {});
        }
        return delegates;
    }

    @Override
    public void registerCategories(me.shedaniel.rei.api.client.registry.category.CategoryRegistry registry) {
        for (ReiClientPlugin d : delegates()) d.registerCategories(registry);
    }

    @Override
    public void registerDisplays(me.shedaniel.rei.api.client.registry.display.DisplayRegistry registry) {
        for (ReiClientPlugin d : delegates()) d.registerDisplays(registry);
    }

    @Override
    public void registerEntries(me.shedaniel.rei.api.client.registry.entry.EntryRegistry registry) {
        for (ReiClientPlugin d : delegates()) d.registerEntries(registry);
    }

    @Override
    public void registerBasicEntryFiltering(me.shedaniel.rei.api.client.entry.filtering.base.BasicFilteringRule<?> rule) {
        for (ReiClientPlugin d : delegates()) d.registerBasicEntryFiltering(rule);
    }

    @Override
    public void registerTransferHandlers(me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry registry) {
        for (ReiClientPlugin d : delegates()) d.registerTransferHandlers(registry);
    }

    @Override
    public void registerScreens(ScreenRegistry registry) {
        for (ReiClientPlugin d : delegates()) d.registerScreens(registry);
        CLICK_AREAS.clear();
        if (!listening) {
            listening = true;
            ViewerScreens.onOpen(screen -> clickAreas(ScreenRegistry.getInstance(), screen));
            registerHarnessQuery();
        }
        // A reload drops every click area, so a screen open through it registers again here.
        if (Minecraft.getInstance().screen instanceof ViewerScreen) clickAreas(registry, Minecraft.getInstance().screen);
        registry.exclusionZones().register(Screen.class, (ExclusionZonesProvider<Screen>) screen -> {
            if (!(screen instanceof ViewerScreen viewer)) return List.of();
            List<Rectangle> out = new ArrayList<>();
            viewer.exclusionAreas((x, y, width, height) -> out.add(new Rectangle(x, y, width, height)));
            return out;
        });
        registry.registerDraggableStackVisitor(new DraggableStackVisitor<Screen>() {
            @Override
            public <R extends Screen> boolean isHandingScreen(R screen) {
                return screen instanceof ViewerScreen;
            }

            @Override
            public Stream<BoundsProvider> getDraggableAcceptingBounds(DraggingContext<Screen> context, DraggableStack stack) {
                List<Rectangle> out = new ArrayList<>();
                targets(context.getScreen(), stack.getStack(), (area, drop) -> out.add(area));
                return out.stream().map(DraggableStackVisitor.BoundsProvider::ofRectangle);
            }

            @Override
            public DraggedAcceptorResult acceptDraggedStack(DraggingContext<Screen> context, DraggableStack stack) {
                Point at = context.getCurrentPosition();
                Runnable[] hit = new Runnable[1];
                targets(context.getScreen(), stack.getStack(), (area, drop) -> {
                    if (hit[0] == null && area.contains(at)) hit[0] = drop;
                });
                if (hit[0] == null) return DraggedAcceptorResult.PASS;
                hit[0].run();
                return DraggedAcceptorResult.CONSUMED;
            }
        });
    }

    /** The harness query {@code rei_screens}: REI's exclusion zones for the open screen and the stack under the mouse. */
    private static void registerHarnessQuery() {
        dev.golem.core.harness.HarnessQueryRegistry.register("rei_screens", (mc, params) -> {
            com.google.gson.JsonObject out = new com.google.gson.JsonObject();
            if (mc.screen == null) return out;
            if (params.has("drop_x")) {
                // A cobblestone released at (drop_x, drop_y), handed to every drag visitor REI holds for this screen.
                out.addProperty("result", drop(mc.screen, new Point(params.get("drop_x").getAsInt(), params.get("drop_y").getAsInt())));
                return out;
            }
            com.google.gson.JsonArray areas = new com.google.gson.JsonArray();
            for (Rectangle r : ScreenRegistry.getInstance().exclusionZones().getExclusionZones(mc.screen)) {
                com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                a.add(r.x);
                a.add(r.y);
                a.add(r.width);
                a.add(r.height);
                areas.add(a);
            }
            out.add("areas", areas);
            EntryStack<?> under = me.shedaniel.rei.api.client.REIRuntime.getInstance().getOverlay()
                    .map(o -> o.getEntryList().getFocusedStack()).orElse(null);
            out.addProperty("under", under == null || under.isEmpty() || under.getType() != VanillaEntryTypes.ITEM ? ""
                    : under.<ItemStack>castValue().getItem().toString());
            return out;
        });
    }

    private static String drop(Screen screen, Point at) {
        EntryStack<?> stack = me.shedaniel.rei.api.common.util.EntryStacks.of(net.minecraft.world.item.Items.COBBLESTONE);
        DraggableStack[] holder = new DraggableStack[1];
        DraggingContext<Screen> context = new DraggingContext<>() {
            @Override
            public Screen getScreen() {
                return screen;
            }

            @Override
            public DraggableStack getCurrentStack() {
                return holder[0];
            }

            @Override
            public me.shedaniel.rei.api.client.gui.drag.component.DraggableComponent<?> getDragged() {
                return holder[0];
            }

            @Override
            public Point getCurrentPosition() {
                return at;
            }

            @Override
            public Rectangle getCurrentBounds() {
                return new Rectangle(at.x - 8, at.y - 8, 16, 16);
            }

            @Override
            public void renderBack(me.shedaniel.rei.api.client.gui.drag.component.DraggableComponent<?> component, Point to,
                                   java.util.function.Supplier<Point> position) {}

            @Override
            public void renderBack(me.shedaniel.rei.api.client.gui.drag.component.DraggableComponent<?> component, Rectangle to,
                                   java.util.function.Supplier<Rectangle> bounds) {}
        };
        DraggableStack dragged = new DraggableStack() {
            @Override
            public EntryStack<?> getStack() {
                return stack;
            }

            @Override
            public void drag() {}
        };
        holder[0] = dragged;
        for (var visitor : ScreenRegistry.getInstance().getDraggableComponentVisitors()) {
            if (!visitor.isHandingScreen(screen)) continue;
            DraggedAcceptorResult result = visitor.acceptDragged(context, dragged);
            if (result != DraggedAcceptorResult.PASS) return result.name();
        }
        return DraggedAcceptorResult.PASS.name();
    }

    private static void targets(Screen screen, EntryStack<?> entry, BiConsumer<Rectangle, Runnable> out) {
        if (!(screen instanceof ViewerScreen viewer)) return;
        ItemStack item = entry.getType() == VanillaEntryTypes.ITEM ? entry.<ItemStack>castValue() : ItemStack.EMPTY;
        Fluid fluid = entry.getType() == VanillaEntryTypes.FLUID ? entry.<FluidStack>castValue().getFluid() : null;
        viewer.dropTargets(new ViewerScreen.DropTargets() {
            @Override
            public void item(int x, int y, int width, int height, Consumer<ItemStack> accept) {
                if (!item.isEmpty()) out.accept(new Rectangle(x, y, width, height), () -> accept.accept(item.copy()));
            }

            @Override
            public void fluid(int x, int y, int width, int height, Consumer<Fluid> accept) {
                if (fluid != null) out.accept(new Rectangle(x, y, width, height), () -> accept.accept(fluid));
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void clickAreas(ScreenRegistry registry, Screen opened) {
        if (!CLICK_AREAS.add(opened.getClass())) return;
        registry.registerClickArea((Class) opened.getClass(), (ClickArea<Screen>) context -> {
            if (!(context.getScreen() instanceof ViewerScreen viewer)) return ClickArea.Result.fail();
            Point mouse = context.getMousePosition();
            List<CategoryIdentifier<?>> hit = new ArrayList<>();
            viewer.recipeAreas((x, y, width, height, types) -> {
                if (!new Rectangle(x, y, width, height).contains(mouse)) return;
                for (ViewerType<?> type : types) hit.add(Rei.id(type));
            });
            return hit.isEmpty() ? ClickArea.Result.fail() : ClickArea.Result.success().categories(hit);
        });
    }
}
//?}
