package dev.golem.core.world;

import com.mojang.serialization.Codec;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jspecify.annotations.Nullable;

/** Codec-backed SavedData with stable lookup and serialization across SavedData API revisions. */
public abstract class CompatSavedData<T extends CompatSavedData<T>> extends SavedData {

    protected abstract Codec<T> codec();

    /**
     * Hosted only. {@code DimensionDataStorage} is main-only: main fills, region workers read, a worker miss throws.
     * First access to each id MUST happen on main/exclusive (e.g. {@link #prime}).
     */
    private static final class Primed {
        static final ConcurrentHashMap<ServerLevel, ConcurrentHashMap<String, Object>> BY_LEVEL =
                new ConcurrentHashMap<>();
        /** Main-side probe found nothing; {@code get} replaces it on creation. */
        static final Object ABSENT = new Object();

        static {
            dev.golem.core.platform.Lifecycle.onLevelUnload((server, level) -> BY_LEVEL.remove(level));
        }
    }

    /** Loads {@code id} into the hosted worker-readable cache; call from main before workers need it. */
    public static <T extends CompatSavedData<T>> void prime(ServerLevel level, String id, Supplier<T> factory,
                                                             Codec<T> codec) {
        get(level, id, factory, codec);
    }

    /** As {@link #prime} but never creates; workers then see null from {@link #getIfPresent} until main creates it. */
    public static <T extends CompatSavedData<T>> void primeIfPresent(ServerLevel level, String id, Supplier<T> factory,
                                                                      Codec<T> codec) {
        getIfPresent(level, id, factory, codec);
    }

    @SuppressWarnings("unchecked")
    public static <T extends CompatSavedData<T>> T get(ServerLevel level, String id, Supplier<T> factory,
                                                          Codec<T> codec) {
        if (!Regions.hosted()) return load(level, id, factory, codec);
        var cache = Primed.BY_LEVEL.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
        Object hit = cache.get(id);
        if (hit != null && hit != Primed.ABSENT) return (T) hit;
        Regions.assertMainOrExclusive("CompatSavedData.get miss for " + id + " (prime it on main first)");
        T loaded = load(level, id, factory, codec);
        cache.put(id, loaded);
        return loaded;
    }

    private static <T extends CompatSavedData<T>> T load(ServerLevel level, String id, Supplier<T> factory,
                                                           Codec<T> codec) {
        //? if >=26.1 {
        return level.getDataStorage().computeIfAbsent(new net.minecraft.world.level.saveddata.SavedDataType<>(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(id.substring(0, id.indexOf(':')),
                        id.substring(id.indexOf(':') + 1)), factory, codec,
                net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_MAP_DATA));
        //?} elif >=1.21.11 {
        /*return level.getDataStorage().computeIfAbsent(new net.minecraft.world.level.saveddata.SavedDataType<>(
                legacyFileId(id), factory, codec, net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_MAP_DATA));
        *///?} elif >=1.21 {
        /*return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(factory,
                        (tag, registries) -> codec.parse(
                                net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, registries), tag)
                                .result().orElseGet(factory),
                        net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_MAP_DATA), legacyFileId(id));
        *///?} else {
        /*return level.getDataStorage().computeIfAbsent(
                tag -> codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result().orElseGet(factory), factory, legacyFileId(id));
        *///?}
    }

    /** As {@link #get} but never creates: null when the level has no such data yet. */
    @SuppressWarnings("unchecked")
    public static <T extends CompatSavedData<T>> @Nullable T getIfPresent(ServerLevel level, String id,
                                                                          Supplier<T> factory, Codec<T> codec) {
        if (!Regions.hosted()) return loadIfPresent(level, id, factory, codec);
        var cache = Primed.BY_LEVEL.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
        Object hit = cache.get(id);
        if (hit != null) return hit == Primed.ABSENT ? null : (T) hit;
        Regions.assertMainOrExclusive("CompatSavedData.getIfPresent miss for " + id + " (prime it on main first)");
        T loaded = loadIfPresent(level, id, factory, codec);
        cache.put(id, loaded != null ? loaded : Primed.ABSENT);
        return loaded;
    }

    private static <T extends CompatSavedData<T>> @Nullable T loadIfPresent(ServerLevel level, String id,
                                                                            Supplier<T> factory, Codec<T> codec) {
        //? if >=26.1 {
        return level.getDataStorage().get(new net.minecraft.world.level.saveddata.SavedDataType<>(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(id.substring(0, id.indexOf(':')),
                        id.substring(id.indexOf(':') + 1)), factory, codec,
                net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_MAP_DATA));
        //?} elif >=1.21.11 {
        /*return level.getDataStorage().get(new net.minecraft.world.level.saveddata.SavedDataType<>(
                legacyFileId(id), factory, codec, net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_MAP_DATA));
        *///?} elif >=1.21 {
        /*return level.getDataStorage().get(
                new SavedData.Factory<>(factory,
                        (tag, registries) -> codec.parse(
                                net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, registries), tag)
                                .result().orElseGet(factory),
                        net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_MAP_DATA), legacyFileId(id));
        *///?} else {
        /*return level.getDataStorage().get(
                tag -> codec.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result().orElseGet(factory), legacyFileId(id));
        *///?}
    }

    /**
     * Pre-26.1 SavedData uses this value as a filesystem basename. Keep a namespace in the identity while
     * replacing the colon Windows rejects; modern nodes retain the real {@code Identifier} above.
     */
    private static String legacyFileId(String id) {
        return id.replace(':', '_');
    }

    //? if >=1.21 && <1.21.11 {
    /*@Override
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag,
            net.minecraft.core.HolderLookup.Provider registries) {
        codec().encodeStart(net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, registries), self())
                .result().ifPresent(encoded -> {
                    if (encoded instanceof net.minecraft.nbt.CompoundTag compound) tag.merge(compound);
                });
        return tag;
    }

    @SuppressWarnings("unchecked")
    private T self() { return (T) this; }
    *///?} elif <1.21 {
    /*@Override
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
        codec().encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, self()).result().ifPresent(encoded -> {
            if (encoded instanceof net.minecraft.nbt.CompoundTag compound) tag.merge(compound);
        });
        return tag;
    }

    @SuppressWarnings("unchecked")
    private T self() {
        return (T) this;
    }
    *///?}
}
