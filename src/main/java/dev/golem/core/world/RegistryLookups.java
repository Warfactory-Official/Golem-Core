package dev.golem.core.world;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** Registry-holder resolution whose lookup spelling changed across the supported range. */
public final class RegistryLookups {

    private RegistryLookups() {}

    /** Resolves a registered key from live dynamic registry access. */
    public static <T> Holder<T> holder(RegistryAccess registries, ResourceKey<Registry<T>> registry, ResourceKey<T> key) {
        //? if >=1.21.1 {
        return registries.lookupOrThrow(registry).getOrThrow(key);
        //?} else {
        /*return registries.registryOrThrow(registry).getHolderOrThrow(key);
        *///?}
    }

    /**
     * The registered id of {@code value} in a dynamic registry, or null when it is not registered. 1.21.11 reads
     * the registry with {@code lookupOrThrow}; before it, {@code registryOrThrow}.
     */
    public static <T> @Nullable
    //? if >=1.21.11 {
    Identifier
    //?} else {
    /*ResourceLocation
    *///?}
    key(RegistryAccess registries, ResourceKey<Registry<T>> registry, T value) {
        //? if >=1.21.11 {
        return registries.lookupOrThrow(registry).getKey(value);
        //?} else {
        /*return registries.registryOrThrow(registry).getKey(value);
        *///?}
    }

    /** The block registered as {@code id} (1.21.11 renamed {@code Registry.get(id)} to {@code getValue}). */
    public static Block block(
            //? if >=1.21.11 {
            Identifier
            //?} else {
            /*ResourceLocation
            *///?}
            id) {
        //? if >=1.21.11 {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id);
        //?} else {
        /*return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id);
        *///?}
    }
}
