package dev.golem.core.client;

import dev.golem.core.render.Poses;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.golem.core.render.HumanoidPose;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

//? if >=1.21.11 {
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//?}
//? if neoforge && >=1.21.11 {
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
//?}

/** Frame bindings keep player model and layer callbacks attached to the same rendered player. */
public final class PlayerRenderHooks {

    private PlayerRenderHooks() {}
    private static final dev.golem.core.hook.Hook<Predicate<Player>> FLIGHT_POSES =
            dev.golem.core.hook.Hook.of(listeners -> player -> {
                for (int index = 0; index < listeners.size(); index++)
                    if (listeners.get(index).test(player)) return true;
                return false;
            });
    private static boolean flightEventsInstalled;

    /** Requests a fully blended fall-flying render pose without changing travel or velocity yaw. */
    public static synchronized void flightPose(Predicate<Player> condition) {
        FLIGHT_POSES.register(condition);
        if (flightEventsInstalled) return;
        flightEventsInstalled = true;
        //? if neoforge && >=1.21.11 {
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Pre<?> event) -> applyFlightState(event.getRenderState()));
        //?}
    }

    private static final dev.golem.core.hook.Hook<Predicate<Player>> HIDDEN =
            dev.golem.core.hook.Hook.of(listeners -> player -> {
                for (int index = 0; index < listeners.size(); index++)
                    if (listeners.get(index).test(player)) return true;
                return false;
            });
    private static boolean hideEventsInstalled;

    /** Skips the whole player render (model, layers, name) while the condition holds, as 1.7's cancelled
     * {@code RenderPlayerEvent.Pre}. */
    public static synchronized void hide(Predicate<Player> condition) {
        HIDDEN.register(condition);
        if (hideEventsInstalled) return;
        hideEventsInstalled = true;
        //? if neoforge && >=1.21.11 {
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Pre<?> event) -> {
            if (isHidden(playerForState(event.getRenderState()))) event.setCanceled(true);
        });
        //?} elif neoforge {
        /*net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) -> {
                    if (isHidden(event.getEntity())) event.setCanceled(true);
                });
        *///?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.client.event.RenderPlayerEvent.Pre event) -> {
                    if (isHidden(event.getEntity())) event.setCanceled(true);
                });
        *///?}
    }

    /** Fabric has no player render event; {@code MixinPlayerRenderHide} asks this. */
    public static boolean isHidden(Player player) {
        return player != null && !HIDDEN.isEmpty() && HIDDEN.invoker().test(player);
    }

    //? if >=1.21.11 {
    public static void applyFlightState(AvatarRenderState state) {
        var player = playerForState(state);
        if (player != null && FLIGHT_POSES.invoker().test(player)) {
            state.isFallFlying = true;
            state.fallFlyingTimeInTicks = 10F;
            state.shouldApplyFlyingYRot = false;
        }
    }
    //?}

    public static void applyFlightRotation(Player player, PoseStack pose) {
        if (FLIGHT_POSES.invoker().test(player))
            Poses.rotate(pose, Axis.XP.rotationDegrees(-90F - player.getXRot()));
    }

    @FunctionalInterface
    public interface Hook {
        void apply(Player player, PoseStack pose, float partialTick);
    }

    /**
     * Every listener that changes the humanoid model's parts after {@code setupAnim}, in phase order, each seeing the
     * previous one's parts (HBM: the glider's flight freeze, then the gun arm pose). A list, not a slot: a second mod's
     * listener joins the first's instead of replacing it.
     */
    public static final dev.golem.core.hook.Hook<Consumer<HumanoidPose>> MODEL =
            dev.golem.core.hook.Hook.notifying();

    public static void applyModel(Player player, HumanoidModel<?> model) {
        if (player == null) return;
        // 26.1's setupAnim locks the head at -45 degrees for a fall-flying state; older nodes only get the root rotation
        //? if <1.21.11 {
        /*if (FLIGHT_POSES.invoker().test(player)) model.head.xRot = -(float) Math.PI / 4F;
        *///?}
        if (!MODEL.isEmpty()) {
            HumanoidPose parts = new HumanoidPose(model, player.isCrouching(),
                    player.isBaby(), player.isInvisible(), player);
            for (Consumer<HumanoidPose> listener : MODEL) listener.accept(parts);
        }
        // Below 26.1 the hat is a sibling, not a child of the head. PlayerModel copies the other
        // skin layers after HumanoidModel.setupAnim returns.
        //? if <1.21.11 {
        /*model.hat.copyFrom(model.head);
        *///?}
    }
    // Render states are frame-scoped. Weak keys cover skipped renderer paths without pinning a player or
    // a frame indefinitely, while allowing every attached HBM layer to read the same player binding.
    private static final Map<Object, Player> STATE_PLAYERS = new WeakHashMap<>();

    /**
     * Every pose listener, in phase order: each may transform the player's whole model (1.7 {@code RenderPlayerEvent.Pre}
     * with a {@code glRotate}). The pose is the render pose at the player's position, relative to the camera;
     * {@link #renderOffset} gives that offset in world axes. HBM's own pose (the jetpack/glider) is in its phase
     * {@code hbm:player}, ordered before the default phase.
     */
    public static final dev.golem.core.hook.Hook<Hook> POSE = dev.golem.core.hook.Hook.notifying();

    private static void run(Player player, PoseStack pose, float partialTick) {
        if (!POSE.isEmpty()) for (Hook listener : POSE) listener.apply(player, pose, partialTick);
    }

    /**
     * The player's position relative to 1.7's render origin, in world axes: the {@code (x, y, z)} of
     * {@code RenderPlayer.doRender}, measured from {@code RenderManager.renderPos}, the viewing entity's eye. The third
     * person pull-back was already in the view matrix there, so a {@code RenderPlayerEvent.Pre} rotation turned about
     * the viewer's head, not the camera. To rotate about that origin, translate by the negation, rotate, translate back.
     */
    public static Vec3 renderOffset(Player player, float partialTick) {
        Entity viewer = Minecraft.getInstance().getCameraEntity();
        if (viewer == null) viewer = player;
        return player.getPosition(partialTick).subtract(viewer.getEyePosition(partialTick));
    }

    public static void apply(Player player, PoseStack pose, float partialTick) {
        if (player != null) run(player, pose, partialTick);
    }

    /** The 26.1 state renderer has no entity argument at setupRotations; local camera pose is still useful. */
    public static void applyLocal(PoseStack pose, float partialTick) {
        Player player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) run(player, pose, partialTick);
    }

    public static void bindState(Object state, Player player) {
        if (state != null && player != null) STATE_PLAYERS.put(state, player);
    }

    public static void applyState(Object state, PoseStack pose, float partialTick) {
        Player player = STATE_PLAYERS.get(state);
        if (player != null) run(player, pose, partialTick);
    }

    public static Player playerForState(Object state) {
        return STATE_PLAYERS.get(state);
    }
}
