package dev.golem.core.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.FrameSize;

//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Base for an atlas sprite source whose type was registered through {@link Sprites#registerSourceType}.
 *
 * <p>26.1 identifies a source by its codec; below it by a {@code SpriteSourceType} object. This class owns that
 * override, the {@code Output.add} supplier shape (a loader lambda from 1.21, a plain supplier on 1.20.1) and the
 * {@code SpriteContents} constructor's metadata argument. Client only.
 */
public abstract class CompatSpriteSource implements SpriteSource {

    private final Sprites.SourceType type;

    protected CompatSpriteSource(Sprites.SourceType type) {
        this.type = type;
    }

    //? if >=1.21.11 {
    @Override
    public final MapCodec<? extends SpriteSource> codec() {
        return type.codec();
    }
    //?} else {
    /*@Override
    public final net.minecraft.client.renderer.texture.atlas.SpriteSourceType type() {
        return type.type();
    }
    *///?}

    /** Adds a sprite whose contents are built when the stitcher asks for them. */
    public static void add(
            Output output,
            //? if >=1.21.11 {
            Identifier id,
            //?} else {
            /*ResourceLocation id,
            *///?}
            Supplier<SpriteContents> contents) {
        //? if >=1.21 {
        output.add(id, loader -> contents.get());
        //?} else {
        /*output.add(id, contents::get);
        *///?}
    }

    /** A still sprite with no animation metadata. */
    public static SpriteContents contents(
            //? if >=1.21.11 {
            Identifier id,
            //?} else {
            /*ResourceLocation id,
            *///?}
            NativeImage image) {
        var size = new FrameSize(image.getWidth(), image.getHeight());
        //? if >=1.21.11 {
        return new SpriteContents(id, size, image);
        //?} elif >=1.21 {
        /*return new SpriteContents(id, size, image, net.minecraft.server.packs.resources.ResourceMetadata.EMPTY);
        *///?} else {
        /*return new SpriteContents(id, size, image,
                net.minecraft.client.resources.metadata.animation.AnimationMetadataSection.EMPTY);
        *///?}
    }
}
