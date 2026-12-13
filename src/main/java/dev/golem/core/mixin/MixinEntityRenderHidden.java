package dev.golem.core.mixin;

import dev.golem.core.client.EntityRenderHooks;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// EntityRenderHooks.HIDDEN. Rung 1: vanilla asks only the renderer, whose shouldRender belongs to the entity type's own
// mod. Rung 2: Forge and NeoForge cancel RenderLivingEvent.Pre for living entities alone, after the shadow and
// culling decisions, and fabric-api has no cancellable entity render event. Rung 3: an access widener cannot add a
// callback. One HEAD inject into the dispatcher's culling check, which every entity passes through before anything of
// it is drawn or extracted, except the local player's mounts (MixinEntityRenderHiddenMount).
@Mixin(EntityRenderDispatcher.class)
public class MixinEntityRenderHidden {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void golem$hidden(Entity entity, Frustum frustum, double camX, double camY, double camZ,
                              //? if >=26.3 {
                              /*float partialTicks,
                              *///?}
                              CallbackInfoReturnable<Boolean> cir) {
        if (EntityRenderHooks.HIDDEN.invoker().test(entity)) cir.setReturnValue(false);
    }
}
