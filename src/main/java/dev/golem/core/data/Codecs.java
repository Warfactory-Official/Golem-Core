package dev.golem.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;
import java.util.Optional;
import java.util.function.Function;

/** DataFixerUpper spellings that moved between the 1.20.1 and 1.20.5 DFU lines. */
public final class Codecs {

    private Codecs() {}

    /**
     * {@code keyCodec.dispatch(key, type, codec)} where each variant is a {@link MapCodec}; the 1.20.1 DFU
     * only accepts plain codecs there, so the map codec is wrapped for it.
     */
    public static <K, E> Codec<E> dispatch(Codec<K> keyCodec, String key, Function<? super E, ? extends K> type,
                                           Function<? super K, ? extends MapCodec<? extends E>> codec) {
        //? if >=1.20.5 {
        return keyCodec.dispatch(key, type, codec);
        //?} else {
        /*return keyCodec.dispatch(key, type, k -> codec.apply(k).codec());
        *///?}
    }

    /**
     * {@code keyCodec.partialDispatch(key, type, codec)} (failing lookups) where each variant is a {@link MapCodec}; the
     * 1.20.1 DFU only accepts plain codecs there, so the map codec is wrapped for it.
     */
    public static <K, E> Codec<E> partialDispatch(Codec<K> keyCodec, String key,
                                                  Function<? super E, ? extends DataResult<? extends K>> type,
                                                  Function<? super K, ? extends DataResult<? extends MapCodec<? extends E>>> codec) {
        //? if >=1.20.5 {
        return keyCodec.partialDispatch(key, type, codec);
        //?} else {
        /*return keyCodec.partialDispatch(key, type, k -> codec.apply(k).map(MapCodec::codec));
        *///?}
    }

    /**
     * An optional field that fails on a value it cannot decode, as {@code optionalFieldOf} does from 1.20.5; the 1.20.1
     * DFU's {@code optionalFieldOf} reads such a value as absent.
     */
    public static <A> MapCodec<Optional<A>> strictOptionalField(Codec<A> codec, String name) {
        //? if >=1.20.5 {
        return codec.optionalFieldOf(name);
        //?} else {
        /*return new MapCodec<>() {
            @Override
            public <T> com.mojang.serialization.RecordBuilder<T> encode(Optional<A> input,
                    com.mojang.serialization.DynamicOps<T> ops, com.mojang.serialization.RecordBuilder<T> prefix) {
                return input.isPresent() ? prefix.add(name, codec.encodeStart(ops, input.get())) : prefix;
            }

            @Override
            public <T> DataResult<Optional<A>> decode(com.mojang.serialization.DynamicOps<T> ops,
                    com.mojang.serialization.MapLike<T> input) {
                T value = input.get(name);
                return value == null ? DataResult.success(Optional.empty()) : codec.parse(ops, value).map(Optional::of);
            }

            @Override
            public <T> java.util.stream.Stream<T> keys(com.mojang.serialization.DynamicOps<T> ops) {
                return java.util.stream.Stream.of(ops.createString(name));
            }
        };
        *///?}
    }

    /** A string codec bounded to {@code [min, max]} characters; 26.1 has {@code Codec.string}, below it the plain codec is validated. */
    public static Codec<String> boundedString(int min, int max) {
        //? if >=26.1 {
        return Codec.string(min, max);
        //?} else {
        /*return validated(Codec.STRING, value -> value.length() >= min && value.length() <= max
                ? DataResult.success(value)
                : DataResult.error(() -> "String length out of range [" + min + ", " + max + "]"));
        *///?}
    }

    /** {@code codec} that rejects, on decode and encode, every value {@code check} turns into an error. */
    public static <T> Codec<T> validated(Codec<T> codec, Function<T, DataResult<T>> check) {
        return codec.flatXmap(check, check);
    }

    /** The success value, or an {@link IllegalStateException} carrying the error message. */
    public static <T> T orThrow(DataResult<T> result) {
        return orThrow(result, IllegalStateException::new);
    }

    /** The success value, or the exception {@code error} builds from the error message ({@code getOrThrow(boolean, Consumer)} on 1.20.1). */
    public static <T> T orThrow(DataResult<T> result, Function<String, ? extends RuntimeException> error) {
        //? if >=1.20.5 {
        return result.getOrThrow(error::apply);
        //?} else {
        /*return result.getOrThrow(false, message -> {
            throw error.apply(message);
        });
        *///?}
    }
}
