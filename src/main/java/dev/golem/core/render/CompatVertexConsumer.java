package dev.golem.core.render;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * A {@link VertexConsumer} that receives only complete vertices.
 *
 * <p>1.21 replaced the {@code vertex/color/uv/overlayCoords/uv2/normal/endVertex} builder with
 * {@code addVertex/setColor/setUv/setUv1/setUv2/setNormal}, 1.21.11 added a per-vertex line width and 26.3 a third
 * UV. Baked geometry (block quads, model parts) arrives through the one all-attributes call on 1.21+ and through the
 * builder sequence below it, so a recorder only has to implement {@link #vertex}. A 1.21+ consumer rejects
 * builder-style writes; they never occur for baked geometry.
 */
public abstract class CompatVertexConsumer implements VertexConsumer {

    /** Receives one complete vertex; {@code color} is ARGB and {@code overlay}/{@code light} are packed. */
    protected abstract void vertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                                   float nx, float ny, float nz);

    //? if >=1.21 {
    @Override
    public final void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                                float nx, float ny, float nz) {
        vertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
    }

    @Override
    public final VertexConsumer addVertex(float x, float y, float z) {
        throw incomplete();
    }

    @Override
    public final VertexConsumer setColor(int r, int g, int b, int a) {
        throw incomplete();
    }

    @Override
    public final VertexConsumer setColor(int color) {
        throw incomplete();
    }

    @Override
    public final VertexConsumer setUv(float u, float v) {
        throw incomplete();
    }

    @Override
    public final VertexConsumer setUv1(int u, int v) {
        throw incomplete();
    }

    @Override
    public final VertexConsumer setUv2(int u, int v) {
        throw incomplete();
    }

    @Override
    public final VertexConsumer setNormal(float x, float y, float z) {
        throw incomplete();
    }

    private static IllegalStateException incomplete() {
        return new IllegalStateException("Expected complete vertex");
    }
    //?}

    //? if >=1.21.11 {
    @Override
    public final VertexConsumer setLineWidth(float width) {
        throw incomplete();
    }
    //?}

    //? if >=26.3 {
    /*@Override
    public final VertexConsumer setUv3(float u, float v) {
        throw incomplete();
    }
    *///?}

    //? if <1.21 {
    /*private float x, y, z, u, v, nx, ny, nz;
    private int color = -1, overlay, light;

    @Override
    public final VertexConsumer vertex(double x, double y, double z) {
        this.x = (float) x;
        this.y = (float) y;
        this.z = (float) z;
        return this;
    }

    @Override
    public final VertexConsumer color(int r, int g, int b, int a) {
        color = a << 24 | r << 16 | g << 8 | b;
        return this;
    }

    @Override
    public final VertexConsumer uv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    @Override
    public final VertexConsumer overlayCoords(int u, int v) {
        overlay = u & 0xFFFF | v << 16;
        return this;
    }

    @Override
    public final VertexConsumer uv2(int u, int v) {
        light = u & 0xFFFF | v << 16;
        return this;
    }

    @Override
    public final VertexConsumer normal(float x, float y, float z) {
        nx = x;
        ny = y;
        nz = z;
        return this;
    }

    @Override
    public final void endVertex() {
        vertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
    }

    @Override
    public final void defaultColor(int r, int g, int b, int a) {
    }

    @Override
    public final void unsetDefaultColor() {
    }
    *///?}
}
