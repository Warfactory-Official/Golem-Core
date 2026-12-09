package dev.golem.core.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The sprite source type registry, which vanilla keeps private and only NeoForge publishes an event
 * for. Fabric and Forge register through this instead; see {@code Sprites.install()}.
 *
 * <p>On 26.1 the types are a late-bound id mapper of codecs instead of a {@code BiMap}, so the accessor's shape
 * differs. From 26.4 they are the client registry {@code SPRITE_SOURCE_TYPE}, so the accessor is empty there.
 */
//? if >=26.4 {
/*@Mixin(net.minecraft.client.renderer.texture.atlas.SpriteSources.class)
public interface SpriteSourceTypesAccess {
}
*///?} elif >=1.21.11 {
@Mixin(net.minecraft.client.renderer.texture.atlas.SpriteSources.class)
public interface SpriteSourceTypesAccess {

    @Accessor("ID_MAPPER")
    static net.minecraft.util.ExtraCodecs.LateBoundIdMapper<net.minecraft.resources.Identifier,
            com.mojang.serialization.MapCodec<? extends net.minecraft.client.renderer.texture.atlas.SpriteSource>>
            golem$idMapper() {
        throw new AssertionError("mixin accessor not applied");
    }
}
//?} else {
/*@Mixin(net.minecraft.client.renderer.texture.atlas.SpriteSources.class)
public interface SpriteSourceTypesAccess {

    @Accessor("TYPES")
    static com.google.common.collect.BiMap<net.minecraft.resources.ResourceLocation,
            net.minecraft.client.renderer.texture.atlas.SpriteSourceType> golem$types() {
        throw new AssertionError("mixin accessor not applied");
    }
}
*///?}
