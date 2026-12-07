package dev.golem.core.jei;

//? if jei {
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.golem.core.Ids;
import dev.golem.core.harness.HarnessQueryRegistry;
import dev.golem.core.gui.CompatContainerScreen;
import dev.golem.core.gui.CompatScreen;
import dev.golem.core.viewer.ViewerPlugin;
import dev.golem.core.viewer.ViewerPlugins;
import dev.golem.core.viewer.ViewerScreen;
import dev.golem.core.viewer.ViewerType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * Core's own JEI plugin: it asks whichever screen is open, if it is a {@link ViewerScreen}, for exclusion areas,
 * ghost-ingredient targets and (on container screens) recipe areas, and feeds JEI the {@link ViewerPlugins}. Found by its annotation on NeoForge and Forge and
 * by the {@code jei_mod_plugin} entrypoint on Fabric.
 */
@JeiPlugin
public final class ScreensJeiPlugin implements IModPlugin {

    @Override
    //? if >=1.21.11 {
    public net.minecraft.resources.Identifier getPluginUid() {
    //?} else {
    /*public net.minecraft.resources.ResourceLocation getPluginUid() {
    *///?}
        return Ids.of("golemcore", "screens");
    }

    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.ingredients(registration, plugin);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.categories(registration, plugin);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.recipes(registration, plugin);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.stations(registration, plugin);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.transfers(registration, plugin);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.clickAreas(registration, plugin);
        IIngredientTypeWithSubtypes<Fluid, ?> fluidType = registration.getJeiHelpers().getPlatformFluidHelper().getFluidIngredientType();
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override
            public Collection<Rect2i> getGuiExtraAreas() {
                if (!(Minecraft.getInstance().screen instanceof ViewerScreen screen)) return List.of();
                List<Rect2i> out = new ArrayList<>();
                screen.exclusionAreas((x, y, width, height) -> out.add(new Rect2i(x, y, width, height)));
                return out;
            }
        });
        registration.addGenericGuiContainerHandler(AbstractContainerScreen.class, new IGuiContainerHandler<AbstractContainerScreen<?>>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
                if (!(screen instanceof ViewerScreen viewer) || !(screen instanceof CompatContainerScreen<?> compat)) return List.of();
                List<IGuiClickableArea> out = new ArrayList<>();
                viewer.recipeAreas((x, y, width, height, types) -> {
                    for (ViewerType<?> type : types) {
                        out.add(Jei.clickArea(x - compat.containerLeft(), y - compat.containerTop(), width, height, JeiViewer.type(type)));
                    }
                });
                return out;
            }
        });
        // JEI refuses a ghost handler on Screen itself; Core's two screen bases cover every ViewerScreen with focus.
        registration.addGhostIngredientHandler(CompatScreen.class, ghosts(fluidType));
        registration.addGhostIngredientHandler(CompatContainerScreen.class, ghosts(fluidType));
    }

    private static <T extends Screen> IGhostIngredientHandler<T> ghosts(IIngredientTypeWithSubtypes<Fluid, ?> fluidType) {
        return new IGhostIngredientHandler<T>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(T screen, ITypedIngredient<I> ingredient, boolean doStart) {
                if (!(screen instanceof ViewerScreen viewer)) return List.of();
                List<Target<I>> out = new ArrayList<>();
                ItemStack stack = ingredient.getItemStack().orElse(ItemStack.EMPTY);
                Fluid fluid = fluid(fluidType, ingredient);
                viewer.dropTargets(new ViewerScreen.DropTargets() {
                    @Override
                    public void item(int x, int y, int width, int height, Consumer<ItemStack> accept) {
                        if (!stack.isEmpty()) out.add(target(x, y, width, height, () -> accept.accept(stack.copy())));
                    }

                    @Override
                    public void fluid(int x, int y, int width, int height, Consumer<Fluid> accept) {
                        if (fluid != null) out.add(target(x, y, width, height, () -> accept.accept(fluid)));
                    }
                });
                return out;
            }

            @Override
            public void onComplete() {}
        };
    }

    /**
     * The harness query {@code jei_screens}: the exclusion areas JEI computes for the open screen, the ingredient
     * under the mouse in its list, and the ghost targets it would offer a cobblestone stack.
     */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        for (ViewerPlugin plugin : ViewerPlugins.all()) JeiViewer.runtime(runtime, plugin);
        HarnessQueryRegistry.register("jei_screens", (mc, params) -> {
            JsonObject out = new JsonObject();
            Screen screen = mc.screen;
            if (screen == null) return out;
            JsonArray areas = new JsonArray();
            runtime.getScreenHelper().getGuiExclusionAreas(screen).forEach(r -> areas.add(rect(r)));
            out.add("areas", areas);
            out.addProperty("under", runtime.getIngredientListOverlay().getIngredientUnderMouse()
                    .flatMap(ITypedIngredient::getItemStack).map(s -> s.getItem().toString()).orElse(""));
            out.addProperty("list_shown", runtime.getIngredientListOverlay().isListDisplayed());
            JsonArray targets = new JsonArray();
            ItemStack probe = new ItemStack(net.minecraft.world.item.Items.COBBLESTONE);
            runtime.getIngredientManager().createTypedIngredient(VanillaTypes.ITEM_STACK, probe).ifPresent(typed -> {
                for (IGhostIngredientHandler<Screen> handler : runtime.getScreenHelper().getGhostIngredientHandlers(screen)) {
                    for (IGhostIngredientHandler.Target<ItemStack> target : handler.getTargetsTyped(screen, typed, false))
                        targets.add(rect(target.getArea()));
                }
            });
            out.add("targets", targets);
            return out;
        });
    }

    private static JsonArray rect(Rect2i r) {
        JsonArray a = new JsonArray();
        a.add(r.getX());
        a.add(r.getY());
        a.add(r.getWidth());
        a.add(r.getHeight());
        return a;
    }

    private static <T, I> Fluid fluid(IIngredientTypeWithSubtypes<Fluid, T> type, ITypedIngredient<I> ingredient) {
        return ingredient.getIngredient(type).map(type::getBase).orElse(null);
    }

    private static <I> IGhostIngredientHandler.Target<I> target(int x, int y, int width, int height, Runnable drop) {
        Rect2i area = new Rect2i(x, y, width, height);
        return new IGhostIngredientHandler.Target<>() {
            @Override
            public Rect2i getArea() {
                return area;
            }

            @Override
            public void accept(I ingredient) {
                drop.run();
            }
        };
    }
}
//?}
