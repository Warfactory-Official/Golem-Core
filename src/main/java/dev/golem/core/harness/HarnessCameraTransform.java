package dev.golem.core.harness;

import com.google.gson.JsonObject;
import dev.golem.core.client.CameraHooks;
import net.minecraft.client.Minecraft;

/**
 * {@code golem_camera_transform}: rolls the camera by {@code roll} and turns it by {@code yaw} degrees through
 * {@link CameraHooks#TRANSFORM}, so shots can compare the world view across nodes. Zero for both turns it off.
 */
final class HarnessCameraTransform {

    private static volatile float roll, yaw;

    private HarnessCameraTransform() {}

    static void register() {
        CameraHooks.TRANSFORM.register((entity, rotation, offset) -> {
            if (roll != 0F || yaw != 0F) rotation.rotateY((float) Math.toRadians(-yaw)).rotateZ((float) Math.toRadians(roll));
        });
        HarnessQueryRegistry.register("golem_camera_transform", HarnessCameraTransform::set);
    }

    private static JsonObject set(Minecraft mc, JsonObject params) {
        roll = params.has("roll") ? params.get("roll").getAsFloat() : 0F;
        yaw = params.has("yaw") ? params.get("yaw").getAsFloat() : 0F;
        return Json.ok();
    }
}
