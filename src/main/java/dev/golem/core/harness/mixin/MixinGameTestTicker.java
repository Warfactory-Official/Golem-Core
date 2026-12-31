package dev.golem.core.harness.mixin;

import net.minecraft.gametest.framework.GameTestTicker;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21 && <1.21.11 {
/*import dev.golem.core.world.Regions;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

// GameTestTicker runs inside tickChildren, before the tick-end window: its callbacks must not race region workers.
// Hooked here and not at vanilla's call: Fabric API ticks the tests from an injection of its own.
// Mixin because no vanilla or loader event fires between the level ticks and GameTestTicker.tick, and widening opens no hook.
@Mixin(GameTestTicker.class)
public abstract class MixinGameTestTicker {
    //? if >=1.21 && <1.21.11 {
    /*@Inject(method = "tick", at = @At("HEAD"))
    private void golem$openWindow(CallbackInfo ci) {
        Regions.openWindowEarly();
    }
    *///?}
}
