package dev.golem.core.mixin;

//? if >=26.4 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/^* A slot widget's own drawing, for {@code CompatContainerScreen.extractVanillaSlot} on 26.4. ^/
@Mixin(SlotWidget.class)
public interface SlotWidgetAccess {
    @Invoker("extractWidgetRenderState")
    void golem$extractWidget(GuiGraphicsExtractor graphics);
}
*///?}
