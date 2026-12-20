package dev.golem.core.mixin;

//? if fabric && <1.21.11 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.golem.core.render.Stencil;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/^*
 * Fabric before 1.21.11: NeoForge's {@code PostChain#addTempTarget}. A chain's targets take its screen target's
 * {@link Stencil}, since the level renderer copies the main depth into them (Fabulous). The targets are made and
 * stored inside addTempTarget with no vanilla or Fabric API event in between.
 ^/
@Mixin(PostChain.class)
public abstract class MixinPostChainStencil {
    @Shadow
    @Final
    private RenderTarget screenTarget;

    @ModifyArg(method = "addTempTarget", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"), index = 1)
    private Object golem$inheritStencil(Object target) {
        if (Stencil.enabled(screenTarget)) Stencil.enable((RenderTarget) target);
        return target;
    }
}
*///?}
