#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:fullscreen_triangle.glsl>

layout(location = 0) out vec2 vUv;

void main() {
    vec2 position = fullscreen_triangle_position();
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    float z = 0.0;
    #else
    float z = -1.0;
    #endif
    gl_Position = vec4(position, z, 1.0);
    vUv = position * 0.5 + 0.5;
}
