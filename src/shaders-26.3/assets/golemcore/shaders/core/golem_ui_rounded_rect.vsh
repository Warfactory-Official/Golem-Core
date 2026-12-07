#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// GuiShapes in the world: UV0 is the position from the shape's centre in panel pixels, UV1 four 8-bit corner radii,
// UV2 the half size in sixteenths of a pixel, Normal.x the stroke width over 16, Normal.y 1 for the stroke pass.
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

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    color = Color;
    local = UV0;
    halfSize = vec2(UV2.x & 0xFFFF, UV2.y & 0xFFFF) / 16.0;
    int lo = UV1.x & 0xFFFF;
    int hi = UV1.y & 0xFFFF;
    radii = vec4(lo & 0xFF, lo >> 8, hi & 0xFF, hi >> 8);
    strokeWidth = Normal.x * 16.0;
    ring = Normal.y;
}
