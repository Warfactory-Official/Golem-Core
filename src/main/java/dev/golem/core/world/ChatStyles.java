package dev.golem.core.world;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

/**
 * Hover and click events on a chat style. 1.21.5 made the events records per action ({@code HoverEvent.ShowText},
 * {@code ClickEvent.SuggestCommand}); below it they are built from an action and a value.
 */
public final class ChatStyles {

    private ChatStyles() {}

    /** {@code style} with a tooltip shown on hover. */
    public static Style showText(Style style, Component text) {
        //? if >=1.21.5 {
        return style.withHoverEvent(new HoverEvent.ShowText(text));
        //?} else {
        /*return style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, text));
        *///?}
    }

    /** {@code style} that puts {@code command} into the chat box when clicked. */
    public static Style suggestCommand(Style style, String command) {
        //? if >=1.21.5 {
        return style.withClickEvent(new ClickEvent.SuggestCommand(command));
        //?} else {
        /*return style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command));
        *///?}
    }
}
