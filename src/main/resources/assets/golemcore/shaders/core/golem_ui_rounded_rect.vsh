#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// GuiShapes in the world: UV0 is the position from the shape's centre in panel pixels, UV1 four 8-bit corner radii,
// UV2 the half size in sixteenths of a pixel, Normal.x the stroke width over 16, Normal.y 1 for the stroke pass.
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 color;
out vec2 local;
flat out vec2 halfSize;
flat out vec4 radii;
flat out float strokeWidth;
flat out float ring;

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
