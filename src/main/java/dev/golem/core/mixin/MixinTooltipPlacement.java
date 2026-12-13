package dev.golem.core.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.golem.core.client.Tooltips;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? if >=1.21.11 {
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
//?} else {
/*import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/**
 * Loader tooltip events fire after every vanilla line; contributions placed around {@code Item.appendHoverText}
 * need the call site itself. 1.21.11 streams lines into a consumer from {@code addDetailsToTooltip}; before it the lines
 * are the list local of {@code getTooltipLines}.
 */
@Mixin(ItemStack.class)
public abstract class MixinTooltipPlacement {

    //? if >=1.21.11 {
    @Inject(method = "addDetailsToTooltip", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/item/component/TooltipDisplay;Ljava/util/function/Consumer;Lnet/minecraft/world/item/TooltipFlag;)V"))
    private void golem$beforeItem(CallbackInfo callback, @Local(argsOnly = true) TooltipFlag flag,
            @Local(argsOnly = true) Consumer<Component> out) {
        Tooltips.beforeItem((ItemStack) (Object) this, flag, out);
    }

    @Inject(method = "addDetailsToTooltip", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/item/component/TooltipDisplay;Ljava/util/function/Consumer;Lnet/minecraft/world/item/TooltipFlag;)V",
            shift = At.Shift.AFTER))
    private void golem$afterItem(CallbackInfo callback, @Local(argsOnly = true) TooltipFlag flag,
            @Local(argsOnly = true) Consumer<Component> out) {
        Tooltips.afterItem((ItemStack) (Object) this, flag, out);
    }
    //?} else {
    /*@Inject(method = "getTooltipLines", at = @At(value = "INVOKE", target =
            //? if >=1.21 {
            "Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/Item$TooltipContext;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V"))
            //?} else {
            /^"Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V"))
            ^///?}
    private void golem$beforeItem(CallbackInfoReturnable<List<Component>> callback, @Local(argsOnly = true) TooltipFlag flag,
            @Local List<Component> lines) {
        Tooltips.beforeItem((ItemStack) (Object) this, flag, lines::add);
    }

    @Inject(method = "getTooltipLines", at = @At(value = "INVOKE", target =
            //? if >=1.21 {
            "Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/Item$TooltipContext;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V",
            //?} else {
            /^"Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V",
            ^///?}
            shift = At.Shift.AFTER))
    private void golem$afterItem(CallbackInfoReturnable<List<Component>> callback, @Local(argsOnly = true) TooltipFlag flag,
            @Local List<Component> lines) {
        Tooltips.afterItem((ItemStack) (Object) this, flag, lines::add);
    }
    *///?}
}
