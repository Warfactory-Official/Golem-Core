package dev.golem.core.gui;

import java.util.Optional;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** Walking a text's styled runs, which 26.4 renamed to {@code visitUnbounded} when it gave {@code visit} a length cap. */
public final class FormattedTexts {

    private FormattedTexts() {}

    /** Every run of {@code text} with its style over {@code parent}, until {@code consumer} returns a value. */
    public static <T> Optional<T> visit(FormattedText text, FormattedText.StyledContentConsumer<T> consumer, Style parent) {
        //? if >=26.4 {
        /*return text.visitUnbounded(consumer, parent);
        *///?} else {
        return text.visit(consumer, parent);
        //?}
    }
}
