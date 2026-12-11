package dev.golem.core.harness;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@code golem_pickup_particle}: holds vanilla's item pickup particle (it lives three ticks) at {@code x, y, z} for
 * {@code ticks}, so a shot can catch the layers drawn after it. Unsupported from 26.1.
 */
final class HarnessParticles {

    private HarnessParticles() {}

    static void register() {
        HarnessQueryRegistry.register("golem_pickup_particle", HarnessParticles::pickup);
    }

    private static JsonObject pickup(Minecraft mc, JsonObject params) {
        JsonObject json = Json.ok();
        if (mc.level == null || mc.player == null) return Json.error("no world");
        ItemEntity item = new ItemEntity(mc.level, params.get("x").getAsDouble(), params.get("y").getAsDouble(),
                params.get("z").getAsDouble(), new ItemStack(Items.DIAMOND_BLOCK));
        int ticks = params.has("ticks") ? params.get("ticks").getAsInt() : 100;
        //? if <1.21.11 {
        /*mc.particleEngine.add(new Held(mc, item, ticks));
        json.addProperty("supported", true);
        *///?} else {
        json.addProperty("supported", false);
        //?}
        return json;
    }

    //? if <1.21.11 {
    /*private static final class Held extends net.minecraft.client.particle.ItemPickupParticle {
        private int left;

        Held(Minecraft mc, ItemEntity item, int ticks) {
            super(mc.getEntityRenderDispatcher(), mc.renderBuffers(), mc.level, item, mc.player);
            this.left = ticks;
        }

        @Override
        public void tick() {
            if (--left <= 0) remove();
        }
    }
    *///?}
}
