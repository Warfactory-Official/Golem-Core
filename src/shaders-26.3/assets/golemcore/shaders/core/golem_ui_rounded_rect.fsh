#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 color;
layout(location = 1) in vec2 local;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) flat in vec4 radii;
layout(location = 4) flat in float strokeWidth;
layout(location = 5) flat in float ring;
layout(location = 6) flat in float shape;
layout(location = 7) flat in vec4 sector;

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

void main() {
    float d = shape > 0.5 ? arc(local, radii.xy, sector, shape > 1.5) : roundedBox(local, halfSize, radii);
    float w = max(fwidth(d), 1e-4);
    float outer = clamp(0.5 - d / w, 0.0, 1.0);
    float inner = strokeWidth > 0.0 ? clamp(0.5 - (d + strokeWidth) / w, 0.0, 1.0) : outer;
    float alpha = color.a * (ring > 0.5 ? outer - inner : inner);
    if (alpha <= 0.0) {
        discard;
    }
    fragColor = vec4(color.rgb, alpha) * ColorModulator;
}
