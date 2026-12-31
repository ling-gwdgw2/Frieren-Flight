#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Full Raymarched SDF v3 slim vertex shader (POSITION_TEX_COLOR, 100% NDC/Vulkan/Reverse-Z safe).
// Reconstructs exact 32-bit float entity-local proxy quad coordinates via UV0 in {-1,+1} and
// camera-aligned basis uniforms (QuadRight, QuadUp) without dead attributes or clip-Z hacks.

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 QuadRight; // xyz = screenRight * quadHalf (entity-local), w = quadOffset along screenBack
uniform vec4 QuadUp;    // xyz = screenUp * quadHalf (entity-local), w = passMode (0=Aura, 1=Core+3D Rings)

out vec2 vUv;
out vec4 vColor;
out vec3 vLocalPos;

void main() {
    vUv = UV0;
    vColor = Color;
    vec3 backRaw = cross(QuadRight.xyz, QuadUp.xyz);
    float backLen = length(backRaw);
    vec3 screenBack = vec3(0.0, 0.0, 1.0);
    if (backLen > 1.0e-5) {
        screenBack = backRaw / backLen;
    }
    vLocalPos = screenBack * QuadRight.w + QuadRight.xyz * UV0.x + QuadUp.xyz * UV0.y;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
