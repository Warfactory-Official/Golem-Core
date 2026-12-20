package dev.golem.core.mixin;

//? if fabric && <1.21.11 {
/*import com.mojang.blaze3d.pipeline.MainTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.golem.core.render.Stencil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Fabric before 1.21.11: {@link Stencil#requireMain}, applied as the main target is made, before any post chain sizes a
 * target after it. Fabric's client entrypoints run before the main target exists and no event follows its creation.
 ^/
@Mixin(MainTarget.class)
public abstract class MixinMainTargetStencil {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void golem$requiredStencil(int width, int height, CallbackInfo ci) {
        if (Stencil.mainRequired()) Stencil.enable((RenderTarget) (Object) this);
    }
}
*///?}
