#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

layout(location = 0) out vec2 vUv;
layout(location = 1) out vec3 vEyeNormal;
layout(location = 2) out vec3 vViewDir;
layout(location = 3) out vec4 vColor;

void main() {
    vec4 eyePos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eyePos;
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

    vUv = UV0;
    vEyeNormal = (ModelViewMat * vec4(Normal, 0.0)).xyz;
    vViewDir = -eyePos.xyz;
    vColor = Color;
}
