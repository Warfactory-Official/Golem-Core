package dev.golem.core.mixin;

import dev.golem.core.world.Equipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.11 {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}

/**
 * Reports {@code Inventory.setItem}, and from 1.21.11 {@code setSelectedItem}, to {@link Equipment#onReplace}.
 *
 * <p>Why a mixin: (1) vanilla has no callback for a slot write; (2) neither loader raises an event for one;
 * (3) widening does not help, the write is the method. From 1.21.11 the equipment slots write through
 * {@code EntityEquipment} ({@link MixinEquipmentStore}), so only the plain item list is reported here, plus
 * {@code setSelectedItem}, which writes that list directly.
 */
@Mixin(Inventory.class)
public abstract class MixinEquipmentInventory {

    @Inject(method = "setItem", at = @At("HEAD"))
    private void golem$replaceSlot(int slot, ItemStack incoming, CallbackInfo ci) {
        var inventory = (Inventory) (Object) this;
        //? if >=1.21.11 {
        if (slot >= inventory.getNonEquipmentItems().size()) return;
        //?}
        Equipment.replaced(inventory.getItem(slot), incoming);
    }

    //? if >=1.21.11 {
    @Inject(method = "setSelectedItem", at = @At("HEAD"))
    private void golem$replaceSelected(ItemStack incoming, CallbackInfoReturnable<ItemStack> ci) {
        Equipment.replaced(((Inventory) (Object) this).getSelectedItem(), incoming);
    }
    //?}
}
