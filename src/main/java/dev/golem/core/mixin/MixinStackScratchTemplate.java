package dev.golem.core.mixin;

//? if >=26.1 {
import dev.golem.core.world.StackScratch;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Container items keep their contents as templates, which carry components only: a stored stack takes its
 * {@link StackScratch} projection along, as a save does. No vanilla or loader hook builds a template, and widening adds none.
 */
@Mixin(ItemStackTemplate.class)
public abstract class MixinStackScratchTemplate {

    // From 26.2 fromNonEmptyStack delegates to fromStack, which other callers also use.
    //? if >=26.2 {
    /*@Inject(method = "fromStack(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStackTemplate;",
            at = @At("RETURN"), cancellable = true)
    *///?} else {
    @Inject(method = "fromNonEmptyStack(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStackTemplate;",
            at = @At("RETURN"), cancellable = true)
    //?}
    private static void golem$storeScratch(ItemStack stack, CallbackInfoReturnable<ItemStackTemplate> cir) {
        if (cir.getReturnValue() == null) return;
        ItemStack stored = StackScratch.forSave(stack);
        if (stored != stack) {
            cir.setReturnValue(new ItemStackTemplate(stored.typeHolder(), stored.getCount(), stored.getComponentsPatch()));
        }
    }
}
//?}
