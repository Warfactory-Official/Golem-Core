package dev.golem.core.mixin;

import dev.golem.core.world.CompatArmorItem;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >=1.21.11 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
*///?}

@Mixin(HumanoidArmorLayer.class)
public abstract class MixinCustomArmorModel {
    //? if >=1.21.11 {
    // Extraction uses the stack overload to retain worn equipment and exclude it from the head-item pass.
    // Submission checks the equippable's asset separately, leaving the drawing to the custom layer.
    @Inject(method = "shouldRender(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void golem$extractCustomModel(ItemStack stack, EquipmentSlot slot, CallbackInfoReturnable<Boolean> ci) {
        if (stack.getItem() instanceof CompatArmorItem armor
                && armor.wornAppearance() == CompatArmorItem.WornAppearance.CUSTOM_MODEL) {
            var equippable = stack.get(DataComponents.EQUIPPABLE);
            if (equippable != null && equippable.slot() == slot) ci.setReturnValue(true);
        }
    }
    //?} else {
    /*// NeoForge 1.21.1 adds an overload taking the animation values; the stack is read there, not in the original.
    @ModifyExpressionValue(method =
            //? if neoforge {
            "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            //?} else {
            /^"renderArmorPiece",
            ^///?}
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack golem$skipMaterialLayer(ItemStack stack) {
        return stack.getItem() instanceof CompatArmorItem armor
                && armor.wornAppearance() == CompatArmorItem.WornAppearance.CUSTOM_MODEL ? ItemStack.EMPTY : stack;
    }
    *///?}
}
