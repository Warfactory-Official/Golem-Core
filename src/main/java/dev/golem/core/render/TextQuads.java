package dev.golem.core.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.Font;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Text as the quads vanilla would draw for it, one per glyph, shadow and underline, with the sheet each samples, for a
 * renderer that draws text quad by quad (a world panel, a GUI shape batch). Vanilla lays it out on every node;
 * {@code MixinGlyphRenderTypes} records each glyph render type's sheet, which no node exposes. Render thread only.
 */
public final class TextQuads {

    /**
     * One quad in text space (+Y down, from the text's origin), corners in vanilla's order. {@code intensity} marks a
     * sheet that keeps coverage in its red channel (unifont), drawn with vanilla's {@code text_intensity} program.
     */
    public record Quad(String texture, boolean intensity, float[] x, float[] y, float[] u, float[] v, int[] argb) {}

    /** Takes text vertices four to a quad, each with its quad's sheet; {@code texture} is null for an unknown sheet. */
    @FunctionalInterface
    public interface Sink {
        void vertex(@Nullable String texture, boolean intensity, float x, float y, float z, float u, float v, int argb);
    }

    private record Sheet(String texture, boolean intensity) {}

    private static final Map<RenderType, Sheet> SHEETS = Collections.synchronizedMap(new WeakHashMap<>());
    private static long dropped;

    private TextQuads() {}

    /** Called by {@code MixinGlyphRenderTypes} for every glyph render type set vanilla makes. */
    public static void sheet(RenderType normal, RenderType seeThrough, RenderType polygonOffset, String texture, boolean intensity) {
        TextGlyphs.forget();
        Sheet sheet = new Sheet(texture, intensity);
        SHEETS.put(normal, sheet);
        SHEETS.put(seeThrough, sheet);
        SHEETS.put(polygonOffset, sheet);
    }

    /** GUI texts replayed from cached glyphs rather than laid out by vanilla's font. */
    public static long replayed() {
        return TextGlyphs.replayed;
    }

    /** Quads whose sheet was unknown and so were left out; 0 unless a mod makes glyph render types of its own. */
    public static long dropped() {
        return dropped;
    }

    public static List<Quad> of(Font font, FormattedCharSequence text, float x, float y, int argb, boolean shadow) {
        List<Quad> out = new ArrayList<>();
        float[] xs = new float[4], ys = new float[4], us = new float[4], vs = new float[4];
        int[] colors = new int[4];
        int[] corner = {0};
        visit(font, text, x, y, argb, shadow, false, (texture, intensity, px, py, pz, pu, pv, color) -> {
            int c = corner[0]++;
            xs[c] = px;
            ys[c] = py;
            us[c] = pu;
            vs[c] = pv;
            colors[c] = color;
            if (corner[0] < 4) return;
            corner[0] = 0;
            if (texture == null) dropped++;
            else out.add(new Quad(texture, intensity, xs.clone(), ys.clone(), us.clone(), vs.clone(), colors.clone()));
        });
        return out;
    }

    /**
     * Lays {@code text} out with vanilla's font and hands each vertex to {@code sink} in text space, in vanilla's
     * order. {@code flat} is the GUI's layout from 1.21.11, with no depth between a glyph and its shadow. Before
     * 1.21.11 text keeps vanilla's depth steps: the shadow at 0, the text 0.03 above it, effects 0.01 above their pass.
     * GUI text is replayed from {@link TextGlyphs} where it can be, with the same vertices.
     */
    public static void visit(Font font, FormattedCharSequence text, float x, float y, int argb, boolean shadow,
                             boolean flat, Sink sink) {
        if (flat && TextGlyphs.replay(font, text, x, y, argb, shadow, sink)) return;
        vanilla(font, text, x, y, argb, shadow, flat, sink);
    }

    /** {@link #visit} through vanilla's font, always. */
    static void vanilla(Font font, FormattedCharSequence text, float x, float y, int argb, boolean shadow,
                        boolean flat, Sink sink) {
        Recorder recorder = new Recorder(sink);
        Matrix4f identity = new Matrix4f();
        //? if >=1.21.11 {
        font.prepareText(text, x, y, argb, shadow, false, 0).visit(new Font.GlyphVisitor() {
            @Override
            public void acceptGlyph(net.minecraft.client.gui.font.TextRenderable.Styled glyph) {
                record(glyph);
            }

            @Override
            public void acceptEffect(net.minecraft.client.gui.font.TextRenderable effect) {
                record(effect);
            }

            private void record(net.minecraft.client.gui.font.TextRenderable glyph) {
                recorder.sheet(SHEETS.get(glyph.renderType(Font.DisplayMode.NORMAL)));
                glyph.render(identity, recorder, 0xF000F0, flat);
            }
        });
        //?} else {
        /*font.drawInBatch(text, x, y, argb, shadow, identity, type -> {
            recorder.sheet(SHEETS.get(type));
            return recorder;
        }, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        *///?}
        recorder.flush();
    }

    /** Passes a vertex on when the next starts, or at {@link #flush}: vanilla sets attributes after starting one. */
    private static final class Recorder implements VertexConsumer {
        private final Sink sink;
        private @Nullable String texture;
        private boolean intensity;
        private boolean open;
        private float x, y, z, u, v;
        private int argb;

        Recorder(Sink sink) {
            this.sink = sink;
        }

        /** The sheet of the vertices that follow; the vertex in progress keeps its own. */
        void sheet(@Nullable Sheet sheet) {
            flush();
            texture = sheet == null ? null : sheet.texture();
            intensity = sheet != null && sheet.intensity();
        }

        private void start(float px, float py, float pz) {
            flush();
            open = true;
            x = px;
            y = py;
            z = pz;
            u = 0F;
            v = 0F;
            argb = 0xFFFFFFFF;
        }

        private void tint(int value) {
            argb = value;
        }

        private void texCoord(float pu, float pv) {
            u = pu;
            v = pv;
        }

        void flush() {
            if (!open) return;
            open = false;
            sink.vertex(texture, intensity, x, y, z, u, v, argb);
        }

        //? if >=1.21 {
        @Override public VertexConsumer addVertex(float px, float py, float pz) {
            start(px, py, pz);
            return this;
        }
        @Override public VertexConsumer addVertex(PoseStack.Pose pose, float px, float py, float pz) {
            Vector3f at = pose.pose().transformPosition(px, py, pz, new Vector3f());
            return addVertex(at.x, at.y, at.z);
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            tint(a << 24 | r << 16 | g << 8 | b);
            return this;
        }
        @Override public VertexConsumer setColor(int value) {
            tint(value);
            return this;
        }
        @Override public VertexConsumer setUv(float pu, float pv) {
            texCoord(pu, pv);
            return this;
        }
        @Override public VertexConsumer setUv1(int pu, int pv) { return this; }
        @Override public VertexConsumer setUv2(int pu, int pv) { return this; }
        //? if >=26.3 {
        /*@Override public VertexConsumer setUv3(float pu, float pv) { return this; }
        *///?}
        @Override public VertexConsumer setNormal(float nx, float ny, float nz) { return this; }
        //?}
        //? if >=1.21.11 {
        @Override public VertexConsumer setLineWidth(float width) { return this; }
        //?}
        //? if <1.21 {
        /*@Override public VertexConsumer vertex(double px, double py, double pz) {
            start((float) px, (float) py, (float) pz);
            return this;
        }
        @Override public VertexConsumer vertex(Matrix4f matrix, float px, float py, float pz) {
            Vector3f at = matrix.transformPosition(px, py, pz, new Vector3f());
            return vertex(at.x, at.y, at.z);
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            tint(a << 24 | r << 16 | g << 8 | b);
            return this;
        }
        @Override public VertexConsumer uv(float pu, float pv) {
            texCoord(pu, pv);
            return this;
        }
        @Override public VertexConsumer overlayCoords(int pu, int pv) { return this; }
        @Override public VertexConsumer uv2(int pu, int pv) { return this; }
        @Override public VertexConsumer normal(float nx, float ny, float nz) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
        *///?}
    }
}
