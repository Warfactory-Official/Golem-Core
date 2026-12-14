package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.golem.core.gui.Screenshots;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The screenshot key calls Screenshot.grab inside keyPress (26.2: inside Screenshot.grab(Minecraft, boolean)). Vanilla and
// the loaders have no event before it and a widener cannot add one, so a mod that must change the screen first (or grab
// a frame later) intercepts that call.
//? if >=26.2 {
/*@Mixin(net.minecraft.client.Screenshot.class)
*///?} else {
@Mixin(KeyboardHandler.class)
//?}
public abstract class MixinScreenshotGrab {

    //? if >=26.2 {
    /*@WrapOperation(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"))
    private static void golem$beforeGrab(File directory, RenderTarget target, Consumer<Component> message,
            Operation<Void> original) {
        if (!Screenshots.BEFORE_GRAB.invoker().getAsBoolean()) original.call(directory, target, message);
    }
    *///?} else {
    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Screenshot;grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"))
    private void golem$beforeGrab(File directory, RenderTarget target, Consumer<Component> message,
            Operation<Void> original) {
        if (!Screenshots.BEFORE_GRAB.invoker().getAsBoolean()) original.call(directory, target, message);
    }
    //?}
}
