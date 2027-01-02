#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 vUv;
layout(location = 1) in vec3 vEyeNormal;
layout(location = 2) in vec3 vViewDir;
layout(location = 3) in vec4 vColor;

layout(location = 0) out vec4 fragColor;

// Energy-conserving screen-space anti-aliased Gaussian line
float aaLine(float dist, float invWidth, float fw) {
    float sigma0 = 1.0 / invWidth;
    float filterW = fw * 0.85;
    float sigmaEff = sqrt(sigma0 * sigma0 + filterW * filterW);
    float x = dist / sigmaEff;
    return exp(-(x * x)) * (sigma0 / sigmaEff);
}

// Screen-space anti-aliased periodic cosine lobe matching pow(max(0, cos(angle * freq)), sharpExp)
float aaCosPeak(float angle, float freq, float sharpExp, float fwAngle) {
    float tau = 6.283185307;
    float phase = angle * freq;
    float dPhase = abs(fract(phase / tau + 0.5) - 0.5) * tau;
    float sigma0 = sqrt(2.0 / sharpExp);
    float fwPhase = fwAngle * freq;
    float filterW = fwPhase * 0.85;
    float sigmaEff = sqrt(sigma0 * sigma0 + filterW * filterW);
    float x = dPhase / sigmaEff;
    float nyquistFade = 1.0 - smoothstep(1.8, 3.8, fwPhase);
    return exp(-(x * x)) * (sigma0 / sigmaEff) * nyquistFade;
}

void main() {
    float eyeLen = length(vEyeNormal);
    vec3 E = eyeLen > 0.0001 ? vEyeNormal / eyeLen : vec3(0.0, 0.0, 1.0);
    float viewLen = length(vViewDir);
    vec3 V = viewLen > 0.0001 ? vViewDir / viewLen : vec3(0.0, 0.0, 1.0);

    // Use unsigned facing for rim curves and fade back-face Fresnel so NO_CULL cannot fill the disc solid white.
    float rawDot = dot(E, V);
    float ndotv = clamp(abs(rawDot), 0.0, 1.0);
    float frontOnly = smoothstep(-0.06, 0.08, rawDot);
    float backMix = mix(0.28, 1.0, frontOnly);

    float sec = mod(GameTime * 1200.0, 240.0);
    float t = sec * 1.15;

    float castProgress = clamp(vColor.r, 0.0, 1.0);
    float pulse = clamp(vColor.g, 0.0, 1.0);
    float fade = clamp(vColor.a, 0.0, 1.0);

    // 1. Edge rim glow (front hemisphere + grazing silhouette only)
    float invNdotV = max(1.0 - ndotv, 0.0);
    float safeInv = max(invNdotV, 1.0e-4);
    float fresnel = pow(safeInv, 3.2) * step(1.0e-4, invNdotV);
    float edgeArg = ndotv * 14.0;
    float edgeRim = exp(-(edgeArg * edgeArg));
    float rimRipples = (sin(pow(safeInv, 0.75) * 38.0 - t * 2.0) * 0.5 + 0.5) * fresnel * 0.40;
    float rimTerm = (edgeRim * 1.15 + fresnel * 0.55 + rimRipples) * frontOnly;

    // 2. Twisted sphere grid lines from spherical UV (pole-, seam-, and moire-safe via fwidth)
    float phi = (vUv.y - 0.5) * 3.14159265;
    float ny = sin(phi);
    float lambda = vUv.x * 6.283185307;
    float lambdaTwisted = lambda + sin(phi * 2.4) * 0.85 - t * 0.40;

    float fwPhi = clamp(fwidth(phi), 1.0e-4, 1.5);
    float fwLambda = clamp(fwidth(lambda), 1.0e-4, 1.5);
    float fwLon = clamp(max(fwidth(lambdaTwisted), fwLambda * 0.75), 1.0e-4, 2.0);
    float fwNy = clamp(fwidth(ny), 1.0e-4, 1.0);

    float latGrid = aaCosPeak(phi, 16.0, 36.0, fwPhi);
    float lonGrid = aaCosPeak(lambdaTwisted, 12.0, 28.0, fwLon);
    float curvatureGrid = (latGrid + lonGrid) * (0.45 + 0.55 * fresnel);

    // 3. Equator and polar rings (fwidth-stabilized against distant shimmering)
    float equatorSeam = aaLine(ny, 32.0, fwNy) * 1.15;
    float polarRings = (aaLine(abs(ny) - 0.70, 35.0, fwNy) + aaLine(abs(ny) - 0.90, 45.0, fwNy)) * 0.55;
    float gridTerm = (curvatureGrid * 0.95 + equatorSeam + polarRings) * backMix;

    // 4. Final intensity
    float intensity = (rimTerm + gridTerm) * (0.85 + 0.50 * castProgress);

    float alpha = clamp(intensity * fade * pulse * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.005) discard;

    // 5. Amber and gold palette
    vec3 deepAmber   = vec3(0.96, 0.45, 0.08);
    vec3 radiantGold = vec3(1.00, 0.80, 0.28);
    vec3 whiteHot    = vec3(1.00, 0.98, 0.92);

    vec3 color = mix(deepAmber, radiantGold, clamp(fresnel * frontOnly * 1.1 + curvatureGrid * 0.55, 0.0, 1.0));
    color = mix(color, whiteHot, clamp(edgeRim * frontOnly * 1.15 + equatorSeam * backMix * 0.65 + castProgress * 0.30, 0.0, 1.0));

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
