package dev.golem.core.mixin;

//? if fabric && <1.21.11 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.golem.core.render.Stencil;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL30;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/^*
 * Fabric before 1.21.11: Forge's and NeoForge's {@code RenderTarget#enableStencil} ({@link Stencil}). The depth texture
 * becomes a combined depth and stencil one in their format, so depth copies to and from their targets match. Vanilla
 * has no stencil and Fabric API no render-target hook, and the format is a constant argument in createBuffers, not a
 * visibility problem a widener could solve.
 ^/
@Mixin(RenderTarget.class)
public abstract class MixinRenderTargetStencil implements Stencil.Target {
    @Shadow
    @Final
    public boolean useDepth;
    @Shadow
    public int viewWidth;
    @Shadow
    public int viewHeight;
    @Unique
    private boolean golem$stencil;

    @Shadow
    public abstract void resize(int width, int height, boolean clearError);

    @Override
    public boolean golem$stencil() {
        return golem$stencil;
    }

    @Override
    public void golem$enableStencil() {
        // As on Forge and NeoForge, a target without depth takes no stencil.
        if (golem$stencil || !useDepth) return;
        golem$stencil = true;
        resize(viewWidth, viewHeight, Minecraft.ON_OSX);
    }

    // With depth, createBuffers allocates the depth texture first and attaches it second, after the colour texture.
    @ModifyArg(method = "createBuffers", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/mojang/blaze3d/platform/GlStateManager;_texImage2D(IIIIIIIILjava/nio/IntBuffer;)V"), index = 2)
    private int golem$internalFormat(int internalFormat) {
        return golem$stencil ? GL30.GL_DEPTH32F_STENCIL8 : internalFormat;
    }

    @ModifyArg(method = "createBuffers", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/mojang/blaze3d/platform/GlStateManager;_texImage2D(IIIIIIIILjava/nio/IntBuffer;)V"), index = 6)
    private int golem$format(int format) {
        return golem$stencil ? GL30.GL_DEPTH_STENCIL : format;
    }

    @ModifyArg(method = "createBuffers", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/mojang/blaze3d/platform/GlStateManager;_texImage2D(IIIIIIIILjava/nio/IntBuffer;)V"), index = 7)
    private int golem$type(int type) {
        return golem$stencil ? GL30.GL_FLOAT_32_UNSIGNED_INT_24_8_REV : type;
    }

    @ModifyArg(method = "createBuffers", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/mojang/blaze3d/platform/GlStateManager;_glFramebufferTexture2D(IIIII)V"), index = 1)
    private int golem$attachment(int attachment) {
        return golem$stencil ? GL30.GL_DEPTH_STENCIL_ATTACHMENT : attachment;
    }
}
*///?}
