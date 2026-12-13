package dev.golem.core.mixin;

import dev.golem.core.world.StackRemainder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

// StackRemainder. Every loader asks an item for the crafting remainder of one stack through a default interface
// method (NeoForge IItemExtension, Forge IForgeItem, fabric-api FabricItem), which only a subclass can override; an item
// that implements StackRemainder may extend any item class. Rung 1: vanilla asks the item, not the stack. Rung 2: no
// loader has an event for it. Rung 3: an access widener cannot add an override. So Item itself gets the override, with
// the interface's default body for every other item.
@Mixin(Item.class)
public abstract class MixinStackRemainder {
    //? if neoforge && >=26.1 {
    public net.minecraft.world.item.@org.jspecify.annotations.Nullable ItemStackTemplate getCraftingRemainder(
            net.minecraft.world.item.ItemInstance instance) {
        if (!((Object) this instanceof StackRemainder remainder)) return ((Item) (Object) this).getCraftingRemainder();
        ItemStack consumed = instance instanceof ItemStack stack ? stack
                : ((net.minecraft.world.item.ItemStackTemplate) instance).create();
        ItemStack left = remainder.craftingRemainder(consumed);
        return left.isEmpty() ? null : net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(left);
    }
    //?} elif fabric && >=26.1 {
    /*public net.minecraft.world.item.@org.jspecify.annotations.Nullable ItemStackTemplate getCraftingRemainder(
            ItemStack stack) {
        if (!((Object) this instanceof StackRemainder remainder)) return ((Item) (Object) this).getCraftingRemainder();
        ItemStack left = remainder.craftingRemainder(stack);
        return left.isEmpty() ? null : net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(left);
    }
    *///?} elif neoforge && >=1.21.11 {
    /*public ItemStack getCraftingRemainder(ItemStack stack) {
        if ((Object) this instanceof StackRemainder remainder) return remainder.craftingRemainder(stack);
        return ((Item) (Object) this).getCraftingRemainder();
    }
    *///?} elif fabric && >=1.21.11 {
    /*public ItemStack getRecipeRemainder(ItemStack stack) {
        if ((Object) this instanceof StackRemainder remainder) return remainder.craftingRemainder(stack);
        return ((Item) (Object) this).getCraftingRemainder();
    }
    *///?} elif fabric {
    /*public ItemStack getRecipeRemainder(ItemStack stack) {
        if ((Object) this instanceof StackRemainder remainder) return remainder.craftingRemainder(stack);
        Item item = (Item) (Object) this;
        return item.hasCraftingRemainingItem() ? item.getCraftingRemainingItem().getDefaultInstance() : ItemStack.EMPTY;
    }
    *///?} else {
    /*public ItemStack getCraftingRemainingItem(ItemStack stack) {
        if ((Object) this instanceof StackRemainder remainder) return remainder.craftingRemainder(stack);
        if (!hasCraftingRemainingItem(stack)) return ItemStack.EMPTY;
        return new ItemStack(((Item) (Object) this).getCraftingRemainingItem());
    }

    public boolean hasCraftingRemainingItem(ItemStack stack) {
        if ((Object) this instanceof StackRemainder remainder) return !remainder.craftingRemainder(stack).isEmpty();
        return ((Item) (Object) this).hasCraftingRemainingItem();
    }
    *///?}
}
