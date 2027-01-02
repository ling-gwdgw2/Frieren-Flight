#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Unified Studio MADHOUSE Rapid Barrage Lance Shader (World-Meter UV + Analytic Nyquist Low-Pass, Zero Magenta):
//   modeCode < 0.25 (Human, Normal Blend): Pure White Core (#FFFFFF) + Luminous Ice-Cyan Shoulder (#B7EBF9) + Royal Periwinkle-Cobalt Halo (#4762C9 -> #26368B -> #1B3468)
//   modeCode in [0.25, 0.75) (Corrupted Pass 1, Normal Blend): Pitch Void Core (#05030A) + Crackling Bite + Saturated Dark Royal Blue Crystal Bed (#15226B) + Tight Cobalt Backdrop (#1E417D)
//   modeCode >= 0.75 (Corrupted Pass 2, Additive Blend, 1.28x width): Inner Crackling Indigo-Lavender Crust (#3341AD/#7463D5/#E0E7FF) + Outer Aqua/Ice-Cyan Sheath (#73DAFA/#ADECFC) + Tight Cobalt Fringe

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec2 uv;
layout(location = 1) in float age;
layout(location = 2) in float energy;
layout(location = 3) in float lenMeters;
layout(location = 4) in float modeCode;

layout(location = 0) out vec4 fragColor;

const float TAU_480 = 6.28318530 / 480.0;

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

float fbmFast(vec2 p) {
    float v = 0.62 * noise2D(p);
    v += 0.38 * noise2D(mat2(0.80, -0.60, 0.60, 0.80) * p * 2.05);
    return v;
}

// Unified Studio MADHOUSE Frieren Ep. 3 Shared Border Ramp (Human Polarity)
vec3 frierenRapidRamp(float lum) {
    vec3 deepCobaltNavy  = vec3(0.106, 0.204, 0.408); // #1B3468
    vec3 deepUltramarine = vec3(0.149, 0.212, 0.545); // #26368B
    vec3 royalCobalt     = vec3(0.278, 0.384, 0.788); // #4762C9
    vec3 skyPeriwinkle   = vec3(0.459, 0.659, 0.945); // #75A8F1
    vec3 iceCyan         = vec3(0.718, 0.922, 0.976); // #B7EBF9
    vec3 pureWhite       = vec3(1.000, 1.000, 1.000); // #FFFFFF

    vec3 col = mix(deepCobaltNavy, deepUltramarine, smoothstep(0.06, 0.24, lum));
    col = mix(col, royalCobalt, smoothstep(0.22, 0.44, lum));
    col = mix(col, skyPeriwinkle, smoothstep(0.42, 0.60, lum));
    col = mix(col, iceCyan, smoothstep(0.58, 0.78, lum));
    col = mix(col, pureWhite, smoothstep(0.80, 0.92, lum));
    return col;
}

vec3 demonOuterFringeRamp(float lum, float violetShift) {
    vec3 deepCobaltTeal = vec3(0.118, 0.255, 0.490); // #1E417D
    vec3 royalIndigo    = vec3(0.200, 0.255, 0.680); // #3341AD
    vec3 periwinkle     = vec3(0.380, 0.460, 0.800); // #6175CC
    vec3 indigoViolet   = vec3(0.455, 0.390, 0.835); // #7463D5
    vec3 iceCyan        = vec3(0.678, 0.925, 0.990); // #ADECFC

    vec3 midCol = mix(periwinkle, indigoViolet, clamp(violetShift, 0.0, 1.0));
    vec3 col = mix(deepCobaltTeal, royalIndigo, smoothstep(0.14, 0.44, lum));
    col = mix(col, midCol, smoothstep(0.42, 0.74, lum));
    col = mix(col, iceCyan, smoothstep(0.74, 0.95, lum));
    return col;
}

void main() {
    // Unconditional screen-space derivatives BEFORE any branch or discard
    float x = clamp(uv.x, 0.0, 1.0);
    float y = abs(uv.y * 2.0 - 1.0);
    float distMeters = x * lenMeters;
    float metersPerPx = max(fwidth(distMeters), 0.001);
    float yAA = clamp(fwidth(y), 0.004, 0.10);

    // Analytic Nyquist Low-Pass Filter so distant rapid lances never alias or shimmer
    float waveKeep = 1.0 - smoothstep(0.08, 0.30, metersPerPx);
    float fineKeep = 1.0 - smoothstep(0.025, 0.11, metersPerPx);

    // 1. Sleek anime needle profile (clean tapered tail, razor-straight shaft, sharp spearhead tip)
    float tailFade = smoothstep(0.0, 0.12, x);
    float lanceWidth;
    if (x < 0.10) {
        lanceWidth = mix(0.54, 1.0, smoothstep(0.0, 0.10, x));
    } else if (x < 0.88) {
        lanceWidth = 1.0;
    } else {
        float t = (x - 0.88) / 0.12;
        lanceWidth = (1.0 + 0.10 * sin(t * 3.14159265)) * (1.0 - t * 0.94);
    }

    // Fast post-impact dissolution: pinch into a razor thread and break into crisp world-meter light beads
    float decay = clamp((0.68 - energy) / 0.68, 0.0, 1.0);
    float pinchFactor = mix(1.0, 0.30, smoothstep(0.0, 0.80, decay));
    float beadWaveA = 0.5 + 0.5 * sin(distMeters * 2.40 - age * (520.0 * TAU_480));
    float beadWaveB = 0.5 + 0.5 * sin(distMeters * 1.15 - age * (310.0 * TAU_480) + 1.7);
    float beadField = mix(0.50, beadWaveA * 0.68 + beadWaveB * 0.32, waveKeep);
    float beadThresh = mix(0.0, 0.70, smoothstep(0.10, 0.92, decay));
    float beadMask = mix(1.0, smoothstep(beadThresh, beadThresh + 0.18, beadField), smoothstep(0.06, 0.28, decay));
    float beadBoost = 1.0 + 0.42 * decay * beadMask;

    // World-meter plasma flow and fine crystalline crackle grain (zero length stretching)
    float scrollM = age * 4.6;
    float flowSoft = mix(0.50, fbmFast(vec2(distMeters * 1.35 - scrollM, y * 4.2)), waveKeep);
    float biteWave = mix(0.50, noise2D(vec2(distMeters * 6.5 - scrollM * 1.5, y * 14.0)), fineKeep);
    float sprayMed = mix(0.50, noise2D(vec2(distMeters * 9.5 - scrollM * 1.8, y * 28.0)), fineKeep);
    float sprayFine = mix(0.50, noise2D(vec2(distMeters * 24.0 - scrollM * 2.6 + 5.7, y * 68.0)), fineKeep);

    float edgeFade = 1.0 - smoothstep(0.80, 1.0, y);
    float ripple = 1.0 + 0.018 * (flowSoft - 0.50) + 0.010 * sin(distMeters * 4.2 - age * (649.0 * TAU_480)) * waveKeep;
    float beadCapsule = mix(1.0, 0.62 + 0.62 * beadMask, smoothstep(0.08, 0.35, decay));
    float effectiveWidth = max(lanceWidth * pinchFactor * beadCapsule * ripple, 0.005);
    float dist = y / effectiveWidth;
    float distAA = clamp(yAA / max(effectiveWidth, 0.18), 0.004, 0.10);

    float grainScale = 1.0 / (1.0 + distAA * 4.2);
    float crackKeep = grainScale * fineKeep;
    float crackGrain = clamp(sprayFine * 0.60 + sprayMed * 0.40, 0.0, 1.0);
    float sparkleSharp = pow(max(crackGrain, 1.0e-4), 3.4);
    float sparklePin = pow(max(sprayFine, 1.0e-4), 4.8);
    float stippleCentered = (crackGrain - 0.50) * crackKeep;

    float glintX = abs(x - 0.95) * 24.0;
    float glintY = y * 8.0;
    float diamondGlint = exp(-glintX - glintY) * 1.35 * grainScale;
    float tipApex = smoothstep(0.86, 1.0, x) * exp(-y * 6.5) * 1.15;
    float axialPulse = 0.94 + 0.06 * sin(distMeters * 3.8 - age * (1070.0 * TAU_480)) * waveKeep;

    // =========================================================================
    // CORRUPTED BARRAGE — 2-PASS UNIFIED STUDIO MADHOUSE REVERSED BORDER
    // =========================================================================
    if (modeCode >= 0.25) {
        vec3 voidBlack      = vec3(0.020, 0.012, 0.039); // #05030A Pitch Void Black
        vec3 abyssIndigo    = vec3(0.055, 0.067, 0.165); // #0E112A Abyssal Seam
        vec3 deepBedBlue    = vec3(0.082, 0.133, 0.420); // #15226B Saturated Dark Royal Blue Crystal Bed
        vec3 deepCobaltTeal = vec3(0.118, 0.255, 0.490); // #1E417D Tight Outer Cobalt Backdrop
        vec3 royalIndigo    = vec3(0.200, 0.255, 0.680); // #3341AD Electric Royal Indigo
        vec3 periwinkle     = vec3(0.380, 0.460, 0.800); // #6175CC Periwinkle-Cobalt
        vec3 indigoViolet   = vec3(0.455, 0.390, 0.835); // #7463D5 Cold Indigo-Violet
        vec3 aquaIceCyan    = vec3(0.450, 0.855, 0.980); // #73DAFA Saturated Glacial Aqua-Cyan
        vec3 iceCyan        = vec3(0.678, 0.925, 0.990); // #ADECFC Luminous Ice-Cyan Sheath
        vec3 sparkLavender  = vec3(0.880, 0.905, 1.000); // #E0E7FF Crisp White-Lavender Crystal Glitter

        // PASS 1 (Normal Blend, modeCode ~ 0.5): Void Black Core + Crackling Bite + Saturated Dark Royal Blue Bed
        if (modeCode < 0.75) {
            float coreRad = 0.48;
            float coreDist = dist / coreRad;
            float facing = sqrt(max(0.0, 1.0 - min(coreDist * coreDist, 1.0)));
            float crackTeeth = ((crackGrain - 0.50) * 0.13 + (biteWave - 0.50) * 0.08) * crackKeep;
            float effFacing = clamp(facing + crackTeeth - decay * 0.12, 0.0, 1.0);
            float cAA = clamp(distAA * 1.9, 0.020, 0.085);

            float inCyl = 1.0 - smoothstep(0.95 - cAA * 0.3, 1.03 + cAA * 0.5, coreDist);
            float voidCore = smoothstep(0.24 - cAA * 0.4, 0.44 + cAA * 0.4, effFacing) * inCyl;
            float fresnelRim = pow(max(1.0 - effFacing, 1.0e-4), 2.8) * inCyl;
            float sharpRim = pow(max(1.0 - effFacing, 1.0e-4), 5.0) * inCyl;

            vec3 rimCol = mix(abyssIndigo, deepBedBlue, smoothstep(0.10, 0.48, fresnelRim));
            rimCol = mix(rimCol, mix(royalIndigo, indigoViolet, smoothstep(0.32, 0.78, sprayMed)), smoothstep(0.42, 0.85, sharpRim));
            rimCol = mix(rimCol, sparkLavender, clamp(sharpRim * (0.20 + 0.82 * sparkleSharp * crackKeep), 0.0, 0.76));

            float dCrystalBed = max(coreDist - 0.94 - (biteWave - 0.50) * 0.07 * crackKeep, 0.0) / 0.30;
            float crystalBed = exp(-(dCrystalBed * dCrystalBed)) * (0.88 + 0.12 * flowSoft);
            float dVeil = max(coreDist - 1.12, 0.0) / 0.42;
            float shadowVeil = exp(-(dVeil * dVeil)) * 0.58;

            vec3 bedCol = mix(deepBedBlue, mix(royalIndigo, indigoViolet, smoothstep(0.30, 0.80, sprayMed)), smoothstep(0.18, 0.72, crystalBed));
            bedCol = mix(bedCol, sparkLavender, clamp(sparkleSharp * crystalBed * crackKeep * 0.62, 0.0, 0.65));
            vec3 veilCol = mix(deepCobaltTeal, bedCol, smoothstep(0.15, 0.75, crystalBed));
            vec3 cylCol = mix(rimCol, voidBlack, clamp(voidCore, 0.0, 1.0));
            vec3 lanceColor = mix(veilCol, cylCol, clamp(inCyl, 0.0, 1.0));

            float envAlpha = max(voidCore * 0.995, max(fresnelRim * 0.94, max(crystalBed * 0.80, shadowVeil * 0.50)));
            float lanceAlpha = clamp(envAlpha * tailFade * edgeFade * beadMask * energy * ColorModulator.a, 0.0, 1.0);
            if (lanceAlpha <= 0.003) {
                discard;
            }
            fragColor = vec4(lanceColor * ColorModulator.rgb, lanceAlpha);
            return;
        }

        // PASS 2 (Additive Blend, modeCode ~ 1.0, emitted at 1.28x width so coreRad = 0.48 / 1.28 = 0.375 aligns flush!)
        float coreDist = dist / 0.375;
        float outsideCore = smoothstep(0.84, 0.98, coreDist);

        // Band 1: Inner High-Contrast Crystalline Electric Sparkle Crust hugging the Void Core edge
        float dCrack = (coreDist - 1.04 - (biteWave - 0.50) * 0.06 * crackKeep - stippleCentered * 0.07) / 0.14;
        float crackEnv = exp(-(dCrack * dCrack)) * outsideCore;
        float crackMod = mix(0.68, 0.18 + 1.44 * sparkleSharp + 0.92 * sparklePin, crackKeep);
        float innerCrackRim = crackEnv * crackMod * axialPulse;

        vec3 innerBase = mix(royalIndigo, indigoViolet, smoothstep(0.28, 0.78, sprayMed * 0.62 + flowSoft * 0.38));
        vec3 innerCol = mix(innerBase, periwinkle, smoothstep(0.22, 0.66, crackMod));
        innerCol = mix(innerCol, sparkLavender, clamp((sparkleSharp * 0.82 + sparklePin * 0.78) * crackKeep, 0.0, 0.94));

        // Band 2: Outer Luminous Aqua/Ice-Cyan Sheath wrapping tightly outside the crystal crust
        float dIce = (coreDist - 1.26 - stippleCentered * 0.04) / 0.14;
        float iceBand = exp(-(dIce * dIce)) * smoothstep(1.04, 1.18, coreDist) * 0.92 * axialPulse;
        vec3 iceCol = mix(aquaIceCyan, iceCyan, smoothstep(0.24, 0.82, iceBand));

        // Band 3: Compact Cobalt-Indigo Fringe hugging outside the Ice-Cyan sheath (zero wide cloud snow)
        float dAura = max(coreDist - 1.28, 0.0) / 0.40;
        float outerAura = exp(-(dAura * dAura)) * smoothstep(1.08, 1.26, coreDist) * (0.78 + 0.22 * flowSoft) * 0.36;
        vec3 auraCol = demonOuterFringeRamp(clamp(outerAura * 0.92 + tipApex * 0.30, 0.0, 1.0), smoothstep(0.32, 0.82, flowSoft));

        float innerZone = outsideCore * (1.0 - smoothstep(1.18, 1.32, coreDist));
        float fineDot = sparklePin * innerZone * crackKeep;

        float wInner = innerCrackRim * 0.96;
        float wIce = iceBand * 0.94;
        float wAura = outerAura * 0.62;
        float wSum = max(wInner + wIce + wAura, 1.0e-5);
        vec3 col = (innerCol * wInner + iceCol * wIce + auraCol * wAura) / wSum;
        col += mix(indigoViolet, sparkLavender, smoothstep(0.35, 0.75, sprayFine)) * (fineDot * 0.58 + tipApex * 0.28 * outsideCore);

        float rawAlpha = max(max(innerCrackRim * 0.86, iceBand * 0.84), outerAura * 0.70 + fineDot * 0.60 + tipApex * 0.30 * outsideCore) * outsideCore;
        float auraAlpha = clamp(rawAlpha * tailFade * edgeFade * beadMask * beadBoost * energy * ColorModulator.a, 0.0, 1.0);
        if (auraAlpha <= 0.003) {
            discard;
        }
        fragColor = vec4(col * (1.0 + 0.16 * innerCrackRim + 0.10 * iceBand) * ColorModulator.rgb, auraAlpha);
        return;
    }

    // =========================================================================
    // HUMAN BARRAGE (Fern's Rapid Zoltraak — Normal Blend Unified MADHOUSE Border)
    // =========================================================================
    float coreAA = clamp(distAA * 1.30 + 0.025, 0.025, 0.085);
    float core = 1.0 - smoothstep(0.38 - coreAA * 0.45, 0.38 + coreAA, dist);

    float dShoulder = max(dist - 0.35 - stippleCentered * 0.06, 0.0) / 0.24;
    float shoulder = exp(-(dShoulder * dShoulder)) * axialPulse;

    float dCobalt = max(dist - 0.34 - stippleCentered * 0.10, 0.0) / 0.54;
    float cobaltHalo = exp(-pow(max(dCobalt, 1.0e-4), 1.72));

    float crackBand = smoothstep(0.34, 0.46, dist) * (1.0 - smoothstep(0.66, 0.92, dist));
    float lum = clamp(
        max(core * 0.995, max(shoulder * 0.82, cobaltHalo * 0.50))
        + stippleCentered * 0.18 * crackBand + diamondGlint * 0.44 + tipApex * 0.36 + decay * 0.22 * beadMask,
        0.0, 1.0
    );
    vec3 holyTheme = frierenRapidRamp(lum);

    float crackSpark = sparkleSharp * crackBand * crackKeep;
    vec3 sparkTint = mix(vec3(0.502, 0.447, 0.820), vec3(0.867, 0.957, 1.000), smoothstep(0.36, 0.78, sprayFine));
    holyTheme = mix(holyTheme, sparkTint, clamp(crackSpark * 0.54 + diamondGlint * 0.32, 0.0, 0.64));

    float density = max(core * 0.995, max(shoulder * 0.92, cobaltHalo * 0.78)) + crackSpark * 0.20 + diamondGlint * 0.36 + tipApex * 0.26;
    float alpha = clamp(density * tailFade * edgeFade * beadMask * beadBoost * max(energy, energy * 1.15 * beadMask) * ColorModulator.a, 0.0, 0.995);

    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(holyTheme * ColorModulator.rgb, alpha);
}
