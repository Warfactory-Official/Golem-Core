package dev.golem.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;

/** Field values in and out of a synced compound, through registry-aware ops when the registries are known. */
final class FieldTags {

    private FieldTags() {}

    static <T> void put(CompoundTag tag, String key, Codec<T> codec, T value, HolderLookup.Provider registries) {
        codec.encodeStart(ops(registries), value).result().ifPresent(encoded -> tag.put(key, encoded));
    }

    static <T> Optional<T> get(CompoundTag tag, String key, Codec<T> codec, HolderLookup.Provider registries) {
        Tag value = tag.get(key);
        return value == null ? Optional.empty() : codec.parse(ops(registries), value).result();
    }

    private static DynamicOps<Tag> ops(HolderLookup.Provider registries) {
        return registries == null ? NbtOps.INSTANCE : RegistryOps.create(NbtOps.INSTANCE, registries);
    }
}
