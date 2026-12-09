package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.golem.core.client.FrameTime;
import dev.golem.core.hook.Hook;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
//? if >=26.4 {
/*import com.mojang.blaze3d.systems.RenderPass;
*///?}

/**
 * A mod's own sky drawing in an overworld-type sky - the stand-in for 1.7's
 * {@code WorldProvider.setSkyRenderer(IRenderHandler)}, which a mod used either to replace the sky or to chain-load
 * extra objects after it.
 *
 * <p>Two seams, both inside the frame's sky pass (before terrain, depth not written):
 * <ul>
 *   <li>{@link Skybox#celestial}: replaces vanilla's sun, moon and stars for a frame. Vanilla's sky disc before it and
 *       its dark disc below the horizon after it stay. The sunrise/sunset glow is vanilla's too; a skybox that has none
 *       returns null from {@link dev.golem.core.world.Skies.Modifier#sunriseColor}.</li>
 *   <li>{@link Skybox#afterSky}: draws after the whole sky, dark disc included, on every frame the sky is drawn.</li>
 * </ul>
 *
 * <p>Hooks ({@code MixinSkyRender}): on 26.1 {@code SkyRenderer.renderSunMoonAndStars} (head, cancellable; return) and
 * {@code renderDarkDisc} (return); before 26.1 {@code LevelRenderer.renderSky} at its sun-blend call (cancellable; the
 * rest of vanilla's tail - colour reset and dark disc - is repeated) and at its final {@code depthMask(true)}. Neither
 * fires where vanilla skips the sky (fog, lava, powder snow, blindness, End/Nether skies), the same frames 1.7 skipped.
 * On 26.4 vanilla opens the sky's pass itself: the skyboxes run in {@code SkyRenderer.prepare} into recordings that
 * the two seams replay into that pass.
 */
public final class Skyboxes {

    private Skyboxes() {}

    public interface Skybox {
        /** True when this skybox draws {@code level}'s sun, moon and stars this frame instead of vanilla. */
        default boolean replacesCelestial(ClientLevel level) {
            return false;
        }

        /** Draws the replacement sun, moon and stars (only called after {@link #replacesCelestial} said true). */
        default void celestial(Sky sky) {}

        /** Draws after the whole sky; every frame an overworld-type sky is drawn. */
        default void afterSky(Sky sky) {}
    }

    /** Every listener, in phase order; register through the {@code on...} method or directly, with a phase. */
    public static final Hook<Skybox> SKYBOXES = Hook.notifying();
    private static float lastAngle;
    private static int lastPhase;

    public static void register(Skybox skybox) {
        SKYBOXES.register(skybox);
    }

    // Hooks (MixinSkyRender only)

    //? if >=26.4 {
    /*private static final Sky.Recording CELESTIAL = new Sky.Recording();
    private static final Sky.Recording AFTER_SKY = new Sky.Recording();
    private static boolean replaced;

    /^* Runs this frame's skyboxes into recordings, before vanilla opens the pass they are replayed into. ^/
    public static void record(float celestialAngle, int moonPhase) {
        CELESTIAL.clear();
        AFTER_SKY.clear();
        replaced = false;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || SKYBOXES.isEmpty()) return;
        Sky.Recording.beginFrame();
        float partialTick = FrameTime.partialTick();
        for (Skybox skybox : SKYBOXES) {
            if (!skybox.replacesCelestial(level)) continue;
            skybox.celestial(new Sky(level, new PoseStack(), partialTick, celestialAngle, moonPhase, CELESTIAL));
            replaced = true;
            break;
        }
        Sky sky = new Sky(level, new PoseStack(), partialTick, celestialAngle, moonPhase, AFTER_SKY);
        for (Skybox skybox : SKYBOXES) skybox.afterSky(sky);
        Sky.Recording.upload();
    }

    /^* Draws the recorded replacement sun, moon and stars; true when vanilla's must be skipped. ^/
    public static boolean replayCelestial(RenderPass pass) {
        if (replaced) CELESTIAL.replay(pass);
        return replaced;
    }

    public static void replayAfterSky(RenderPass pass) {
        AFTER_SKY.replay(pass);
    }
    *///?} else {

    /** Draws the first replacing skybox's celestial bodies; true when vanilla's must be skipped. */
    public static boolean celestial(PoseStack pose, float partialTick, float celestialAngle, int moonPhase) {
        lastAngle = celestialAngle;
        lastPhase = moonPhase;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || SKYBOXES.isEmpty()) return false;
        for (Skybox skybox : SKYBOXES) {
            if (!skybox.replacesCelestial(level)) continue;
            Sky sky = new Sky(level, pose, partialTick, celestialAngle, moonPhase);
            try {
                skybox.celestial(sky);
            } finally {
                sky.end();
            }
            return true;
        }
        return false;
    }

    /** Runs every skybox's after-sky drawing. */
    public static void afterSky(PoseStack pose, float partialTick, float celestialAngle, int moonPhase) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || SKYBOXES.isEmpty()) return;
        Sky sky = new Sky(level, pose, partialTick, celestialAngle, moonPhase);
        try {
            for (Skybox skybox : SKYBOXES) skybox.afterSky(sky);
        } finally {
            sky.end();
        }
    }

    /** 26.1: the after-sky call, with the sun position {@link #celestial} recorded earlier in the same sky pass. */
    public static void afterSky() {
        afterSky(new PoseStack(), FrameTime.partialTick(), lastAngle, lastPhase);
    }
    //?}

    /** 26.1: whether vanilla will draw the dark disc (26.4: the sky occluder) after the sun, moon and stars this frame. */
    public static boolean darkDiscFollows() {
        //? if >=26.4 {
        /*return Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.skyRenderState.hasSkyOccluder;
        *///?} elif >=26.1 {
        return Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.skyRenderState.shouldRenderDarkDisc;
        //?} elif >=1.21.11 {
        /*Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return false;
        return minecraft.player.getEyePosition(FrameTime.partialTick()).y
                - minecraft.level.getLevelData().getHorizonHeight(minecraft.level) < 0.0;
        *///?} else {
        /*return false;
        *///?}
    }
}
