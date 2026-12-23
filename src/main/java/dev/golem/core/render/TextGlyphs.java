package dev.golem.core.render;

import dev.golem.core.GolemCore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import org.jspecify.annotations.Nullable;

/**
 * GUI text replayed from each glyph's quads as vanilla first laid it out at the origin, and each colour channel as
 * vanilla first tinted it, so a string is a loop over tables rather than a pass through vanilla's font. Only text whose
 * coordinates are exact in 64ths of a pixel is replayed, so float sums cannot round differently in another order;
 * other text, effects and unknown sheets go through vanilla. After every font reload test strings are laid out both
 * ways, and any difference turns replay off. Render thread only.
 */
final class TextGlyphs {

    /** Coordinates and advances are whole 64ths below this size, so every sum of them is exact. */
    private static final float EXACT = 64F, LIMIT = 65536F;
    /** How often a vanilla glyph is laid out to notice a font reload that has made no glyph since. */
    private static final long TOUCH_NANOS = 10_000_000L;
    private static final FormattedCharSequence SENTINEL = FormattedCharSequence.codepoint('A', Style.EMPTY);

    private static final Map<Table.Key, Table> TABLES = new HashMap<>();
    /** Per pass, text then shadow: the drawn value of each requested colour channel and alpha; -1 until seen. */
    private static final int[] CHANNELS = new int[512], ALPHAS = new int[512];
    private static @Nullable Font font;
    private static boolean checked, disabled;
    private static long touched;
    static long replayed;
    /** Why the last text could not be replayed, for the warning when the check fails. */
    private static String refusal = "";
    private static Glyph[] run = new Glyph[64];
    private static float[] runX = new float[64];
    private static int[] runMain = new int[64], runShadow = new int[64];
    private static final Probe PROBE = new Probe();
    private static final Layout LAYOUT = new Layout();

    static {
        Arrays.fill(CHANNELS, -1);
        Arrays.fill(ALPHAS, -1);
    }

    private TextGlyphs() {}

    /** Vanilla made a glyph sheet: a font loaded or grew a page, so glyphs may sit elsewhere now. */
    static void forget() {
        TABLES.clear();
        LAYOUT.style = LAYOUT.tableStyle = null;
        checked = false;
    }

    static final int QUAD_STRIDE = Glyph.STRIDE;

    @FunctionalInterface
    interface QuadSink {
        void quads(Glyph glyph, float[] corners, float x, float y, int argb);
    }

    /** Hands {@code text}'s vertices to {@code sink} as vanilla's GUI layout would, or returns false untouched. */
    static boolean replay(Font font, FormattedCharSequence text, float x, float y, int argb, boolean shadow,
                          TextQuads.Sink sink) {
        if (disabled || !exact(x) || !exact(y)) return false;
        touch(font);
        prepare(font);
        if (!checked && !check(font)) return false;
        int count = layout(font, text, x, argb, shadow);
        if (count < 0) return false;
        emit(count, y, shadow, sink);
        replayed++;
        return true;
    }

    /** {@link #replay} glyph by glyph, for a caller that calls {@link #touch} itself. */
    static boolean replayQuads(Font font, FormattedCharSequence text, float x, float y, int argb, boolean shadow,
                               QuadSink sink) {
        if (disabled || !exact(x) || !exact(y)) return false;
        prepare(font);
        if (!checked && !check(font)) return false;
        int count = layout(font, text, x, argb, shadow);
        if (count < 0) return false;
        emitQuads(count, y, shadow, sink);
        replayed++;
        return true;
    }

    static boolean replayQuads(Font font, CharSequence text, int start, int end, Style style, float x, float y,
                               int argb, boolean shadow, QuadSink sink) {
        if (disabled || !exact(x) || !exact(y)) return false;
        prepare(font);
        if (!checked && !check(font)) return false;
        int count = layoutChars(font, text, start, end, style, x, argb, shadow);
        if (count < 0) return false;
        emitQuads(count, y, shadow, sink);
        replayed++;
        return true;
    }

    private static void prepare(Font font) {
        if (font != TextGlyphs.font) {
            forget();
            TextGlyphs.font = font;
        }
    }

    /** Makes vanilla lay a glyph out now and then, which a font reload answers with {@link #forget}. */
    static void touch(Font font) {
        long now = System.nanoTime();
        if (now - touched > TOUCH_NANOS) {
            touched = now;
            TextQuads.vanilla(font, SENTINEL, 0F, 0F, 0xFFFFFFFF, false, true, PROBE.reset());
        }
    }

    /** Fills the run with each glyph, where it starts and its tints; -1 when some of the text cannot be replayed. */
    private static int layout(Font font, FormattedCharSequence text, float x, int argb, boolean shadow) {
        Layout layout = LAYOUT.start(font, x, argb, shadow);
        return text.accept(layout) ? layout.count : -1;
    }

    private static int layoutChars(Font font, CharSequence text, int start, int end, Style style, float x, int argb,
                                   boolean shadow) {
        Layout layout = LAYOUT.start(font, x, argb, shadow);
        if (!layout.prepareStyle(style)) return -1;
        Table table = layout.table;
        int main = layout.main, shade = layout.shade;
        float pen = x;
        int count = 0;
        for (int idx = start; idx < end; idx++) {
            char c = text.charAt(idx);
            if (c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE) return -1;
            Glyph glyph = table.get(c);
            if (glyph == null) {
                glyph = Glyph.probe(font, style, c, shadow);
                table.put(c, glyph);
            }
            if (glyph == Glyph.NONE) return -1;
            int i = count++;
            if (i == run.length) {
                run = Arrays.copyOf(run, i * 2);
                runX = Arrays.copyOf(runX, i * 2);
                runMain = Arrays.copyOf(runMain, i * 2);
                runShadow = Arrays.copyOf(runShadow, i * 2);
            }
            run[i] = glyph;
            runX[i] = pen;
            runMain[i] = main;
            runShadow[i] = shade;
            pen += glyph.advance;
            if (Math.abs(pen) >= LIMIT) return -1;
        }
        return count;
    }

    /** Walks the text's codepoints, keeping the last style's table and tints, as a run of text shares them. */
    private static final class Layout implements FormattedCharSink {
        private Font font;
        private int argb, count, main, shade;
        private boolean shadow;
        private float pen;
        private @Nullable Style style;
        private @Nullable Style tableStyle;
        private boolean tableShadow;
        private Table table;

        Layout start(Font font, float x, int argb, boolean shadow) {
            if (font != this.font || argb != this.argb || shadow != this.shadow) style = null;
            this.font = font;
            this.argb = argb;
            this.shadow = shadow;
            pen = x;
            count = 0;
            return this;
        }

        boolean prepareStyle(Style style) {
            if (style == this.style) return true;
            if (style != tableStyle || shadow != tableShadow) {
                if (style.isObfuscated() || style.isUnderlined() || style.isStrikethrough()) return refuse("an effect");
                //? if >=1.21.11 {
                if (style.getShadowColor() != null) return refuse("a shadow colour");
                //?}
                table = TABLES.computeIfAbsent(new Table.Key(style.getFont(), style.isBold(), style.isItalic(), shadow),
                        key -> new Table());
                tableStyle = style;
                tableShadow = shadow;
            }
            TextColor color = style.getColor();
            int requested = argb & 0xFF000000 | (color != null ? color.getValue() : argb) & 0xFFFFFF;
            if (!tinted(requested, 0) || shadow && !tinted(requested, 1)) {
                if (!learn(font, requested, shadow)) return refuse("the tint of " + Integer.toHexString(argb));
            }
            main = tint(requested, 0);
            shade = shadow ? tint(requested, 1) : 0;
            this.style = style;
            return true;
        }

        @Override
        public boolean accept(int index, Style style, int codepoint) {
            if (style != this.style && !prepareStyle(style)) return false;
            Glyph glyph = table.get(codepoint);
            if (glyph == null) {
                glyph = Glyph.probe(font, style, codepoint, shadow);
                table.put(codepoint, glyph);
            }
            if (glyph == Glyph.NONE) return refuse("glyph " + codepoint + ": " + Glyph.refusal);
            int i = count++;
            if (i == run.length) {
                run = Arrays.copyOf(run, i * 2);
                runX = Arrays.copyOf(runX, i * 2);
                runMain = Arrays.copyOf(runMain, i * 2);
                runShadow = Arrays.copyOf(runShadow, i * 2);
            }
            run[i] = glyph;
            runX[i] = pen;
            runMain[i] = main;
            runShadow[i] = shade;
            pen += glyph.advance;
            return Math.abs(pen) < LIMIT || refuse("pen at " + pen);
        }
    }

    /** Shadows then text as one pass each before 1.21.11; from 1.21.11 each glyph's shadow right before it. */
    private static void emit(int count, float y, boolean shadow, TextQuads.Sink sink) {
        //? if >=1.21.11 {
        for (int i = 0; i < count; i++) {
            if (shadow) quads(run[i].shadow, run[i], runX[i], y, runShadow[i], sink);
            quads(run[i].main, run[i], runX[i], y, runMain[i], sink);
        }
        //?} else {
        /*if (shadow) {
            for (int i = 0; i < count; i++) quads(run[i].shadow, run[i], runX[i], y, runShadow[i], sink);
        }
        for (int i = 0; i < count; i++) quads(run[i].main, run[i], runX[i], y, runMain[i], sink);
        *///?}
    }

    private static void emitQuads(int count, float y, boolean shadow, QuadSink sink) {
        //? if >=1.21.11 {
        for (int i = 0; i < count; i++) {
            Glyph g = run[i];
            if (shadow && g.shadow.length > 0) sink.quads(g, g.shadow, runX[i], y, runShadow[i]);
            if (g.main.length > 0) sink.quads(g, g.main, runX[i], y, runMain[i]);
        }
        //?} else {
        /*if (shadow) {
            for (int i = 0; i < count; i++) {
                Glyph g = run[i];
                if (g.shadow.length > 0) sink.quads(g, g.shadow, runX[i], y, runShadow[i]);
            }
        }
        for (int i = 0; i < count; i++) {
            Glyph g = run[i];
            if (g.main.length > 0) sink.quads(g, g.main, runX[i], y, runMain[i]);
        }
        *///?}
    }

    /** Each corner is the pen plus its exact offset, then less the bold thickness last, as vanilla subtracts it. */
    private static void quads(float[] vertices, Glyph glyph, float x, float y, int argb, TextQuads.Sink sink) {
        for (int i = 0; i < vertices.length; i += Glyph.STRIDE) {
            float px = x + vertices[i], py = y + vertices[i + 1];
            if (vertices[i + 5] != 0F) px += vertices[i + 5];
            if (vertices[i + 6] != 0F) py += vertices[i + 6];
            sink.vertex(glyph.sheet, glyph.intensity, px, py, vertices[i + 2], vertices[i + 3], vertices[i + 4], argb);
        }
    }

    private static boolean tinted(int requested, int pass) {
        int at = pass * 256;
        return ALPHAS[at + (requested >>> 24)] >= 0 && CHANNELS[at + (requested >> 16 & 0xFF)] >= 0
                && CHANNELS[at + (requested >> 8 & 0xFF)] >= 0 && CHANNELS[at + (requested & 0xFF)] >= 0;
    }

    private static int tint(int requested, int pass) {
        int at = pass * 256;
        return ALPHAS[at + (requested >>> 24)] << 24 | CHANNELS[at + (requested >> 16 & 0xFF)] << 16
                | CHANNELS[at + (requested >> 8 & 0xFF)] << 8 | CHANNELS[at + (requested & 0xFF)];
    }

    /** Vanilla tints one glyph; each channel it draws fills that channel's entry, which must match any seen before. */
    private static boolean learn(Font font, int requested, boolean shadow) {
        Probe probe = PROBE.reset();
        TextQuads.vanilla(font, SENTINEL, 0F, 0F, requested, shadow, true, probe);
        if (probe.vertices == 0 || (shadow && probe.vertices % 8 != 0)) return false;
        int split = shadow ? probe.vertices / 2 : 0;
        for (int i = 0; i < probe.vertices; i++) {
            if (probe.colors[i] != probe.colors[i < split ? 0 : split]) return false;
        }
        return (!shadow || learn(requested, probe.colors[0], 1)) && learn(requested, probe.colors[split], 0);
    }

    private static boolean learn(int requested, int drawn, int pass) {
        for (int shift = 0; shift <= 24; shift += 8) {
            int[] table = shift == 24 ? ALPHAS : CHANNELS;
            int at = pass * 256 + (requested >>> shift & 0xFF), value = drawn >>> shift & 0xFF;
            if (table[at] < 0) {
                table[at] = value;
            } else if (table[at] != value) {
                disabled = true;
                GolemCore.LOG.warn("GUI text replay is off: vanilla tints colour channels together ({} drew {})",
                        Integer.toHexString(requested), Integer.toHexString(drawn));
                return false;
            }
        }
        return true;
    }

    private static boolean refuse(String why) {
        refusal = why;
        return false;
    }

    static boolean exact(float value) {
        float scaled = value * EXACT;
        return scaled == Math.rint(scaled) && Math.abs(value) < LIMIT;
    }

    /**
     * Lays test strings out both ways. A string replay refuses goes through vanilla, which is safe; one it replays
     * differently turns replay off for good, with a warning.
     */
    private static boolean check(Font font) {
        checked = true;
        Style bold = Style.EMPTY.withBold(true).withColor(TextColor.fromRgb(0x55FF55));
        List<Component> tests = List.of(Component.literal("Ab 9,"), Component.literal("Cd").withStyle(bold),
                Component.literal("éf").withStyle(Style.EMPTY.withItalic(true)),
                Component.literal("x ").append(Component.literal("Yz").withStyle(bold)));
        for (Component test : tests) {
            for (boolean shadow : new boolean[] {false, true}) {
                for (int argb : new int[] {0xFFFFFFFF, 0x80E0C040, 0x02123456}) {
                    FormattedCharSequence text = test.getVisualOrderText();
                    int count = layout(font, text, 3F, argb, shadow);
                    if (count < 0) continue;
                    Probe expected = new Probe(), actual = new Probe();
                    emit(count, 5F, shadow, actual);
                    TextQuads.vanilla(font, text, 3F, 5F, argb, shadow, true, expected);
                    String difference = expected.difference(actual);
                    if (difference != null) {
                        disabled = true;
                        GolemCore.LOG.warn("GUI text replay is off: \"{}\" differs from vanilla at {}",
                                test.getString(), difference);
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * A glyph's quads at the origin, shadow quads apart from the text's. Per vertex: x and y exact in 64ths, z, u, v,
     * and the bold thickness vanilla takes off x and y last (from 1.21.11), or 0.
     */
    static final class Glyph {
        static final Glyph NONE = new Glyph();
        static final int STRIDE = 7;
        /** Vanilla's extra bold thickness, which leaves a bold glyph's corners off the 64ths grid. */
        static final float THICKNESS = 0.1F;
        static String refusal = "";

        float advance;
        @Nullable String sheet;
        boolean intensity;
        boolean thick;
        /** Whether every quad is an upright rectangle, given by its first and third corner. */
        boolean upright = true;
        float[] shadow = new float[0], main = new float[0];

        /** Vanilla lays the codepoint out alone; NONE when it cannot be replayed exactly. */
        static Glyph probe(Font font, Style style, int codepoint, boolean shadow) {
            FormattedCharSequence text = FormattedCharSequence.codepoint(codepoint, style);
            Probe probe = PROBE.reset();
            TextQuads.vanilla(font, text, 0F, 0F, 0xFFFFFFFF, shadow, true, probe);
            Glyph glyph = new Glyph();
            glyph.advance = font.getSplitter().stringWidth(text);
            if (!exact(glyph.advance)) return none("advance " + glyph.advance);
            if (probe.vertices % 4 != 0) return none(probe.vertices + " vertices");
            float[] values = new float[probe.vertices * STRIDE];
            for (int i = 0; i < probe.vertices; i++) {
                for (int k = 0; k < 2; k++) {
                    float at = probe.at(i, k), thickness = thickness(at);
                    if (Float.isNaN(thickness)) return none("corner at " + probe.at(i, 0) + "," + probe.at(i, 1));
                    values[i * STRIDE + k] = thickness == 0F ? at : at - thickness;
                    values[i * STRIDE + 5 + k] = thickness;
                    glyph.thick |= thickness != 0F;
                }
                for (int k = 2; k < 5; k++) values[i * STRIDE + k] = probe.at(i, k);
                if (!Objects.equals(probe.sheets.get(i), probe.sheets.get(0))) return none("two sheets");
            }
            for (int i = 0; i < probe.vertices; i += 4) glyph.upright &= probe.upright(i);
            if (probe.vertices > 0) {
                if (probe.sheets.get(0) == null) return none("an unknown sheet");
                // Interned, so sheets compare by identity.
                glyph.sheet = probe.sheets.get(0).intern();
                glyph.intensity = probe.intensity[0];
            }
            int split = shadow ? probe.vertices / 2 : 0;
            if (shadow && split % 4 != 0) return none(probe.vertices + " vertices with a shadow");
            glyph.shadow = Arrays.copyOfRange(values, 0, split * STRIDE);
            glyph.main = Arrays.copyOfRange(values, split * STRIDE, probe.vertices * STRIDE);
            return glyph;
        }

        /** 0 for a coordinate on the grid; the thickness term when it is a grid point plus or minus it; else NaN. */
        private static float thickness(float at) {
            if (exact(at)) return 0F;
            for (float term : new float[] {-THICKNESS, THICKNESS}) {
                float rest = at - term;
                if (exact(rest) && rest + term == at) return term;
            }
            return Float.NaN;
        }

        private static Glyph none(String why) {
            refusal = why;
            return NONE;
        }
    }

    /** Glyphs of one font and style, by codepoint. */
    private static final class Table {
        record Key(Object font, boolean bold, boolean italic, boolean shadow) {}

        private final Glyph[][] blocks = new Glyph[256][];
        private final Map<Integer, Glyph> beyond = new HashMap<>();

        @Nullable Glyph get(int codepoint) {
            if (codepoint >= 0x10000) return beyond.get(codepoint);
            Glyph[] block = blocks[codepoint >>> 8];
            return block == null ? null : block[codepoint & 0xFF];
        }

        void put(int codepoint, Glyph glyph) {
            if (codepoint >= 0x10000) {
                beyond.put(codepoint, glyph);
                return;
            }
            Glyph[] block = blocks[codepoint >>> 8];
            if (block == null) block = blocks[codepoint >>> 8] = new Glyph[256];
            block[codepoint & 0xFF] = glyph;
        }
    }

    /** Collects vertices as a sink. */
    private static final class Probe implements TextQuads.Sink {
        float[] values = new float[5 * 32];
        int[] colors = new int[32];
        boolean[] intensity = new boolean[32];
        final List<String> sheets = new ArrayList<>();
        int vertices;

        Probe reset() {
            vertices = 0;
            sheets.clear();
            return this;
        }

        @Override
        public void vertex(@Nullable String texture, boolean red, float x, float y, float z, float u, float v,
                           int argb) {
            if (vertices == colors.length) {
                values = Arrays.copyOf(values, vertices * 10);
                colors = Arrays.copyOf(colors, vertices * 2);
                intensity = Arrays.copyOf(intensity, vertices * 2);
            }
            int i = vertices++;
            values[i * 5] = x;
            values[i * 5 + 1] = y;
            values[i * 5 + 2] = z;
            values[i * 5 + 3] = u;
            values[i * 5 + 4] = v;
            colors[i] = argb;
            intensity[i] = red;
            sheets.add(texture);
        }

        float at(int vertex, int value) {
            return values[vertex * 5 + value];
        }

        /** Whether the quad from {@code first} runs top-left, bottom-left, bottom-right, top-right with one z. */
        boolean upright(int first) {
            for (int k = 0; k < 5; k++) {
                boolean vertical = k == 1 || k == 4;
                if (at(first + 1, k) != at(vertical ? first + 2 : first, k)) return false;
                if (at(first + 3, k) != at(vertical ? first : first + 2, k)) return false;
            }
            return at(first, 2) == at(first + 2, 2);
        }

        /** The first vertex that differs from {@code other}'s, or null when every one matches exactly. */
        @Nullable String difference(Probe other) {
            if (vertices != other.vertices) return vertices + " vertices against " + other.vertices;
            for (int i = 0; i < vertices; i++) {
                for (int k = 0; k < 5; k++) {
                    if (Float.compare(at(i, k), other.at(i, k)) != 0) {
                        return "vertex " + i + " value " + k + ": " + at(i, k) + " against " + other.at(i, k);
                    }
                }
                if (colors[i] != other.colors[i] || intensity[i] != other.intensity[i]
                        || !Objects.equals(sheets.get(i), other.sheets.get(i))) {
                    return "vertex " + i + " colour or sheet";
                }
            }
            return null;
        }
    }
}
