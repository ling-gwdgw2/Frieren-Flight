#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vColor;

layout(location = 0) out vec4 fragColor;

// Energy-conserving screen-space anti-aliased Gaussian ring
float aaRing(float dist, float invWidth, float fw) {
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
    float castProgress = clamp(vColor.r, 0.0, 1.0);
    float pulse = clamp(vColor.g, 0.0, 1.0);
    float fade = clamp(vColor.a, 0.0, 1.0);

    // Final 15% Implosion Snap: draw reticle rings rapidly inward before Act 1 Spacetime Rupture
    float implosionSnap = smoothstep(0.85, 1.0, castProgress);
    vec2 p = (uv * 2.0 - 1.0) * (1.0 + implosionSnap * 0.24);
    float r = length(p);

    // Compute screen-space derivatives in uniform control flow (branch-cut-free analytical fwidth(theta))
    float fwR = clamp(fwidth(r), 1.0e-4, 1.0);
    vec2 dpdx = dFdx(p);
    vec2 dpdy = dFdy(p);
    float rSq = max(dot(p, p), 1.0e-5);
    vec2 gradTheta = vec2(-p.y, p.x) / rSq;
    float fwTheta = clamp(abs(dot(gradTheta, dpdx)) + abs(dot(gradTheta, dpdy)), 1.0e-4, 3.14159265);

    if (r > 1.0) discard;

    float theta = 0.0;
    if (dot(p, p) > 1.0e-8) {
        theta = atan(p.y, p.x);
    }
    float sec = mod(GameTime * 1200.0, 240.0);
    float t = sec * 1.1;

    // 1. Faster spin near center (Keplerian differential rotation)
    float rotSpeed = t * (0.22 / sqrt(max(r, 0.08)));
    float localTheta = theta - rotSpeed;

    // 2. Dark center cutout
    float horizonMask = smoothstep(0.125 - fwR * 0.5, 0.155 + fwR * 0.5, r);

    // 3. Bright inner photon ring
    float photonRing = aaRing(r - 0.165, 110.0, fwR);
    float photonHazeArg = (r - 0.165) * 20.0;
    float photonHaze = exp(-(photonHazeArg * photonHazeArg)) * 0.45;

    // 4. Swirling spiral arms
    float spiral1 = sin(localTheta * 3.0 + 9.5 * log(max(r, 0.02)) - t * 0.8) * 0.5 + 0.5;
    float spiral2 = sin(localTheta * 6.0 + 15.0 * log(max(r, 0.02)) + t * 0.5) * 0.5 + 0.5;
    float armBase = max(spiral1 * 0.7 + spiral2 * 0.3, 1.0e-4);
    float armPattern = pow(armBase, 2.2);

    float diskArg = max(0.0, r - 0.22) * 2.6;
    float diskEnvelope = smoothstep(0.16, 0.22, r) * exp(-pow(max(diskArg, 1.0e-4), 1.7));
    float accretionFlow = armPattern * diskEnvelope * (0.85 + 0.45 * castProgress);

    // 5. Brighter approaching left side
    float sideBoost = 1.0 + 0.65 * sin(theta) * smoothstep(0.16, 0.70, r);

    // 6. Target range rings (fwidth-anti-aliased for zero moire at oblique angles)
    // Inner disk ring (r ~ 0.28)
    float iscoRing = aaRing(r - 0.28, 85.0, fwR) * 0.80;
    // Gravity boundary ring (r ~ 0.45)
    float shadowRing = aaRing(r - 0.45, 80.0, fwR) * 0.70;
    // Main blast radius ring (r ~ 0.72 = 32 blocks)
    float blastRing = aaRing(r - 0.72, 75.0, fwR) * 1.35;
    float blastHazeArg = (r - 0.72) * 18.0;
    float blastInnerGlow = exp(-(blastHazeArg * blastHazeArg)) * 0.35;
    // Outer pull ring (r ~ 0.95)
    float outerRing = aaRing(r - 0.95, 60.0, fwR) * 0.55;

    // 7. Range tick marks and crosshair guides (azimuthal + radial screen-space AA)
    float fineTicks = aaCosPeak(theta, 36.0, 18.0, fwTheta)
                      * smoothstep(0.68 - fwR, 0.72, r) * (1.0 - smoothstep(0.72, 0.76 + fwR, r));
    float majorTicks = aaCosPeak(theta, 8.0, 28.0, fwTheta)
                       * smoothstep(0.25 - fwR, 0.75, r) * (1.0 - smoothstep(0.73 - fwR * 0.5, 0.75 + fwR * 0.5, r));
    float crossAxes = (aaCosPeak(theta, 2.0, 64.0, fwTheta) + aaCosPeak(theta - 0.78539816, 2.0, 64.0, fwTheta))
                      * smoothstep(0.18 - fwR, 0.95, r) * 0.25;

    // 8. Expanding charge pulses (symmetric AA ring avoids 0->1 fract() step aliasing at oblique angles)
    float shockPhase = r * 4.0 - t * 1.25 - castProgress * castProgress * 3.5;
    float shockDist = abs(fract(shockPhase + 0.5) - 0.5);
    float shockPulse = aaRing(shockDist, 4.5, fwR * 4.0) * (0.2 + 0.65 * castProgress)
                       * smoothstep(0.18, 0.72, r) * (1.0 - smoothstep(0.72, 0.85, r));

    // 9. Combine brightness
    float baseLuma = (photonRing * 1.6 + photonHaze * 0.8
                      + accretionFlow * 1.4
                      + iscoRing + shadowRing + blastRing + blastInnerGlow + outerRing
                      + fineTicks * 1.1 + majorTicks * 1.3 + crossAxes
                      + shockPulse) * sideBoost * horizonMask;

    // Smooth outer edge
    float edgeCut = 1.0 - smoothstep(0.98 - min(fwR, 0.04), 1.00, r);
    float totalAlpha = clamp(baseLuma * fade * pulse * edgeCut * ColorModulator.a, 0.0, 1.0);

    if (totalAlpha < 0.005) discard;

    // 10. Amber and gold palette
    vec3 deepAmber   = vec3(0.96, 0.42, 0.06);
    vec3 radiantGold = vec3(1.00, 0.78, 0.24);
    vec3 whiteHot    = vec3(1.00, 0.98, 0.92);

    vec3 color = mix(deepAmber, radiantGold, clamp(baseLuma * 0.65, 0.0, 1.0));
    color = mix(color, whiteHot, clamp((photonRing * 1.4 + blastRing * 0.7 + majorTicks) * 0.8, 0.0, 1.0));

    // Boost white-hot emission as spell cast completes + final implosion flash
    color = mix(color, whiteHot, clamp(castProgress * 0.45 + implosionSnap * 0.40, 0.0, 1.0));

    fragColor = vec4(color * ColorModulator.rgb, totalAlpha);
}
