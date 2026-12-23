#version 150
#define GLYPHS
#define GLYPH_LIGHTMAP
#define SLOTS

uniform vec4 ColorModulator;
// The mask's box, no width without one: rows taking a window pixel to it, its half size and its radii.
uniform vec4 MaskX;
uniform vec4 MaskY;
uniform vec4 MaskSize;
uniform vec4 MaskRadii;

#ifdef GLYPHS
uniform sampler2D Sampler0;
#endif
#ifdef SLOTS
uniform sampler2D Sampler1;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform sampler2D Sampler5;
uniform sampler2D Sampler6;
uniform sampler2D Sampler7;
#endif

in vec4 fillColor;
in vec2 local;
in vec2 halfSize;
flat in vec4 radii;
flat in vec4 strokeColor;
flat in float strokeWidth;
flat in float shape;
flat in vec4 sector;
flat in float red;
flat in float slot;
flat in vec4 tint;

out vec4 fragColor;

// Signed distance to a rounded box; radii run top-left, top-right, bottom-right, bottom-left with +Y down.
float roundedBox(vec2 p, vec2 b, vec4 r) {
    float radius = p.x > 0.0 ? (p.y > 0.0 ? r.z : r.y) : (p.y > 0.0 ? r.w : r.x);
    radius = min(radius, min(b.x, b.y));
    vec2 q = abs(p) - b + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

// Signed distance to the ring between radii r.x and r.y (r.y 0 fills to the centre), cut unless whole to the sector
// around direction s.xy whose half angle has cosine s.z and sine s.w. Exact along the edges, sharp at the corners.
float arc(vec2 p, vec2 r, vec4 s, bool whole) {
    float len = length(p);
    float d = r.y > 0.0 ? max(len - r.x, r.y - len) : len - r.x;
    if (whole) {
        return d;
    }
    vec2 q = vec2(dot(p, s.xy), abs(s.x * p.y - s.y * p.x));
    float edge = s.z * q.y - s.w * q.x;
    return max(d, dot(q, s.zw) >= 0.0 ? edge : sign(edge) * len);
}

#ifdef GLYPHS
// The batch's texture in this slot: Sampler0, or where a batch binds several, 1 and 3 to 7 (2 is the lightmap).
vec4 texel(vec2 uv) {
#ifdef SLOTS
    if (slot > 5.5) {
        return textureLod(Sampler7, uv, 0.0);
    }
    if (slot > 4.5) {
        return textureLod(Sampler6, uv, 0.0);
    }
    if (slot > 3.5) {
        return textureLod(Sampler5, uv, 0.0);
    }
    if (slot > 2.5) {
        return textureLod(Sampler4, uv, 0.0);
    }
    if (slot > 1.5) {
        return textureLod(Sampler3, uv, 0.0);
    }
    if (slot > 0.5) {
        return textureLod(Sampler1, uv, 0.0);
    }
#endif
    return textureLod(Sampler0, uv, 0.0);
}
#endif

vec4 shade() {
#ifdef GLYPHS
    // Vanilla's blit: the texel times the tint, cut where the texel is clear.
    if (shape > 4.5) {
        vec4 sampled = texel(local);
        if (sampled.a == 0.0) {
            discard;
        }
        return sampled * tint * ColorModulator;
    }
    // Vanilla's GUI text: the sheet's texel, red coverage on a grayscale sheet, cut below 0.1 alpha.
    if (shape > 3.5) {
        vec4 sampled = texel(local);
        vec4 color = (red > 0.5 ? sampled.rrrr : sampled) * fillColor * ColorModulator;
        if (color.a < 0.1) {
            discard;
        }
        return color;
    }
#endif
    // Vanilla's GUI fill: the colour as it is, edges where the quad's are.
    if (shape > 2.5) {
        if (fillColor.a == 0.0) {
            discard;
        }
        return fillColor * ColorModulator;
    }
    float d = shape > 0.5 ? arc(local, radii.xy, sector, shape > 1.5) : roundedBox(local, halfSize, radii);
    float w = max(fwidth(d), 1e-4);
    float outer = clamp(0.5 - d / w, 0.0, 1.0);
    float inner = strokeWidth > 0.0 ? clamp(0.5 - (d + strokeWidth) / w, 0.0, 1.0) : outer;
    float fillA = fillColor.a * inner;
    float strokeA = strokeColor.a * (outer - inner);
    float alpha = fillA + strokeA;
    if (alpha <= 0.0) {
        discard;
    }
    vec3 rgb = (fillColor.rgb * fillA + strokeColor.rgb * strokeA) / alpha;
    return vec4(rgb, alpha) * ColorModulator;
}

void main() {
    if (MaskSize.x <= 0.0) {
        fragColor = shade();
        return;
    }
    // Before shade(), whose discard would leave the derivative undefined.
    vec3 pixel = vec3(gl_FragCoord.xy, 1.0);
    float d = roundedBox(vec2(dot(MaskX.xyz, pixel), dot(MaskY.xyz, pixel)), MaskSize.xy, MaskRadii);
    float coverage = clamp(0.5 - d / max(fwidth(d), 1e-4), 0.0, 1.0);
    fragColor = shade() * vec4(1.0, 1.0, 1.0, coverage);
}
