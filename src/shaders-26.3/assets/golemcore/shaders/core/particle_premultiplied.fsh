#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

// Vanilla 26.1 particle.fsh for ParticleLayer.PREMULTIPLIED (ONE, ONE_MINUS_SRC_ALPHA): the vertex colour
// arrives premultiplied and the sprite is premultiplied here. Only empty texels are discarded, as a quad at alpha 0
// still adds its colour. Fog is premultiplied too: the added colour fades out as the covered part takes the fog colour.

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 texCoord0;
layout(location = 3) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    if (texel.a <= 0.0) {
        discard;
    }
    vec4 color = vec4(texel.rgb * texel.a, texel.a) * vertexColor * ColorModulator;
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = vec4(mix(color.rgb, FogColor.rgb * color.a, fog * FogColor.a), color.a);
}
