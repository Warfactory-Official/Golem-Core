package dev.golem.core.harness.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21 && <1.21.11 {
/*import dev.golem.core.world.Regions;
import java.util.function.BooleanSupplier;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

// GameTestTicker runs inside tickChildren, before the tick-end window: its callbacks must not race region workers.
// Mixin because no vanilla or loader event fires between the level ticks and GameTestTicker.tick, and widening opens no hook.
@Mixin(MinecraftServer.class)
public abstract class MixinGameTestTicker {
    //? if >=1.21 && <1.21.11 {
    /*@Inject(method = "tickChildren", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/gametest/framework/GameTestTicker;tick()V"))
    private void golem$openWindow(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Regions.openWindowEarly();
    }
    *///?}
}
