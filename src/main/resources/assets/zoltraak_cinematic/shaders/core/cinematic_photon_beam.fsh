#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Frieren Ep. 3 Human Zoltraak Beam (Normal Blend):
//   Mode rayMode > 1.5: True Analytic 3D Volumetric Ray-Capsule clipped flush to the magic circle plane (z >= 0)
//                       -> 100% round 3D cylinder from side, front-on & 1st-person Staff-to-Crosshair POV (zero flat triangles!)
//   Mode rayMode <= 1.5: Legacy fallback quad

#include <minecraft:dynamictransforms.glsl>

layout(push_constant) uniform BeamPushConstants {
    vec4 BeamOptions;
    vec4 BeamStartEye; // xyz = eye-space beam start on magic circle plane, w = near outer bounding radius (t = 0)
    vec4 BeamEndEye;   // xyz = eye-space beam tip center, w = far outer bounding radius (t >= 14m)
};

layout(location = 0) in vec2 uv;
layout(location = 1) in vec3 viewPosition;
layout(location = 2) in float age;
layout(location = 3) in float energy;
layout(location = 4) in float span;
layout(location = 5) in float halfWidth;
layout(location = 6) in float fpReduce;
layout(location = 7) in float camInside;
layout(location = 8) in float rayMode;

layout(location = 0) out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash12(i), hash12(i + vec2(1.0, 0.0)), f.x),
        mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm2(vec2 p) {
    float v = 0.56 * noise2D(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.03;
    v += 0.29 * noise2D(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.07;
    v += 0.15 * noise2D(p);
    return v;
}

// Unified Studio MADHOUSE Frieren Ep. 3 Shared Border Ramp (Human Polarity — Pure White Core):
//   Deep Cobalt-Navy #1B3468 -> Deep Royal Ultramarine #26368B -> Royal Periwinkle-Cobalt #4762C9
//   -> Glacial Sky-Periwinkle #75A8F1 -> Luminous Ice-Cyan #B7EBF9 -> Blinding Pure White #FFFFFF
vec3 frierenBeamRamp(float lum) {
    vec3 deepCobaltNavy  = vec3(0.106, 0.204, 0.408); // #1B3468 clean anime outer cobalt-navy
    vec3 deepUltramarine = vec3(0.149, 0.212, 0.545); // #26368B deep royal ultramarine
    vec3 royalCobalt     = vec3(0.278, 0.384, 0.788); // #4762C9 royal periwinkle-cobalt
    vec3 skyPeriwinkle   = vec3(0.459, 0.659, 0.945); // #75A8F1 glacial sky-periwinkle
    vec3 iceCyan         = vec3(0.718, 0.922, 0.976); // #B7EBF9 luminous anime ice-cyan shoulder
    vec3 pureWhite       = vec3(1.000, 1.000, 1.000); // #FFFFFF pure white core

    vec3 col = mix(deepCobaltNavy, deepUltramarine, smoothstep(0.06, 0.24, lum));
    col = mix(col, royalCobalt, smoothstep(0.22, 0.44, lum));
    col = mix(col, skyPeriwinkle, smoothstep(0.42, 0.60, lum));
    col = mix(col, iceCyan, smoothstep(0.58, 0.78, lum));
    col = mix(col, pureWhite, smoothstep(0.80, 0.92, lum));
    return col;
}

void main() {
    // Unconditional screen-space derivatives BEFORE any branch or discard
    float viewLen = length(viewPosition);
    vec3 rd = vec3(0.0, 0.0, -1.0);
    if (viewLen > 1.0e-5) {
        rd = viewPosition / viewLen;
    }
    float rayAngAA = clamp(length(fwidth(rd)), 0.0005, 0.045);
    float uvYAA = clamp(fwidth(uv.y), 0.002, 0.045);

    // =========================================================================
    // ANALYTIC 3D VOLUMETRIC RAY-CAPSULE (rayMode > 1.5)
    // =========================================================================
    if (rayMode > 1.5) {
        // Hardware CULL + inside-flipped box winding passes only the wanted face (gl_FrontFacing == true)
        if (!gl_FrontFacing) discard;

        vec3 A = BeamStartEye.xyz;
        vec3 B = BeamEndEye.xyz;
        float rNear = max(BeamStartEye.w, 0.02);
        float rFar = max(BeamEndEye.w, 0.02);
        vec3 AB = B - A;
        float L = max(length(AB), 0.02);
        vec3 W = AB / L;

        // 1. Half-space clipping to z >= 0 (flush magic circle emergence plane, zero protrusion behind circle!)
        float dw = dot(rd, W);
        float da = dot(rd, A);
        float wa = dot(W, A);
        float sMin = 0.05;
        float sMax = 1.0e5;

        if (dw > 1.0e-5) {
            sMin = max(sMin, wa / dw);
        } else if (dw < -1.0e-5) {
            sMax = min(sMax, wa / dw);
        } else {
            if (-wa < -0.10) discard;
        }
        if (sMax < sMin) discard;

        // 2. Exact closest point between eye ray (0, rd) and 3D beam segment [A, B] restricted to [sMin, sMax]
        float denom = 1.0 - dw * dw;
        float tRaw = 0.0;
        if (denom > 1.0e-5) {
            tRaw = (dw * da - wa) / denom;
        } else {
            tRaw = max(0.0, -wa);
        }
        float t = clamp(tRaw, 0.0, L);
        float s = clamp(dot(A + W * t, rd), sMin, sMax);
        t = clamp(dot(rd * s - A, W), 0.0, L);
        s = clamp(dot(A + W * t, rd), sMin, sMax);
        t = clamp(dot(rd * s - A, W), 0.0, L);

        vec3 closestOnRay = rd * s;
        vec3 closestOnAxis = A + W * t;
        float d3D = length(closestOnRay - closestOnAxis);
        float R = mix(rNear, rFar, smoothstep(0.0, 14.0, t));
        float r = clamp(d3D / R, 0.0, 1.5);
        if (r >= 0.995) discard;

        // Pixel-accurate angular anti-aliasing radius in normalized beam units
        float rAA = clamp((rayAngAA * s) / R, 0.002, 0.055);
        float distBase = t;
        float x = clamp(t / max(L, 0.05), 0.0, 1.0);
        float circleClearance = smoothstep(0.06, 1.65, distBase);
        float mouthBloom = smoothstep(0.0, 2.8, distBase);

        // Seam-free 3D azimuthal unit vector around beam axis W so top/bottom/side halo edges surge independently (asymmetric!)
        vec3 refUp = vec3(0.0, 1.0, 0.0);
        if (abs(W.y) >= 0.92) {
            refUp = vec3(1.0, 0.0, 0.0);
        }
        vec3 Ub = normalize(cross(W, refUp));
        vec3 Vb = cross(Ub, W);
        vec3 radialVec = closestOnRay - closestOnAxis;
        vec2 radDir = vec2(1.0, 0.0);
        if (d3D > 1.0e-4) {
            radDir = vec2(dot(radialVec, Ub), dot(radialVec, Vb)) / d3D;
        }
        float azA = dot(radDir, vec2(1.15, 0.85));
        float azB = dot(radDir, vec2(-0.80, 1.25));

        // Soft anti-aliased transition strictly behind the z = 0 plane (1.0 everywhere on/in front of circular mouth!)
        float signedZ = dot(closestOnRay - A, W);
        float planeEdgeW = max(0.025, rayAngAA * s * 1.4);
        float planeMask = smoothstep(-planeEdgeW, 0.0, signedZ);

        // Razor-crisp Mach compression ignition pulse racing cleanly down the shaft right after release (age = 14)
        float postShot = max(0.0, age - 14.0);
        float shockHead = postShot * 0.20;
        float dShock = (x - shockHead) / 0.068;
        float ignitionPulse = exp(-(dShock * dShock)) * exp(-postShot * 0.30) * smoothstep(0.0, 0.14, postShot);

        float decayPinch = 1.0 - smoothstep(0.0, 0.72, energy);
        float rPinched = r * mix(1.0, 1.58, decayPinch);
        float rAuraBase = mix(r, rPinched, 0.46);

        float endOnFactor = abs(dw);
        float coreTargetR = mix(0.358, 0.382, endOnFactor * endOnFactor);
        bool deepSolidCore = (decayPinch < 0.01) && (rPinched < coreTargetR - 0.055);

        // Organic Studio MADHOUSE Frieren Ep. 3 billowing outer plasma aura with Analytic Nyquist Low-Pass Filter:
        // Broad lazy cloud swells (~6m macro + ~3m mid) that smoothly low-pass away as perspective compresses distBase (zero far-range bristles!)
        float sinView = sqrt(max(1.0 - dw * dw, 0.02));
        float metersPerPx = (rayAngAA * s) / max(sinView, 0.14);
        float macroKeep = 1.0 - smoothstep(0.22, 0.65, metersPerPx);
        float midKeep   = 1.0 - smoothstep(0.055, 0.17, metersPerPx);
        float fineKeep  = 1.0 - smoothstep(0.020, 0.070, metersPerPx);

        float billowMacro = 0.50;
        float billowMid   = 0.50;
        float billowFine  = 0.50;
        if (!deepSolidCore) {
            if (macroKeep > 0.002) {
                float macroOct1 = noise2D(vec2(distBase * 0.16 - age * 2.4, azA * 1.15 + 2.3));
                float macroOct2 = noise2D(vec2(distBase * 0.29 - age * 3.8 + 5.1, azB * 1.35 - 1.7));
                billowMacro = mix(0.50, macroOct1 * 0.68 + macroOct2 * 0.32, macroKeep);
            }
            if (midKeep > 0.002) {
                billowMid = mix(0.50, noise2D(vec2(distBase * 0.36 - age * 4.5 + 9.4, azB * 1.55 - 3.1)), midKeep);
            }
            if (fineKeep > 0.002) {
                billowFine = mix(0.50, noise2D(vec2(distBase * 0.85 - age * 7.2 + 4.2, azA * 2.4 + r * 2.8)), fineKeep);
            }
        }
        float billowWave  = billowMacro * 0.64 + billowMid * 0.26 + billowFine * 0.10;
        float surge       = smoothstep(0.18, 0.84, billowWave);

        // Silky airbrush micro-stipple inside the turbulent outer aura (skipped inside solid white core)
        float grainScale = 1.0 / (1.0 + rAA * 18.0);
        float flowSoft = 0.50;
        float sprayMed = 0.50;
        float sprayFine = 0.50;
        float stipple = 0.50;
        if (!deepSolidCore) {
            flowSoft = fbm2(vec2(distBase * 1.35 - age * 11.5, r * 4.4 + azA * 0.85));
            if (rPinched > coreTargetR - 0.025 && grainScale > 0.02) {
                sprayMed = noise2D(vec2(distBase * 22.0 - age * 28.0, r * 68.0 + azB * 6.0 + flowSoft * 0.8));
                sprayFine = noise2D(vec2(distBase * 54.0 - age * 44.0 + 7.3, r * 156.0 + azA * 12.0));
                stipple = mix(0.50, sprayMed * 0.46 + sprayFine * 0.54, grainScale);
            }
        }
        float stippleCentered = stipple - 0.50;

        // Ruler-straight architectural core edge (micro wobble <= 0.0025 during sustain)
        float rCore = max(0.0, rPinched - (flowSoft - 0.50) * (0.0025 + 0.008 * decayPinch));
        // Outer halo edge undulates organically with smooth billows & fine airbrush grain (strictly outside white core)
        float outerRegion = smoothstep(coreTargetR - 0.02, coreTargetR + 0.14, rAuraBase);
        float rHalo = max(0.0, rAuraBase - (billowFine - 0.50) * 0.042 * outerRegion - stippleCentered * 0.036 * outerRegion);

        float coreEdge = clamp(rAA * 1.35 + 0.014, 0.016, 0.042);
        float core = 1.0 - smoothstep(coreTargetR - coreEdge * 0.45, coreTargetR + coreEdge, rCore);

        // Dynamic undulating aura spans: broader luminous Ice-Cyan shoulder + smooth cobalt-ultramarine swells (zero far-range bristles!)
        float shoulderSpan = mix(0.108, 0.172, surge) * mix(0.76, 1.0, mouthBloom);
        float ultraSpan    = mix(0.185, 0.365, surge) * mix(0.56, 1.0, mouthBloom);
        float inkSpan      = mix(0.195, 0.420, surge) * mix(0.42, 1.0, mouthBloom);

        float dShoulder = max(rHalo - (coreTargetR - 0.012), 0.0) / shoulderSpan;
        float shoulder = exp(-(dShoulder * dShoulder));

        float dUltra = max(rHalo - (coreTargetR - 0.024), 0.0) / ultraSpan;
        float ultraHalo = exp(-pow(max(dUltra, 1.0e-4), 1.72));

        float dInkHalo = max(rHalo - (coreTargetR + 0.020), 0.0) / inkSpan;
        float inkContrastHalo = exp(-pow(max(dInkHalo, 1.0e-4), 1.85)) * mix(0.42, 0.88, surge);

        float crackKeep = grainScale * (1.0 - smoothstep(0.045, 0.18, metersPerPx));
        float grainBand = smoothstep(coreTargetR - 0.015, coreTargetR + 0.08, rPinched) * (1.0 - smoothstep(0.66, 0.94, rAuraBase));
        float crackBand = smoothstep(coreTargetR - 0.015, coreTargetR + 0.035, rPinched) * (1.0 - smoothstep(coreTargetR + 0.14, coreTargetR + 0.34, rAuraBase));
        float powderLift = stippleCentered * 0.16 * grainBand * (0.45 + 0.55 * crackKeep);
        float shockR = (r - (coreTargetR + 0.04)) / 0.15;
        float shockAura = ignitionPulse * exp(-(shockR * shockR));

        // Gentle perspective eye-distance clearance only within 0.35m of camera lens
        float nearLensFade = smoothstep(0.18, 0.55, s);
        // Sightline clarity near the magic circle mouth in WORLD_POV when user picks CENTER_FADE / MINIMAL / EDGE_ONLY
        float fpComfort = mix(1.0, smoothstep(0.0, 2.40, distBase) * 0.72 + 0.28, fpReduce * 0.85);

        float lum = clamp(
            max(core * 0.995, max(shoulder * (0.83 + 0.12 * ignitionPulse), ultraHalo * (0.46 + 0.10 * (1.0 - surge)))) + powderLift + shockAura * 0.24,
            0.0, 1.0
        );
        vec3 beamColor = frierenBeamRamp(lum);

        // Flush luminous ice-cyan transition at magic circle mouth (seamless circular portal glow!)
        vec3 circleTint = vec3(0.718, 0.922, 0.976);
        vec3 color = mix(mix(circleTint, beamColor, circleClearance), beamColor, smoothstep(0.68, 0.88, lum));

        // Crisp Studio MADHOUSE crystalline crackling grain along the core-to-shoulder boundary (Nyquist low-passed at distance)
        float crackNoise = clamp(sprayFine * 0.58 + sprayMed * 0.42, 0.0, 1.0);
        float crackSpark = pow(max(crackNoise, 1.0e-4), 3.4) * crackBand * crackKeep;
        float fineDot = pow(max(clamp(sprayFine, 1.0e-4, 1.0), 1.0e-4), 4.8) * grainBand * grainScale;
        vec3 sparkTint = mix(vec3(0.502, 0.447, 0.820), vec3(0.867, 0.957, 1.000), smoothstep(0.36, 0.78, sprayFine));
        color = mix(color, sparkTint, clamp(crackSpark * 0.62 + fineDot * 0.28 + shockAura * 0.24, 0.0, 0.68));

        float edgeCut = 1.0 - smoothstep(0.84, 0.99, r);
        float grainErode = clamp(1.0 + stippleCentered * 0.24 * smoothstep(coreTargetR + 0.08, 0.92, rAuraBase) * (0.40 + 0.60 * crackKeep), 0.68, 1.18);
        float outerAlpha = max(ultraHalo * 0.84, inkContrastHalo * 0.52) * grainErode + crackSpark * 0.22 + shockAura * 0.30;
        float decayBreakup = mix(1.0, clamp(core * 1.15 + shoulder * 0.95 + flowSoft * 0.35, 0.0, 1.0), decayPinch * 0.60);
        float rawAlpha = max(core * 0.995, max(shoulder * 0.95, outerAlpha)) * decayBreakup;
        float alpha = clamp(rawAlpha * energy * planeMask * nearLensFade * fpComfort * edgeCut * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;

        fragColor = vec4(color * ColorModulator.rgb, alpha);
        return;
    }

    // =========================================================================
    // LEGACY FALLBACK QUAD MODE (rayMode <= 1.5)
    // =========================================================================
    float x = uv.x;
    if (x < 0.0) discard;
    float y = abs(uv.y * 2.0 - 1.0);
    float safeSpan = max(span, 0.05);
    float distBase = x * safeSpan;
    float distTip = (1.0 - x) * safeSpan;
    float distY = y * halfWidth;
    float capRadius = min(halfWidth * 0.88, max(0.25, safeSpan * 0.45));
    float dxTip = max(0.0, capRadius - distTip);
    float r = clamp(sqrt(dxTip * dxTip + distY * distY) / max(halfWidth, 0.01), 0.0, 1.0);
    float coreEdge = clamp(uvYAA * 1.25 + 0.016, 0.018, 0.044);
    float core = 1.0 - smoothstep(0.415 - coreEdge * 0.45, 0.415 + coreEdge, r);
    float dUltra = max(r - 0.38, 0.0) / 0.32;
    float halo = exp(-pow(max(dUltra, 1.0e-4), 1.78));
    float lum = clamp(max(core * 0.995, halo * 0.56), 0.0, 1.0);
    vec3 color = frierenBeamRamp(lum);
    float alpha = clamp(max(core * 0.995, halo * 0.84) * energy * (1.0 - smoothstep(0.80, 0.98, r)) * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;
    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
