#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 vUv;
layout(location = 1) in vec3 vEyeNormal;
layout(location = 2) in vec3 vViewDir;
layout(location = 3) in vec3 vLocalDir;
layout(location = 4) in vec4 vColor;

layout(location = 0) out vec4 fragColor;

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float valNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);

    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash13(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash13(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash13(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash13(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash13(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash13(i + vec3(1.0, 1.0, 1.0));

    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);
    return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
}

float fbm3(vec3 p) {
    float v = 0.54 * valNoise3(p);
    p = p * 2.05 + vec3(13.1, 7.7, 19.3);
    v += 0.30 * valNoise3(p);
    p = p * 2.07 + vec3(5.3, 17.9, 11.1);
    v += 0.16 * valNoise3(p);
    return v;
}

// Fast 2x2x2 3D Worley boiling plasma cells (replaces beachball sine stripes with organic cellular boiling)
float worley3(vec3 p) {
    vec3 n = floor(p - 0.5);
    vec3 f = p - n;
    float md = 2.0;
    for (int k = 0; k <= 1; k++) {
        for (int j = 0; j <= 1; j++) {
            for (int i = 0; i <= 1; i++) {
                vec3 g = vec3(float(i), float(j), float(k));
                vec3 o = hash33(n + g);
                vec3 r = g + 0.16 + 0.68 * o - f;
                md = min(md, dot(r, r));
            }
        }
    }
    return clamp(1.0 - sqrt(md) * 0.90, 0.0, 1.0);
}

void main() {
    float eyeLen = length(vEyeNormal);
    vec3 E = eyeLen > 0.0001 ? vEyeNormal / eyeLen : vec3(0.0, 0.0, 1.0);
    float viewLen = length(vViewDir);
    vec3 V = viewLen > 0.0001 ? vViewDir / viewLen : vec3(0.0, 0.0, 1.0);
    float dirLen = length(vLocalDir);
    vec3 L = dirLen > 0.0001 ? vLocalDir / dirLen : vec3(0.0, 1.0, 0.0);

    float progress = clamp(vColor.r, 0.0, 1.0);
    float heatFlash = clamp(vColor.g, 0.0, 1.0);
    // shellLayer encoding:
    // <= 0.35 : cel-shaded boiling cellular ignition core (pairs with 3D raymarched mushroom volume)
    // 0.35..0.78: fast translucent supersonic spherical pressure shockwave shell
    // > 0.78   : wide soft volumetric exterior blast corona halo
    float shellLayer = vColor.b;
    float fade = clamp(vColor.a, 0.0, 1.0);

    float elev = clamp(vUv.y, 0.0, 1.0);
    // GameTime wraps 0..1 per 24000 ticks (1200s); convert to bounded real seconds
    float sec = mod(GameTime * 1200.0, 240.0);
    float t = sec * 0.65 + progress * 2.8;

    float rawDot = dot(E, V);
    float frontOnly = smoothstep(-0.04, 0.12, rawDot);
    float ndotv = clamp(abs(rawDot), 0.0, 1.0);
    // Compute derivative in uniform control flow before per-pixel discard
    float ndotvAA = clamp(fwidth(ndotv), 0.002, 0.075);

    // Early backface discard before any 3D noise evaluation (cuts ~50% fragment work immediately)
    if (frontOnly < 0.02) discard;

    // 1. Wide Exterior Volumetric Bloom Corona Shell (1.48x radius) — fast 1x valNoise3 (8 hashes)
    if (shellLayer > 0.78) {
        float haloLife = 1.0 - smoothstep(0.36, 0.76, progress);
        if (haloLife < 0.005) discard;

        float coronaNoise = valNoise3(L * 3.8 + vec3(0.0, -t * 0.55, 0.0));
        float rootTurbulence = (coronaNoise - 0.5) * 0.24;
        float rootMerge = smoothstep(-0.20, 0.26, L.y + rootTurbulence)
                        * smoothstep(0.0, 0.16, elev + (coronaNoise - 0.5) * 0.10);

        float outsideLimb = clamp(ndotv / 0.73, 0.0, 1.0);
        float outsideGlow = (outsideLimb * outsideLimb) * smoothstep(0.0, 0.32, ndotv);
        float insideAtten = 1.0 - smoothstep(0.73, 0.95, ndotv) * 0.76;
        float baseGlow = outsideGlow * insideAtten;
        float glowStrength = baseGlow * rootMerge * (0.80 + 0.32 * coronaNoise);

        vec3 crimsonOuter = vec3(1.06, 0.18, 0.02);
        vec3 amberBloom = vec3(1.22, 0.58, 0.08);
        vec3 goldBloom = vec3(1.30, 0.92, 0.26);
        vec3 col = mix(crimsonOuter, amberBloom, smoothstep(0.08, 0.70, ndotv));
        col = mix(col, goldBloom, clamp(heatFlash * 0.58, 0.0, 1.0));

        float alpha = clamp(glowStrength * haloLife * frontOnly * fade * 0.86 * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.004) discard;
        fragColor = vec4(col * ColorModulator.rgb, alpha);
        return;
    }

    // 2. Fast Translucent Spherical Pressure Shockwave Dome (supersonic Mach wave shell) — fast 1x valNoise3 (8 hashes)
    if (shellLayer > 0.35) {
        float shockNoise = valNoise3(L * 6.4 + vec3(0.0, -t * 0.75, 0.0));
        float rootTurbulence = (shockNoise - 0.5) * 0.22;
        float rootMerge = smoothstep(-0.20, 0.26, L.y + rootTurbulence)
                        * smoothstep(0.0, 0.16, elev + (shockNoise - 0.5) * 0.08);
        float innerLimbFade = smoothstep(0.02, 0.22 + (1.0 - shockNoise) * 0.16, ndotv);

        float rimWidth = max(0.118, ndotvAA * 1.85);
        float rimDelta = (ndotv - 0.15) / rimWidth;
        float rimWave = exp(-rimDelta * rimDelta) * 0.86;
        float rippleDelta = (ndotv - 0.30) / max(0.091, ndotvAA * 1.45);
        float doubleRipple = exp(-rippleDelta * rippleDelta) * 0.32;
        float shellFill = pow(max(1.0 - ndotv, 1.0e-4), 2.8) * 0.30;
        float shockFade = 1.0 - smoothstep(0.30, 0.96, progress);
        float machShimmer = 0.90 + 0.16 * shockNoise;
        float alpha = clamp((rimWave + doubleRipple + shellFill) * machShimmer * shockFade * rootMerge * innerLimbFade * frontOnly * fade * 0.72 * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.004) discard;
        vec3 col = mix(vec3(1.06, 0.68, 0.26), vec3(1.34, 1.28, 1.14), clamp(rimWave, 0.0, 1.0));
        fragColor = vec4(col * ColorModulator.rgb, alpha);
        return;
    }

    // 3. Sculpted Wind-Sheared 3D Anime Wilson Mach Condensation Vapor Collar (ragged swirling cloud lobes, zero donut look!)
    // vUv.y = 0 at fireball-facing underside, 1 at sunlit upper crest; L = outward tube normal in world space
    float theta = vUv.x * 6.2831853;
    vec3 torusCoord = vec3(cos(theta) * 3.4, elev * 2.6 - t * 0.48, sin(theta) * 3.4) + L * 1.85;
    float vaporNoise = fbm3(torusCoord);
    float shearStreak = valNoise3(vec3(cos(theta) * 7.2, elev * 1.4 - t * 0.72, sin(theta) * 7.2) + L * 0.85);
    float billowTex = clamp(vaporNoise * 0.64 + shearStreak * 0.36, 0.0, 1.0);

    // Wide organic cloud carving right from t=0 so the Mach ring reads as ragged supersonic condensation mist, not a closed donut
    float limbSoft = smoothstep(0.10, 0.54 + ndotvAA * 2.2 + (1.0 - billowTex) * 0.28, ndotv);
    float cloudCarve = smoothstep(0.28 + progress * 0.42, 0.76 + progress * 0.16, billowTex * 0.86 + elev * 0.14);

    // 2-Band Studio MADHOUSE cel-shaded condensation vapor + warm fireball underside bounce glow
    vec3 sunDir = normalize(vec3(0.35, 0.88, 0.32));
    float sunTerm = clamp(dot(L, sunDir) * 0.45 + 0.50 + (billowTex - 0.5) * 0.40, 0.0, 1.0);
    float celCrest = smoothstep(0.44, 0.68, sunTerm + elev * 0.22);

    vec3 peachShadow = vec3(0.78, 0.60, 0.48);
    vec3 pureIvory = vec3(1.04, 1.00, 0.94);
    vec3 coolMist = vec3(0.66, 0.62, 0.60);
    vec3 undersideFire = vec3(1.12, 0.48, 0.12);

    vec3 vaporCol = mix(peachShadow, pureIvory, celCrest);
    float underMask = (1.0 - smoothstep(0.08, 0.58, elev)) * (1.0 - smoothstep(0.22, 0.72, progress));
    vaporCol = mix(vaporCol, undersideFire, clamp(underMask * (0.54 + 0.30 * heatFlash), 0.0, 0.68));
    vaporCol = mix(vaporCol, coolMist, smoothstep(0.46, 0.92, progress) * 0.64);

    float toroidAlpha = clamp(limbSoft * cloudCarve * (0.58 + 0.34 * billowTex) * frontOnly * fade * ColorModulator.a, 0.0, 1.0);
    if (toroidAlpha < 0.008) discard;

    fragColor = vec4(vaporCol * ColorModulator.rgb, toroidAlpha);
}
