#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// 100% Procedural Studio MADHOUSE Instant 2-Beat Rapid Barrage Discharge FX (Zero Compression Phase, O(1) Analytic Sparks):
//   Beat 1 [0.00..0.46]: Instant Muzzle Flash + Crisp Launch Ring + Razor Cross Glint
//   Beat 2 [0.24..1.00]: Razor-Thin Expanding Micro-Aftershock Ring + O(1) Analytic Polar Sector Sparks
//   Unified MADHOUSE Palette: Human (#3DC3F5/#B7EBF9/#FFFFFF) & Corrupted (#1E417D/#6175CC/#7463D5/#B7EBF9/#E0E7FF)
//   vertexColor channels: R = discharge progress [0..1], G = isDark [0|1], B = per-circle seed, A = alpha

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

const float PI  = 3.14159265;
const float TAU = 6.28318530;

float sq(float x) {
    return x * x;
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

void main() {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float fwR = clamp(fwidth(r), 0.002, 0.08);
    float sec = mod(GameTime * 1200.0, 240.0);
    float shimmer = 0.96 + 0.04 * sin(sec * (120.0 * TAU / 240.0) + vertexColor.b * TAU);

    float prog = clamp(vertexColor.r, 0.0, 1.0);
    bool isDark = (vertexColor.g > 0.5);
    float seed = vertexColor.b * TAU;

    float ang = 0.0;
    if (dot(p, p) > 1.0e-8) {
        ang = atan(p.y, p.x);
    }

    // Beat 1 [0.00..0.46]: Instant Muzzle Discharge Ring + Crisp Cross Glint (Zero Pre-Fire Compression)
    float t1 = clamp(prog / 0.46, 0.0, 1.0);
    float env1 = (1.0 - smoothstep(0.28, 0.54, prog));
    float innerR = mix(0.16, 0.58, t1);
    float innerW = max(mix(0.030, 0.010, t1), fwR * 1.1);
    float innerMuzzleRing = exp(-sq((r - innerR) / innerW)) * env1 * 1.38;

    float muzzlePop = exp(-r * 10.5) * exp(-t1 * 4.2) * 1.25;
    float glintPeak = exp(-prog * 7.5);
    float vTaper = 1.0 - smoothstep(0.26, 0.90, abs(p.y));
    float hTaper = 1.0 - smoothstep(0.24, 0.88, abs(p.x));
    float vBlade = exp(-abs(p.x) / max(0.0055, fwR * 0.78)) * exp(-abs(p.y) * 1.25) * vTaper;
    float hBlade = exp(-abs(p.y) / max(0.0070, fwR * 0.86)) * exp(-abs(p.x) * 1.85) * hTaper * 0.72;
    float crossGlint = (vBlade + hBlade) * glintPeak * 1.15;

    // Beat 2 [0.24..1.00]: Razor-Thin Expanding Micro-Aftershock Ring
    float t2 = clamp((prog - 0.16) / 0.84, 0.0, 1.0);
    float env2 = smoothstep(0.05, 0.22, prog) * (1.0 - smoothstep(0.68, 1.00, prog));
    float afterR = mix(0.68, 0.97, t2);
    float halfW = max(0.0045, fwR * 0.75);
    float aa = max(fwR * 0.95, 0.0025);
    float razorRing = (1.0 - smoothstep(max(0.0, halfW - aa * 0.4), halfW + aa, abs(r - afterR))) * env2 * 1.25;
    float razorHalo = exp(-abs(r - afterR) * 54.0) * env2 * 0.36;

    // O(1) Analytic Polar-Sector Flying Spark Streaks (0 loops! 8 crisp radiating micro-needles)
    float sparkEnv = smoothstep(0.04, 0.18, prog) * (1.0 - smoothstep(0.62, 1.00, prog));
    float sparks = 0.0;
    if (sparkEnv > 0.01 && r > 0.22 && r < 0.98) {
        float sectorCount = 8.0;
        float normAng = fract((ang + seed + PI) / TAU) * sectorCount;
        float secId = floor(normAng);
        float secLocal = (fract(normAng) - 0.5) * (TAU / sectorCount);
        float jitterA = (hash11(secId * 13.7 + vertexColor.b * 41.3) - 0.5) * 0.34;
        float dAng = abs(secLocal - jitterA);
        float tangDist = dAng * r;

        float speedMul = 0.78 + 0.36 * hash11(secId * 29.1 + vertexColor.b * 17.9);
        float headR = 0.34 + prog * 0.62 * speedMul;
        float streakLen = mix(0.16, 0.06, prog);
        float radialAlong = clamp((headR - r) / max(streakLen, 0.01), 0.0, 1.0);
        float inRadial = step(r, headR) * (1.0 - smoothstep(0.75, 1.0, radialAlong));
        float widthSigma = max(0.0065, fwR * 0.95) * (1.0 - 0.55 * radialAlong);
        float needle = exp(-sq(tangDist / widthSigma)) * inRadial * (1.0 - radialAlong * 0.65);
        sparks = needle * sparkEnv * 1.10;
    }

    // Keep Sampler0 referenced cleanly for pipeline validation without muddying procedural crispness
    float samplerKeep = texture(Sampler0, uv).a * 0.0;

    float edgeFade = 1.0 - smoothstep(0.94, 1.00, max(abs(p.x), abs(p.y)));
    float ringEnergy = (innerMuzzleRing + razorRing + razorHalo + muzzlePop) * (1.0 - smoothstep(0.95, 1.00, r));
    float flareEnergy = (crossGlint + sparks) * edgeFade;
    float density = (ringEnergy + flareEnergy) * shimmer;

    // Unified Studio MADHOUSE Palette (Zero Magenta):
    //   Human:     #3DC3F5 Electric Cyan -> #B7EBF9 Ice-Cyan -> #FFFFFF HDR Core + #FFFDF0 glints
    //   Corrupted: #1E417D Deep Cobalt -> #6175CC/#7463D5 Cold Indigo-Periwinkle -> #B7EBF9/#E0E7FF Ice-Cyan & Crystal Sparks
    float grayLum = clamp(density * 0.74, 0.0, 1.0);
    vec3 color;
    if (isDark) {
        vec3 deepCobalt   = vec3(0.118, 0.255, 0.490); // #1E417D
        vec3 periwinkle   = vec3(0.380, 0.460, 0.800); // #6175CC
        vec3 indigoViolet = vec3(0.455, 0.390, 0.835); // #7463D5
        vec3 iceCyan      = vec3(0.718, 0.922, 0.976); // #B7EBF9
        vec3 sparkLav     = vec3(0.880, 0.905, 1.000); // #E0E7FF

        vec3 baseAura = mix(deepCobalt, indigoViolet, smoothstep(0.18, 0.72, r));
        color = mix(baseAura, periwinkle, smoothstep(0.22, 0.54, grayLum));
        color = mix(color, iceCyan, smoothstep(0.52, 0.82, grayLum));
        color = mix(color, sparkLav, smoothstep(0.80, 0.96, grayLum));
        color += mix(indigoViolet, iceCyan, smoothstep(0.30, 0.80, sparks + crossGlint)) * (sparks * 0.52 + crossGlint * 0.28);
    } else {
        vec3 outerCyan = vec3(0.240, 0.765, 0.960); // #3DC3F5
        vec3 iceCyan   = vec3(0.718, 0.922, 0.976); // #B7EBF9
        vec3 pureWhite = vec3(1.000, 1.000, 1.000); // #FFFFFF
        vec3 sparkGold = vec3(1.000, 0.992, 0.941); // #FFFDF0

        color = mix(outerCyan, iceCyan, smoothstep(0.24, 0.58, grayLum));
        color = mix(color, pureWhite, smoothstep(0.60, 0.86, grayLum));
        color += mix(iceCyan, sparkGold, smoothstep(0.30, 0.80, sparks + crossGlint)) * (sparks * 0.50 + crossGlint * 0.24);
    }
    color *= (1.0 + 0.26 * smoothstep(0.76, 0.98, grayLum)) * ColorModulator.rgb;

    float alpha = clamp(density * vertexColor.a * ColorModulator.a + samplerKeep, 0.0, 1.0);
    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(color, alpha);
}
