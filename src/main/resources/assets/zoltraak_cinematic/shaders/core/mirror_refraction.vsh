#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Water-Mirror Refraction Pane Core Vertex Shader (MC 26.4 / Vulkan-Safe)

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 uv;
out vec4 vertexColor;
out vec3 viewPosition;

void main() {
    vec4 eyePos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * eyePos;

    uv = UV0;
    vertexColor = Color;
    viewPosition = eyePos.xyz;
}
