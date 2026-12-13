package dev.golem.core.gui;

//? if >=1.21.11 {
import net.minecraft.client.input.KeyEvent;
//?} else {
/*import net.minecraft.client.gui.screens.Screen;
*///?}

/** A version-neutral key event for compatibility-screen hooks. */
public final class KeyInput {

    private final int key;
    private final int scanCode;
    private final int modifiers;
    private final boolean shiftDown;

    //? if >=1.21.11 {
    private final KeyEvent event;
    //?}

    //? if >=1.21.11 {
    public KeyInput(KeyEvent event) {
        this.key = event.key();
        //? if >=26.3 {
        /*this.scanCode = event.keycode();
        *///?} else {
        this.scanCode = event.scancode();
        //?}
        this.modifiers = event.modifiers();
        this.shiftDown = event.hasShiftDown();
        this.event = event;
    }
    //?} else {
    /*public KeyInput(int key, int scanCode, int modifiers) {
        this.key = key;
        this.scanCode = scanCode;
        this.modifiers = modifiers;
        this.shiftDown = Screen.hasShiftDown();
    }
    *///?}

    public int key() { return this.key; }
    public int scanCode() { return this.scanCode; }
    public int modifiers() { return this.modifiers; }
    public boolean hasShiftDown() { return this.shiftDown; }

    /**
     * Control, or Command on macOS, as vanilla's text fields read it. From 1.21.11 that is the event's
     * {@code hasControlDownWithQuirk}; its plain {@code hasControlDown} ignores Command.
     */
    public boolean hasControlDown() {
        //? if >=1.21.11 {
        return this.event.hasControlDownWithQuirk();
        //?} else {
        /*return Screen.hasControlDown();
        *///?}
    }

    public boolean hasAltDown() {
        //? if >=1.21.11 {
        return this.event.hasAltDown();
        //?} else {
        /*return Screen.hasAltDown();
        *///?}
    }

    public boolean isSelectAll() {
        //? if >=1.21.11 {
        return this.event.isSelectAll();
        //?} else {
        /*return Screen.isSelectAll(this.key);
        *///?}
    }

    public boolean isCopy() {
        //? if >=1.21.11 {
        return this.event.isCopy();
        //?} else {
        /*return Screen.isCopy(this.key);
        *///?}
    }

    public boolean isPaste() {
        //? if >=1.21.11 {
        return this.event.isPaste();
        //?} else {
        /*return Screen.isPaste(this.key);
        *///?}
    }

    public boolean isCut() {
        //? if >=1.21.11 {
        return this.event.isCut();
        //?} else {
        /*return Screen.isCut(this.key);
        *///?}
    }

    /** Whether the client runs on macOS. */
    public static boolean isMacOs() {
        //? if >=1.21.11 {
        return net.minecraft.util.Util.getPlatform() == net.minecraft.util.Util.OS.OSX;
        //?} else {
        /*return net.minecraft.Util.getPlatform() == net.minecraft.Util.OS.OSX;
        *///?}
    }

    /** Matches a configurable vanilla key binding without exposing version-specific events. */
    public boolean matches(net.minecraft.client.KeyMapping mapping) {
        //? if >=1.21.11 {
        return mapping.matches(this.event);
        //?} else {
        /*return mapping.matches(this.key, this.scanCode);
        *///?}
    }

    /** Delivers this input to a text widget without exposing its version-specific event type. */
    public boolean keyPressed(net.minecraft.client.gui.components.EditBox editBox) {
        //? if >=1.21.11 {
        return editBox.keyPressed(this.event);
        //?} else {
        /*return editBox.keyPressed(this.key, this.scanCode, this.modifiers);
        *///?}
    }

    /** Delivers a key release to a text widget without exposing its version-specific event type. */
    public boolean keyReleased(net.minecraft.client.gui.components.EditBox editBox) {
        //? if >=1.21.11 {
        return editBox.keyReleased(this.event);
        //?} else {
        /*return editBox.keyReleased(this.key, this.scanCode, this.modifiers);
        *///?}
    }
}
