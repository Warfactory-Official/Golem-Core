#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// GuiShapes: UV0 is the position from the rectangle's centre in GUI pixels, UV1 four 8-bit corner radii,
// UV2 the stroke's ARGB split in two 16-bit halves, Normal.x the stroke width over 16.
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec4 fillColor;
layout(location = 1) out vec2 local;
layout(location = 2) out vec2 halfSize;
layout(location = 3) flat out vec4 radii;
layout(location = 4) flat out vec4 strokeColor;
layout(location = 5) flat out float strokeWidth;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    fillColor = Color;
    local = UV0;
    // Normal.y marks a vertex on the vertical margin; one inside it sits on the true edge.
    halfSize = abs(UV0) - vec2(1.0, Normal.y > 0.5 ? 1.0 : 0.0);
    int lo = UV1.x & 0xFFFF;
    int hi = UV1.y & 0xFFFF;
    radii = vec4(lo & 0xFF, lo >> 8, hi & 0xFF, hi >> 8);
    int low = UV2.x & 0xFFFF;
    int high = UV2.y & 0xFFFF;
    strokeColor = vec4(high & 0xFF, low >> 8, low & 0xFF, high >> 8) / 255.0;
    strokeWidth = Normal.x * 16.0;
}
