package dev.golem.core.mixin;

//? if >=1.21.11 {
import dev.golem.core.world.Equipment;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports {@code EntityEquipment} writes (every living entity's, and a player's armor and offhand through {@code Inventory})
 * to {@link Equipment#onReplace}; see {@link MixinEquipmentInventory} for why a mixin. Empty and not listed before
 * 1.21.11, where {@code EntityEquipment} does not exist.
 */
@Mixin(EntityEquipment.class)
public abstract class MixinEquipmentStore {

    @Inject(method = "set", at = @At("HEAD"))
    private void golem$replaceEquipment(EquipmentSlot slot, ItemStack incoming, CallbackInfoReturnable<ItemStack> ci) {
        Equipment.replaced(((EntityEquipment) (Object) this).get(slot), incoming);
    }
}
//?} else {
/*import org.spongepowered.asm.mixin.Mixin;

@Mixin(net.minecraft.world.entity.player.Player.class)
public abstract class MixinEquipmentStore {}
*///?}
