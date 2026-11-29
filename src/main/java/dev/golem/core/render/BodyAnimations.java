package dev.golem.core.render;

import dev.golem.core.hook.Hook;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;
import org.jspecify.annotations.Nullable;

/**
 * Mods that pose a humanoid's skeleton themselves (Mo' Bends): they write the pose into the model's parts before
 * the layers draw, so vanilla's crouch pose is not on the model ({@link HumanoidPose#sneaking} is false). Such a mod
 * can also bend limbs at their middle joint through {@link #BENDS}, and a modelled suit then cuts its pieces there.
 * Client-only.
 */
public final class BodyAnimations {

    private BodyAnimations() {}

    private static Predicate<LivingEntity> animated = entity -> false;

    public static void install(Predicate<LivingEntity> test) {
        animated = test;
    }

    public static boolean animates(LivingEntity entity) {
        return animated.test(entity);
    }

    /** A part that bends halfway along its vanilla cube: elbow, knee, waist. */
    public enum Limb {
        RIGHT_ARM(4F), LEFT_ARM(4F), RIGHT_LEG(6F), LEFT_LEG(6F),
        /** The waist: the chest above it bends, the hips stay with the body part. */
        BODY(6F);

        /** Model units below the part's pivot, in the part's own frame. */
        public final float joint;

        Limb(float joint) {
            this.joint = joint;
        }

        /** A rotation about this joint, in the part's frame in blocks: what {@link Bends#bend} returns. */
        public Matrix4f about(Quaternionfc rotation) {
            float y = joint / 16F;
            return new Matrix4f().translate(0F, y, 0F).rotate(rotation).translate(0F, -y, 0F);
        }
    }

    @FunctionalInterface
    public interface Bends {
        /**
         * The transform of the half past the joint (forearm, shin, or the chest for {@link Limb#BODY}) in the part's
         * own frame in blocks, applied after the part's pose; null for a straight limb.
         */
        @Nullable Matrix4fc bend(HumanoidPose pose, Limb limb);
    }

    /** The first non-null answer wins. Register during client setup: suits decide whether to cut when first drawn. */
    public static final Hook<Bends> BENDS = Hook.of(listeners -> (pose, limb) -> {
        for (Bends listener : listeners) {
            Matrix4fc bend = listener.bend(pose, limb);
            if (bend != null) return bend;
        }
        return null;
    });

    /** Whether any mod bends limbs. */
    public static boolean bendsLimbs() {
        return !BENDS.isEmpty();
    }

    public static @Nullable Matrix4fc bend(HumanoidPose pose, Limb limb) {
        return BENDS.isEmpty() ? null : BENDS.invoker().bend(pose, limb);
    }
}
