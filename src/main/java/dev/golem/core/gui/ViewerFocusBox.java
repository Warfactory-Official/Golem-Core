package dev.golem.core.gui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;

/**
 * An empty, unplaced text box that reports a screen's own text input as focused to recipe viewers, which only
 * recognise vanilla's {@link EditBox}: JEI scans a screen's EditBox fields, EMI its children, REI its focused child.
 * It is never drawn, never reached by Tab and holds no text.
 */
final class ViewerFocusBox extends EditBox {

    private final BooleanSupplier focused;
    private final Runnable release;

    ViewerFocusBox(BooleanSupplier focused, Runnable release) {
        super(Minecraft.getInstance().font, -10_000, -10_000, 0, 0, Component.empty());
        this.focused = focused;
        this.release = release;
        setMaxLength(0);
    }

    @Override
    public boolean isFocused() {
        return focused.getAsBoolean();
    }

    @Override
    public void setFocused(boolean focused) {
        if (!focused && this.focused.getAsBoolean()) release.run();
    }

    @Override
    public ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return null;
    }
}
