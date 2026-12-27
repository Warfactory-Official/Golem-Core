package dev.golem.core.gui;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import dev.golem.core.viewer.ViewerScreen;
import dev.golem.core.viewer.ViewerScreens;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import dev.golem.core.hook.Hook;
//? if >=26.4 {
/*import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.jspecify.annotations.Nullable;
*///?}
//? if >=1.21.11 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//?} else {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?}

/**
 * A container screen that behaves like 26.1's on every version.
 *
 * <p>Three differences in {@code AbstractContainerScreen} are invisible at compile time (the overrides
 * bind, the screen draws) and surface only as a misplaced label and tooltips that never appear:
 *
 * <ul>
 *   <li><b>26.1 has a constructor taking the screen's size</b>; 1.21.1 has only the three-argument one
 *       and expects subclasses to assign {@code imageWidth}/{@code imageHeight} afterwards.</li>
 *   <li><b>The inventory label's Y is derived at a different moment.</b> 26.1 computes
 *       {@code inventoryLabelY = imageHeight - 94} from that constructor <i>argument</i>. 1.21.1 computes
 *       it from the {@code imageHeight} <i>field</i>, which is still the 166 default at that point, so the
 *       label is stranded at 72. The sized constructor here fixes both.</li>
 *   <li><b>The tooltip hook is engine-called on 26.1 and subclass-called below it.</b> 26.1's
 *       {@code extractRenderState} always invokes {@code extractTooltip}. In 1.21.1 nothing in
 *       {@code AbstractContainerScreen} calls {@code renderTooltip}; every vanilla screen that
 *       wants tooltips calls it from its own {@code render}. A port that only renames the override
 *       compiles to a method nobody invokes.</li>
 *   <li><b>On 26.1 that hook is already occupied.</b> {@code extractTooltip} draws the hovered slot's
 *       <em>item</em> tooltip; below 26.1 it is empty. A screen that overrides it to add a gauge tooltip
 *       keeps item tooltips on five targets and loses them on the sixth. Subclasses override
 *       {@link #extractOwnTooltip} instead.</li>
 * </ul>
 *
 * <p>Extend this instead of {@code AbstractContainerScreen} and all three behave as they do on 26.1.
 */
public abstract class CompatContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {

    /**
     * Consulted before a click or release reaches any screen of this family, after {@link #transformMouse}. A
     * listener returning true consumes the event; every screen's own handling is skipped.
     */
    public interface ClickFilter {

        /** {@code left}/{@code top} are the screen's {@code leftPos}/{@code topPos}. */
        boolean click(CompatContainerScreen<?> screen, MouseInput event, int left, int top);

        default boolean release(CompatContainerScreen<?> screen, MouseInput event) {
            return false;
        }
    }

    /** First listener to consume wins. */
    public static final Hook<ClickFilter> CLICK_FILTERS = Hook.of(listeners -> new ClickFilter() {
        @Override
        public boolean click(CompatContainerScreen<?> screen, MouseInput event, int left, int top) {
            for (ClickFilter listener : listeners) if (listener.click(screen, event, left, top)) return true;
            return false;
        }

        @Override
        public boolean release(CompatContainerScreen<?> screen, MouseInput event) {
            for (ClickFilter listener : listeners) if (listener.release(screen, event)) return true;
            return false;
        }
    });

    /** Direct field for JEI's pre-key focus probe; it cannot discover EditBox instances inside arrays. */
    protected EditBox focusedEditBoxForInput;
    /** A {@link ViewerScreen}'s text focus, as recipe viewers can see it: JEI reads this field's type. */
    private final ViewerFocusBox viewerFocus = new ViewerFocusBox(() -> this instanceof ViewerScreen screen && screen.textFocused(),
            () -> {
                if (this instanceof ViewerScreen screen) screen.releaseTextFocus();
            });

    protected CompatContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** The sized constructor, which 26.1 has natively and older versions reproduce field by field. */
    protected CompatContainerScreen(T menu, Inventory inventory, Component title, int imageWidth, int imageHeight) {
        //? if >=26.1 {
        super(menu, inventory, title, imageWidth, imageHeight);
        //?} else {
        /*super(menu, inventory, title);
        // Exactly what 26.1's sized constructor does, in the same order.
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = imageHeight - 94;
        *///?}
    }

    /**
     * The 26.1 background hook, backported for subclasses. Vanilla's backdrop, the in-game dim, is drawn before it on
     * every node, so an override need not call super.
     */
    public void extractBackground(
            //? if >=1.21.11 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
            *///?}
            int mouseX, int mouseY, float partialTick) {}

    //? if >=26.4 {
    /*/^* 26.4's background method: vanilla's backdrop, then the hook above. ^/
    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        this.extractBackground(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }
    *///?} elif >=26.1 {
    /** Entry for the backdrop mixin: vanilla's {@code extractBackground}, which the hook above replaces. */
    public final void extractBackdrop(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }
    //?}

    /**
     * The 26.1 label hook, backported for subclasses. The default is vanilla's: the title at
     * ({@code titleLabelX}, {@code titleLabelY}) and "Inventory" at ({@code inventoryLabelX},
     * {@code inventoryLabelY}), dark grey, no shadow, on every version. An empty body would be
     * wrong on 26.1, where it overrides vanilla's labels away.
     */
    protected void extractLabels(
            //? if >=1.21.11 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
            *///?}
            int mouseX, int mouseY) {
        //? if >=26.4 {
        /*super.extractLabels(graphics);
        *///?} elif >=26.1 {
        super.extractLabels(graphics, mouseX, mouseY);
        //?} else {
        /*super.renderLabels(graphics, mouseX, mouseY);
        *///?}
    }

    /**
     * This screen's <em>own</em> tooltips: the ones for gauges, tanks, bars and other painted regions.
     *
     * <p>Not named {@code extractTooltip}: on 26.1 that is the vanilla method that draws the hovered
     * <em>slot's item</em> tooltip, so overriding it without calling super deletes item tooltips for
     * the whole screen, on one of the six targets only. {@code extractTooltip} is {@code final} here so
     * such an override fails to compile.
     *
     * <p>Called <b>before</b> the item tooltip. 26.1's {@code setTooltipForNextFrame} keeps the
     * <em>first</em> tooltip set in a frame, so a screen can override the item tooltip for a region that
     * overlaps a slot, while a region that does not overlap leaves the item's alone.
     */
    protected void extractOwnTooltip(
            //? if >=1.21.11 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
            *///?}
            int mouseX, int mouseY) {}

    /**
     * Runs every frame before vanilla draws the slots: before the background hook up to 1.21.1, after it from
     * 1.21.11. Up to 1.21.1 {@code render} copies {@code leftPos} and {@code topPos} before the background hook, so a
     * screen laid out at run time moves its box and slots here, or in the background hook if that comes first.
     */
    protected void prepareFrame(int mouseX, int mouseY) {}

    /**
     * Moves and resizes the container box: where slots are measured from, what recipe viewers keep clear and outside
     * which a click drops the carried stack. For screens laid out at run time; 26.1 otherwise fixes the size at
     * construction.
     */
    protected void setContainerBox(int left, int top, int width, int height) {
        this.leftPos = left;
        this.topPos = top;
        this.imageWidth = width;
        this.imageHeight = height;
    }

    /** The container box's left edge in GUI pixels, which slot and recipe-viewer coordinates are relative to. */
    public int containerLeft() {
        return leftPos;
    }

    public int containerTop() {
        return topPos;
    }

    //? if >=26.4 {
    /*@Override
    protected final void extractLabels(GuiGraphicsExtractor graphics) {
        this.extractLabels(graphics, graphics.mouseX(), graphics.mouseY());
    }
    *///?} elif >=26.1 {
    /** Runs this screen's own tooltips, then vanilla's hovered-item one. See {@link #extractOwnTooltip}. */
    @Override
    protected final void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        GuiDraw.beginOwnTooltips();
        this.extractOwnTooltip(graphics, mouseX, mouseY);
        super.extractTooltip(graphics, mouseX, mouseY);
    }
    //?}

    /**
     * The whole frame: contents, then the item tooltip. 26.1's {@code extractRenderState}, {@code render} below.
     * Override to draw around or over it (a scaled canvas, a foreground overlay) and call
     * {@link #extractVanillaFrame}.
     */
    protected void extractFrame(
            //? if >=26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
             *///?}
            int mouseX, int mouseY, float partialTick) {
        this.extractVanillaFrame(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * Vanilla's frame for this version: {@link #extractContentsCompat} then the tooltips.
     */
    protected final void extractVanillaFrame(
            //? if >=26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
             *///?}
            int mouseX, int mouseY, float partialTick) {
        //? if >=26.4 {
        /*// Slots are widgets on 26.4 and set their item tooltip while drawn, so this screen's own run first.
        GuiDraw.beginOwnTooltips();
        this.extractOwnTooltip(graphics, mouseX, mouseY);
        super.extractRenderState(graphics);
        *///?} elif >=26.1 {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        //?} else {
        /*this.extractContentsCompat(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        *///?}
    }

    /**
     * The frame without its tooltips: background, widgets, labels and slots, carried item. 26.1's
     * {@code extractContents}; below 26.1 vanilla's {@code render}, which is one block.
     */
    protected void extractContentsCompat(
            //? if >=26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
             *///?}
            int mouseX, int mouseY, float partialTick) {
        this.extractVanillaContents(graphics, mouseX, mouseY, partialTick);
    }

    protected final void extractVanillaContents(
            //? if >=26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
             *///?}
            int mouseX, int mouseY, float partialTick) {
        //? if >=26.4 {
        /*slotOwner = this;
        try {
            super.extractContents(graphics);
        } finally {
            slotOwner = null;
        }
        *///?} elif >=26.1 {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        //?} else {
        /*super.render(graphics, mouseX, mouseY, partialTick);
        *///?}
    }

    /**
     * Draws one slot (26.1's {@code extractSlot}, 1.21.11's protected {@code renderSlot}; below that vanilla's private
     * {@code renderSlot}, reached through a mixin), in the slot's own coordinates: the pose is already translated to the
     * screen origin.
     */
    protected void extractSlotCompat(
            //? if >=26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
             *///?}
            Slot slot, int mouseX, int mouseY) {
        this.extractVanillaSlot(graphics, slot, mouseX, mouseY);
    }

    protected final void extractVanillaSlot(
            //? if >=26.1 {
            GuiGraphicsExtractor graphics,
            //?} else {
            /*GuiGraphicsExtractor graphics,
             *///?}
            Slot slot, int mouseX, int mouseY) {
        //? if >=26.4 {
        /*// The widget being dispatched draws itself, back in its own coordinates.
        graphics.pose().pushMatrix();
        graphics.pose().translate(slot.x - slotWidget.getX() - 1, slot.y - slotWidget.getY() - 1);
        vanillaSlot = true;
        try {
            ((dev.golem.core.mixin.SlotWidgetAccess) slotWidget).golem$extractWidget(graphics);
        } finally {
            vanillaSlot = false;
            graphics.pose().popMatrix();
        }
        *///?} elif >=26.1 {
        super.extractSlot(graphics, slot, mouseX, mouseY);
        //?} elif >=1.21.11 {
        /*super.renderSlot(graphics, slot, mouseX, mouseY);
        *///?} else {
        /*((SlotRenderer) (Object) this).golem$renderVanillaSlot(graphics, slot);
        *///?}
    }

    //? if >=26.4 {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        this.prepareFrame(graphics.mouseX(), graphics.mouseY());
        this.placeSlotWidgets();
        this.extractFrame(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }

    /^* A slot widget copies its slot's position when built, so slots moved by {@link Slots#move} or the box move it here. ^/
    private void placeSlotWidgets() {
        for (GuiEventListener child : super.children()) {
            if (!(child instanceof SlotGroup group)) continue;
            for (SlotWidget widget : group.children()) widget.setY(widget.slot().y + topPos - 1);
        }
        this.updateScreenPositions();
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics) {
        this.extractContentsCompat(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }

    private static @Nullable CompatContainerScreen<?> slotOwner;
    private @Nullable SlotWidget slotWidget;
    private boolean vanillaSlot;

    /^* The screen whose slot widgets are being drawn, for the slot widget mixin. ^/
    public static @Nullable CompatContainerScreen<?> slotOwner() {
        return slotOwner;
    }

    /^*
     * Entry for the slot widget mixin: draws {@code widget} through {@link #extractSlotCompat} in the slot's own
     * coordinates, or returns false while {@link #extractVanillaSlot} runs the widget's own drawing.
     ^/
    public final boolean dispatchSlotWidget(SlotWidget widget, GuiGraphicsExtractor graphics) {
        if (vanillaSlot) return false;
        Slot slot = widget.slot();
        graphics.pose().pushMatrix();
        graphics.pose().translate(widget.getX() + 1 - slot.x, widget.getY() + 1 - slot.y);
        slotWidget = widget;
        try {
            this.extractSlotCompat(graphics, slot, graphics.mouseX(), graphics.mouseY());
        } finally {
            slotWidget = null;
            graphics.pose().popMatrix();
        }
        return true;
    }
    *///?} elif >=26.1 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.prepareFrame(mouseX, mouseY);
        this.extractFrame(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractContentsCompat(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
        this.extractSlotCompat(graphics, slot, mouseX, mouseY);
    }
    //?} elif >=1.21.11 {
    /*@Override
    protected void renderSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
        this.extractSlotCompat(graphics, slot, mouseX, mouseY);
    }
    *///?} else {
    /*// Entry for the slot mixin.
    public final void dispatchSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
        this.extractSlotCompat(graphics, slot, mouseX, mouseY);
    }
    *///?}

    /**
     * Maps the cursor into this screen's coordinates before any input hook, widget or slot sees it; identity by
     * default. For screens that draw on a scaled or offset canvas.
     */
    protected MouseInput transformMouse(MouseInput event) {
        return event;
    }

    /** Maps a drag delta alongside {@link #transformMouse}. */
    protected double transformMouseDelta(double delta) {
        return delta;
    }

    /**
     * Whether a click at ({@code mouseX}, {@code mouseY}) lies outside the screen at {@code left}/{@code top}, which
     * is what drops the carried stack. 26.1's {@code hasClickedOutside} lost its button argument, which vanilla
     * ignores, and 26.4's the position too: there vanilla measures against {@code leftPos}/{@code topPos}.
     */
    protected boolean clickedOutside(double mouseX, double mouseY, int left, int top) {
        //? if >=26.4 {
        /*return super.hasClickedOutside(mouseX, mouseY);
        *///?} elif >=1.21.11 {
        return super.hasClickedOutside(mouseX, mouseY, left, top);
        //?} else {
        /*return super.hasClickedOutside(mouseX, mouseY, left, top, 0);
        *///?}
    }

    @Override
    //? if >=26.4 {
    /*protected boolean hasClickedOutside(double mouseX, double mouseY) {
        return this.clickedOutside(mouseX, mouseY, this.leftPos, this.topPos);
    }
    *///?} elif >=1.21.11 {
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
        return this.clickedOutside(mouseX, mouseY, left, top);
    }
    //?} else {
    /*protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return this.clickedOutside(mouseX, mouseY, left, top);
    }
    *///?}

    /** Version-neutral click hook. */
    protected boolean mouseClicked(MouseInput event, boolean doubleClick) { return false; }

    /** Version-neutral release hook. */
    protected boolean mouseReleased(MouseInput event) { return false; }

    /** A drag uses the same cursor, button and deltas on every node. */
    protected boolean mouseDragged(MouseInput event, double deltaX, double deltaY) {
        return false;
    }

    /** Version-neutral key hook. */
    protected boolean keyPressed(KeyInput event) {
        return false;
    }

    /** Version-neutral key-release hook. */
    protected boolean keyReleased(KeyInput event) {
        return false;
    }

    /** Version-neutral character hook. */
    protected boolean charTyped(CharInput event) {
        return false;
    }
    /** Version-neutral wheel hook. */
    protected boolean mouseScrolledCompat(double mouseX, double mouseY, double scrollX, double scrollY) { return false; }

    //? if >=1.21.11 {
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        MouseInput raw = new MouseInput(event);
        MouseInput input = this.transformMouse(raw);
        if (CLICK_FILTERS.invoker().click(this, input, this.leftPos, this.topPos)) return true;
        boolean handled = this.mouseClicked(input, doubleClick)
                || super.mouseClicked(input == raw ? event : forwarded(input, event), doubleClick);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        MouseInput raw = new MouseInput(event);
        MouseInput input = this.transformMouse(raw);
        if (CLICK_FILTERS.invoker().release(this, input)) return true;
        return this.mouseReleased(input) || super.mouseReleased(input == raw ? event : forwarded(input, event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        MouseInput raw = new MouseInput(event);
        MouseInput input = this.transformMouse(raw);
        double dx = this.transformMouseDelta(deltaX), dy = this.transformMouseDelta(deltaY);
        return this.mouseDragged(input, dx, dy)
                || super.mouseDragged(input == raw ? event : forwarded(input, event), dx, dy);
    }

    private static MouseButtonEvent forwarded(MouseInput input, MouseButtonEvent event) {
        return new MouseButtonEvent(input.x(), input.y(), event.buttonInfo());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        KeyInput input = new KeyInput(event);
        boolean handled = this.keyPressed(input) || this.keyPressedFocusedEditBox(input) || super.keyPressed(event);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        KeyInput input = new KeyInput(event);
        boolean handled = this.keyReleased(input) || this.keyReleasedFocusedEditBox(input) || super.keyReleased(event);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        CharInput input = new CharInput(event);
        boolean handled = this.charTyped(input) || this.charTypedFocusedEditBox(input) || super.charTyped(event);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.mouseScrolledCompat(mouseX, mouseY, scrollX, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        MouseInput input = this.transformMouse(new MouseInput(mouseX, mouseY, button));
        if (CLICK_FILTERS.invoker().click(this, input, this.leftPos, this.topPos)) return true;
        boolean handled = this.mouseClicked(input, false) || super.mouseClicked(input.x(), input.y(), button);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        MouseInput input = this.transformMouse(new MouseInput(mouseX, mouseY, button));
        if (CLICK_FILTERS.invoker().release(this, input)) return true;
        if (this.mouseReleased(input)) return true;
        if (button == 0 && this.isDragging() && this.getFocused() instanceof AbstractSliderButton slider) {
            this.setDragging(false);
            return slider.mouseReleased(input.x(), input.y(), button);
        }
        return super.mouseReleased(input.x(), input.y(), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        MouseInput input = this.transformMouse(new MouseInput(mouseX, mouseY, button));
        double dx = this.transformMouseDelta(deltaX), dy = this.transformMouseDelta(deltaY);
        if (this.mouseDragged(input, dx, dy)) return true;
        // Older AbstractContainerScreen consumes every drag, even when a slider owns the press.
        if (button == 0 && this.isDragging() && this.getFocused() instanceof AbstractSliderButton slider)
            return slider.mouseDragged(input.x(), input.y(), button, dx, dy);
        return super.mouseDragged(input.x(), input.y(), button, dx, dy);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        KeyInput input = new KeyInput(keyCode, scanCode, modifiers);
        boolean handled = this.keyPressed(input) || this.keyPressedFocusedEditBox(input)
                || super.keyPressed(keyCode, scanCode, modifiers);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        KeyInput input = new KeyInput(keyCode, scanCode, modifiers);
        boolean handled = this.keyReleased(input) || this.keyReleasedFocusedEditBox(input)
                || super.keyReleased(keyCode, scanCode, modifiers);
        this.updateFocusedEditBox();
        return handled;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        CharInput input = new CharInput(codePoint, modifiers);
        boolean handled = this.charTyped(input) || this.charTypedFocusedEditBox(input)
                || super.charTyped(codePoint, modifiers);
        this.updateFocusedEditBox();
        return handled;
    }
    *///?}

    //? if >=1.21 && <1.21.11 {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.mouseScrolledCompat(mouseX, mouseY, scrollX, scrollY)
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    *///?} elif <1.21 {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollDelta) {
        return this.mouseScrolledCompat(mouseX, mouseY, 0.0D, scrollDelta)
                || super.mouseScrolled(mouseX, mouseY, scrollDelta);
    }
    *///?}

    //? if <26.1 {
    /*@Override
    protected void renderBg(GuiGraphicsExtractor graphics, float partialTick, int mouseX, int mouseY) {
        this.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.extractLabels(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // This era draws immediately rather than deferring, so the later call wins the z-order: the
        // item tooltip first, this screen's own over it. The net effect matches 26.1's first-writer
        // rule for the only case that arises in practice, a region tooltip over a slot.
        super.renderTooltip(graphics, mouseX, mouseY);
        GuiDraw.beginOwnTooltips();
        this.extractOwnTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.prepareFrame(mouseX, mouseY);
        // 1.20.1 container screens draw their backdrop from their own render; 1.21.1 draws it in renderBackground.
        //? if <1.21 {
        /^this.renderBackground(graphics);
        ^///?}
        // 26.1 draws the tooltips from extractRenderState; here extractVanillaFrame does, after the slots,
        // matching the order the tooltip hooks run in.
        this.extractFrame(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    @Override
    protected void init() {
        super.init();
        ViewerScreens.opened(this);
    }

    /** The viewer focus box comes first, where EMI's search for a focused text box looks before any container child. */
    @Override
    public List<? extends GuiEventListener> children() {
        List<GuiEventListener> out = new ArrayList<>(super.children().size() + 1);
        out.add(viewerFocus);
        out.addAll(super.children());
        return out;
    }

    /** While the screen's own text input has focus, REI's check of the focused child finds the viewer focus box. */
    @Override
    public GuiEventListener getFocused() {
        return viewerFocus.isFocused() ? viewerFocus : super.getFocused();
    }

    private EditBox focusedEditBox() {
        if (this.focusedEditBoxForInput != null && this.focusedEditBoxForInput.isActive()
                && this.focusedEditBoxForInput.isFocused()) return this.focusedEditBoxForInput;
        return super.getFocused() instanceof EditBox editBox && editBox.isActive() && editBox.isFocused()
                ? editBox : null;
    }

    @Override
    public void setFocused(GuiEventListener focused) {
        // A viewer handing focus back restores the box it saw; it is never vanilla's focused child.
        if (focused == viewerFocus) return;
        super.setFocused(focused);
        this.focusedEditBoxForInput = focused instanceof EditBox editBox ? editBox : null;
    }

    private void updateFocusedEditBox() {
        if (super.getFocused() instanceof EditBox editBox && editBox.isActive() && editBox.isFocused()) {
            this.focusedEditBoxForInput = editBox;
        } else if (this.focusedEditBoxForInput == null || !this.focusedEditBoxForInput.isFocused()) {
            this.focusedEditBoxForInput = null;
        }
    }

    private boolean keyPressedFocusedEditBox(KeyInput event) {
        EditBox editBox = this.focusedEditBox();
        if (editBox == null || !EditBoxInput.consumesKey(event.key())) return false;
        event.keyPressed(editBox);
        return true;
    }

    private boolean keyReleasedFocusedEditBox(KeyInput event) {
        EditBox editBox = this.focusedEditBox();
        if (editBox == null || !EditBoxInput.consumesKey(event.key())) return false;
        event.keyReleased(editBox);
        return true;
    }

    private boolean charTypedFocusedEditBox(CharInput event) {
        EditBox editBox = this.focusedEditBox();
        if (editBox == null) return false;
        event.charTyped(editBox);
        return true;
    }
}
