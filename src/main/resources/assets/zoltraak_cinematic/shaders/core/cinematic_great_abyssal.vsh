#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(push_constant) uniform GreatBeamPushConstants {
    vec4 BeamParams;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 uv;
layout(location = 1) out vec3 viewPosition;
layout(location = 2) out float age;
layout(location = 3) out float energy;
layout(location = 4) out float span;
layout(location = 5) out float halfWidth;

void main() {
    vec4 pos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * pos;
    if (gl_Position.w > 0.0) {
        if (ProjMat[3][2] > 0.0) {
            #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
            gl_Position.z = max(gl_Position.z, gl_Position.w * 0.00025);
            #else
            gl_Position.z = max(gl_Position.z, -0.9995 * gl_Position.w);
            #endif
        } else {
            gl_Position.z = min(gl_Position.z, gl_Position.w * 0.9995);
        }
    }
    viewPosition = pos.xyz;
    uv = UV0;
    float hasUniform = step(0.5, BeamParams.w);
    float fallbackAge = Color.r * 255.0;
    float fallbackSpan = max(Color.g * Color.g * 512.0, 0.01);
    float fallbackHalfW = max(Color.b * 32.0, 0.01);
    age = mix(fallbackAge, BeamParams.x, hasUniform);
    energy = Color.a;
    span = max(mix(fallbackSpan, BeamParams.y, hasUniform), 0.01);
    halfWidth = max(mix(fallbackHalfW, BeamParams.z, hasUniform), 0.01);
}
