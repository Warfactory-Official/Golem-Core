package dev.golem.core.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;

// Below 1.21.11 slots are drawn by a private renderSlot call inside AbstractContainerScreen.render, with no overridable
// seam; 1.21.11 has a protected renderSlot and 26.1 the protected extractSlot, which CompatContainerScreen overrides.
// This routes the call to CompatContainerScreen.extractSlotCompat and exposes vanilla's drawing back to it. A @Shadow
// on the private method rather than an access widener, which Forge 1.20.1 would need as a second, SRG-named entry.
// Empty from 1.21.11.
@Mixin(AbstractContainerScreen.class)
public abstract class MixinContainerScreenSlots
        //? if <1.21.11 {
        /*implements dev.golem.core.gui.SlotRenderer
        *///?}
{
    //? if <1.21.11 {
    /*@org.spongepowered.asm.mixin.Shadow
    protected abstract void renderSlot(net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            net.minecraft.world.inventory.Slot slot);

    public void golem$renderVanillaSlot(net.minecraft.client.gui.GuiGraphicsExtractor graphics,
            net.minecraft.world.inventory.Slot slot) {
        this.renderSlot(graphics, slot);
    }

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "render",
            at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;)V"))
    private void golem$routeSlot(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen,
            net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.world.inventory.Slot slot,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 0) int mouseX,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true, ordinal = 1) int mouseY) {
        if (screen instanceof dev.golem.core.gui.CompatContainerScreen<?> compat) {
            compat.dispatchSlot(graphics, slot, mouseX, mouseY);
        } else {
            original.call(screen, graphics, slot);
        }
    }
    *///?}
}
