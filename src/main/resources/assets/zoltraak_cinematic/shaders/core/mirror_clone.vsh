#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Spiegel Water-Mirror Clone & Frieren Echo Core Vertex Shader (MC 26.4 DefaultVertexFormat.ENTITY / Vulkan-Safe)

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec2 texCoord0;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) out vec3 viewPosition;
layout(location = 3) out vec3 viewNormal;
layout(location = 4) flat out ivec2 overlayCoord;
layout(location = 5) flat out ivec2 lightCoord;

void main() {
    vec4 eyePos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eyePos;

    texCoord0 = UV0;
    vertexColor = Color;
    viewPosition = eyePos.xyz;

    vec3 rawNormal = mat3(ModelViewMat) * Normal;
    float nLen = length(rawNormal);
    if (nLen > 1.0e-4) {
        viewNormal = rawNormal / nLen;
    } else {
        viewNormal = vec3(0.0, 0.0, 1.0);
    }

    overlayCoord = UV1;
    lightCoord = UV2;
}
