package dev.golem.core.mixin;

//? if fabric && <1.21.11 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.golem.core.world.CompatShieldItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Fabric below 1.21.11 has no shield-item hook; vanilla hard-codes Items.SHIELD for wear, stats and the axe cooldown.
// A widener cannot change which item is compared or put on cooldown.
@Mixin(Player.class)
public abstract class MixinShieldWear {
    @WrapOperation(method = "hurtCurrentlyUsedShield", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0))
    private boolean golem$wearCustomShield(ItemStack stack, Item item, Operation<Boolean> original) {
        return original.call(stack, item) || stack.getItem() instanceof CompatShieldItem;
    }

    // getUseItem is still the shield here: stopUsingItem runs after the cooldown.
    @WrapOperation(method = "disableShield", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"))
    private void golem$cooldownCustomShield(ItemCooldowns cooldowns, Item item, int ticks, Operation<Void> original) {
        Item used = ((Player) (Object) this).getUseItem().getItem();
        original.call(cooldowns, used instanceof CompatShieldItem ? used : item, ticks);
    }
}
*///?}
