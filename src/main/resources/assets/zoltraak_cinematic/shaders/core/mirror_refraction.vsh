#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Water-Mirror Refraction Pane Core Vertex Shader (MC 26.4 / Vulkan-Safe)

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 uv;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) out vec3 viewPosition;

void main() {
    vec4 eyePos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eyePos;

    uv = UV0;
    vertexColor = Color;
    viewPosition = eyePos.xyz;
}
