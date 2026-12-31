package dev.golem.core.harness.mixin;

import net.minecraft.gametest.framework.GameTestTicker;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21 && <1.21.11 {
/*import dev.golem.core.world.Regions;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

// Mixin because no event covers both vanilla and Fabric API calls to the ticker before test callbacks run.
@Mixin(GameTestTicker.class)
public abstract class MixinGameTestTicker {
    //? if >=1.21 && <1.21.11 {
    /*@Inject(method = "tick", at = @At("HEAD"))
    private void golem$openWindow(CallbackInfo ci) {
        Regions.openWindowEarly();
    }
    *///?}
}
