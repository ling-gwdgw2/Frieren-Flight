#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Full Raymarched SDF v3 slim vertex shader (POSITION_TEX_COLOR, 100% NDC/Vulkan/Reverse-Z safe).
// Reconstructs exact 32-bit float entity-local proxy quad coordinates via UV0 in {-1,+1} and
// camera-aligned basis push constants (QuadRight, QuadUp) without dead attributes or clip-Z hacks.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(push_constant) uniform SpiegelPushConstants {
    vec4 SpiegelTime;   // offset  0: x = timeSec, y = spinRad, z = bobOffset, w = scale
    vec4 SpiegelState;  // offset 16: x = exposed01, y = blindspot01, z = deflectFlash01, w = shatter01
    vec4 CameraLocal;   // offset 32: xyz = camera origin in entity-local space, w = boxHalfExtent
    vec4 SpiegelParams; // offset 48: x = auraIntensity, y = spikeCount, z = flashSeed, w = alphaScale
    vec4 QuadRight;     // offset 64: xyz = screenRight * quadHalf (entity-local), w = quadOffset along screenBack
    vec4 QuadUp;        // offset 80: xyz = screenUp * quadHalf (entity-local), w = passMode (0=Aura, 1=Core+3D Rings)
    vec4 SpiegelAux;    // offset 96: x = activeCloneCount (0..4), y = sealRingEnergy (0..1), z = crackIntensity (0..1), w = refractionStrength (0..1)
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 vUv;
layout(location = 1) out vec4 vColor;
layout(location = 2) out vec3 vLocalPos;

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
