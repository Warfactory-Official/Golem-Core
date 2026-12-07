package dev.golem.core.mixin;

import dev.golem.core.render.TextQuads;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Records the glyph sheet behind each glyph render type, for {@link TextQuads}.
 *
 * <p>Rung 1: no node exposes it (a 26.x glyph hands out a GPU texture view, older ones nothing). Rung 2: no loader
 * event covers font loading. Rung 3: an access widener could open the texture state, but its path differs on every
 * node (a composite state shard below 1.21.11, a render setup from it). Both factories exist with the same names on
 * all nodes, so a RETURN inject reads the name they were given and changes nothing.
 */
@Mixin(GlyphRenderTypes.class)
public class MixinGlyphRenderTypes {

    //? if >=26.2 {
    /*@Inject(method = "createForGrayscaleTexture", at = @At("RETURN"))
    *///?} else {
    @Inject(method = "createForIntensityTexture", at = @At("RETURN"))
    //?}
    private static void golem$intensity(
            //? if >=1.21.11 {
            net.minecraft.resources.Identifier
            //?} else {
            /*net.minecraft.resources.ResourceLocation
            *///?}
            texture, CallbackInfoReturnable<GlyphRenderTypes> callback) {
        GlyphRenderTypes types = callback.getReturnValue();
        TextQuads.sheet(types.normal(), types.seeThrough(), types.polygonOffset(), texture.toString(), true);
    }

    @Inject(method = "createForColorTexture", at = @At("RETURN"))
    private static void golem$color(
            //? if >=1.21.11 {
            net.minecraft.resources.Identifier
            //?} else {
            /*net.minecraft.resources.ResourceLocation
            *///?}
            texture, CallbackInfoReturnable<GlyphRenderTypes> callback) {
        GlyphRenderTypes types = callback.getReturnValue();
        TextQuads.sheet(types.normal(), types.seeThrough(), types.polygonOffset(), texture.toString(), false);
    }
}
