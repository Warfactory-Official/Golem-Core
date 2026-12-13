package dev.golem.core.gui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A button base whose constructor is the same on every version: 26.1 made {@code Button} abstract with
 * {@code Button.Plain} as its concrete form, below 26.1 {@code Button} itself is concrete.
 */
public class CompatButton extends
        //? if >=1.21.11 {
        Button.Plain
        //?} else {
        /*Button
        *///?}
{

    public CompatButton(int x, int y, int width, int height, Component message, OnPress onPress,
            CreateNarration narration) {
        super(x, y, width, height, message, onPress, narration);
    }
}
