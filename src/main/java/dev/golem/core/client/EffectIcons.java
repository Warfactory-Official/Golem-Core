package dev.golem.core.client;

import dev.golem.core.hook.Hook;
import net.minecraft.world.effect.MobEffectInstance;

//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
*///?}

/**
 * Chooses the icon the HUD and the inventory screen draw for a particular effect instance, so one effect type can
 * show different icons (by amplifier, say).
 *
 * <p>Ids are GUI sprite ids on every node: {@code namespace:mob_effect/name}, as 1.21.11 spells them. Before 1.21.11 the
 * icon is a sprite of the mob-effect atlas, whose ids drop the {@code mob_effect/} segment; that mapping is done
 * here in both directions, so a selector's ids read the same on every node (the texture still lives in each
 * era's own folder: {@code textures/gui/sprites/mob_effect} from 1.21.11, {@code textures/mob_effect} before).
 *
 * <p>Client-only.
 */
public final class EffectIcons {

    private EffectIcons() {}

    @FunctionalInterface
    public interface Selector {
        /** The icon to draw for {@code effect}; return {@code vanilla} to keep the default. */
        //? if >=1.21.11 {
        Identifier select(MobEffectInstance effect, Identifier vanilla);
        //?} else {
        /*ResourceLocation select(MobEffectInstance effect, ResourceLocation vanilla);
        *///?}
    }

    /** Selectors chain: each receives the previous one's answer as its {@code vanilla} argument. */
    public static final Hook<Selector> SELECTORS = Hook.of(listeners -> (effect, vanilla) -> {
        var icon = vanilla;
        for (Selector selector : listeners) icon = selector.select(effect, icon);
        return icon;
    });

    //movblock: DO NOT CHANGE - ASK ME FIRST
    /** Adds a selector. */
    public static void register(Selector selector) {
        SELECTORS.register(selector);
    }

    //? if >=1.21.11 {
    /** Called by the HUD and inventory mixins around vanilla's sprite lookup. */
    public static Identifier select(MobEffectInstance effect, Identifier vanilla) {
        return SELECTORS.isEmpty() ? vanilla : SELECTORS.invoker().select(effect, vanilla);
    }
    //?} else {
    /*private static final String PREFIX = "mob_effect/";

    /^* Called by the HUD and inventory mixins around vanilla's sprite lookup. ^/
    public static TextureAtlasSprite select(MobEffectInstance effect, TextureAtlasSprite vanilla) {
        if (SELECTORS.isEmpty()) return vanilla;
        var name = vanilla.contents().name();
        var vanillaId = dev.golem.core.Ids.of(name.getNamespace(), PREFIX + name.getPath());
        var chosen = SELECTORS.invoker().select(effect, vanillaId);
        if (chosen.equals(vanillaId)) return vanilla;
        var path = chosen.getPath();
        var id = dev.golem.core.Ids.of(chosen.getNamespace(), path.startsWith(PREFIX) ? path.substring(PREFIX.length()) : path);
        var atlas = (net.minecraft.client.renderer.texture.TextureAtlas) net.minecraft.client.Minecraft.getInstance()
                .getTextureManager().getTexture(dev.golem.core.Ids.of("minecraft", "textures/atlas/mob_effects.png"));
        return atlas.getSprite(id);
    }
    *///?}
}
