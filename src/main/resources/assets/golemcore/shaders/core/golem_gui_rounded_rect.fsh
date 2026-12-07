#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec4 fillColor;
in vec2 local;
in vec2 halfSize;
flat in vec4 radii;
flat in vec4 strokeColor;
flat in float strokeWidth;

out vec4 fragColor;

// Signed distance to a rounded box; radii run top-left, top-right, bottom-right, bottom-left with +Y down.
float roundedBox(vec2 p, vec2 b, vec4 r) {
    float radius = p.x > 0.0 ? (p.y > 0.0 ? r.z : r.y) : (p.y > 0.0 ? r.w : r.x);
    radius = min(radius, min(b.x, b.y));
    vec2 q = abs(p) - b + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius;
}

void main() {
    float d = roundedBox(local, halfSize, radii);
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
    fragColor = vec4(rgb, alpha) * ColorModulator;
}
