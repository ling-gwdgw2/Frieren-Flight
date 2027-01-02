#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Unified Studio MADHOUSE Frieren Ep. 3 Monumental Great Human Zoltraak Pillar (Normal Blend):
//   Ruler-Straight Blinding Pure White Core (#FFFFFF)
//   Luminous Ice-Cyan Shoulder (#B7EBF9 -> #75A8F1) + Crystalline Crackling Rim Grain
//   Clean Royal Periwinkle-Cobalt & Deep Cobalt-Navy Halo (#4762C9 -> #26368B -> #1B3468)

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec2 uv;
layout(location = 1) in vec3 viewPosition;
layout(location = 2) in float age;
layout(location = 3) in float energy;
layout(location = 4) in float span;
layout(location = 5) in float halfWidth;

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

vec3 frierenGreatRamp(float lum) {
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
    // Unconditional screen-space derivatives BEFORE discard and non-uniform branching
    vec3 crossP = cross(dFdx(viewPosition), dFdy(viewPosition));
    float yAA = clamp(fwidth(uv.y), 0.002, 0.045);
    float beamSpan = max(span, 1.0);
    float distBase = max(uv.x, 0.0) * beamSpan;
    float metersPerPx = max(fwidth(distBase), 0.001);

    bool isVolume = uv.y >= 2.0;
    float x = uv.x;
    if (x < 0.0) discard;

    float circleClearance = smoothstep(0.25, 3.20, distBase);
    vec3 circleTint = vec3(0.718, 0.922, 0.976); // #B7EBF9 flush ice-cyan mouth fusion

    // Crisp supersonic ignition wave sweeping down the monumental pillar upon release (age = 20)
    float isPostRelease = step(20.0, age);
    float postFireAge = mix(age, age - 20.0, isPostRelease);
    float fireActive = mix(smoothstep(1.5, 4.0, beamSpan), 1.0, isPostRelease);
    float shockHead = postFireAge * 0.092;
    float shockDist = x - shockHead;
    float shockScaled = shockDist / 0.072;
    float shockWave = exp(-shockScaled * shockScaled)
                    * exp(-postFireAge * 0.12)
                    * smoothstep(0.0, 0.08, postFireAge)
                    * fireActive;
    float trailScaled = (shockDist + 0.10) / 0.048;
    float shockTrail = exp(-trailScaled * trailScaled)
                     * exp(-postFireAge * 0.15)
                     * smoothstep(1.2, 3.0, postFireAge)
                     * fireActive * 0.45;
    float ignitionPulse = clamp(shockWave + shockTrail, 0.0, 1.30);

    float decayPinch = 1.0 - smoothstep(0.0, 0.55, energy);

    if (isVolume) {
        // 1. Monumental 3D Architectural White Pillar with razor-clean periwinkle-indigo Fresnel limb
        float crossLen = length(crossP);
        vec3 normal = vec3(0.0, 0.0, 1.0);
        if (crossLen > 0.0001) {
            normal = crossP / crossLen;
        }
        float viewLen = length(viewPosition);
        vec3 viewDir = vec3(0.0, 0.0, 1.0);
        if (viewLen > 0.0001) {
            viewDir = -viewPosition / viewLen;
        }
        float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);

        float theta = (uv.y - 2.0) * 6.2831853;
        vec2 cylRing = vec2(cos(theta), sin(theta));
        float scrollFast = distBase * 0.40 - age * 0.95;
        float fbmFlow = fbm2(vec2(scrollFast, cylRing.x * 2.0 + cylRing.y * 1.6 + 4.1));

        // Restrained laminar vertical energy filaments hugging the grazing silhouette (never wavy stripes)
        float streakPhase = theta * 6.0 + fbmFlow * 0.45;
        float st = max(0.0, 0.5 + 0.5 * sin(streakPhase));
        float st2 = st * st;
        float striations = (st2 * st2) * (0.40 + 0.60 * fbmFlow) * (1.0 - facing);

        float pinchedFacing = smoothstep(decayPinch * 0.40, 1.0, facing);
        // Stay seamlessly pure blinding white (#FFFFFF -> #EFF7FF) across the 3D pillar so grazing edge never draws a blue seam inside rimBeam's white core
        float limbFade = smoothstep(0.16, 0.52, pinchedFacing);
        vec3 volColor = mix(vec3(0.90, 0.95, 1.00), vec3(1.00, 1.00, 1.00), smoothstep(0.24, 0.68, pinchedFacing + striations * 0.20 + ignitionPulse * 0.25));

        float decayFilamentMask = mix(1.0, clamp(pinchedFacing * 1.15 + striations * 0.72 + fbmFlow * 0.22, 0.0, 1.0), decayPinch);
        float volAlpha = clamp(limbFade * energy * decayFilamentMask * ColorModulator.a, 0.0, 0.995);
        if (volAlpha < 0.003) discard;

        fragColor = vec4(volColor * ColorModulator.rgb, volAlpha);
        return;
    }

    // 2. Camera-Facing Organic Surging Deep Royal Ultramarine-Violet Halo (Exact Frieren Ep. 3 Pillar Silhouette)
    float ySigned = uv.y * 2.0 - 1.0;
    float y = abs(ySigned);
    float sideSeed = -2.35;
    if (ySigned >= 0.0) {
        sideSeed = 2.35;
    }
    float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
    float r = clamp(sqrt(dxCap * dxCap + y * y), 0.0, 1.0);
    float rPinched = r * mix(1.0, 1.50, decayPinch);
    float rAuraBase = mix(r, rPinched, 0.44);
    float mouthBloom = smoothstep(0.0, 6.5, distBase);

    // Independent asymmetric billowing surges with screen-space Nyquist low-pass filter (zero far-range bristles!)
    float macroKeep = 1.0 - smoothstep(0.45, 1.40, metersPerPx);
    float midKeep   = 1.0 - smoothstep(0.14, 0.42, metersPerPx);
    float fineKeep  = 1.0 - smoothstep(0.05, 0.18, metersPerPx);

    float macroOct1 = noise2D(vec2(distBase * 0.075 - age * 0.45, sideSeed + 1.3));
    float macroOct2 = noise2D(vec2(distBase * 0.135 - age * 0.72 + 4.8, -sideSeed * 1.15 + 2.4));
    float billowMacro = mix(0.50, macroOct1 * 0.68 + macroOct2 * 0.32, macroKeep);
    float billowMid   = mix(0.50, noise2D(vec2(distBase * 0.17 - age * 0.88 + 7.1, -sideSeed * 1.45 + 3.7)), midKeep);
    float billowFine  = mix(0.50, noise2D(vec2(distBase * 0.40 - age * 1.50 + 2.9, ySigned * 2.6)), fineKeep);
    float billowWave  = billowMacro * 0.64 + billowMid * 0.26 + billowFine * 0.10;
    float surge       = smoothstep(0.18, 0.84, billowWave);

    float grainScale = 1.0 / (1.0 + yAA * 18.0);
    float flowSoft = fbm2(vec2(distBase * 0.42 - age * 1.55, ySigned * 4.4));
    float sprayMed = noise2D(vec2(distBase * 6.5 - age * 3.6, ySigned * 68.0 + flowSoft * 0.8));
    float sprayFine = noise2D(vec2(distBase * 16.0 - age * 6.2 + 7.3, ySigned * 156.0));
    float stipple = mix(0.50, sprayMed * 0.46 + sprayFine * 0.54, grainScale);
    float stippleCentered = stipple - 0.50;

    // Ruler-straight architectural white core (micro wobble <= 0.0025), organically surging outer indigo-violet aura
    float outerRegion = smoothstep(0.37, 0.52, rAuraBase);
    float rCore = max(0.0, rPinched - (flowSoft - 0.50) * (0.0025 + 0.008 * decayPinch));
    float rHalo = max(0.0, rAuraBase - (billowFine - 0.50) * 0.042 * outerRegion - stippleCentered * 0.036 * outerRegion);

    float coreEdge = clamp(yAA * 1.25 + 0.014, 0.016, 0.040);
    float core = 1.0 - smoothstep(0.405 - coreEdge * 0.45, 0.405 + coreEdge, rCore);

    float shoulderSpan = mix(0.110, 0.176, surge) * mix(0.76, 1.0, mouthBloom);
    float ultraSpan    = mix(0.190, 0.365, surge) * mix(0.56, 1.0, mouthBloom);
    float inkSpan      = mix(0.200, 0.420, surge) * mix(0.45, 1.0, mouthBloom);

    float dShoulder = max(rHalo - 0.392, 0.0) / shoulderSpan;
    float shoulder = exp(-(dShoulder * dShoulder));
    float dUltra = max(rHalo - 0.380, 0.0) / ultraSpan;
    float ultraHalo = exp(-pow(max(dUltra, 1.0e-4), 1.72));
    float dInkHalo = max(rHalo - 0.425, 0.0) / inkSpan;
    float inkContrastHalo = exp(-pow(max(dInkHalo, 1.0e-4), 1.85)) * mix(0.42, 0.88, surge);

    float shockR = (r - 0.44) / 0.16;
    float shockAura = ignitionPulse * exp(-(shockR * shockR));

    float crackKeep = grainScale * (1.0 - smoothstep(0.10, 0.36, metersPerPx));
    float grainBand = smoothstep(0.39, 0.49, rPinched) * (1.0 - smoothstep(0.66, 0.94, rAuraBase));
    float crackBand = smoothstep(0.39, 0.44, rPinched) * (1.0 - smoothstep(0.55, 0.74, rAuraBase));
    float lum = clamp(
        max(core * 0.995, max(shoulder * (0.83 + 0.12 * ignitionPulse), ultraHalo * (0.46 + 0.10 * (1.0 - surge)))) + stippleCentered * 0.16 * grainBand * (0.45 + 0.55 * crackKeep) + shockAura * 0.30,
        0.0, 1.0
    );
    vec3 beamColor = frierenGreatRamp(lum);
    vec3 color = mix(mix(circleTint, beamColor, circleClearance), beamColor, smoothstep(0.68, 0.88, lum));

    float crackNoise = clamp(sprayFine * 0.58 + sprayMed * 0.42, 0.0, 1.0);
    float crackSpark = pow(max(crackNoise, 1.0e-4), 3.4) * crackBand * crackKeep;
    float fineDot = pow(max(clamp(sprayFine, 1.0e-4, 1.0), 1.0e-4), 4.8) * grainBand * grainScale;
    vec3 sparkTint = mix(vec3(0.502, 0.447, 0.820), vec3(0.867, 0.957, 1.000), smoothstep(0.36, 0.78, sprayFine));
    color = mix(color, sparkTint, clamp(crackSpark * 0.62 + fineDot * 0.30 + shockAura * 0.28, 0.0, 0.68));

    float edgeCut = 1.0 - smoothstep(0.84, 0.99, r);
    float grainErode = clamp(1.0 + stippleCentered * 0.24 * smoothstep(0.50, 0.92, rAuraBase) * (0.40 + 0.60 * crackKeep), 0.68, 1.18);
    float outerAlpha = max(ultraHalo * 0.84, inkContrastHalo * 0.52) * grainErode + crackSpark * 0.22 + shockAura * 0.42;
    float decayBreakup = mix(1.0, clamp(core * 1.15 + shoulder * 0.95 + flowSoft * 0.35, 0.0, 1.0), decayPinch * 0.62);
    float rawAlpha = max(core * 0.995, max(shoulder * 0.94, outerAlpha)) * decayBreakup;
    float alpha = clamp(rawAlpha * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
