package dev.golem.core.mixin;

//? if >=1.21.11 {
import org.spongepowered.asm.mixin.Mixin;

@Mixin(net.minecraft.world.entity.player.Player.class)
public abstract class MixinEquipmentPlayerSlot {}
//?} else {
/*import dev.golem.core.world.Equipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Reports {@code Player.setItemSlot} to {@link Equipment#onReplace} before 1.21.11, where it writes the inventory's lists
 * without passing through {@code Inventory.setItem}; see {@link MixinEquipmentInventory} for why a mixin. Empty and
 * not listed from 1.21.11, where {@link MixinEquipmentStore} covers it.
 ^/
@Mixin(Player.class)
public abstract class MixinEquipmentPlayerSlot {

    @Inject(method = "setItemSlot", at = @At("HEAD"))
    private void golem$replaceSlot(EquipmentSlot slot, ItemStack incoming, CallbackInfo ci) {
        Equipment.replaced(((Player) (Object) this).getItemBySlot(slot), incoming);
    }
}
*///?}
