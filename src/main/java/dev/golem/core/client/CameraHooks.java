package dev.golem.core.client;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Client decision seam for a player-specific camera offset. */
public final class CameraHooks {

    private CameraHooks() {}

    @FunctionalInterface
    public interface Hook {
        boolean lowerThirdPersonCamera(Player player);
    }

    /**
     * Every {@link Hook} listener, in phase order: the third-person camera is lowered when any of them asks for it (HBM:
     * the active glider). A list, not a slot: a second mod's listener joins the first's instead of replacing it.
     */
    public static final dev.golem.core.hook.Hook<Hook> LOWER_THIRD_PERSON = dev.golem.core.hook.Hook.notifying();

    public static boolean lowerThirdPersonCamera(Player player) {
        if (player == null || LOWER_THIRD_PERSON.isEmpty()) return false;
        for (Hook listener : LOWER_THIRD_PERSON) if (listener.lowerThirdPersonCamera(player)) return true;
        return false;
    }

    /**
     * How far behind (or, mirrored, in front of) the player a detached camera wants to sit: receives vanilla's distance
     * (4 blocks, scaled by the entity's size from 1.21 on, its {@code camera_distance} attribute on 26.1) and returns the
     * one to use. The camera still pulls in where a block is in the way, as vanilla's. 1.7 mods set
     * {@code EntityRenderer.thirdPersonDistance} for this (hbm-space: 12 blocks while riding a rocket).
     */
    @FunctionalInterface
    public interface Distance {
        float thirdPersonDistance(Player player, float distance);
    }

    /** Every {@link Distance} listener, in phase order; each receives the previous one's answer. */
    public static final dev.golem.core.hook.Hook<Distance> DISTANCE = dev.golem.core.hook.Hook.notifying();

    /**
     * Degrees added to the camera's pitch once it is placed, turning the view without moving the camera or the entity:
     * 1.12's {@code EntityViewRenderEvent.CameraSetup.setPitch}. Called once per camera setup.
     */
    @FunctionalInterface
    public interface Pitch {
        float pitchOffset(Entity entity);
    }

    /** Every {@link Pitch} listener; their offsets add up. */
    public static final dev.golem.core.hook.Hook<Pitch> PITCH = dev.golem.core.hook.Hook.notifying();

    /** The sum of every {@link #PITCH} listener's offset for this camera setup. */
    public static float pitchOffset(Entity entity) {
        if (entity == null || PITCH.isEmpty()) return 0F;
        float offset = 0F;
        for (Pitch listener : PITCH) offset += listener.pitchOffset(entity);
        return offset;
    }

    /** Degrees added to the camera's yaw once it is placed, as {@link #PITCH}; offsets of every listener add up. */
    @FunctionalInterface
    public interface Yaw {
        float yawOffset(Entity entity);
    }

    public static final dev.golem.core.hook.Hook<Yaw> YAW = dev.golem.core.hook.Hook.notifying();

    public static float yawOffset(Entity entity) {
        if (entity == null || YAW.isEmpty()) return 0F;
        float offset = 0F;
        for (Yaw listener : YAW) offset += listener.yawOffset(entity);
        return offset;
    }

    /**
     * Turns and moves the placed camera, after {@link #PITCH}: {@code rotation} is the camera's own orientation, to be
     * multiplied in place (roll included), and {@code offset} a world-space shift of its position that listeners add to.
     * A listener sees the rotation the earlier ones left. Called once per camera setup.
     */
    @FunctionalInterface
    public interface Transform {
        void transform(Entity entity, org.joml.Quaternionf rotation, org.joml.Vector3d offset);
    }

    /** Every {@link Transform} listener, in phase order. */
    public static final dev.golem.core.hook.Hook<Transform> TRANSFORM = dev.golem.core.hook.Hook.notifying();

    private static volatile float legacyRoll;

    /** 1.20.1 only: the roll of the last {@link #TRANSFORM}, in degrees, which the view applies before the pitch. */
    public static float legacyRoll() {
        return legacyRoll;
    }

    public static void setLegacyRoll(float roll) {
        legacyRoll = roll;
    }

    //? if forge {
    /*/^* Forge 1.20.1 applies its {@code ComputeCameraAngles} roll before the pitch; the transform's roll joins it. ^/
    public static void installLegacyRoll() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,
                (net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) -> event.setRoll(event.getRoll() + legacyRoll));
    }
    *///?}

    /** Runs every {@link #TRANSFORM} listener; false (nothing touched) without one. */
    public static boolean transform(Entity entity, org.joml.Quaternionf rotation, org.joml.Vector3d offset) {
        if (entity == null || TRANSFORM.isEmpty()) return false;
        for (Transform listener : TRANSFORM) listener.transform(entity, rotation, offset);
        return true;
    }

    /** The detached camera distance after every {@link #DISTANCE} listener (vanilla's when there are none). */
    public static float thirdPersonDistance(Entity entity, float distance) {
        if (!(entity instanceof Player player) || DISTANCE.isEmpty()) return distance;
        for (Distance listener : DISTANCE) distance = listener.thirdPersonDistance(player, distance);
        return distance;
    }
}
