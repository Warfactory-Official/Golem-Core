package dev.golem.core.render;

import org.lwjgl.system.MemoryUtil;
//? if <1.21.11 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
*///?}

/**
 * A rounded box that cuts a {@link GuiShapes.Batch}, smooth along its edge: centre and x axis on screen (scale
 * included), half size and radii in its own pixels. It goes to the shader with each vertex or instance, so shapes
 * under different masks draw together; plain quads before 1.21.11 take one as uniforms.
 */
record Mask(float cx, float cy, float axisX, float axisY, float hw, float hh, int radii) {

    static final int BYTES = 32;
    /** For what is drawn outside any mask in a batch that has some. */
    static final Mask NONE = new Mask(0F, 0F, 1F, 0F, 0F, 0F, 0);

    /** Masks in turn, each from the quad in {@code starts} until the next. */
    record Runs(Mask[] masks, int[] starts) {}

    void write(long at) {
        MemoryUtil.memPutFloat(at, cx);
        MemoryUtil.memPutFloat(at + 4, cy);
        MemoryUtil.memPutFloat(at + 8, axisX);
        MemoryUtil.memPutFloat(at + 12, axisY);
        MemoryUtil.memPutFloat(at + 16, hw);
        MemoryUtil.memPutFloat(at + 20, hh);
        MemoryUtil.memPutFloat(at + 24, radius(0) * 256F + radius(1));
        MemoryUtil.memPutFloat(at + 28, radius(2) * 256F + radius(3));
    }

    private int radius(int corner) {
        return radii >>> corner * 8 & 0xFF;
    }

    //? if <1.21.11 {
    /*/^* Sets the shader's mask, or none, for its next {@code apply}. ^/
    static void uniforms(ShaderInstance shader, @Nullable Mask mask) {
        if (mask == null) {
            shader.safeGetUniform("MaskSize").set(0F, 0F, 0F, 0F);
        } else {
            // A point (u, v) of the box is at (cx, cy) + u * axis + v * its normal, then through to window pixels.
            Matrix4f view = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix());
            float sx = GlStateManager.Viewport.width() / 2F, sy = GlStateManager.Viewport.height() / 2F;
            float ax = view.m00() * sx, ay = view.m01() * sy, bx = view.m10() * sx, by = view.m11() * sy;
            float ux = ax * mask.axisX + bx * mask.axisY, uy = ay * mask.axisX + by * mask.axisY;
            float vx = bx * mask.axisX - ax * mask.axisY, vy = by * mask.axisX - ay * mask.axisY;
            float ox = ax * mask.cx + bx * mask.cy + (view.m30() + 1F) * sx + GlStateManager.Viewport.x();
            float oy = ay * mask.cx + by * mask.cy + (view.m31() + 1F) * sy + GlStateManager.Viewport.y();
            float det = ux * vy - vx * uy;
            shader.safeGetUniform("MaskX").set(vy / det, -vx / det, (vx * oy - vy * ox) / det, 0F);
            shader.safeGetUniform("MaskY").set(-uy / det, ux / det, (uy * ox - ux * oy) / det, 0F);
            shader.safeGetUniform("MaskSize").set(mask.hw, mask.hh, 0F, 0F);
            shader.safeGetUniform("MaskRadii").set((float) mask.radius(0), (float) mask.radius(1), (float) mask.radius(2),
                    (float) mask.radius(3));
        }
    }
    *///?}
}
