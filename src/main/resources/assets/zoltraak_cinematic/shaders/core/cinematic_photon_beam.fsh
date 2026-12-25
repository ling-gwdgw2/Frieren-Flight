#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Anime-Accurate Human Zoltraak Beam (Normal Blend):
//   Straight, velvety-crisp Pure White Core (#FFFFFF)
//   Periwinkle-Ice Inner Shoulder (#ACC8E6 -> #6376C5) with fine stippled airbrush grain
//   Deep Royal Ultramarine-Indigo Outer Aura (#414CA5 -> #313984 -> #1E2D66)

uniform vec4 ColorModulator;

in vec2 uv;
in float age;
in float energy;
in float span;
in float halfWidth;
in float fpReduce;

out vec4 fragColor;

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
    float v = 0.55 * noise2D(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.03;
    v += 0.30 * noise2D(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.07;
    v += 0.15 * noise2D(p);
    return v;
}

// Measured directly from Studio MADHOUSE Frieren Ep. 3 anime frames:
//   Deep Ultramarine Feather #182458 -> Royal Indigo #2B347C -> Ultramarine #414CA5
//   -> Luminous Periwinkle-Cobalt #5E78D0 -> Electric Ice-Periwinkle #B2D4F4 -> Pure White #FFFFFF
vec3 madhouseBeamRamp(float lum) {
    vec3 outerIndigo     = vec3(0.094, 0.141, 0.345); // #182458
    vec3 royalIndigo     = vec3(0.169, 0.204, 0.486); // #2B347C
    vec3 ultramarine     = vec3(0.255, 0.298, 0.647); // #414CA5
    vec3 royalPeriwinkle = vec3(0.369, 0.471, 0.816); // #5E78D0
    vec3 icePeriwinkle   = vec3(0.698, 0.831, 0.957); // #B2D4F4
    vec3 pureWhite       = vec3(1.000, 1.000, 1.000); // #FFFFFF

    vec3 col = mix(outerIndigo, royalIndigo, smoothstep(0.08, 0.28, lum));
    col = mix(col, ultramarine, smoothstep(0.26, 0.48, lum));
    col = mix(col, royalPeriwinkle, smoothstep(0.46, 0.68, lum));
    col = mix(col, icePeriwinkle, smoothstep(0.66, 0.82, lum));
    col = mix(col, pureWhite, smoothstep(0.80, 0.92, lum));
    return col;
}

void main() {
    float x = uv.x;
    float y = abs(uv.y * 2.0 - 1.0);
    // Unconditional screen-space derivative before any discard (GLSL 1.50 §8.8)
    float yAA = clamp(fwidth(y), 0.002, 0.045);

    float distBase = x * span;
    float distTip  = (1.0 - x) * span;
    float distY    = y * halfWidth;

    // 1. Flush anime base emission at magic circle & first-person crosshair clearance
    float rLinear = clamp(distY / max(halfWidth, 0.01), 0.0, 1.0);
    float baseCapLen = 0.07 * halfWidth;
    float dxBase = max(0.0, baseCapLen - distBase) / max(baseCapLen, 0.001);
    float fpClearSpan = min(2.2, max(0.35, span * 0.45));
    float fpDistRamp = smoothstep(0.0, fpClearSpan, distBase);
    float fpRadialPinch = mix(1.0, mix(1.55, 1.0, fpDistRamp), fpReduce);
    float fpNearAlpha = mix(1.0, mix(0.15, 1.0, fpDistRamp), fpReduce);
    float r = clamp(sqrt(rLinear * rLinear + dxBase * dxBase * 0.04) * fpRadialPinch, 0.0, 1.0);
    float baseFade = smoothstep(0.0, 0.025, distBase + (1.0 - rLinear) * 0.02);
    float circleClearance = smoothstep(0.08, 0.85, distBase);

    // Firing ignition shock pulse racing swiftly down the shaft right after release (age = 14 ticks)
    float postShot = max(0.0, age - 14.0);
    float shockHead = postShot * 0.18;
    float dShock = (x - shockHead) / 0.095;
    float ignitionPulse = exp(-(dShock * dShock)) * exp(-postShot * 0.28) * smoothstep(0.0, 0.15, postShot);

    // 2. Rounded beam tip cap
    float capRadius = min(halfWidth * 0.82, max(0.35, span * 0.45));
    float dxDome = max(0.0, capRadius - distTip);
    float dyDome = distY;
    float domeDistance = sqrt(dxDome * dxDome + dyDome * dyDome);
    float headCap = 1.0 - smoothstep(capRadius * 0.72, capRadius, domeDistance);

    // 3. Exponential Ease-Out decay pinch as beam rapidly thins into a needle
    float decayPinch = 1.0 - smoothstep(0.0, 0.72, energy);
    float rPinched = r * mix(1.0, 1.56, decayPinch);
    float rAuraBase = mix(r, rPinched, 0.48);

    // 4. Fine Studio MADHOUSE Stippled Airbrush Grain & Smooth Mana Flow (zero spiky Voronoi sawteeth!)
    float grainScale = 1.0 / (1.0 + yAA * 14.0);
    float flowSoft = fbm2(vec2(distBase * 1.9 - age * 12.0, rLinear * 5.5));
    float sprayMed = noise2D(vec2(distBase * 14.0 - age * 26.0, rLinear * 48.0 + flowSoft * 1.4));
    float sprayFine = noise2D(vec2(distBase * 34.0 - age * 42.0 + 7.3, rLinear * 112.0));
    float stipple = mix(0.50, sprayMed * 0.52 + sprayFine * 0.48, grainScale);
    float stippleCentered = stipple - 0.50;

    // Velvety straight core edge (only micro organic breath ~0.009, never jagged spikes)
    float rCore = max(0.0, rPinched - (flowSoft - 0.50) * (0.010 + 0.012 * decayPinch));
    float rHalo = max(0.0, rAuraBase - (flowSoft - 0.50) * 0.055 - stippleCentered * 0.068 * smoothstep(0.30, 0.65, rAuraBase));

    // 5. Anime Radial Profile (~40% solid pure-white core, ~60% rich ultramarine-indigo stippled halo)
    float coreEdge = clamp(yAA * 1.35 + 0.020, 0.022, 0.050);
    float core = 1.0 - smoothstep(0.355 - coreEdge * 0.5, 0.355 + coreEdge, rCore);

    // Inner periwinkle-cobalt shoulder hugging the white shaft
    float dShoulder = max(rHalo - 0.33, 0.0) / 0.165;
    float shoulder = exp(-(dShoulder * dShoulder));

    // Wide deep royal ultramarine-indigo halo (signature MADHOUSE silhouette)
    float dIndigo = max(rHalo - 0.31, 0.0) / 0.340;
    float indigoHalo = exp(-pow(max(dIndigo, 1.0e-5), 1.65));

    // Fine powdery stipple speckles strictly in the periwinkle-indigo transition band (Image 4 look)
    float grainBand = smoothstep(0.33, 0.42, rPinched) * (1.0 - smoothstep(0.58, 0.80, rAuraBase));
    float powderLift = stippleCentered * 0.28 * grainBand;
    float shockR = (r - 0.40) / 0.18;
    float shockAura = ignitionPulse * exp(-(shockR * shockR));

    // Unified Grayscale Energy -> Measured MADHOUSE Color Ramp
    float lum = clamp(
        max(core * 0.99, max(shoulder * (0.78 + 0.14 * ignitionPulse), indigoHalo * 0.52)) + powderLift + shockAura * 0.28,
        0.0, 1.0
    );
    vec3 beamColor = madhouseBeamRamp(lum);

    // Near the magic circle plane, transition outer halo smoothly from bright cyan-ice into deep indigo
    vec3 circleTint = vec3(0.420, 0.800, 0.980);
    vec3 color = mix(mix(circleTint, beamColor, circleClearance), beamColor, smoothstep(0.65, 0.90, lum));

    // Subtle crisp bright dust dots scattered in the stippled periwinkle shoulder (like Image 4 closeup)
    float fineDot = pow(clamp(sprayFine, 1.0e-5, 1.0), 4.6) * grainBand * grainScale;
    color = mix(color, vec3(0.88, 0.94, 1.00), clamp(fineDot * 0.65 + shockAura * 0.30, 0.0, 0.62));

    // 6. Rich Normal-Blend Alpha so deep ultramarine-indigo holds full saturation against bright daylight sky
    float edgeCut = 1.0 - smoothstep(0.76, 0.96, r);
    float grainErode = clamp(1.0 + stippleCentered * 0.42 * smoothstep(0.45, 0.82, rAuraBase), 0.45, 1.25);
    float outerAlpha = (indigoHalo * 0.84 * grainErode + shockAura * 0.35) * mix(0.48, 1.0, circleClearance);
    float decayBreakup = mix(1.0, clamp(core * 1.15 + shoulder * 0.95 + flowSoft * 0.40, 0.0, 1.0), decayPinch * 0.62);
    float rawAlpha = max(core * 0.995, max(shoulder * 0.93, outerAlpha)) * decayBreakup;
    float alpha = clamp(rawAlpha * energy * baseFade * fpNearAlpha * headCap * edgeCut * ColorModulator.a, 0.0, 1.0);

    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
