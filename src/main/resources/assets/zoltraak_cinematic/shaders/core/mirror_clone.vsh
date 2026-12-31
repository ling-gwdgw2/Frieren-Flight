#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Spiegel Water-Mirror Clone & Frieren Echo Core Vertex Shader (MC 26.4 / Vulkan-Safe)

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 texCoord0;
out vec4 vertexColor;
out vec3 viewPosition;
out vec3 viewNormal;
flat out ivec2 overlayCoord;
flat out ivec2 lightCoord;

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
