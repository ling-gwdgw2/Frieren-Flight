#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 uv;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) out vec3 viewPosition;

void main() {
    viewPosition = (ModelViewMat * vec4(Position, 1.0)).xyz;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    if (gl_Position.w > 0.0) {
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
        float depthBias = 0.0002 * gl_Position.w;
        if (ProjMat[3][2] > 0.0) {
            gl_Position.z = clamp(gl_Position.z + depthBias, gl_Position.w * 0.00025, gl_Position.w * 0.9995);
        } else {
            gl_Position.z = min(gl_Position.z - depthBias, gl_Position.w * 0.9995);
        }
#else
        float depthBias = 0.0004 * gl_Position.w;
        if (ProjMat[3][2] > 0.0) {
            gl_Position.z = clamp(gl_Position.z + depthBias, -0.9995 * gl_Position.w, gl_Position.w * 0.9995);
        } else {
            gl_Position.z = min(gl_Position.z - depthBias, gl_Position.w * 0.9995);
        }
#endif
    }
    uv = UV0;
    vertexColor = Color;
}
