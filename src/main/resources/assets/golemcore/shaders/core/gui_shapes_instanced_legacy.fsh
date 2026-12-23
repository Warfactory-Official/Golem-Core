#version 150

uniform vec4 ColorModulator;
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform sampler2D Sampler5;
uniform sampler2D Sampler6;
uniform sampler2D Sampler7;

in vec4 fillColor;
in vec2 local;
flat in vec2 halfSize;
flat in vec4 radii;
flat in vec4 extra;
flat in vec4 tint;
flat in vec4 kind;
#ifdef MASKED
in vec2 maskLocal;
flat in vec2 maskSize;
flat in vec4 maskRadii;
#endif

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

// The batch's texture in this slot: Sampler0, 1 and 3 to 7 (2 is the lightmap).
vec4 texel(vec2 uv) {
    if (kind.y > 5.5) {
        return textureLod(Sampler7, uv, 0.0);
    }
    if (kind.y > 4.5) {
        return textureLod(Sampler6, uv, 0.0);
    }
    if (kind.y > 3.5) {
        return textureLod(Sampler5, uv, 0.0);
    }
    if (kind.y > 2.5) {
        return textureLod(Sampler4, uv, 0.0);
    }
    if (kind.y > 1.5) {
        return textureLod(Sampler3, uv, 0.0);
    }
    if (kind.y > 0.5) {
        return textureLod(Sampler1, uv, 0.0);
    }
    return textureLod(Sampler0, uv, 0.0);
}

vec4 shade() {
    float shape = kind.x;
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
        vec4 color = (kind.z > 0.5 ? sampled.rrrr : sampled) * fillColor * ColorModulator;
        if (color.a < 0.1) {
            discard;
        }
        return color;
    }
    // Vanilla's GUI fill: the colour as it is, edges where the quad's are.
    if (shape > 2.5) {
        if (fillColor.a == 0.0) {
            discard;
        }
        return fillColor * ColorModulator;
    }
    float d = shape > 0.5 ? arc(local, radii.xy, extra, shape > 1.5) : roundedBox(local, halfSize, radii);
    // A box's gradient runs from its top edge to its bottom one.
    vec4 fill = shape > 0.5 ? fillColor
            : mix(fillColor, tint, clamp((local.y + halfSize.y) / max(2.0 * halfSize.y, 1e-4), 0.0, 1.0));
    float strokeWidth = kind.w;
    float w = max(fwidth(d), 1e-4);
    float outer = clamp(0.5 - d / w, 0.0, 1.0);
    float inner = strokeWidth > 0.0 ? clamp(0.5 - (d + strokeWidth) / w, 0.0, 1.0) : outer;
    float fillA = fill.a * inner;
    float strokeA = extra.a * (outer - inner);
    float alpha = fillA + strokeA;
    if (alpha <= 0.0) {
        discard;
    }
    vec3 rgb = (fill.rgb * fillA + extra.rgb * strokeA) / alpha;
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
