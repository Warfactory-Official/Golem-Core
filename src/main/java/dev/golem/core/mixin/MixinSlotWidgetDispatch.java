package dev.golem.core.mixin;

//? if >=26.4 {
/*import dev.golem.core.gui.CompatContainerScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * {@link CompatContainerScreen#extractSlotCompat} on 26.4, where each slot is a widget that draws itself and the screen
 * has no per-slot method. Rung 1: vanilla has no hook between a screen and its slot widgets. Rung 2: neither loader has
 * a per-slot event. Rung 3: widening cannot reroute a draw.
 ^/
@Mixin(SlotWidget.class)
public abstract class MixinSlotWidgetDispatch {
    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
    private void golem$dispatch(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        CompatContainerScreen<?> screen = CompatContainerScreen.slotOwner();
        if (screen != null && screen.dispatchSlotWidget((SlotWidget) (Object) this, graphics)) ci.cancel();
    }
}
*///?}
