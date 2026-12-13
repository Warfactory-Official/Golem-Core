package dev.golem.core.mixin;

//? if >=26.1 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderPass;
import dev.golem.core.client.Precipitation;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.TextureHandle;
*///?} else {
import net.minecraft.client.renderer.texture.AbstractTexture;
//?}
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 26.1's half of {@link Precipitation#onRainColumns}: vanilla's rain draw is split into runs of columns that share a
 * texture. Why a mixin: vanilla extracts every column into one list and draws it with one texture in one
 * {@code renderWeather} call, and neither loader has an event around that call; widening cannot split a draw. The rain
 * call is wrapped (the first {@code renderWeather} of {@code render}, snow is the second); nothing changes unless a
 * listener is registered.
 */
@Mixin(WeatherEffectRenderer.class)
public abstract class MixinRainColumns {

    // 26.3 draws through one private render that also serves the order-independent pass, and passes no camera.
    //? if >=26.4 {
    /*@WrapOperation(method = "render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/blaze3d/systems/RenderPass;Lnet/minecraft/client/renderer/oit/OitStage;)V",
    *///?} elif >=26.3 {
    /*@WrapOperation(method = "render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/blaze3d/systems/RenderPass;Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V",
    *///?} elif neoforge {
    @WrapOperation(method = "render(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V",
    //?} else {
    /*@WrapOperation(method = "render(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/state/level/WeatherRenderState;)V",
    *///?}
            at = @At(value = "INVOKE", target =
                    //? if >=26.4 {
                    /*"Lnet/minecraft/client/renderer/WeatherEffectRenderer;renderWeather(Lcom/mojang/blaze3d/systems/RenderPass;Lnet/minecraft/client/renderer/texture/TextureHandle;II)V",
                    *///?} else {
                    "Lnet/minecraft/client/renderer/WeatherEffectRenderer;renderWeather(Lcom/mojang/blaze3d/systems/RenderPass;Lnet/minecraft/client/renderer/texture/AbstractTexture;II)V",
                    //?}
                    ordinal = 0))
    private void golem$rainColumnTextures(WeatherEffectRenderer renderer, RenderPass pass,
                                          //? if >=26.4 {
                                          /*TextureHandle ordinary,
                                          *///?} else {
                                          AbstractTexture ordinary,
                                          //?}
                                          int start, int count, Operation<Void> original,
                                          //? if <26.3 {
                                          @Local(argsOnly = true) Vec3 camera,
                                          //?}
                                          @Local(argsOnly = true) WeatherRenderState state) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !Precipitation.hasRainColumns()) {
            original.call(renderer, pass, ordinary, start, count);
            return;
        }
        //? if >=26.3 {
        /*int y = Mth.floor(Minecraft.getInstance().gameRenderer.getMainCamera().position().y);
        *///?} else {
        int y = Mth.floor(camera.y);
        //?}
        String run = null;
        int from = 0;
        for (int i = 0; i < count; i++) {
            var column = state.rainColumns.get(i);
            String texture = Precipitation.rainColumnTexture(level, column.x(), y, column.z());
            if (i > 0 && !Objects.equals(texture, run)) {
                golem$drawRun(renderer, pass, ordinary, original, run, start + from, i - from);
                from = i;
            }
            run = texture;
        }
        if (count > 0) golem$drawRun(renderer, pass, ordinary, original, run, start + from, count - from);
    }

    private static void golem$drawRun(WeatherEffectRenderer renderer, RenderPass pass,
                                      //? if >=26.4 {
                                      /*TextureHandle ordinary,
                                      *///?} else {
                                      AbstractTexture ordinary,
                                      //?}
                                      Operation<Void> original, String texture, int start, int count) {
        original.call(renderer, pass, texture == null ? ordinary : Minecraft.getInstance().getTextureManager()
                .getTexture(dev.golem.core.Ids.parse(texture)), start, count);
    }
}
//?} else {
/*public final class MixinRainColumns {
    // Empty below 26.1: renderSnowAndRain's column loop has no per-column texture seam (see Precipitation).
    private MixinRainColumns() {}
}
*///?}
