package dev.golem.core.gui;

//? if >=1.21.11 {
import net.minecraft.client.input.CharacterEvent;
//?}

/** A version-neutral character event for compatibility-screen hooks. */
public final class CharInput {

    private final char codePoint;
    private final int modifiers;

    //? if >=1.21.11 {
    private final CharacterEvent event;
    //?}

    //? if >=1.21.11 {
    public CharInput(CharacterEvent event) {
        this.codePoint = (char) event.codepoint();
        this.modifiers = 0;
        this.event = event;
    }
    //?} else {
    /*public CharInput(char codePoint, int modifiers) {
        this.codePoint = codePoint;
        this.modifiers = modifiers;
    }
    *///?}

    public char codePoint() { return this.codePoint; }
    public int modifiers() { return this.modifiers; }

    /**
     * The typed character in full. From 1.21.11 one event carries a whole code point, which {@link #codePoint()}
     * cuts to its low 16 bits for characters such as emoji; older nodes deliver the two UTF-16 halves as two events.
     */
    public String text() {
        //? if >=1.21.11 {
        return this.event.codepointAsString();
        //?} else {
        /*return String.valueOf(this.codePoint);
        *///?}
    }

    /** Delivers this character to a text widget without exposing its version-specific event type. */
    public boolean charTyped(net.minecraft.client.gui.components.EditBox editBox) {
        //? if >=1.21.11 {
        return editBox.charTyped(this.event);
        //?} else {
        /*return editBox.charTyped(this.codePoint, this.modifiers);
        *///?}
    }
}
