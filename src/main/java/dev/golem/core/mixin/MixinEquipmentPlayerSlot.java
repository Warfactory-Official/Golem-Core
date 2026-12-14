package dev.golem.core.mixin;

//? if >=1.21.11 {
import org.spongepowered.asm.mixin.Mixin;

@Mixin(net.minecraft.world.entity.player.Player.class)
public abstract class MixinEquipmentPlayerSlot {}
//?} else {
/*import dev.golem.core.world.Equipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Reports {@code setItemSlot} of players, mobs and armor stands to {@link Equipment#onReplace} before 1.21.11, where
 * each writes its own lists; see {@link MixinEquipmentInventory} for why a mixin. Empty and not listed from 1.21.11,
 * where {@link MixinEquipmentStore} covers them.
 ^/
@Mixin({Player.class, Mob.class, ArmorStand.class})
public abstract class MixinEquipmentPlayerSlot {

    @Inject(method = "setItemSlot", at = @At("HEAD"))
    private void golem$replaceSlot(EquipmentSlot slot, ItemStack incoming, CallbackInfo ci) {
        Equipment.replaced(((LivingEntity) (Object) this).getItemBySlot(slot), incoming);
    }
}
*///?}
