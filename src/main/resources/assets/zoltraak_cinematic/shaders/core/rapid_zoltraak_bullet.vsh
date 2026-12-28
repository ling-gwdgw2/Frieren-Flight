#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;

out vec2 uv;
out float age;
out float energy;
out float lenMeters;
out float modeCode;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    gl_Position.z = min(gl_Position.z, gl_Position.w * 0.9995);
    uv = UV0;
    // Continuous sub-tick animation time wrapped every 480 ticks (exact 1/50 of 24000-tick cycle) + per-bolt seed
    age = mod(GameTime * 24000.0, 480.0) + Color.r * 16.0;
    // Actual world-meter lance length packed into Color.g (up to 16m) so plasma scale never stretches across bolts
    lenMeters = max(Color.g * 16.0, 0.25);
    // Batchable mode selector: 0.0 = Human Normal Blend, 0.5 = Corrupted Pass 1 (Void+Bed), 1.0 = Corrupted Pass 2 (Additive Border)
    modeCode = Color.b;
    energy = Color.a;
}
