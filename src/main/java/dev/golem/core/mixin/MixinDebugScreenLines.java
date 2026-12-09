package dev.golem.core.mixin;

//? if fabric && >=1.21.11 {

/*import com.llamalad7.mixinextras.sugar.Local;
import dev.golem.core.client.DebugLines;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=26.4 {
/^import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
^///?}

/^*
 * Appends Golem's debug-screen lines on Fabric.
 *
 * <p>26.1 made the debug screen a registry of {@code DebugScreenEntry}, but its registration method is
 * private and fabric-api publishes no way in. Its {@code debug} module covers debug <em>renderers</em>
 * and entity subscriptions, not screen entries. NeoForge fires an event for exactly this, so only this
 * loader needs bytecode.
 *
 * <p>The lines go in the left column, where vanilla keeps its chunk and entity render statistics. 26.4 has no
 * line lists; there they join the untitled MISC group, where NeoForge's entries go too.
 ^/
@Mixin(DebugScreenOverlay.class)
public class MixinDebugScreenLines {

    //? if >=26.4 {
    /^@Inject(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private void golemcore$appendLines(GuiGraphicsExtractor graphics, CallbackInfo info,
                                       @Local DebugScreenDisplayer displayer) {
        DebugLines.collectInto(line -> displayer.addToGroup(DebugGroups.MISC, line));
    }
    ^///?} else {
    //? if >=26.1 {
    @Inject(method = "extractLines", at = @At("TAIL"))
    //?} else {
    /^@Inject(method = "renderLines", at = @At("TAIL"))
    ^///?}
    //? if >=26.3 {
    /^private void golemcore$appendLines(GuiGraphicsExtractor graphics, List<String> lines, boolean left, int screenWidth,
                                       CallbackInfo info) {
    ^///?} else {
    private void golemcore$appendLines(GuiGraphicsExtractor graphics, List<String> lines, boolean left,
                                       CallbackInfo info) {
    //?}
        if (!left) return;
        DebugLines.collectInto(lines::add);
    }
    //?}
}
*///?}
