package dev.golem.core.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import dev.golem.core.client.ShaderPacks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//? if <1.21.11 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.TextureAtlas;
*///?}
//? if >=1.21.11 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
//?}

/**
 * The base class for a mod's own textured, camera-facing particle.
 *
 * <p>26.1 merged {@code TextureSheetParticle} into {@code SingleQuadParticle} and replaced per-particle
 * GL state with an immutable {@code Layer} record; below 26.1 the two classes are separate and the render
 * type sets GL state by hand. Both eras give a subclass a sprite, a camera-facing quad and a roll angle,
 * so this shim reconciles the spelling and subclasses are written once.
 *
 * <ul>
 *   <li><b>Do not hand-roll the billboard.</b> 1.12 particles overrode {@code renderParticle} and
 *       built the quad themselves. {@code SingleQuadParticle.extract} already does camera-facing plus
 *       a {@code roll} rotation: set {@link #oRoll}/{@link #roll}.
 *   <li><b>Fullbright is a lighting override, not a blend mode.</b> The 1.12 idiom of
 *       {@code getBrightnessForRender() -> 0xF000F0} maps onto {@link ParticleLayer#EMISSIVE}, which
 *       is handled here, so subclasses should not override the light method.
 * </ul>
 *
 * <p>Client-only.
 */
public abstract class CompatParticle extends
        //? if >=1.21.11 {
        net.minecraft.client.particle.SingleQuadParticle
        //?} else {
        /*net.minecraft.client.particle.TextureSheetParticle
        *///?}
{

    /** Full sky+block light, the modern spelling of 1.12's {@code 0xF000F0}. */
    private static final int FULLBRIGHT = 0xF000F0;
    // Faint and premultiplied quads below this draw at it under a shader pack. A higher floor keeps more of a soft
    // sprite's edge texels through the pack's alpha test; 0.4 kept haze closest to its look without a pack.
    private static final float PACK_ALPHA_FLOOR = 0.4F;

    private int lightOverride = -1;
    private ParticleLayer golemLayer = ParticleLayer.TRANSLUCENT;
    private boolean golemFaint;
    private boolean golemFogless;
    private boolean planeOriented;
    private float planeYaw;
    private float planePitch;

    //? if >=1.21.11 {
    // PARTICLE_SNIPPET keeps the vanilla particle atlas bindings while this replaces only blend/depth.
    // The loader hooks register this pipeline alongside their normal particle pipeline registration.
    public static final RenderPipeline ADDITIVE_PIPELINE = WorldPipelines.add(PipelineStates.depth(PipelineStates.blend(RenderPipeline.builder(VanillaPipelines.PARTICLE_SNIPPET)
            .withLocation("pipeline/golem_particle_additive"), BlendFunction.ADDITIVE),
            PipelineStates.Depth.LESS_OR_EQUAL, false).build(), VanillaPipelines.TRANSLUCENT_PARTICLE);
    private static final net.minecraft.client.particle.SingleQuadParticle.Layer ADDITIVE_LAYER = layer(ADDITIVE_PIPELINE);

    /** A translucent particle-atlas layer drawn by {@code pipeline}, which has no OIT stages (26.4 asks per stage). */
    static net.minecraft.client.particle.SingleQuadParticle.Layer layer(RenderPipeline pipeline) {
        //? if >=26.4 {
        /*return new net.minecraft.client.particle.SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES,
                stage -> stage == null ? pipeline : null);
        *///?} else {
        return new net.minecraft.client.particle.SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, pipeline);
        //?}
    }
    //?}
    //? if <1.21.11 {
    /*private static final net.minecraft.client.particle.ParticleRenderType ADDITIVE_LAYER =
            new net.minecraft.client.particle.ParticleRenderType() {
                //? if >=1.21 {
                @Override
                public com.mojang.blaze3d.vertex.BufferBuilder begin(
                        com.mojang.blaze3d.vertex.Tesselator tesselator,
                        net.minecraft.client.renderer.texture.TextureManager textureManager) {
                    RenderSystem.depthMask(false);
                    RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
                    FaintParticleLayers.bindLightmap();
                    RenderSystem.enableBlend();
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                    return tesselator.begin(VertexFormat.Mode.QUADS,
                            com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE);
                }
                //?} else {
                /^@Override
                public void begin(com.mojang.blaze3d.vertex.BufferBuilder buffer,
                        net.minecraft.client.renderer.texture.TextureManager textureManager) {
                    RenderSystem.depthMask(false);
                    RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
                    FaintParticleLayers.bindLightmap();
                    RenderSystem.enableBlend();
                    RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                    buffer.begin(VertexFormat.Mode.QUADS,
                            com.mojang.blaze3d.vertex.DefaultVertexFormat.PARTICLE);
                }
                ^///?}

                //? if <1.21 {
                /^@Override
                public void end(com.mojang.blaze3d.vertex.Tesselator tesselator) {
                    tesselator.end();
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.depthMask(true);
                    RenderSystem.disableBlend();
                }
                ^///?}

                @Override
                public String toString() {
                    return "GOLEM_PARTICLE_ADDITIVE";
                }
            };
    *///?}

    //? if fabric && <1.21.11 {
    /*static {
        // Vanilla's ParticleEngine draws only the render types listed in its RENDER_ORDER (NeoForge and Forge patch it
        // to draw every type that holds particles), so on Fabric a particle in one of Core's own layers would be ticked and
        // never drawn. They are appended once, after vanilla's; the field is widened by golemcore.legacy*.accesswidener.
        java.util.List<net.minecraft.client.particle.ParticleRenderType> order =
                new java.util.ArrayList<>(net.minecraft.client.particle.ParticleEngine.RENDER_ORDER);
        for (net.minecraft.client.particle.ParticleRenderType type : java.util.List.of(ADDITIVE_LAYER,
                FaintParticleLayers.TRANSLUCENT, FaintParticleLayers.ADDITIVE, FaintParticleLayers.FOGLESS_ADDITIVE,
                FaintParticleLayers.PREMULTIPLIED)) {
            if (!order.contains(type)) order.add(type);
        }
        net.minecraft.client.particle.ParticleEngine.RENDER_ORDER = java.util.List.copyOf(order);
    }
    *///?}

    protected CompatParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        //? if >=1.21.11 {
        super(level, x, y, z, sprite);
        //?} else {
        /*super(level, x, y, z);
        this.setSprite(sprite);
        *///?}
    }

    protected CompatParticle(ClientLevel level, double x, double y, double z,
            double xa, double ya, double za, TextureAtlasSprite sprite) {
        //? if >=1.21.11 {
        super(level, x, y, z, xa, ya, za, sprite);
        //?} else {
        /*super(level, x, y, z, xa, ya, za);
        this.setSprite(sprite);
        *///?}
    }

    /** Chooses how this particle's quad is drawn. Call from the subclass constructor. */
    protected final void setLayer(ParticleLayer layer) {
        this.golemLayer = layer;
    }

    /**
     * Draws every fragment whose alpha is above zero, and writes no depth: a 1.7 particle that set
     * {@code glAlphaFunc(GL_GREATER, 0)} (or disabled the alpha test) and {@code glDepthMask(false)}. Vanilla's particle
     * shader discards below alpha 0.1 on every node, which hides a faint particle completely (1.7's white-phosphorus haze
     * never exceeds 0.025). Keeps this particle's {@link ParticleLayer} blend and light; call from the constructor.
     */
    protected final void keepFaintFragments() {
        this.golemFaint = true;
    }

    /** 1.7's additive pass inside {@code glDisable(GL_FOG)}: fog would light a black-backed sprite as a square. */
    protected final void drawAdditiveWithoutFog() {
        this.setLayer(ParticleLayer.ADDITIVE);
        this.golemFaint = true;
        this.golemFogless = true;
    }

    /** 1.7's flat quad: in XZ before {@code glRotated(yaw, Y)}, {@code glRotated(pitch, X)}, both faces drawn. */
    public final void setPlaneOrientation(float yaw, float pitch) {
        this.planeOriented = true;
        this.planeYaw = yaw;
        this.planePitch = pitch;
    }

    /** The layer this particle draws with. */
    public final ParticleLayer layer() {
        return this.golemLayer;
    }

    /**
     * Sets the quad's edge length. {@code quadSize} is the modern name for 1.12's
     * {@code particleScale}, but it is {@code protected} in a different package, so subclasses ported
     * from 1.12 get a setter rather than a field assignment.
     */
    protected final void setQuadSize(float size) {
        this.quadSize = size;
    }

    /** The current quad edge length. */
    protected final float quadSize() {
        return this.quadSize;
    }

    /**
     * Whether the quad should lie flat on the ground instead of facing the camera.
     *
     * <p>Settled ash and scorch decals want a horizontal quad. 1.21+ expresses it as a
     * {@code FacingCameraMode}, a rotation the engine applies instead of the camera's, so "flat" is
     * a quarter turn about X, and {@code roll}, applied afterwards, still spins it in place.
     *
     * <p>The Core-owned plane orientation seam works on both eras. This flat-particle convenience is
     * limited to 1.21+, where vanilla exposes a facing-mode hook.
     */
    protected boolean isFlatOnGround() {
        return false;
    }

    //? if >=1.21 {
    @Override
    public net.minecraft.client.particle.SingleQuadParticle.FacingCameraMode getFacingCameraMode() {
        if (this.planeOriented) {
            return (target, camera, partialTick) -> target.identity()
                    .rotateY((float) Math.toRadians(this.planeYaw))
                    .rotateX((float) Math.toRadians(this.planePitch - 90F));
        }
        if (!this.isFlatOnGround()) return super.getFacingCameraMode();
        return (target, camera, partialTick) -> target.rotationX((float) (-Math.PI / 2D));
    }
    //?}

    /**
     * Called once per frame, just before the quad is built, with the frame's partial tick.
     *
     * <p>The seam for 1.12 particles that animated colour ramps, alpha fades and size curves inside
     * {@code renderParticle}. The engine reads {@code rCol}/{@code gCol}/{@code bCol}/{@code alpha} off
     * the fields and calls {@code getQuadSize(partialTick)}, so set the colour fields here and override
     * {@code getQuadSize} for the size curve.
     *
     * <p>Do <b>not</b> put GL state changes here: there is nowhere for them to go on 26.1. A particle
     * that needs a different blend mode wants a {@link ParticleLayer}.
     */
    protected void updateForFrame(float partialTick) {}

    /**
     * Receives one quad of a particle that draws several: {@code d*} offset the particle's own
     * interpolated position in world units, {@code size} is the quad's half-edge.
     */
    @FunctionalInterface
    public interface QuadSink {
        void quad(float dx, float dy, float dz, float size);
    }

    /**
     * Emits this particle's quads. The default emits the single camera-facing quad vanilla draws.
     *
     * <p>Override to draw a <b>cluster</b>. Some HBM particles are more than one quad
     * ({@code ParticleRocketFlame} is ten); {@code SingleQuadParticle} emits exactly one.
     *
     * <p>The quads share this particle's position, rotation, sprite and light, but <b>not</b>
     * necessarily its colour: {@code setColor}/{@code setAlpha} may be called between emissions.
     */
    protected void emitQuads(QuadSink sink, float partialTick) {
        sink.quad(0F, 0F, 0F, this.getQuadSize(partialTick));
    }

    // The per-frame entry point: 26.1 extracts into a render state, older versions write vertices
    // directly. Both are called once per particle per frame, which is all updateForFrame needs, and
    // both then route the quads through emitQuads so a cluster particle works on either era.
    //? if >=1.21.11 {
    @Override
    public void extract(net.minecraft.client.renderer.state.level.QuadParticleRenderState renderState,
            net.minecraft.client.Camera camera, float partialTick) {
        this.updateForFrame(partialTick);

        org.joml.Quaternionf rotation = new org.joml.Quaternionf();
        this.getFacingCameraMode().setRotation(rotation, camera, partialTick);
        if (this.roll != 0.0F) {
            rotation.rotateZ(net.minecraft.util.Mth.lerp(partialTick, this.oRoll, this.roll));
        }

        net.minecraft.world.phys.Vec3 cameraPos = camera.position();
        float baseX = (float) (net.minecraft.util.Mth.lerp(partialTick, this.xo, this.x) - cameraPos.x());
        float baseY = (float) (net.minecraft.util.Mth.lerp(partialTick, this.yo, this.y) - cameraPos.y());
        float baseZ = (float) (net.minecraft.util.Mth.lerp(partialTick, this.zo, this.z) - cameraPos.z());
        //? if >=26.1 {
        int light = this.getLightCoords(partialTick);
        //?} else {
        /*int light = this.getLightColor(partialTick);
        *///?}

        int[] quad = {0};
        this.emitQuads((dx, dy, dz, size) -> renderState.add(this.getLayer(),
                baseX + dx, baseY + dy, baseZ + dz,
                rotation.x, rotation.y, rotation.z, rotation.w, size,
                this.getU0(), this.getU1(), this.getV0(), this.getV1(),
                this.golemColor(quad[0]++),
                light), partialTick);
        if (!this.planeOriented) return;
        quad[0] = 0;
        org.joml.Quaternionf back = new org.joml.Quaternionf(rotation).rotateX((float) Math.PI);
        this.emitQuads((dx, dy, dz, size) -> renderState.add(this.getLayer(),
                baseX + dx, baseY + dy, baseZ + dz,
                back.x, back.y, back.z, back.w, size,
                this.getU0(), this.getU1(), this.getV0(), this.getV1(),
                this.golemColor(quad[0]++),
                light), partialTick);
    }
    //?} else {
    /*@Override
    public void render(com.mojang.blaze3d.vertex.VertexConsumer buffer,
            net.minecraft.client.Camera camera, float partialTick) {
        this.updateForFrame(partialTick);

        org.joml.Quaternionf rotation;
        //? if >=1.21 {
        rotation = new org.joml.Quaternionf();
        this.getFacingCameraMode().setRotation(rotation, camera, partialTick);
        //?} else {
        /^// 1.20.1 has no FacingCameraMode seam; the camera's own rotation is all there is.
        rotation = this.planeOriented
                ? new org.joml.Quaternionf().rotateY((float) Math.toRadians(this.planeYaw))
                        .rotateX((float) Math.toRadians(this.planePitch - 90F))
                : new org.joml.Quaternionf(camera.rotation());
        ^///?}
        if (this.roll != 0.0F) {
            rotation.rotateZ(net.minecraft.util.Mth.lerp(partialTick, this.oRoll, this.roll));
        }

        net.minecraft.world.phys.Vec3 cameraPos = camera.getPosition();
        float baseX = (float) (net.minecraft.util.Mth.lerp((double) partialTick, this.xo, this.x) - cameraPos.x());
        float baseY = (float) (net.minecraft.util.Mth.lerp((double) partialTick, this.yo, this.y) - cameraPos.y());
        float baseZ = (float) (net.minecraft.util.Mth.lerp((double) partialTick, this.zo, this.z) - cameraPos.z());
        int light = this.getLightColor(partialTick);

        // 1.20.1's Camera.rotation() is rotationYXZ(-yaw, pitch, 0), 1.21's rotationYXZ(pi - yaw, -pitch, roll): the
        // two face opposite ways, and vanilla 1.20.1 SingleQuadParticle mirrors the corners in x to keep the quad's
        // front toward the camera. With 1.21's corner order a camera-facing quad was back-face culled on 1.20.1.
        //? if >=1.21 {
        final float sx = 1F;
        //?} else {
        /^final float sx = this.planeOriented ? 1F : -1F;
        ^///?}
        int[] quad = {0};
        this.emitQuads((dx, dy, dz, size) -> {
            float alpha = golemAlpha(quad[0]++);
            float x = baseX + dx;
            float y = baseY + dy;
            float z = baseZ + dz;
            golemQuadVertex(buffer, rotation, x, y, z,  sx, -1F, size, this.getU1(), this.getV1(), alpha, light);
            golemQuadVertex(buffer, rotation, x, y, z,  sx,  1F, size, this.getU1(), this.getV0(), alpha, light);
            golemQuadVertex(buffer, rotation, x, y, z, -sx,  1F, size, this.getU0(), this.getV0(), alpha, light);
            golemQuadVertex(buffer, rotation, x, y, z, -sx, -1F, size, this.getU0(), this.getV1(), alpha, light);
            if (!this.planeOriented) return;
            golemQuadVertex(buffer, rotation, x, y, z, -sx, -1F, size, this.getU0(), this.getV1(), alpha, light);
            golemQuadVertex(buffer, rotation, x, y, z, -sx,  1F, size, this.getU0(), this.getV0(), alpha, light);
            golemQuadVertex(buffer, rotation, x, y, z,  sx,  1F, size, this.getU1(), this.getV0(), alpha, light);
            golemQuadVertex(buffer, rotation, x, y, z,  sx, -1F, size, this.getU1(), this.getV1(), alpha, light);
        }, partialTick);
    }

    /^* One corner of a particle quad. The particle vertex format is position/uv/colour/light only. ^/
    private void golemQuadVertex(com.mojang.blaze3d.vertex.VertexConsumer buffer, org.joml.Quaternionf rotation,
            float x, float y, float z, float cornerX, float cornerY, float size, float u, float v, float alpha,
            int light) {
        org.joml.Vector3f corner = new org.joml.Vector3f(cornerX, cornerY, 0.0F)
                .rotate(rotation).mul(size).add(x, y, z);
        //? if >=1.21 {
        buffer.addVertex(corner.x(), corner.y(), corner.z())
                .setUv(u, v)
                .setColor(golemChannel(this.rCol), golemChannel(this.gCol), golemChannel(this.bCol),
                        alpha)
                .setLight(light);
        //?} else {
        /^buffer.vertex(corner.x(), corner.y(), corner.z())
                .uv(u, v)
                .color(golemChannel(this.rCol), golemChannel(this.gCol), golemChannel(this.bCol),
                        alpha)
                .uv2(light)
                .endVertex();
        ^///?}
    }
    *///?}

    //? if >=1.21.11 {
    private int golemColor(int quad) {
        return net.minecraft.util.ARGB.colorFromFloat(golemAlpha(quad), golemChannel(this.rCol),
                golemChannel(this.gCol), golemChannel(this.bCol));
    }
    //?}

    // A pack's particle program discards fragments whose alpha (texture x vertex) is 0.1 or less, which hides a faint
    // particle whole. Below the floor each quad is drawn at the floor with probability alpha / floor, fixed per quad.
    // A premultiplied quad adds its colour at any alpha, so it is drawn at the floor, or at its brightest channel where
    // that is lower: it hides a little more of what lies behind it, and still fades out with its colour.
    private float golemAlpha(int quad) {
        float alpha = golemChannel(this.alpha);
        if (this.golemLayer == ParticleLayer.PREMULTIPLIED) {
            if (alpha >= PACK_ALPHA_FLOOR || !ShaderPacks.inUse()) return alpha;
            float brightest = Math.max(golemChannel(this.rCol), Math.max(golemChannel(this.gCol), golemChannel(this.bCol)));
            return Math.max(alpha, Math.min(PACK_ALPHA_FLOOR, brightest));
        }
        if (!this.golemFaint || alpha <= 0F || alpha >= PACK_ALPHA_FLOOR || !ShaderPacks.inUse()) return alpha;
        float keep = ((System.identityHashCode(this) + quad) * 0x9E3779B9 >>> 8 & 0xFFFF) / 65536F;
        return keep * PACK_ALPHA_FLOOR < alpha ? PACK_ALPHA_FLOOR : 0F;
    }

    /** 1.7's Tessellator clamped each channel; packing a fade below zero wraps it to nearly opaque. */
    private static float golemChannel(float value) {
        return Math.max(0F, Math.min(1F, value));
    }

    /** Packed sky/block light, or -1 for the particle layer's lighting. */
    protected final void setLightOverride(int light) {
        lightOverride = light;
    }

    //? if >=26.1 {
    @Override
    protected int getLightCoords(float partialTick) {
        return lightOverride >= 0 ? lightOverride : this.golemLayer.isFullbright() ? FULLBRIGHT : super.getLightCoords(
                partialTick);
    }
    //?} else {
    /*@Override
    protected int getLightColor(float partialTick) {
        return lightOverride >= 0 ? lightOverride : this.golemLayer.isFullbright() ? FULLBRIGHT : super.getLightColor(partialTick);
    }
    *///?}

    //? if >=1.21.11 {
    @Override
    protected net.minecraft.client.particle.SingleQuadParticle.Layer getLayer() {
        if (this.golemLayer == ParticleLayer.PREMULTIPLIED) return FaintParticleLayers.PREMULTIPLIED;
        if (this.golemFogless) return FaintParticleLayers.FOGLESS_ADDITIVE;
        if (this.golemFaint) {
            return this.golemLayer == ParticleLayer.ADDITIVE ? FaintParticleLayers.ADDITIVE : FaintParticleLayers.TRANSLUCENT;
        }
        return this.golemLayer == ParticleLayer.ADDITIVE ? ADDITIVE_LAYER
                : net.minecraft.client.particle.SingleQuadParticle.Layer.TRANSLUCENT;
    }
    //?} else {
    /*@Override
    public net.minecraft.client.particle.ParticleRenderType getRenderType() {
        if (this.golemLayer == ParticleLayer.PREMULTIPLIED) return FaintParticleLayers.PREMULTIPLIED;
        if (this.golemFogless) return FaintParticleLayers.FOGLESS_ADDITIVE;
        if (this.golemFaint) {
            return this.golemLayer == ParticleLayer.ADDITIVE ? FaintParticleLayers.ADDITIVE : FaintParticleLayers.TRANSLUCENT;
        }
        return this.golemLayer == ParticleLayer.ADDITIVE ? ADDITIVE_LAYER
                : net.minecraft.client.particle.ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
    *///?}
}
