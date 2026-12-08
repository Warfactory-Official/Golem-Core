package dev.golem.core.mixin;

// PlayerRenderHooks.hide: NeoForge and Forge cancel RenderPlayerEvent.Pre. Fabric API has no event that skips an
// entity's render, vanilla has no callback there, and an access widener cannot add one.
//? if fabric {

/*import com.llamalad7.mixinextras.sugar.Local;
import dev.golem.core.client.PlayerRenderHooks;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.11 {
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//?} else {
/^import net.minecraft.world.entity.LivingEntity;
^///?}

@Mixin(LivingEntityRenderer.class)
public class MixinPlayerRenderHide {

    //? if >=1.21.11 {
    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void golem$hidePlayer(CallbackInfo ci, @Local(argsOnly = true) LivingEntityRenderState state) {
        if (PlayerRenderHooks.isHidden(PlayerRenderHooks.playerForState(state))) ci.cancel();
    }
    //?} else {
    /^@Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void golem$hidePlayer(CallbackInfo ci, @Local(argsOnly = true) LivingEntity entity) {
        if (entity instanceof Player player && PlayerRenderHooks.isHidden(player)) ci.cancel();
    }
    ^///?}
}
*///?}
