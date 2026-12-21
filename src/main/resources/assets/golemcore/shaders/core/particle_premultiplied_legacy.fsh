#version 150

// Vanilla 1.20.1/1.21.1 particle.fsh for ParticleLayer.PREMULTIPLIED (ONE, ONE_MINUS_SRC_ALPHA): the vertex colour
// arrives premultiplied and the sprite is premultiplied here. Only empty texels are discarded, as a quad at alpha 0
// still adds its colour. Fog is premultiplied too: the added colour fades out as the covered part takes the fog colour.
// The fog value is vanilla fog.glsl's linear_fog, inlined so the program needs no import.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    if (texel.a <= 0.0) {
        discard;
    }
    vec4 color = vec4(texel.rgb * texel.a, texel.a) * vertexColor * ColorModulator;
    float fog = vertexDistance <= FogStart ? 0.0 : vertexDistance < FogEnd ? smoothstep(FogStart, FogEnd, vertexDistance) : 1.0;
    fragColor = vec4(mix(color.rgb, FogColor.rgb * color.a, fog * FogColor.a), color.a);
}
