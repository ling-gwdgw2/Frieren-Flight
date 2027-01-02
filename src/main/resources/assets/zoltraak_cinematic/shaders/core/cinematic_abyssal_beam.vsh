#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(push_constant) uniform BeamPushConstants {
    vec4 BeamOptions;
    vec4 BeamStartEye;
    vec4 BeamEndEye;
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
layout(location = 6) out float fpReduce;
layout(location = 7) out float camInside;
layout(location = 8) out float rayMode;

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

    float optMode = BeamOptions.w;
    float hasUniform = step(0.5, optMode);
    float fallbackAge = Color.r * 64.0;
    float fallbackSpan = max(Color.g * Color.g * 256.0, 0.01);
    age = mix(fallbackAge, BeamOptions.z, hasUniform);
    energy = Color.a;
    span = max(mix(fallbackSpan, BeamOptions.y, hasUniform), 0.01);
    halfWidth = max(Color.b * 16.0, 0.01);
    fpReduce = clamp(BeamOptions.x, 0.0, 1.0);
    camInside = Color.r;
    rayMode = optMode;
}
