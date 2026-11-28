package dev.golem.core.jei;

//? if jei {

import dev.golem.core.fluid.FluidUnits;
import dev.golem.core.gui.GuiDraw;
import dev.golem.core.viewer.Drawable;
import dev.golem.core.viewer.FluidIcons;
import dev.golem.core.viewer.Role;
import dev.golem.core.viewer.SlotLayout;
import dev.golem.core.viewer.ViewerCategory;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
//? if >=1.21.11 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A {@link ViewerCategory} as a JEI category. The slots go straight to JEI's layout builder, the standard slot frame is
 * JEI's own, and the category's drawing is the category's, so a category written for every viewer draws in JEI exactly
 * as one written against JEI did.
 */
final class JeiCategory<T> extends AbstractRecipeCategory<T> {

    private final ViewerCategory<T> category;
    private final IGuiHelper helper;
    private final long fluidUnitsPerMb;
    private final IIngredientTypeWithSubtypes<Fluid, ?> fluidType;

    JeiCategory(IJeiHelpers helpers, ViewerCategory<T> category) {
        super(JeiViewer.type(category.type()).unwrap(), category.title(), helpers.getGuiHelper().createDrawableItemStack(category.icon()),
                category.width(), category.height());
        this.category = category;
        this.helper = helpers.getGuiHelper();
        this.fluidUnitsPerMb = helpers.getPlatformFluidHelper().bucketVolume() / FluidUnits.MB_PER_BUCKET;
        this.fluidType = helpers.getPlatformFluidHelper().getFluidIngredientType();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses) {
        category.setRecipe(new SlotLayout() {
            @Override
            public SlotLayout.Slot addSlot(Role role, int x, int y) {
                return new JeiSlot(builder.addSlot(role(role), x, y), builder, role);
            }

            @Override
            public void addInvisible(Role role, List<ItemStack> stacks) {
                builder.addInvisibleIngredients(role(role)).addItemStacks(stacks);
            }
        }, recipe);
    }

    @Override
    public void draw(T recipe, IRecipeSlotsView slots,
            //? if >=1.21.11 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
            *///?}
            double mouseX, double mouseY) {
        category.draw(recipe, graphics, mouseX, mouseY);
    }

    private static RecipeIngredientRole role(Role role) {
        return switch (role) {
            case INPUT -> RecipeIngredientRole.INPUT;
            case OUTPUT -> RecipeIngredientRole.OUTPUT;
            case CRAFTING_STATION -> Jei.CRAFTING_STATION;
        };
    }

    private final class JeiSlot implements SlotLayout.Slot {
        private final IRecipeSlotBuilder slot;
        private final IRecipeLayoutBuilder builder;
        private final Role role;

        JeiSlot(IRecipeSlotBuilder slot, IRecipeLayoutBuilder builder, Role role) {
            this.slot = slot;
            this.builder = builder;
            this.role = role;
        }

        /** Icons this slot shows, by the fluid each stands for; its fluids are drawn and described as them. */
        private final Map<Fluid, ItemStack> icons = new HashMap<>();

        /** An icon's fluid fills the slot, drawn as the icon, so a transfer reading the slot (AE2) takes the fluid. */
        @Override
        public SlotLayout.Slot addItemStacks(List<ItemStack> stacks) {
            if (role == Role.CRAFTING_STATION) {
                slot.addItemStacks(stacks);
                return this;
            }
            boolean first = icons.isEmpty();
            List<ItemStack> items = new ArrayList<>();
            for (ItemStack stack : stacks) {
                FluidIcons.Amount amount = FluidIcons.fluidOf(stack);
                if (amount == null) {
                    items.add(stack);
                    continue;
                }
                long units = Math.max(1, amount.milliBuckets()) * fluidUnitsPerMb;
                slot.addFluidStack(amount.fluid(), units);
                icons.putIfAbsent(amount.fluid(), stack);
                IIngredientAcceptor<?> lookups = builder.addInvisibleIngredients(role(role)).addItemStack(stack);
                for (Fluid other : amount.alsoFiledUnder()) lookups.addFluidStack(other, units);
            }
            if (first && !icons.isEmpty()) drawAsIcons(slot, fluidType, icons);
            slot.addItemStacks(items);
            return this;
        }

        @Override
        public SlotLayout.Slot addFluidStack(Fluid fluid, long milliBuckets) {
            slot.addFluidStack(fluid, Math.multiplyExact(milliBuckets, fluidUnitsPerMb));
            return this;
        }

        @Override
        public SlotLayout.Slot setBackground(Drawable background, int dx, int dy) {
            if (background == Drawable.slot()) {
                if (dx == -1 && dy == -1) slot.setStandardSlotBackground();
                else slot.setBackground(helper.getSlotDrawable(), dx, dy);
            } else {
                slot.setBackground(wrap(background), dx, dy);
            }
            return this;
        }

        @Override
        public SlotLayout.Slot addTooltipCallback(SlotLayout.TooltipCallback callback) {
            slot.addRichTooltipCallback((view, tooltip) -> {
                List<Component> lines = new ArrayList<>();
                ItemStack shown = view.getDisplayedItemStack()
                        .or(() -> shownIcon(view, fluidType, icons))
                        .orElse(ItemStack.EMPTY);
                callback.addLines(shown, lines);
                for (Component line : lines) tooltip.add(line);
            });
            return this;
        }
    }

    private static <F> void drawAsIcons(IRecipeSlotBuilder slot, IIngredientTypeWithSubtypes<Fluid, F> type,
                                        Map<Fluid, ItemStack> icons) {
        slot.setCustomRenderer(type, new IconRenderer<>(type, icons));
    }

    private static <F> Optional<ItemStack> shownIcon(IRecipeSlotView view, IIngredientTypeWithSubtypes<Fluid, F> type,
                                                     Map<Fluid, ItemStack> icons) {
        return view.getDisplayedIngredient(type).map(fluid -> icons.get(type.getBase(fluid)));
    }

    /** Draws a slot's fluid as the icon that stands for it, with the icon's tooltip. */
    private record IconRenderer<F>(IIngredientTypeWithSubtypes<Fluid, F> type, Map<Fluid, ItemStack> icons)
            implements IIngredientRenderer<F> {

        private ItemStack icon(F fluid) {
            return icons.getOrDefault(type.getBase(fluid), ItemStack.EMPTY);
        }

        @Override
        public void render(
                //? if >=1.21.11 {
                GuiGraphicsExtractor graphics,
                //?} else {
                /*GuiGraphicsExtractor graphics,
                *///?}
                F fluid) {
            ItemStack icon = icon(fluid);
            GuiDraw.item(graphics, icon, 0, 0);
            GuiDraw.itemDecorations(graphics, Minecraft.getInstance().font, icon, 0, 0);
        }

        @Override
        public List<Component> getTooltip(F fluid, TooltipFlag flag) {
            return Screen.getTooltipFromItem(Minecraft.getInstance(), icon(fluid));
        }
    }

    private static IDrawable wrap(Drawable drawable) {
        return new IDrawable() {
            @Override
            public int getWidth() {
                return drawable.width();
            }

            @Override
            public int getHeight() {
                return drawable.height();
            }

            @Override
            public void draw(
                    //? if >=1.21.11 {
                    GuiGraphicsExtractor graphics,
                    //?} else {
                    /*GuiGraphicsExtractor graphics,
                    *///?}
                    int x, int y) {
                drawable.draw(graphics, x, y);
            }
        };
    }
}
//?}
