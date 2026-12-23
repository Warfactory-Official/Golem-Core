#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

#ifdef GLYPHS
uniform sampler2D Sampler0;
#endif
#ifdef TWO_SLOTS
uniform sampler2D Sampler1;
#endif
#ifdef SLOTS
uniform sampler2D Sampler1;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform sampler2D Sampler5;
uniform sampler2D Sampler6;
uniform sampler2D Sampler7;
#endif

layout(location = 0) in vec4 fillColor;
layout(location = 1) in vec2 local;
layout(location = 2) in vec2 halfSize;
layout(location = 3) flat in vec4 radii;
layout(location = 4) flat in vec4 strokeColor;
layout(location = 5) flat in float strokeWidth;
layout(location = 6) flat in float shape;
layout(location = 7) flat in vec4 sector;
layout(location = 8) flat in float red;
layout(location = 9) flat in float slot;
layout(location = 10) flat in vec4 tint;
#ifdef MASKED
layout(location = 11) in vec2 maskLocal;
layout(location = 12) flat in vec2 maskSize;
layout(location = 13) flat in vec4 maskRadii;
#endif

layout(location = 0) out vec4 fragColor;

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
// The batch's texture in this slot: Sampler0, Sampler1 under TWO_SLOTS, or 1 and 3 to 7 under SLOTS (2 is the lightmap).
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
#elif defined(TWO_SLOTS)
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
#ifdef MASKED
    // Before shade(), whose discard would leave the derivative undefined. A shape without a mask has no size here.
    float d = roundedBox(maskLocal, maskSize, maskRadii);
    float coverage = clamp(0.5 - d / max(fwidth(d), 1e-4), 0.0, 1.0);
    fragColor = shade() * vec4(1.0, 1.0, 1.0, maskSize.x > 0.0 ? coverage : 1.0);
#else
    fragColor = shade();
#endif
}
