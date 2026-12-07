package dev.golem.core.emi;

//? if emi {
/*import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.golem.core.viewer.ViewerScreen;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/^*
 * Core's own EMI plugin: it asks the open screen, if it is a {@link ViewerScreen}, for exclusion areas and drop
 * targets, and feeds EMI the registered viewer plugins. EMI has no click areas. Found by its annotation on NeoForge and Forge and by the {@code emi} entrypoint on
 * Fabric.
 ^/
//? if neoforge || forge {
@dev.emi.emi.api.EmiEntrypoint
//?}
public final class ScreensEmiPlugin implements EmiPlugin {

    private static boolean harnessQuery;

    @Override
    public void register(EmiRegistry registry) {
        if (!harnessQuery) {
            harnessQuery = true;
            // The harness query emi_screens: EMI's exclusion areas for the open screen, the stack under the mouse, a drop.
            dev.golem.core.harness.HarnessQueryRegistry.register("emi_screens", (mc, params) -> {
                com.google.gson.JsonObject out = new com.google.gson.JsonObject();
                if (mc.screen == null) return out;
                if (params.has("drop_x")) {
                    // A cobblestone dropped at (drop_x, drop_y) through EMI's own handler registry, as its release does.
                    out.addProperty("result", dev.emi.emi.registry.EmiDragDropHandlers.dropStack(mc.screen,
                            EmiStack.of(net.minecraft.world.item.Items.COBBLESTONE), params.get("drop_x").getAsInt(),
                            params.get("drop_y").getAsInt()) ? "CONSUMED" : "PASS");
                    return out;
                }
                com.google.gson.JsonArray areas = new com.google.gson.JsonArray();
                dev.emi.emi.screen.EmiScreenBase base = dev.emi.emi.screen.EmiScreenBase.of(mc.screen);
                if (base != null) {
                    for (Bounds b : dev.emi.emi.registry.EmiExclusionAreas.getExclusion(base)) {
                        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
                        a.add(b.x());
                        a.add(b.y());
                        a.add(b.width());
                        a.add(b.height());
                        areas.add(a);
                    }
                }
                out.add("areas", areas);
                EmiStack under = dev.emi.emi.api.EmiApi.getHoveredStack(false).getStack().getEmiStacks().isEmpty() ? EmiStack.EMPTY
                        : dev.emi.emi.api.EmiApi.getHoveredStack(false).getStack().getEmiStacks().get(0);
                out.addProperty("under", under.getItemStack().isEmpty() ? "" : under.getItemStack().getItem().toString());
                return out;
            });
        }
        for (dev.golem.core.viewer.ViewerPlugin plugin : dev.golem.core.viewer.ViewerPlugins.all()) {
            new EmiViewerPlugin(plugin, subtypes -> {}) {}.register(registry);
        }
        registry.addGenericExclusionArea((screen, out) -> {
            if (screen instanceof ViewerScreen viewer) viewer.exclusionAreas((x, y, w, h) -> out.accept(new Bounds(x, y, w, h)));
        });
        registry.addGenericDragDropHandler(new EmiDragDropHandler<Screen>() {
            @Override
            public boolean dropStack(Screen screen, EmiIngredient ingredient, int mouseX, int mouseY) {
                if (!(screen instanceof ViewerScreen viewer) || ingredient.getEmiStacks().isEmpty()) return false;
                EmiStack stack = ingredient.getEmiStacks().get(0);
                ItemStack item = stack.getItemStack();
                Fluid fluid = stack.getKey() instanceof Fluid f ? f : null;
                Runnable[] hit = new Runnable[1];
                viewer.dropTargets(new ViewerScreen.DropTargets() {
                    @Override
                    public void item(int x, int y, int w, int h, Consumer<ItemStack> accept) {
                        if (hit[0] == null && !item.isEmpty() && new Bounds(x, y, w, h).contains(mouseX, mouseY))
                            hit[0] = () -> accept.accept(item.copy());
                    }

                    @Override
                    public void fluid(int x, int y, int w, int h, Consumer<Fluid> accept) {
                        if (hit[0] == null && fluid != null && new Bounds(x, y, w, h).contains(mouseX, mouseY))
                            hit[0] = () -> accept.accept(fluid);
                    }
                });
                if (hit[0] == null) return false;
                hit[0].run();
                return true;
            }
        });
    }
}
*///?}
