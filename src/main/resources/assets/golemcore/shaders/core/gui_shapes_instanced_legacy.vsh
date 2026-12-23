#version 150

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform sampler2D Sampler2;

// One instance a quad (QuadInstances). Kind.x is 0 a box, 1 an arc, 2 a whole ring or disc, 3 a plain quad, 4 a glyph,
// 5 a sprite, 6 a plain quad of any corners; Kind.y the texture slot; Kind.z 1 on a glyph sheet that keeps coverage in red; Kind.w a box's stroke
// width in 127ths of 16 pixels. Kinds 3 to 5 have opposite corners in Rect and their texture coordinates in Params; kind 6 its four corners in both.
// Shapes have their centre and half size in Rect and their x axis on screen in Params.zw. Packed has a box's four 8-bit
// radii and stroke ARGB, or an arc's radii in sixteenths of a pixel and its start and sweep in 65536ths of a turn.
in vec4 Rect;
in vec4 Params;
in ivec2 Packed;
in vec4 Top;
in vec4 Bottom;
in float Depth;
in ivec4 Kind;
#ifdef MASKED
// The mask's centre and x axis on screen, then its half size and its radii, two bytes to a float.
in vec4 MaskFrame;
in vec4 MaskShape;
#endif

out vec4 fillColor;
out vec2 local;
flat out vec2 halfSize;
flat out vec4 radii;
// The stroke's colour, or an arc's sector.
flat out vec4 extra;
// A sprite's tint, or a box's colour at the bottom.
flat out vec4 tint;
// Kind, slot, red, stroke width.
flat out vec4 kind;
#ifdef MASKED
out vec2 maskLocal;
flat out vec2 maskSize;
flat out vec4 maskRadii;
#endif

const float TAU = 6.2831853;

void main() {
    // The strip's corners cut the quad along the diagonal vanilla's quads are cut along.
    bool right = (gl_VertexID & 1) == 1;
    bool low = gl_VertexID < 2;
    vec2 position;
    radii = vec4(0.0);
    extra = vec4(0.0);
    halfSize = Rect.zw;
    fillColor = Top;
    tint = Top;
    kind = vec4(float(Kind.x), float(Kind.y), float(Kind.z), float(Kind.w) * 16.0 / 127.0);
    if (Kind.x > 2) {
        position = vec2(right ? Rect.z : Rect.x, low ? Rect.w : Rect.y);
        local = vec2(right ? Params.z : Params.x, low ? Params.w : Params.y);
        if (Kind.x == 6) {
            position = low ? (right ? Params.xy : Rect.zw) : (right ? Params.zw : Rect.xy);
            kind.x = 3.0;
        }
        if (Kind.x == 4) {
            // Vanilla lights GUI text full-bright.
            fillColor = Top * texelFetch(Sampler2, ivec2(15), 0);
        } else if (low) {
            fillColor = Bottom;
        }
    } else {
        // A pixel around the shape keeps its anti-aliased edge.
        local = vec2(right ? 1.0 : -1.0, low ? 1.0 : -1.0) * (Rect.zw + 1.0);
        position = Rect.xy + local.x * Params.zw + local.y * vec2(-Params.w, Params.z);
        ivec2 lower = Packed & 0xFFFF;
        ivec2 upper = (Packed >> 16) & 0xFFFF;
        tint = Bottom;
        if (Kind.x > 0) {
            radii = vec4(float(lower.x), float(upper.x), 0.0, 0.0) / 16.0;
            float halfSweep = float(upper.y) * TAU / 131072.0;
            float middle = float(lower.y) * TAU / 65536.0 + halfSweep;
            extra = vec4(cos(middle), sin(middle), cos(halfSweep), sin(halfSweep));
        } else {
            radii = vec4(lower.x & 0xFF, lower.x >> 8, upper.x & 0xFF, upper.x >> 8);
            extra = vec4(upper.y & 0xFF, lower.y >> 8, lower.y & 0xFF, upper.y >> 8) / 255.0;
        }
    }
#ifdef MASKED
    vec2 away = position - MaskFrame.xy;
    maskLocal = vec2(dot(away, MaskFrame.zw), dot(away, vec2(-MaskFrame.w, MaskFrame.z))) / dot(MaskFrame.zw, MaskFrame.zw);
    maskSize = MaskShape.xy;
    maskRadii = vec4(floor(MaskShape.zw / 256.0), mod(MaskShape.zw, 256.0)).xzyw;
#endif
    gl_Position = ProjMat * ModelViewMat * vec4(position, Depth, 1.0);
}
