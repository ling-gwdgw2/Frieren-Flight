#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Anime-Accurate Great Human Zoltraak Beam (Normal Blend, matches Frieren Ep. 3):
//   Monumental straight Pure White Core (#FFFFFF)
//   Periwinkle-Cobalt Shoulder (#ACC8E6 -> #6376C5) with fine stippled airbrush grain
//   Deep Royal Ultramarine-Indigo Outer Aura (#414CA5 -> #313984 -> #1E2D66)

uniform vec4 ColorModulator;

in vec2 uv;
in vec3 viewPosition;
in float age;
in float energy;
in float span;
in float halfWidth;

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
    // Unconditional screen-space derivatives BEFORE discard and non-uniform branching (GLSL 1.50 §8.8)
    vec3 crossP = cross(dFdx(viewPosition), dFdy(viewPosition));
    float yAA = clamp(fwidth(uv.y), 0.002, 0.045);

    bool isVolume = uv.y >= 2.0;
    float x = uv.x;
    if (x < 0.0) discard;

    float beamSpan = max(span, 1.0);
    float distBase = x * beamSpan;

    // Ignition shockwave pulse racing down the beam immediately upon firing
    float isPostRelease = step(20.0, age);
    float postFireAge = mix(age, age - 20.0, isPostRelease);
    float fireActive = mix(smoothstep(1.5, 4.0, beamSpan), 1.0, isPostRelease);
    float shockHead = postFireAge * 0.085;
    float shockDist = x - shockHead;
    float shockScaled = shockDist / 0.085;
    float shockWave = exp(-shockScaled * shockScaled)
                    * exp(-postFireAge * 0.11)
                    * smoothstep(0.0, 0.08, postFireAge)
                    * fireActive;
    float trailScaled = (shockDist + 0.11) / 0.055;
    float shockTrail = exp(-trailScaled * trailScaled)
                     * exp(-postFireAge * 0.14)
                     * smoothstep(1.2, 3.0, postFireAge)
                     * fireActive * 0.55;
    float ignitionPulse = clamp(shockWave + shockTrail, 0.0, 1.35);

    float decayPinch = 1.0 - smoothstep(0.0, 0.55, energy);

    if (isVolume) {
        // 1. 3D Cylindrical White Pillar with subtle periwinkle-indigo silhouette limb
        float crossLen = length(crossP);
        vec3 normal = crossLen > 0.0001 ? crossP / crossLen : vec3(0.0, 0.0, 1.0);
        float viewLen = length(viewPosition);
        vec3 viewDir = viewLen > 0.0001 ? -viewPosition / viewLen : vec3(0.0, 0.0, 1.0);
        float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);

        float theta = (uv.y - 2.0) * 6.2831853;
        vec2 cylRing = vec2(cos(theta), sin(theta));
        float scrollFast = distBase * 0.48 - age * 0.88;
        float fbmFlow = fbm2(vec2(scrollFast, cylRing.x * 2.2 + cylRing.y * 1.7 + 4.1));

        float helixPhaseA = theta * 3.0 - distBase * 0.24 + age * 0.62;
        float hA = max(0.0, 0.5 + 0.5 * sin(helixPhaseA));
        float striations = (hA * hA * hA) * (0.45 + 0.55 * fbmFlow);

        float pinchedFacing = smoothstep(decayPinch * 0.42, 1.0, facing);
        float corePow = step(1.0e-5, pinchedFacing) * pow(max(pinchedFacing, 1.0e-5), 0.36);
        float lumVol = clamp(0.46 + corePow * 0.54 + (fbmFlow - 0.5) * 0.08 + striations * 0.12 + ignitionPulse * 0.38, 0.0, 1.0);
        vec3 volColor = madhouseBeamRamp(lumVol);

        float decayFilamentMask = mix(1.0, clamp(pinchedFacing * 1.15 + striations * 0.78 + fbmFlow * 0.25, 0.0, 1.0), decayPinch);
        float volAlpha = clamp(energy * decayFilamentMask * ColorModulator.a, 0.0, 0.995);
        if (volAlpha < 0.003) discard;

        fragColor = vec4(volColor * ColorModulator.rgb, volAlpha);
        return;
    }

    // 2. Camera-facing Outer Deep Ultramarine-Indigo Halo with Fine Stippled Airbrush Grain
    float y = abs(uv.y * 2.0 - 1.0);
    float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
    float r = clamp(sqrt(dxCap * dxCap + y * y), 0.0, 1.0);
    float rPinched = r * mix(1.0, 1.50, decayPinch);
    float rAuraBase = mix(r, rPinched, 0.45);

    float grainScale = 1.0 / (1.0 + yAA * 14.0);
    float flowSoft = fbm2(vec2(distBase * 0.55 - age * 1.5, y * 5.2));
    float sprayMed = noise2D(vec2(distBase * 3.8 - age * 3.2, y * 44.0 + flowSoft * 1.3));
    float sprayFine = noise2D(vec2(distBase * 9.5 - age * 5.4 + 7.3, y * 104.0));
    float stipple = mix(0.50, sprayMed * 0.52 + sprayFine * 0.48, grainScale);
    float stippleCentered = stipple - 0.50;

    float rCore = max(0.0, rPinched - (flowSoft - 0.50) * (0.010 + 0.012 * decayPinch));
    float rHalo = max(0.0, rAuraBase - (flowSoft - 0.50) * 0.055 - stippleCentered * 0.072 * smoothstep(0.30, 0.65, rAuraBase));

    float coreEdge = clamp(yAA * 1.35 + 0.020, 0.022, 0.050);
    float core = 1.0 - smoothstep(0.355 - coreEdge * 0.5, 0.355 + coreEdge, rCore);
    float dShoulder = max(rHalo - 0.33, 0.0) / 0.165;
    float shoulder = exp(-(dShoulder * dShoulder));
    float dIndigo = max(rHalo - 0.31, 0.0) / 0.345;
    float indigoHalo = exp(-pow(max(dIndigo, 1.0e-5), 1.65));

    float shockR = (r - 0.42) / 0.19;
    float shockAura = ignitionPulse * exp(-(shockR * shockR));

    float grainBand = smoothstep(0.33, 0.42, rPinched) * (1.0 - smoothstep(0.58, 0.82, rAuraBase));
    float lum = clamp(
        max(core * 0.99, max(shoulder * 0.78, indigoHalo * 0.52)) + stippleCentered * 0.28 * grainBand + shockAura * 0.35,
        0.0, 1.0
    );
    vec3 color = madhouseBeamRamp(lum);

    float fineDot = pow(clamp(sprayFine, 1.0e-5, 1.0), 4.6) * grainBand * grainScale;
    color = mix(color, vec3(0.86, 0.92, 1.00), clamp(fineDot * 0.65 + shockAura * 0.35, 0.0, 0.65));

    float edgeCut = 1.0 - smoothstep(0.76, 0.96, r);
    float grainErode = clamp(1.0 + stippleCentered * 0.42 * smoothstep(0.45, 0.84, rAuraBase), 0.45, 1.25);
    float decayBreakup = mix(1.0, clamp(core * 1.15 + shoulder * 0.95 + flowSoft * 0.40, 0.0, 1.0), decayPinch * 0.65);
    float rawAlpha = max(core * 0.995, max(shoulder * 0.92, indigoHalo * 0.84 * grainErode + shockAura * 0.50)) * decayBreakup;
    float alpha = clamp(rawAlpha * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
