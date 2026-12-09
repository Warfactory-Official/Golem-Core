package dev.golem.core.render;

//? if >=1.21.11 {
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
*///?} else {
import net.minecraft.client.renderer.texture.AbstractTexture;
//?}

/**
 * Texture-manager textures by id: their view and sampler, and textures whose view is read on each use (a render
 * target's colour). 26.4 replaced {@code AbstractTexture} with {@code TextureHandle} and registers textures as providers.
 * Client-only; call on the render thread.
 */
public final class TextureHandles {

    private TextureHandles() {}

    public static GpuTextureView view(Identifier id) {
        //? if >=26.4 {
        /*return Minecraft.getInstance().getTextureManager().getTexture(id).textureView();
        *///?} else {
        return Minecraft.getInstance().getTextureManager().getTexture(id).getTextureView();
        //?}
    }

    public static GpuSampler sampler(Identifier id) {
        //? if >=26.4 {
        /*return Minecraft.getInstance().getTextureManager().getTexture(id).sampler();
        *///?} else {
        return Minecraft.getInstance().getTextureManager().getTexture(id).getSampler();
        //?}
    }

    /** {@code AbstractTexture}'s default: repeat, nearest minification, linear magnification. */
    public static GpuSampler defaultSampler() {
        return RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.NEAREST,
                FilterMode.LINEAR, false);
    }

    /** Registers {@code id} as a texture someone else owns; releasing the id frees nothing. */
    public static void register(Identifier id, Supplier<GpuTextureView> view, Supplier<GpuSampler> samplerOf) {
        //? if >=26.4 {
        /*TextureHandle handle = new TextureHandle() {
            @Override
            public GpuTextureView textureView() {
                return view.get();
            }

            @Override
            public GpuSampler sampler() {
                return samplerOf.get();
            }
        };
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(handle, (self, dir) -> {}));
        *///?} else {
        Minecraft.getInstance().getTextureManager().register(id, new AbstractTexture() {
            @Override
            public GpuTextureView getTextureView() {
                return view.get();
            }

            @Override
            public GpuSampler getSampler() {
                return samplerOf.get();
            }

            @Override
            public void close() {}
        });
        //?}
    }
}
//?} else {
/*/^* Below 1.21.11 textures are GL ids; see {@code DynamicTextures}. ^/
public final class TextureHandles {
    private TextureHandles() {}
}
*///?}
