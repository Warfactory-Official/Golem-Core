package dev.golem.core.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import dev.golem.core.render.TextureHandles;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?} else {
import net.minecraft.client.renderer.texture.DynamicTexture;
//?}

//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Textures made from pixels at run time - legacy {@code TextureManager.getDynamicTextureLocation(name, new
 * DynamicTexture(bufferedImage))}. Pixels are always {@code 0xAARRGGBB}, row-major: {@code NativeImage} keeps ABGR in
 * memory below 26.1 and takes ARGB from 26.1, and its {@code DynamicTexture} constructor gained a debug label at 26.1;
 * both differences stay here. Client-only; call on the render thread.
 */
public final class DynamicTextures {

    /** The textures {@link #update} rewrites in place, by id. */
    //? if >=26.4 {
    /*private static final Map<Object, Uploaded> UPDATED = new HashMap<>();

    /^* 26.4 keeps no pixels with a texture: the image is kept here for {@link #update}. ^/
    private record Uploaded(NativeImage image, TextureResources resources) {}
    *///?} else {
    private static final Map<Object, DynamicTexture> UPDATED = new HashMap<>();
    //?}

    private DynamicTextures() {}

    /** Uploads {@code argb} ({@code width * height}) as {@code id}, replacing whatever was registered there. */
    public static void register(
            //? if >=1.21.11 {
            Identifier id,
            //?} else {
            /*ResourceLocation id,
            *///?}
            int width, int height, int[] argb) {
        NativeImage image = new NativeImage(width, height, false);
        write(image, width, height, argb);
        //? if >=26.4 {
        /*TextureResources resources = TextureResources.from2dImage(id::toString, image, TextureHandles.defaultSampler());
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
        Uploaded old = UPDATED.put(id, new Uploaded(image, resources));
        if (old != null) {
            old.image().close();
            old.resources().close();
        }
        *///?} else {
        //? if >=1.21.11 {
        DynamicTexture texture = new DynamicTexture(id::toString, image);
        //?} else {
        /*DynamicTexture texture = new DynamicTexture(image);
        *///?}
        Minecraft.getInstance().getTextureManager().register(id, texture);
        UPDATED.put(id, texture);
        //?}
    }

    /**
     * As {@link #register}, but rewrites and re-uploads the pixels of the texture this class last registered as
     * {@code id} when its size is unchanged, so a texture redrawn every frame allocates nothing.
     */
    public static void update(
            //? if >=1.21.11 {
            Identifier id,
            //?} else {
            /*ResourceLocation id,
            *///?}
            int width, int height, int[] argb) {
        //? if >=26.4 {
        /*Uploaded texture = UPDATED.get(id);
        NativeImage image = texture == null ? null : texture.image();
        *///?} else {
        DynamicTexture texture = UPDATED.get(id);
        NativeImage image = texture == null ? null : texture.getPixels();
        //?}
        if (image == null || image.getWidth() != width || image.getHeight() != height) {
            register(id, width, height, argb);
            return;
        }
        write(image, width, height, argb);
        //? if >=26.4 {
        /*image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.resources().texture());
        *///?} else {
        texture.upload();
        //?}
    }

    private static void write(NativeImage image, int width, int height, int[] argb) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = argb[y * width + x];
                //? if >=1.21.11 {
                image.setPixel(x, y, pixel);
                //?} else {
                /*image.setPixelRGBA(x, y, (pixel & 0xFF00FF00) | ((pixel >> 16) & 0xFF) | ((pixel & 0xFF) << 16));
                *///?}
            }
        }
    }

    /**
     * Decodes a PNG into {@code 0xAARRGGBB} pixels; {@code [0]} and {@code [1]} of {@code size} receive its size. Read
     * from a stream: on 1.21.1 and older {@code NativeImage.read(byte[])} copies the file onto the 64 KB LWJGL stack.
     */
    public static int[] decodePng(byte[] png, int[] size) throws IOException {
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(png))) {
            int w = image.getWidth();
            int h = image.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    //? if >=1.21.11 {
                    pixels[y * w + x] = image.getPixel(x, y);
                    //?} else {
                    /*int abgr = image.getPixelRGBA(x, y);
                    pixels[y * w + x] = (abgr & 0xFF00FF00) | ((abgr >> 16) & 0xFF) | ((abgr & 0xFF) << 16);
                    *///?}
                }
            }
            size[0] = w;
            size[1] = h;
            return pixels;
        }
    }
}
