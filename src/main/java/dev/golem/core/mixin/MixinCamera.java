package dev.golem.core.mixin;

import dev.golem.core.client.CameraHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves third-person flight view down by 1.7's 1.22 blocks.
 *
 * <p>Rungs 1 and 2 have no cross-loader camera-position event, and an access widener cannot expose a
 * callback. The smallest remaining hook is an invoker for vanilla's protected {@code Camera.move} plus a
 * TAIL injection into the public setup method; it does not touch private state or transform bytecode.
 *
 * <p>{@link CameraHooks#DISTANCE} (the detached camera's distance, 1.7 {@code thirdPersonDistance}) is one
 * {@code @ModifyArg} on the distance vanilla hands {@code getMaxZoom}, so the block clipping still applies. Rung 2:
 * NeoForge has {@code CalculateDetachedCameraDistanceEvent}, but Forge 1.20.1 and fabric-api have no camera-distance
 * event, and 26.1's {@code camera_distance} attribute is server-synced entity state, not a client view setting; one
 * argument modifier here serves all six nodes the same way.
 *
 * <p>{@link CameraHooks#PITCH}, {@link CameraHooks#YAW} and {@link CameraHooks#TRANSFORM} turn and move the placed
 * camera at the end of the method that placed it. Rung 2: NeoForge and Forge {@code ComputeCameraAngles} cannot move the
 * camera and fabric-api has no camera event, so one TAIL inject serves all six nodes. On 1.20.1 the view is built from
 * the angles, so a transform also sets them and leaves its roll in {@link CameraHooks#legacyRoll}.
 */
@Mixin(net.minecraft.client.Camera.class)
public abstract class MixinCamera {

    //? if >=1.21.1 && <26.1 {
    /*@Invoker("move")
    protected abstract void golem$move(float x, float y, float z);
    *///?} else if <1.21.1 {
    /*@Invoker("move")
    protected abstract void golem$move(double x, double y, double z);
    *///?}

    //? if >=26.1 {
    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "alignWithEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float golem$thirdPersonDistance(float distance) {
        return CameraHooks.thirdPersonDistance(((net.minecraft.client.Camera) (Object) this).entity(), distance);
    }
    //?} elif >=1.21.11 {
    /*@org.spongepowered.asm.mixin.injection.ModifyArg(method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float golem$thirdPersonDistance(float distance) {
        return CameraHooks.thirdPersonDistance(((net.minecraft.client.Camera) (Object) this).entity(), distance);
    }
    *///?} elif >=1.21.1 {
    /*@org.spongepowered.asm.mixin.injection.ModifyArg(method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float golem$thirdPersonDistance(float distance) {
        return CameraHooks.thirdPersonDistance(((net.minecraft.client.Camera) (Object) this).getEntity(), distance);
    }
    *///?} else {
    /*@org.spongepowered.asm.mixin.injection.ModifyArg(method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(D)D"))
    private double golem$thirdPersonDistance(double distance) {
        return CameraHooks.thirdPersonDistance(((net.minecraft.client.Camera) (Object) this).getEntity(), (float) distance);
    }
    *///?}

    @org.spongepowered.asm.mixin.Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @org.spongepowered.asm.mixin.Shadow
    protected abstract void setPosition(net.minecraft.world.phys.Vec3 position);

    @org.spongepowered.asm.mixin.Shadow
    @org.spongepowered.asm.mixin.Final
    private org.joml.Quaternionf rotation;

    @org.spongepowered.asm.mixin.Shadow
    @org.spongepowered.asm.mixin.Final
    private org.joml.Vector3f forwards, up, left;

    //? if >=26.1 {
    @org.spongepowered.asm.mixin.Shadow
    private int matrixPropertiesDirty;
    //?}

    //? if <1.21.1 {
    /*@org.spongepowered.asm.mixin.Shadow
    private float xRot;

    @org.spongepowered.asm.mixin.Shadow
    private float yRot;
    *///?}

    /**
     * Runs {@link CameraHooks#TRANSFORM} after the pitch offset: the orientation vectors are rebuilt from the changed
     * quaternion because {@code setRotation} would drop its roll.
     */
    private void golem$transform(Entity entity, net.minecraft.world.phys.Vec3 position) {
        var offset = new org.joml.Vector3d();
        //? if <1.21.1 {
        /*CameraHooks.setLegacyRoll(0F);
        *///?}
        if (!CameraHooks.transform(entity, rotation, offset)) return;
        //? if >=1.21.1 {
        forwards.set(0F, 0F, -1F).rotate(rotation);
        up.set(0F, 1F, 0F).rotate(rotation);
        left.set(-1F, 0F, 0F).rotate(rotation);
        //?} else {
        /*forwards.set(0F, 0F, 1F).rotate(rotation);
        up.set(0F, 1F, 0F).rotate(rotation);
        left.set(1F, 0F, 0F).rotate(rotation);
        // 1.20.1 builds the view from the angles: rotation is rotationYXZ(-yRot, xRot, -roll) in radians.
        org.joml.Vector3f angles = rotation.getEulerAnglesYXZ(new org.joml.Vector3f());
        yRot = (float) -Math.toDegrees(angles.y);
        xRot = (float) Math.toDegrees(angles.x);
        CameraHooks.setLegacyRoll((float) -Math.toDegrees(angles.z));
        *///?}
        setPosition(position.add(offset.x, offset.y, offset.z));
        //? if >=26.1 {
        matrixPropertiesDirty |= 3;
        //?}
    }

    //? if >=26.1 {
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void golem$pitchOffset(float partialTick, CallbackInfo ci) {
        net.minecraft.client.Camera camera = (net.minecraft.client.Camera) (Object) this;
        float pitch = CameraHooks.pitchOffset(camera.entity());
        float yaw = CameraHooks.yawOffset(camera.entity());
        if (pitch != 0F || yaw != 0F) setRotation(camera.yRot() + yaw, camera.xRot() + pitch);
        golem$transform(camera.entity(), camera.position());
    }
    //?} elif >=1.21.11 {
    /*@Inject(method = "setup", at = @At("TAIL"))
    private void golem$pitchOffset(net.minecraft.world.level.Level level, Entity entity, boolean detached,
            boolean mirror, float partialTick, CallbackInfo ci) {
        net.minecraft.client.Camera camera = (net.minecraft.client.Camera) (Object) this;
        float pitch = CameraHooks.pitchOffset(entity);
        float yaw = CameraHooks.yawOffset(entity);
        if (pitch != 0F || yaw != 0F) setRotation(camera.yRot() + yaw, camera.xRot() + pitch);
        golem$transform(entity, camera.position());
    }
    *///?} else {
    /*@Inject(method = "setup", at = @At("TAIL"))
    private void golem$pitchOffset(net.minecraft.world.level.BlockGetter level, Entity entity, boolean detached,
            boolean mirror, float partialTick, CallbackInfo ci) {
        net.minecraft.client.Camera camera = (net.minecraft.client.Camera) (Object) this;
        float pitch = CameraHooks.pitchOffset(entity);
        float yaw = CameraHooks.yawOffset(entity);
        if (pitch != 0F || yaw != 0F) setRotation(camera.getYRot() + yaw, camera.getXRot() + pitch);
        golem$transform(entity, camera.getPosition());
    }
    *///?}

    //? if >=26.1 {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    //? if >=26.3 {
    /*private void golem$adjustRenderState(net.minecraft.client.renderer.state.level.CameraRenderState state,
            net.minecraft.client.DeltaTracker deltaTracker, CallbackInfo ci) {
        float partialTick = state.cameraEntityPartialTicks;
    *///?} else {
    private void golem$adjustRenderState(net.minecraft.client.renderer.state.level.CameraRenderState state,
            float partialTick, CallbackInfo ci) {
    //?}
        net.minecraft.client.Camera camera = (net.minecraft.client.Camera) (Object) this;
        Entity entity = camera.entity();
        if (camera.isDetached() && entity instanceof Player player && CameraHooks.lowerThirdPersonCamera(player)) {
            state.pos = state.pos.add(0D, -1.22D, 0D);
        }
    }
    //?} elif >=1.21.11 {
    /*@Inject(method = "setup", at = @At("TAIL"))
    private void golem$adjustThirdPerson(net.minecraft.world.level.Level level, Entity entity,
            boolean detached, boolean mirror, float partialTick, CallbackInfo ci) {
        if (detached && entity instanceof Player player && CameraHooks.lowerThirdPersonCamera(player)) {
            golem$move(0F, -1.22F, 0F);
        }
    }
    *///?} else {
    /*
    @Inject(method = "setup", at = @At("TAIL"))
    private void golem$adjustThirdPerson(net.minecraft.world.level.BlockGetter level, Entity entity,
            boolean detached, boolean mirror, float partialTick, CallbackInfo ci) {
        if (detached && entity instanceof Player player && CameraHooks.lowerThirdPersonCamera(player)) {
            //? if >=1.21.1 {
            golem$move(0F, -1.22F, 0F);
            //?} else {
            /^golem$move(0D, -1.22D, 0D);^/
            //?}
        }
    }
    *///?}
}
