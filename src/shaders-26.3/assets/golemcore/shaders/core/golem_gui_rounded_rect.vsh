#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// GuiShapes: Normal.z is the kind (0 a box, 0.5 an arc, 1 a whole ring or disc, -0.25 a sprite, -0.5 a plain quad,
// -1 a glyph) and UV0 the position from the shape's centre in GUI pixels, or a texture coordinate. A box has four 8-bit
// corner radii in UV1, the stroke's ARGB split in two 16-bit halves in UV2 and the stroke width over 16 in Normal.x.
// An arc has its outer and inner radius in sixteenths of a pixel in UV1, and its start and sweep in 65536ths of a
// turn in UV2. A sprite or glyph has its texture slot over 16 in Normal.x; a glyph has 1 in Normal.y on a sheet that
// keeps coverage in red, and vanilla's full-bright light in UV2.
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;
#ifdef MASKED
// The mask's centre and x axis on screen, then its half size and its radii, two bytes to a float.
layout(location = 6) in vec4 MaskFrame;
layout(location = 7) in vec4 MaskShape;
#endif

#ifdef GLYPH_LIGHTMAP
uniform sampler2D Sampler2;
#endif

layout(location = 0) out vec4 fillColor;
layout(location = 1) out vec2 local;
layout(location = 2) out vec2 halfSize;
layout(location = 3) flat out vec4 radii;
layout(location = 4) flat out vec4 strokeColor;
layout(location = 5) flat out float strokeWidth;
layout(location = 6) flat out float shape;
layout(location = 7) flat out vec4 sector;
layout(location = 8) flat out float red;
layout(location = 9) flat out float slot;
layout(location = 10) flat out vec4 tint;
#ifdef MASKED
layout(location = 11) out vec2 maskLocal;
layout(location = 12) flat out vec2 maskSize;
layout(location = 13) flat out vec4 maskRadii;
#endif

const float TAU = 6.2831853;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    fillColor = Color;
    local = UV0;
    // Normal.y marks a vertex on the vertical margin; one inside it sits on the true edge.
    halfSize = abs(UV0) - vec2(1.0, Normal.y > 0.5 ? 1.0 : 0.0);
    int lo = UV1.x & 0xFFFF;
    int hi = UV1.y & 0xFFFF;
    int low = UV2.x & 0xFFFF;
    int high = UV2.y & 0xFFFF;
    shape = Normal.z < -0.75 ? 4.0 : (Normal.z < -0.375 ? 3.0 : (Normal.z < -0.125 ? 5.0
            : (Normal.z > 0.75 ? 2.0 : (Normal.z > 0.25 ? 1.0 : 0.0))));
    red = Normal.y;
    slot = floor(Normal.x * 16.0);
    tint = Color;
    radii = vec4(0.0);
    sector = vec4(0.0);
    strokeColor = vec4(0.0);
    if (shape > 3.5 && shape < 4.5) {
#ifdef GLYPH_LIGHTMAP
        fillColor = Color * texelFetch(Sampler2, UV2 / 16, 0);
#endif
    } else if (shape > 0.5 && shape < 2.5) {
        radii = vec4(float(lo), float(hi), 0.0, 0.0) / 16.0;
        float halfSweep = float(high) * TAU / 131072.0;
        float middle = float(low) * TAU / 65536.0 + halfSweep;
        sector = vec4(cos(middle), sin(middle), cos(halfSweep), sin(halfSweep));
    } else if (shape < 0.5) {
        radii = vec4(lo & 0xFF, lo >> 8, hi & 0xFF, hi >> 8);
        strokeColor = vec4(high & 0xFF, low >> 8, low & 0xFF, high >> 8) / 255.0;
    }
    strokeWidth = Normal.x * 16.0;
#ifdef MASKED
    vec2 away = Position.xy - MaskFrame.xy;
    maskLocal = vec2(dot(away, MaskFrame.zw), dot(away, vec2(-MaskFrame.w, MaskFrame.z))) / dot(MaskFrame.zw, MaskFrame.zw);
    maskSize = MaskShape.xy;
    maskRadii = vec4(floor(MaskShape.zw / 256.0), mod(MaskShape.zw, 256.0)).xzyw;
#endif
}
