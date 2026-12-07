#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// GuiShapes: UV0 is the position from the rectangle's centre in GUI pixels, UV1 four 8-bit corner radii,
// UV2 the stroke's ARGB split in two 16-bit halves, Normal.x the stroke width over 16.
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 fillColor;
out vec2 local;
out vec2 halfSize;
flat out vec4 radii;
flat out vec4 strokeColor;
flat out float strokeWidth;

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
