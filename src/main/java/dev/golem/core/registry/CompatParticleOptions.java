package dev.golem.core.registry;

import net.minecraft.core.particles.ParticleOptions;

/**
 * Particle options whose type comes from {@link ParticleOptionTypes#of}. From 1.21 the type carries the codecs and
 * this adds nothing; 1.20.1 options serialise themselves, which this does through the codecs the type was made with.
 */
public interface CompatParticleOptions extends ParticleOptions {
    //? if <1.21 {
    /*@Override
    default void writeToNetwork(net.minecraft.network.FriendlyByteBuf buffer) {
        ParticleOptionTypes.write(this, buffer);
    }

    @Override
    default String writeToString() {
        return ParticleOptionTypes.toCommand(this);
    }
    *///?}
}
