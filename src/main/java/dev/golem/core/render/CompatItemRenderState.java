package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

//? if >=1.21.11 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
//?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}

/**
 * An item stack prepared for drawing inside a block-entity renderer, a machine's floating output
 * preview, a mould's contents.
 *
 * <p>The two eras split the work differently. 26.1 resolves the stack's model during the extract pass
 * into an {@code ItemStackRenderState} and submits that later, so nothing touches the item registry on
 * the render thread. Older versions have no such split and hand the {@code ItemStack} to
 * {@code ItemRenderer} at draw time.
 *
 * <p>This type holds whichever of the two the target version needs, so renderers keep 26.1's shape
 * ({@link #extract} during the extract pass, {@link SubmitSink#submitItem} during submit) without a
 * version-specific type in their fields.
 */
public final class CompatItemRenderState {

    private boolean gui3d;
    private ItemDisplayContext displayContext = ItemDisplayContext.NONE;
    private float droppedItemYOffset;

    //? if >=1.21.11 {
    final ItemStackRenderState delegate = new ItemStackRenderState();
    //?} else {
    /*@Nullable ItemStack stack;
    *///?}

    /** True when there is nothing to draw. */
    public boolean isEmpty() {
        //? if >=1.21.11 {
        return delegate.isEmpty();
        //?} else {
        /*return stack == null || stack.isEmpty();
        *///?}
    }

    /**
     * Whether the resolved item model has the legacy three-dimensional GUI presentation.
     *
     * <p>Older versions expose this directly on {@code BakedModel}. 26.1 removed that flag with the
     * baked-model API; its resolved item state retains the corresponding block-light presentation bit,
     * which is the only neutral signal available to this facade.
     */
    public boolean isGui3d() {
        return gui3d;
    }

    /** Forgets any previously extracted item. */
    public void clear() {
        gui3d = false;
        displayContext = ItemDisplayContext.NONE;
        droppedItemYOffset = 0F;
        //? if >=1.21.11 {
        delegate.clear();
        //?} else {
        /*stack = null;
        *///?}
    }

    /**
     * Prepares {@code stack} for drawing. Safe to call every frame; a null or empty stack clears.
     *
     * @param context the display context the item is drawn in, e.g. {@code ItemDisplayContext.FIXED}
     */
    public void extract(@Nullable Level level, @Nullable ItemStack stack, ItemDisplayContext context) {
        if (stack == null || stack.isEmpty()) {
            clear();
            return;
        }
        //? if >=1.21.11 {
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(delegate, stack, context, level, null, 0);
        gui3d = delegate.usesBlockLight();
        droppedItemYOffset = (float) (-delegate.getModelBoundingBox().minY + 0.1625D);
        //?} else {
        /*this.stack = stack.copy();
        var model = Minecraft.getInstance().getItemRenderer().getModel(stack, level, null, 0);
        gui3d = model.isGui3d();
        droppedItemYOffset = model.getTransforms().getTransform(context).scale.y() * 0.25F + 0.1F;
        *///?}
        displayContext = context;
    }

    /**
     * {@link #extract} for a copy of {@code stack} drawn with the item model {@code model} instead of its own
     * (see {@link dev.golem.core.world.ItemModels#setModel}; below 1.21.2 the id names a registered item or a model
     * loaded by {@link dev.golem.core.client.ClientRegistrations#standaloneItemModel}).
     */
    public void extractWithModel(@Nullable Level level, ItemStack stack, ItemDisplayContext context,
                                 //? if >=1.21.11 {
                                 net.minecraft.resources.Identifier model
                                 //?} else {
                                 /*net.minecraft.resources.ResourceLocation model
                                 *///?}
    ) {
        var copy = stack.copy();
        dev.golem.core.world.ItemModels.setModel(copy, model);
        extract(level, copy, context);
    }

    /** Vertical offset applied by a zero-age dropped-item renderer, including its initial bob. */
    public float droppedItemYOffset() {
        return droppedItemYOffset;
    }

    //? if <1.21.11 {
    /*/^* Draws immediately; pre-26.1 item rendering is not deferred. ^/
    void draw(PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay, @Nullable Level level) {
        if (stack == null || stack.isEmpty()) return;
        Minecraft.getInstance().getItemRenderer().renderStatic(
                stack, displayContext, light, overlay, poseStack, bufferSource, level, 0);
    }
    *///?}
}
