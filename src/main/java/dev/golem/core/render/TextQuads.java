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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Text as the quads vanilla would draw for it, one per glyph, shadow and underline, with the sheet each samples, for a
 * renderer that clips text quad by quad (a world panel). Vanilla lays it out on every node; {@code MixinGlyphRenderTypes}
 * records each glyph render type's sheet, which no node exposes. Render thread only.
 */
public final class TextQuads {

    /**
     * One quad in text space (+Y down, from the text's origin), corners in vanilla's order. {@code intensity} marks a
     * sheet that keeps coverage in its red channel (unifont), drawn with vanilla's {@code text_intensity} program.
     */
    public record Quad(String texture, boolean intensity, float[] x, float[] y, float[] u, float[] v, int[] argb) {}

    private record Sheet(String texture, boolean intensity) {}

    private static final Map<RenderType, Sheet> SHEETS = Collections.synchronizedMap(new WeakHashMap<>());
    private static long dropped;

    private TextQuads() {}

    /** Called by {@code MixinGlyphRenderTypes} for every glyph render type set vanilla makes. */
    public static void sheet(RenderType normal, RenderType seeThrough, RenderType polygonOffset, String texture, boolean intensity) {
        Sheet sheet = new Sheet(texture, intensity);
        SHEETS.put(normal, sheet);
        SHEETS.put(seeThrough, sheet);
        SHEETS.put(polygonOffset, sheet);
    }

    /** Quads whose sheet was unknown and so were left out; 0 unless a mod makes glyph render types of its own. */
    public static long dropped() {
        return dropped;
    }

    public static List<Quad> of(Font font, FormattedCharSequence text, float x, float y, int argb, boolean shadow) {
        List<Quad> out = new ArrayList<>();
        //? if >=26.1 {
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
                Recorder recorder = new Recorder(SHEETS.get(glyph.renderType(Font.DisplayMode.NORMAL)), out);
                glyph.render(new Matrix4f(), recorder, 0xF000F0, false);
                recorder.flush();
            }
        });
        //?} else {
        /*Recorder[] current = {null};
        font.drawInBatch(text, x, y, argb, shadow, new Matrix4f(), type -> {
            if (current[0] != null) current[0].flush();
            current[0] = new Recorder(SHEETS.get(type), out);
            return current[0];
        }, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        if (current[0] != null) current[0].flush();
        *///?}
        return out;
    }

    /** Keeps every vertex written; {@link #flush} cuts them into quads of four. */
    private static final class Recorder implements VertexConsumer {
        private final Sheet sheet;
        private final List<Quad> out;
        private final List<float[]> vertices = new ArrayList<>();
        private float[] last;

        Recorder(Sheet sheet, List<Quad> out) {
            this.sheet = sheet;
            this.out = out;
        }

        /** x, y, u, v, argb as float bits. */
        private void start(float px, float py) {
            last = new float[]{px, py, 0, 0, Float.intBitsToFloat(0xFFFFFFFF)};
            vertices.add(last);
        }

        private void tint(int value) {
            last[4] = Float.intBitsToFloat(value);
        }

        private void texCoord(float pu, float pv) {
            last[2] = pu;
            last[3] = pv;
        }

        void flush() {
            for (int i = 0; i + 3 < vertices.size(); i += 4) {
                if (sheet == null) {
                    dropped++;
                    continue;
                }
                float[] x = new float[4], y = new float[4], u = new float[4], v = new float[4];
                int[] argb = new int[4];
                for (int c = 0; c < 4; c++) {
                    float[] vertex = vertices.get(i + c);
                    x[c] = vertex[0];
                    y[c] = vertex[1];
                    u[c] = vertex[2];
                    v[c] = vertex[3];
                    argb[c] = Float.floatToRawIntBits(vertex[4]);
                }
                out.add(new Quad(sheet.texture(), sheet.intensity(), x, y, u, v, argb));
            }
            vertices.clear();
        }

        //? if >=1.21 {
        @Override public VertexConsumer addVertex(float px, float py, float pz) {
            start(px, py);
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
            start((float) px, (float) py);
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
