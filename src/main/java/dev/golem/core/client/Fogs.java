package dev.golem.core.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
//? if >=1.21.11 {
import net.minecraft.client.renderer.fog.FogData;
//?} else {
/*import net.minecraft.client.renderer.FogRenderer;
*///?}
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FogType;

import dev.golem.core.hook.Hook;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Runtime changes to the world fog as the legacy {@code EntityViewRenderEvent.FogColors} and {@code FogDensity}
 * events made them: the <b>final</b> fog colour (after vanilla has blended the sky, the weather and the camera's
 * fluid into it), and a linear, spherical fog from 0 to a chosen distance in place of vanilla's.
 *
 * <p>How it is applied: NeoForge and Forge from {@code ViewportEvent.ComputeFogColor} and {@code ViewportEvent.RenderFog}
 * (cancelled below 26.1, where that is how the event applies its distances); Fabric, which has no fog event, from
 * {@code MixinFogRendererModifiers} at the same two places. On 26.1 the distance replaces the environmental fog and
 * caps the sky and cloud fog the way vanilla's own world fog (the boss-bar fog) does; below 26.1 it is the shader fog of
 * both the sky and the terrain pass. Nothing changes unless a modifier is {@link Modifier#active active}.
 *
 * <p>Linear only: Golem ships no override of vanilla's shader includes (an override of
 * {@code minecraft:shaders/include/fog.glsl} risks clashing with other mods and shader packs). A legacy exponential fog
 * ({@code GL_EXP}) is approximated by its caller with a linear fog ending where the exponential one is 95 % opaque
 * ({@code ln 20 / density}).
 *
 * <p>{@link Modifier#ranges} scales the distances vanilla chose instead of replacing them. On 26.1 they are the
 * {@code FogData} fields; below 26.1 the terrain pass's near and far are the nearer of the environmental and render
 * distance pair, the sky pass's far is {@link FogRanges#skyEnd}, and {@link FogRanges#cloudEnd} has no counterpart
 * (clouds use the terrain fog).
 */
public final class Fogs {

    private Fogs() {}

    /** The distances of one fog pass in blocks: 26.1's {@code FogData} fields. */
    public record FogRanges(float envStart, float envEnd, float renderStart, float renderEnd, float skyEnd,
                            float cloudEnd) {}

    public interface Modifier {
        /** Whether this modifier changes the fog seen from {@code camera} (the camera entity) this frame. */
        boolean active(Entity camera);

        /** The fog colour to use, from vanilla's final one; RGB in 0..1. */
        default Vec3 color(Entity camera, Vec3 rgb) { return rgb; }

        /**
         * The far end of a linear fog that starts at the camera, or {@code NaN} to keep vanilla's distances.
         * {@code renderDistanceBlocks} is the render distance in blocks.
         */
        default float far(Entity camera, float renderDistanceBlocks) { return Float.NaN; }

        /** The distances to use, from vanilla's (already changed by earlier modifiers); applied before {@link #far}. */
        default FogRanges ranges(Entity camera, FogRanges ranges) { return ranges; }

    }

    /**
     * Every modifier, in phase order: each one sees the colour and distances the modifiers before it left. Register
     * through {@link #addModifier}; order a phase against another mod's with {@code MODIFIERS.addPhaseOrdering}.
     */
    public static final Hook<Modifier> MODIFIERS = Hook.notifying();
    private static boolean hooked;

    public static synchronized void addModifier(Modifier modifier) {
        addModifier(Hook.DEFAULT_PHASE, modifier);
    }

    /** A modifier in {@code phase}, so that it runs before or after another mod's ({@link #MODIFIERS}). */
    public static synchronized void addModifier(String phase, Modifier modifier) {
        MODIFIERS.register(phase, modifier);
        if (hooked) return;
        hooked = true;
        //? if neoforge {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW,
                (net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) -> {
                    Entity camera = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
                    if (!active(camera)) return;
                    Vec3 out = color(camera, new Vec3(event.getRed(), event.getGreen(), event.getBlue()));
                    event.setRed((float) out.x);
                    event.setGreen((float) out.y);
                    event.setBlue((float) out.z);
                });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW,
                (net.neoforged.neoforge.client.event.ViewportEvent.RenderFog event) -> {
                    Entity camera = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
                    //? if >=1.21.11 {
                    applyDistances(event.getFogData(), camera, event.getFogData().renderDistanceEnd);
                    //?} else {
                    /*float[] out = legacy(camera, event.getMode() == FogRenderer.FogMode.FOG_TERRAIN,
                            event.getNearPlaneDistance(), event.getFarPlaneDistance());
                    if (out == null) return;
                    event.setNearPlaneDistance(out[0]);
                    event.setFarPlaneDistance(out[1]);
                    if (out[2] != 0.0F) event.setFogShape(com.mojang.blaze3d.shaders.FogShape.SPHERE);
                    event.setCanceled(true);
                    *///?}
                });
        //?} elif forge {
        /*net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOW,
                (net.minecraftforge.client.event.ViewportEvent.ComputeFogColor event) -> {
                    Entity camera = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
                    if (!active(camera)) return;
                    Vec3 out = color(camera, new Vec3(event.getRed(), event.getGreen(), event.getBlue()));
                    event.setRed((float) out.x);
                    event.setGreen((float) out.y);
                    event.setBlue((float) out.z);
                });
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOW,
                (net.minecraftforge.client.event.ViewportEvent.RenderFog event) -> {
                    float[] out = legacy(net.minecraft.client.Minecraft.getInstance().getCameraEntity(),
                            event.getMode() == FogRenderer.FogMode.FOG_TERRAIN,
                            event.getNearPlaneDistance(), event.getFarPlaneDistance());
                    if (out == null) return;
                    event.setNearPlaneDistance(out[0]);
                    event.setFarPlaneDistance(out[1]);
                    if (out[2] != 0.0F) event.setFogShape(com.mojang.blaze3d.shaders.FogShape.SPHERE);
                    event.setCanceled(true);
                });
        *///?}
    }

    /** The render distance in blocks, as the fog code reads it ({@code options.renderDistance * 16}). */
    public static float renderDistanceBlocks() {
        return net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F;
    }

    /** The distance vanilla passed to the legacy setupFog: the terrain pass uses at least 32 blocks. */
    private static float legacyFogDistance(boolean terrain) {
        return terrain ? Math.max(renderDistanceBlocks(), 32.0F) : renderDistanceBlocks();
    }

    /**
     * Below 26.1: the near and far of one fog pass after the active modifiers' {@link Modifier#ranges} and
     * {@link Modifier#far}, as {@code {near, far, 1 when the shape must be a sphere}}; null when nothing changes.
     */
    public static float[] legacy(Entity camera, boolean terrain, float near, float far) {
        return legacy(camera, terrain, near, far, legacyFogDistance(terrain));
    }

    /** As {@link #legacy(Entity, boolean, float, float)} with the render distance the caller's vanilla pass used. */
    public static float[] legacy(Entity camera, boolean terrain, float near, float far, float renderDistanceBlocks) {
        if (!active(camera)) return null;
        FogRanges out = ranges(camera, new FogRanges(near, far, near, far, far, far));
        float outNear = terrain ? Math.min(out.envStart, out.renderStart) : near;
        float outFar = terrain ? Math.min(out.envEnd, out.renderEnd) : out.skyEnd;
        float cap = far(camera, renderDistanceBlocks);
        boolean sphere = !Float.isNaN(cap);
        if (sphere) {
            outNear = 0.0F;
            outFar = cap;
        }
        if (!sphere && outNear == near && outFar == far) return null;
        return new float[] {outNear, outFar, sphere ? 1.0F : 0.0F};
    }

    //? if >=1.21.11 {
    /** Writes the active modifiers' distances using this invocation's caller distance, in blocks. */
    public static void applyDistances(FogData data, Entity camera,
                                      float renderDistanceBlocks) {
        if (!active(camera)) return;
        FogRanges scaled = ranges(camera, new FogRanges(data.environmentalStart, data.environmentalEnd,
                data.renderDistanceStart, data.renderDistanceEnd, data.skyEnd, data.cloudEnd));
        data.environmentalStart = scaled.envStart;
        data.environmentalEnd = scaled.envEnd;
        data.renderDistanceStart = scaled.renderStart;
        data.renderDistanceEnd = scaled.renderEnd;
        data.skyEnd = scaled.skyEnd;
        data.cloudEnd = scaled.cloudEnd;
        float far = far(camera, renderDistanceBlocks);
        if (Float.isNaN(far)) return;
        data.environmentalStart = 0.0F;
        data.environmentalEnd = far;
        data.skyEnd = Math.min(data.skyEnd, far);
        data.cloudEnd = Math.min(data.cloudEnd, far);
    }
    //?}

    /** Whether the client's camera sits in water (26.1 fluid-in-camera; earlier the camera entity's eye). */
    public static boolean cameraInWater() {
        //? if >=26.4 {
        /*return Minecraft.getInstance().gameRenderer.getMainCamera().getFogType() == FogType.WATER;
        *///?} elif >=1.21.11 {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera()
                == FogType.WATER;
        //?} else {
        /*var camera = Minecraft.getInstance().getCameraEntity();
        return camera != null && camera.isEyeInFluid(FluidTags.WATER);
        *///?}
    }

    /** Whether the camera is in air: 1.21.11 {@code NONE} or {@code ATMOSPHERIC}; earlier {@code NONE}. */
    public static boolean cameraInAir(Camera camera) {
        //? if >=26.4 {
        /*FogType type = camera.getFogType();
        *///?} else {
        FogType type = camera.getFluidInCamera();
        //?}
        //? if >=1.21.11 {
        return type == FogType.NONE || type == FogType.ATMOSPHERIC;
        //?} else {
        /*return type == FogType.NONE;
        *///?}
    }

    public static boolean active(Entity camera) {
        if (MODIFIERS.isEmpty() || camera == null) return false;
        for (Modifier modifier : MODIFIERS) if (modifier.active(camera)) return true;
        return false;
    }

    public static Vec3 color(Entity camera, Vec3 rgb) {
        for (Modifier modifier : MODIFIERS) if (modifier.active(camera)) rgb = modifier.color(camera, rgb);
        return rgb;
    }

    /** The nearest far distance any active modifier asks for, or NaN when none does. */
    public static float far(Entity camera, float renderDistanceBlocks) {
        float out = Float.NaN;
        if (MODIFIERS.isEmpty() || camera == null) return out;
        for (Modifier modifier : MODIFIERS) {
            if (!modifier.active(camera)) continue;
            float far = modifier.far(camera, renderDistanceBlocks);
            if (!Float.isNaN(far) && (Float.isNaN(out) || far < out)) out = far;
        }
        return out;
    }

    /** The ranges after every active modifier, in phase order. */
    public static FogRanges ranges(Entity camera, FogRanges ranges) {
        if (MODIFIERS.isEmpty() || camera == null) return ranges;
        for (Modifier modifier : MODIFIERS) if (modifier.active(camera)) ranges = modifier.ranges(camera, ranges);
        return ranges;
    }
}
