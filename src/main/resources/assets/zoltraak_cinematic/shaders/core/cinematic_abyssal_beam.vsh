#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 BeamOptions;

out vec2 uv;
out vec3 viewPosition;
out float age;
out float energy;
out float span;
out float halfWidth;
out float fpReduce;
out float camInside;
out float rayMode;

void main() {
    vec4 pos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * pos;
    gl_Position.z = min(gl_Position.z, gl_Position.w * 0.9995);
    viewPosition = pos.xyz;
    uv = UV0;

    float optMode = BeamOptions.w;
    float hasUniform = step(0.5, optMode);
    float fallbackAge = Color.r * 64.0;
    float fallbackSpan = max(Color.g * Color.g * 256.0, 0.01);
    age = mix(fallbackAge, BeamOptions.z, hasUniform);
    energy = Color.a;
    span = max(mix(fallbackSpan, BeamOptions.y, hasUniform), 0.01);
    halfWidth = max(Color.b * 16.0, 0.01);
    fpReduce = clamp(BeamOptions.x, 0.0, 1.0);
    camInside = Color.r;
    rayMode = optMode;
}
