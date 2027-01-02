#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 uv;
layout(location = 1) out float age;
layout(location = 2) out float energy;
layout(location = 3) out float lenMeters;
layout(location = 4) out float modeCode;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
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
    uv = UV0;
    // Continuous sub-tick animation time wrapped every 480 ticks (exact 1/50 of 24000-tick cycle) + per-bolt seed
    age = mod(GameTime * 24000.0, 480.0) + Color.r * 16.0;
    // Actual world-meter lance length packed into Color.g (up to 16m) so plasma scale never stretches across bolts
    lenMeters = max(Color.g * 16.0, 0.25);
    // Batchable mode selector: 0.0 = Human Normal Blend, 0.5 = Corrupted Pass 1 (Void+Bed), 1.0 = Corrupted Pass 2 (Additive Border)
    modeCode = Color.b;
    energy = Color.a;
}
