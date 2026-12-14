package dev.golem.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.golem.core.client.EffectIcons;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=1.21.11 {
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
*///?}

/**
 * Inventory screen effect list: the icon is looked up from the effect instance being drawn ({@link EffectIcons}).
 * Why a mixin: vanilla picks the sprite by effect type only; Forge/NeoForge IClientMobEffectExtensions.renderInventoryIcon
 * applies only to the effect's own mod and Fabric has no hook; a widener cannot change the sprite chosen.
 */
//? if >=1.21.11 {
@Mixin(EffectsInInventory.class)
//?} else {
/*@Mixin(EffectRenderingInventoryScreen.class)
*///?}
public abstract class MixinInventoryEffectIcons {

    //? if >=1.21.11 {
    @ModifyExpressionValue(method =
            //? if >=26.1 {
            "extractEffects",
            //?} else {
            /*"renderEffects",
            *///?}
            at = @At(value = "INVOKE", target =
            //? if >=26.2 {
            /*"Lnet/minecraft/client/gui/Hud;getMobEffectSprite(Lnet/minecraft/core/Holder;)Lnet/minecraft/resources/Identifier;"))
            *///?} else {
            "Lnet/minecraft/client/gui/Gui;getMobEffectSprite(Lnet/minecraft/core/Holder;)Lnet/minecraft/resources/Identifier;"))
            //?}
    private Identifier golem$icon(Identifier vanilla, @Local MobEffectInstance instance) {
        return EffectIcons.select(instance, vanilla);
    }
    //?} else {
    /*@ModifyExpressionValue(method = "renderIcons", at = @At(value = "INVOKE", target =
            //? if >=1.21 {
            "Lnet/minecraft/client/resources/MobEffectTextureManager;get(Lnet/minecraft/core/Holder;)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"))
            //?} else {
            /^"Lnet/minecraft/client/resources/MobEffectTextureManager;get(Lnet/minecraft/world/effect/MobEffect;)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"))
            ^///?}
    private TextureAtlasSprite golem$icon(TextureAtlasSprite vanilla, @Local MobEffectInstance instance) {
        return EffectIcons.select(instance, vanilla);
    }
    *///?}
}
