#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE / Frieren Water-Mirror Refraction Analytic SDF Core Fragment Shader
// Push constant: RefractionState (16B <= 128B Vulkan Push Constant budget)
// Analytic regular-octagon glass pane, concentric water-mirror ripples, chromatic prism bevel,
// antique-gold filigree border, reflect-flash shockwave ring, and radial shard shatter dissolve.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(push_constant) uniform MirrorRefractionPushConstants {
    vec4 RefractionState; // x = ageSec, y = openScale, z = flashStrength, w = shatterProgress
};

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec3 viewPosition;

layout(location = 0) out vec4 fragColor;

float sdOctagon(vec2 p, float r) {
    vec2 q = abs(p);
    float dAxis = max(q.x, q.y);
    float dDiag = (q.x + q.y) * 0.70710678;
    return max(dAxis, dDiag) - r;
}

float hash21(vec2 p) {
    vec2 q = fract(p * vec2(123.34, 456.21));
    q += dot(q, q + 45.32);
    return fract(q.x * q.y);
}

void main() {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float tSec = RefractionState.x + mod(GameTime * 1200.0, 240.0) * 0.08;
    float openScale = clamp(RefractionState.y, 0.05, 1.0);
    float flash = clamp(RefractionState.z, 0.0, 1.0);
    float shatter = clamp(RefractionState.w, 0.0, 1.0);

    // Subtle liquid ripple distortion on pane edge during deploy & flash
    float rippleWave = sin(r * 16.0 - tSec * 7.2) * 0.014 * (0.45 + flash * 1.4);
    float octD = sdOctagon(p, 0.88) + rippleWave * 0.35;
    float fw = clamp(fwidth(octD), 0.004, 0.06);

    // Compute screen-space derivatives BEFORE any non-uniform discard
    vec3 vDx = dFdx(viewPosition);
    vec3 vDy = dFdy(viewPosition);
    vec3 vCross = cross(vDx, vDy);
    float vLen = length(vCross);
    vec3 vNorm = vec3(0.0, 0.0, 1.0);
    if (vLen > 1.0e-4) {
        vNorm = vCross / vLen;
    }

    float paneMask = 1.0 - smoothstep(-fw, fw, octD);
    if (paneMask <= 0.004) {
        discard;
    }

    // View-space Fresnel sheen
    float eyeLen = length(viewPosition);
    vec3 viewDir = vec3(0.0, 0.0, 1.0);
    if (eyeLen > 1.0e-4) {
        viewDir = -viewPosition / eyeLen;
    }
    float facing = abs(dot(vNorm, viewDir));
    float fresnel = pow(max(1.0 - facing, 1.0e-4), 2.1);

    // 1. Liquid-Mirror Glass Interior with Concentric Water Caustics
    float ringA = sin(r * 14.0 - tSec * 5.2 + sin(p.x * 4.5 + tSec * 1.8) * 0.6);
    float ringB = cos((p.x * 5.5 - p.y * 5.5) + tSec * 3.1);
    float caustic = smoothstep(0.25, 0.92, ringA * 0.5 + 0.5) * 0.65 + smoothstep(0.45, 0.95, ringB * 0.5 + 0.5) * 0.35;

    // Inner rune ring inscribed inside the mirror glass
    float innerOct = abs(sdOctagon(p, 0.62));
    float innerRuneLine = 1.0 - smoothstep(0.008, 0.024 + fw, innerOct);
    float crossHair = (1.0 - smoothstep(0.006, 0.020 + fw, min(abs(p.x), abs(p.y)))) * smoothstep(0.48, 0.64, r) * (1.0 - smoothstep(0.76, 0.85, r));

    // Cut-crystal prismatic bevel zone right inside the antique-gold border
    float bevelBand = smoothstep(-0.18, -0.07, octD) * (1.0 - smoothstep(-0.04, 0.01, octD));
    float goldRim = smoothstep(-0.075, -0.040, octD) * (1.0 - smoothstep(-0.005, 0.015 + fw, octD));
    float outerInk = smoothstep(-0.018, 0.002, octD) * paneMask;

    // Prismatic chromatic edge iridescence (amethyst -> liquid cyan -> silver)
    float prismPhase = (p.x * 1.9 - p.y * 1.6) + tSec * 2.2;
    vec3 prismColor = vec3(
        0.72 + 0.28 * sin(prismPhase),
        0.76 + 0.24 * sin(prismPhase + 2.094),
        0.96 + 0.04 * sin(prismPhase + 4.188)
    );

    vec3 deepWater = vec3(0.28, 0.24, 0.56);
    vec3 silverSheen = vec3(0.84, 0.92, 1.00);
    vec3 amethystGlow = vec3(0.78, 0.50, 1.00);
    vec3 antiqueGold = vec3(0.96, 0.80, 0.38);
    vec3 goldHighlight = vec3(1.00, 0.95, 0.74);

    vec3 col = mix(deepWater, silverSheen, 0.38 + caustic * 0.36 + fresnel * 0.42);
    col = mix(col, prismColor, bevelBand * 0.72);
    col += amethystGlow * (innerRuneLine * 0.55 + crossHair * 0.45);
    col = mix(col, mix(antiqueGold, goldHighlight, 0.35 + 0.45 * clamp(p.y * 0.5 + 0.5, 0.0, 1.0)), goldRim);
    col = mix(col, vec3(0.95, 0.90, 1.0), outerInk * 0.45);

    // 2. Reflect Flash Surge Wave (expands outward across pane when bouncing a bolt/beam)
    float flashWavePos = (1.0 - flash) * 1.15;
    float fd = (r - flashWavePos) / 0.14;
    float flashRing = exp(-(fd * fd)) * flash;
    col += vec3(0.92, 0.96, 1.0) * (flash * 0.55 + flashRing * 1.25);

    // 3. Analytic Radial Shatter Fracture Dissolve (shatter > 0)
    float shatterAlpha = 1.0;
    if (shatter > 0.005) {
        vec2 cellUv = floor((p + 1.0) * 4.5);
        float shardSeed = hash21(cellUv);
        float crackGrid = abs(fract((p.x + p.y * 0.65) * 4.5) - 0.5);
        float crackGrid2 = abs(fract((p.x * 0.65 - p.y) * 4.5) - 0.5);
        float crackLine = 1.0 - smoothstep(0.02, 0.08, min(crackGrid, crackGrid2));
        col += vec3(0.95, 0.92, 1.0) * crackLine * shatter * 1.4;
        float dissolveThresh = shatter * 1.18 - r * 0.22;
        if (shardSeed < dissolveThresh) {
            discard;
        }
        shatterAlpha = clamp(1.0 - shatter * 0.92, 0.0, 1.0);
    }

    float baseAlpha = 0.46 + caustic * 0.16 + fresnel * 0.28 + bevelBand * 0.24 + goldRim * 0.46 + innerRuneLine * 0.28 + flash * 0.32;
    float finalAlpha = clamp(baseAlpha, 0.0, 0.96) * paneMask * openScale * shatterAlpha * vertexColor.a * ColorModulator.a;
    if (finalAlpha <= 0.008) {
        discard;
    }

    fragColor = vec4(col * vertexColor.rgb * ColorModulator.rgb, finalAlpha);
}
