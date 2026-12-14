package dev.golem.core.mixin;

import dev.golem.core.world.StackScratch;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Holds {@link StackScratch} values on the stack object, copies them with it and projects them into persistent saves.
 * Rungs 1-3 fail: a stack has no field for non-component state, no loader event fires on copy or save, and widening
 * adds neither. The stream codecs are left alone, so the values never resync a slot.
 */
@Mixin(ItemStack.class)
public abstract class MixinStackScratch implements StackScratch.Holder {

    @Unique
    private Object @Nullable [] golem$scratch;

    @Override
    public Object @Nullable [] golem$scratch() {
        return golem$scratch;
    }

    @Override
    public void golem$setScratch(Object @Nullable [] values) {
        golem$scratch = values;
    }

    @Inject(method = "copy", at = @At("RETURN"))
    private void golem$copyScratch(CallbackInfoReturnable<ItemStack> cir) {
        if (golem$scratch != null) StackScratch.copy((ItemStack) (Object) this, cir.getReturnValue());
    }

    //? if >=1.21.11 {
    // MAP_CODEC is the persistent codec every save path and CODEC build on.
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/serialization/MapCodec;recursive(Ljava/lang/String;Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;"))
    private static com.mojang.serialization.MapCodec<ItemStack> golem$saveScratch(
            com.mojang.serialization.MapCodec<ItemStack> codec) {
        return codec.xmap(stack -> stack, StackScratch::forSave);
    }
    //?} elif >=1.20.5 {
    /*// CODEC and SINGLE_ITEM_CODEC, the persistent codecs.
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lcom/mojang/serialization/Codec;lazyInitialized(Ljava/util/function/Supplier;)Lcom/mojang/serialization/Codec;"))
    private static com.mojang.serialization.Codec<ItemStack> golem$saveScratch(
            com.mojang.serialization.Codec<ItemStack> codec) {
        return codec.xmap(stack -> stack, StackScratch::forSave);
    }
    *///?} else {
    /*// save(CompoundTag) is the persistent form; the network writes the stack tag directly.
    @Inject(method = "save", at = @At("RETURN"))
    private void golem$saveScratch(net.minecraft.nbt.CompoundTag tag,
            CallbackInfoReturnable<net.minecraft.nbt.CompoundTag> cir) {
        ItemStack stored = StackScratch.forSave((ItemStack) (Object) this);
        if (stored != (Object) this && stored.getTag() != null) cir.getReturnValue().put("tag", stored.getTag().copy());
    }
    *///?}
}
