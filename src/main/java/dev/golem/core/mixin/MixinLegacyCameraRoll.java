package dev.golem.core.mixin;

//? if fabric && <1.21.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.golem.core.client.CameraHooks;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Fabric 1.20.1 only: applies {@link CameraHooks#legacyRoll} to the world view before its pitch, where Forge applies its
 * {@code ComputeCameraAngles} roll. Fabric API has no camera event, the view is built inside {@code renderLevel}, and
 * widening adds no hook.
 ^/
@Mixin(GameRenderer.class)
public abstract class MixinLegacyCameraRoll {

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V")))
    private void golem$roll(float partialTick, long finishNanos, PoseStack poses, CallbackInfo ci) {
        float roll = CameraHooks.legacyRoll();
        if (roll != 0F) poses.mulPose(Axis.ZP.rotationDegrees(roll));
    }
}
*///?}
