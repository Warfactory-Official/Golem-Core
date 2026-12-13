package dev.golem.core.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;

/**
 * A particle that draws nothing itself: a ticking handle whose visuals a renderer owns elsewhere.
 *
 * <p>1.21.11 sorts particles by {@code getGroup()}; before that by {@code getRenderType()}, with an abstract
 * {@code render} that this leaves empty.
 *
 * <p>Client-only.
 */
public abstract class NoRenderParticle extends Particle {

    protected NoRenderParticle(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    protected NoRenderParticle(ClientLevel level, double x, double y, double z,
                               double motionX, double motionY, double motionZ) {
        super(level, x, y, z, motionX, motionY, motionZ);
    }

    //? if >=1.21.11 {
    @Override
    public ParticleRenderType getGroup() {
        return ParticleRenderType.NO_RENDER;
    }
    //?} else {
    /*@Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.NO_RENDER;
    }

    @Override
    public void render(com.mojang.blaze3d.vertex.VertexConsumer buffer, net.minecraft.client.Camera camera,
                       float partialTick) {
    }
    *///?}
}
