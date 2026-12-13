package dev.golem.core.registry;

import com.mojang.serialization.MapCodec;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Particle types for {@link CompatParticleOptions}. From 1.21 a type holds a {@code MapCodec} and a
 * {@code StreamCodec}; 1.20.1 holds a plain codec and a {@code Deserializer}, whose command syntax here is the
 * options' SNBT compound (as the later versions parse it) and whose network form is the given writer and reader.
 */
public final class ParticleOptionTypes {

    private ParticleOptionTypes() {}

    /** A particle type for {@code T} with the given persistence/command codec and network writer and reader. */
    public static <T extends CompatParticleOptions> ParticleType<T> of(boolean overrideLimiter, MapCodec<T> codec,
            BiConsumer<FriendlyByteBuf, T> write, Function<FriendlyByteBuf, T> read) {
        //? if >=1.21 {
        var stream = net.minecraft.network.codec.StreamCodec.<FriendlyByteBuf, T>of(
                (output, value) -> write.accept(output, value), read::apply);
        return new ParticleType<T>(overrideLimiter) {
            @Override
            public MapCodec<T> codec() {
                return codec;
            }

            @Override
            public net.minecraft.network.codec.StreamCodec<? super FriendlyByteBuf, T> streamCodec() {
                return stream;
            }
        };
        //?} else {
        /*return new Legacy<>(overrideLimiter, codec, write, read);
        *///?}
    }

    //? if <1.21 {
    /*private static final class Legacy<T extends CompatParticleOptions> extends ParticleType<T> {
        private final MapCodec<T> mapCodec;
        private final BiConsumer<FriendlyByteBuf, T> write;

        Legacy(boolean overrideLimiter, MapCodec<T> codec, BiConsumer<FriendlyByteBuf, T> write,
               Function<FriendlyByteBuf, T> read) {
            super(overrideLimiter, new net.minecraft.core.particles.ParticleOptions.Deserializer<T>() {
                @Override
                public T fromCommand(ParticleType<T> type, com.mojang.brigadier.StringReader reader)
                        throws com.mojang.brigadier.exceptions.CommandSyntaxException {
                    reader.expect(' ');
                    var tag = new net.minecraft.nbt.TagParser(reader).readStruct();
                    return codec.codec().parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow(false, message -> {
                        throw new IllegalArgumentException(message);
                    });
                }

                @Override
                public T fromNetwork(ParticleType<T> type, FriendlyByteBuf buffer) {
                    return read.apply(buffer);
                }
            });
            this.mapCodec = codec;
            this.write = write;
        }

        @Override
        public com.mojang.serialization.Codec<T> codec() {
            return dev.golem.core.world.Dimensions.legacyCodec(mapCodec);
        }
    }

    @SuppressWarnings("unchecked")
    static void write(CompatParticleOptions options, FriendlyByteBuf buffer) {
        ((Legacy<CompatParticleOptions>) options.getType()).write.accept(buffer, options);
    }

    @SuppressWarnings("unchecked")
    static String toCommand(CompatParticleOptions options) {
        var type = (Legacy<CompatParticleOptions>) options.getType();
        var tag = type.mapCodec.codec().encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, options)
                      .getOrThrow(false, message -> {
                          throw new IllegalStateException(message);
                      });
        return net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(type) + " " + tag;
    }
    *///?}
}
