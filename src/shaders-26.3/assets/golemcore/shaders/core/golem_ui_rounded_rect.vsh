#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// GuiShapes in the world: UV0 is the position from the shape's centre in panel pixels, Normal.z the shape (0 a box,
// 0.5 an arc, 1 a whole ring or disc). A box has four 8-bit corner radii in UV1, its half size in sixteenths of a
// pixel in UV2, the stroke width over 16 in Normal.x and 1 in Normal.y for the stroke pass. An arc is as on screen:
// outer and inner radius in sixteenths of a pixel in UV1, start and sweep in 65536ths of a turn in UV2.
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec4 color;
layout(location = 1) out vec2 local;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) flat out vec4 radii;
layout(location = 4) flat out float strokeWidth;
layout(location = 5) flat out float ring;
layout(location = 6) flat out float shape;
layout(location = 7) flat out vec4 sector;

const float TAU = 6.2831853;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    color = Color;
    local = UV0;
    int lo = UV1.x & 0xFFFF;
    int hi = UV1.y & 0xFFFF;
    int low = UV2.x & 0xFFFF;
    int high = UV2.y & 0xFFFF;
    shape = Normal.z > 0.75 ? 2.0 : (Normal.z > 0.25 ? 1.0 : 0.0);
    if (shape > 0.5) {
        radii = vec4(float(lo), float(hi), 0.0, 0.0) / 16.0;
        float halfSweep = float(high) * TAU / 131072.0;
        float middle = float(low) * TAU / 65536.0 + halfSweep;
        sector = vec4(cos(middle), sin(middle), cos(halfSweep), sin(halfSweep));
        halfSize = vec2(0.0);
    } else {
        radii = vec4(lo & 0xFF, lo >> 8, hi & 0xFF, hi >> 8);
        sector = vec4(0.0);
        halfSize = vec2(low, high) / 16.0;
    }
    strokeWidth = Normal.x * 16.0;
    ring = Normal.y;
}
