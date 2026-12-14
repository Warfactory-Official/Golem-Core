package dev.golem.core.gui;

import dev.golem.core.Ids;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Text in vanilla's other fonts. The standard galactic alphabet (the enchanting table's {@code minecraft:alt})
 * is named by a {@code FontDescription} on 26.1 and by a bare font id before it.
 */
public final class Fonts {

    private Fonts() {}

    /** {@code style} using the font {@code id}. */
    public static Style withFont(Style style,
            //? if >=1.21.11 {
            net.minecraft.resources.Identifier id) {
        return style.withFont(new net.minecraft.network.chat.FontDescription.Resource(id));
        //?} else {
        /*net.minecraft.resources.ResourceLocation id) {
        return style.withFont(id);
        *///?}
    }

    /** {@code text} in the standard galactic alphabet (1.7 {@code Minecraft.standardGalacticFontRenderer}). */
    public static MutableComponent galactic(String text) {
        return Component.literal(text).withStyle(withFont(Style.EMPTY, Ids.of("minecraft", "alt")));
    }
}
