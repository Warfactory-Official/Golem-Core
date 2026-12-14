package dev.golem.core.gui;

import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.network.chat.Component;

/** Vanilla widgets whose construction changed across versions. */
public final class Widgets {

    private Widgets() {}

    /**
     * A checkbox at {@code x, y} reporting each toggle. Its box is 17 px from 1.21 and 20 px on 1.20.1, so lay out by
     * {@code getWidth()}/{@code getHeight()}.
     */
    public static Checkbox checkbox(Component label, Font font, int x, int y, boolean selected,
            Consumer<Boolean> onChange) {
        //? if >=1.21 {
        return Checkbox.builder(label, font).pos(x, y).selected(selected)
                .onValueChange((box, value) -> onChange.accept(value)).build();
        //?} else {
        /*return new Checkbox(x, y, label.getString().isEmpty() ? 20 : 24 + font.width(label), 20, label, selected,
                !label.getString().isEmpty()) {
            @Override
            public void onPress() {
                super.onPress();
                onChange.accept(selected());
            }
        };
        *///?}
    }
}
