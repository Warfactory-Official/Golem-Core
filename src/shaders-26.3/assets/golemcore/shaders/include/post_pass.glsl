#extension GL_ARB_separate_shader_objects : require

// Golem PostPasses, 26.3: the include of a pass's 26.3 copy, which begins #version 330, the extension above and
// #include <golemcore:post_pass.glsl>. As the shared include, with locations for SPIR-V; GOLEM_POST_UBO is always set.
layout(std140) uniform GolemPostPass {
    vec4 GolemPostParams[2];
};
#define PARAM(i) GolemPostParams[(i) / 4][(i) % 4]

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;
