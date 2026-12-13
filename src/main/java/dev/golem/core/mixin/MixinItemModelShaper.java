package dev.golem.core.mixin;

//? if <1.21.2 {

/*import dev.golem.core.client.ClientRegistrations;
import dev.golem.core.world.ItemModels;
import net.minecraft.client.renderer.ItemModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^*
 * Redirects a stack to another model, standing in for the item-model component that exists only from 1.21.2.
 * Every item draw resolves its model through this one lookup, and there is no event to substitute it. An id that
 * resolves to nothing gets the missing model, never the stack's own: that may be a custom renderer drawing itself
 * through this redirect.
 ^/
@Mixin(ItemModelShaper.class)
public abstract class MixinItemModelShaper {

    @Shadow
    public abstract BakedModel getItemModel(Item item);

    @Shadow
    public abstract ModelManager getModelManager();

    @Inject(method = "getItemModel(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/resources/model/BakedModel;", at = @At("HEAD"), cancellable = true)
    private void golem$modelOverride(ItemStack stack, CallbackInfoReturnable<BakedModel> cir) {
        var id = ItemModels.modelId(stack);
        if (id == null) return;
        var item = BuiltInRegistries.ITEM.getOptional(id);
        cir.setReturnValue(item.isPresent() ? getItemModel(item.get())
                : ClientRegistrations.bakedStandaloneItemModel(getModelManager(), id));
    }
}
*///?}
