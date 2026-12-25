#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Anime-Accurate Rapid Barrage Beam Shader:
//   Human (Normal Blend): Straight Pure White Core (#FFFFFF) + Stippled Periwinkle-Cobalt & Deep Royal Indigo Halo (#313984 -> #414CA5 -> #6376C5)
//   Demon Pass 1 (passMode < 0.5, Normal Blend): Smooth Void Black Core (#050208) + Fresnel Electric Violet Rim
//   Demon Pass 2 (passMode >= 0.5, Additive Blend): Electric Violet Rim (#8A2BE2 -> #C86DD7) + Stippled Indigo/Magenta Aura

uniform vec4 ColorModulator;

in vec2 uv;
in float age;
in float energy;
in float dark;
in float passMode;

out vec4 fragColor;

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

vec3 madhouseBeamRamp(float lum) {
    vec3 outerIndigo     = vec3(0.118, 0.176, 0.400); // #1E2D66
    vec3 royalIndigo     = vec3(0.192, 0.224, 0.518); // #313984
    vec3 ultramarine     = vec3(0.255, 0.298, 0.647); // #414CA5
    vec3 royalPeriwinkle = vec3(0.388, 0.463, 0.773); // #6376C5
    vec3 icePeriwinkle   = vec3(0.675, 0.784, 0.902); // #ACC8E6
    vec3 pureWhite       = vec3(1.000, 1.000, 1.000); // #FFFFFF

    vec3 col = mix(outerIndigo, royalIndigo, smoothstep(0.08, 0.28, lum));
    col = mix(col, ultramarine, smoothstep(0.26, 0.48, lum));
    col = mix(col, royalPeriwinkle, smoothstep(0.46, 0.68, lum));
    col = mix(col, icePeriwinkle, smoothstep(0.66, 0.82, lum));
    col = mix(col, pureWhite, smoothstep(0.80, 0.92, lum));
    return col;
}

vec3 demonGlowRamp(float lum, float magentaShift) {
    vec3 deepIndigo   = vec3(0.180, 0.031, 0.329); // #2E0854
    vec3 deepMagenta  = vec3(0.361, 0.086, 0.306); // #5C164E
    vec3 elecViolet   = vec3(0.541, 0.169, 0.886); // #8A2BE2
    vec3 brightOrchid = vec3(0.784, 0.427, 0.843); // #C86DD7
    vec3 sparkViolet  = vec3(0.878, 0.639, 1.000); // #E0A3FF

    vec3 outerCol = mix(deepIndigo, deepMagenta, clamp(magentaShift, 0.0, 1.0));
    vec3 col = mix(outerCol, elecViolet, smoothstep(0.24, 0.54, lum));
    col = mix(col, brightOrchid, smoothstep(0.54, 0.80, lum));
    col = mix(col, sparkViolet, smoothstep(0.80, 0.96, lum));
    return col;
}

void main() {
    float x = clamp(uv.x, 0.0, 1.0);
    float y = abs(uv.y * 2.0 - 1.0);

    // 1. Needle bolt shape (tapered tail, straight shaft, diamond tip)
    float tailFade = smoothstep(0.0, 0.08, x);

    float lanceWidth;
    if (x < 0.08) {
        lanceWidth = mix(0.60, 1.0, smoothstep(0.0, 0.08, x));
    } else if (x < 0.90) {
        lanceWidth = 1.0;
    } else {
        float t = (x - 0.90) / 0.10;
        lanceWidth = (1.0 + 0.12 * sin(t * 3.14159)) * (1.0 - t * 0.95);
    }

    // Beat 4 (FRICKE VFX): As energy fades (< 0.72), pinch into a razor filament & break into luminous plasma beads
    float decay = clamp((0.72 - energy) / 0.72, 0.0, 1.0);
    float pinchFactor = mix(1.0, 0.28, smoothstep(0.0, 0.78, decay));
    float beadWaveA = 0.5 + 0.5 * sin(x * 20.0 - age * (520.0 * TAU_480));
    float beadWaveB = 0.5 + 0.5 * sin(x * 8.5 - age * (310.0 * TAU_480) + 1.7);
    float beadField = beadWaveA * 0.68 + beadWaveB * 0.32;
    float beadThresh = mix(0.0, 0.72, smoothstep(0.10, 0.92, decay));
    float beadMask = mix(1.0, smoothstep(beadThresh, beadThresh + 0.18, beadField), smoothstep(0.05, 0.25, decay));
    float beadBoost = 1.0 + 0.45 * decay * beadMask;

    float scrollT = age * 2.2;
    float flowSoft = fbmFast(vec2(x * 12.0 - scrollT, y * 4.5));
    float sprayFine = noise2D(vec2(x * 54.0 - scrollT * 2.4, y * 46.0));

    float edgeFade = 1.0 - smoothstep(0.76, 1.0, y);
    float ripple = 1.0 + 0.025 * (flowSoft - 0.5) + 0.015 * sin(x * 65.0 - age * (649.0 * TAU_480));
    float beadCapsule = mix(1.0, 0.62 + 0.65 * beadMask, smoothstep(0.08, 0.35, decay));
    float effectiveWidth = max(lanceWidth * pinchFactor * beadCapsule * ripple, 0.005);
    float dist = y / effectiveWidth;
    float distAA = clamp(fwidth(dist), 0.005, 0.12);

    float glintScale = 1.0 / (1.0 + distAA * 3.5);
    float glintX = abs(x - 0.96) * 22.0;
    float glintY = y * 7.5;
    float diamondGlint = exp(-glintX - glintY) * 1.45 * glintScale;
    float tipApex = smoothstep(0.88, 1.0, x) * exp(-y * 6.0) * 1.20;
    float axialPulse = 0.92 + 0.08 * sin(x * 42.0 - age * (1070.0 * TAU_480));
    float stippleCentered = mix(0.0, sprayFine - 0.50, glintScale);

    // =========================================================================
    // DEMON VERSION (Qual's Corrupted Barrage — 2-Pass Smooth Fresnel + Stippled Glow)
    // =========================================================================
    if (dark > 0.5) {
        vec3 voidBlack    = vec3(0.020, 0.008, 0.031); // #050208
        vec3 deepIndigo   = vec3(0.180, 0.031, 0.329); // #2E0854
        vec3 elecViolet   = vec3(0.541, 0.169, 0.886); // #8A2BE2
        vec3 brightOrchid = vec3(0.784, 0.427, 0.843); // #C86DD7
        vec3 sparkViolet  = vec3(0.878, 0.639, 1.000); // #E0A3FF
        vec3 sparkCrimson = vec3(0.600, 0.000, 0.302); // #99004D

        float coreRad = 0.54;
        float rNorm = clamp(dist / coreRad, 0.0, 1.0);
        float facing = sqrt(max(0.0, 1.0 - rNorm * rNorm));
        float fresnel = pow(max(1.0 - facing, 1.0e-5), 2.2);

        if (passMode < 0.5) {
            float coreMask = 1.0 - smoothstep(coreRad - distAA * 1.2, coreRad + distAA * 1.2, dist);
            float shadowVeil = exp(-max(dist - coreRad * 0.88, 0.0) * 2.6) * 0.52;
            vec3 rimCol = mix(deepIndigo, elecViolet, smoothstep(0.25, 0.78, fresnel));
            rimCol = mix(rimCol, brightOrchid, smoothstep(0.72, 0.98, fresnel));
            vec3 lanceColor = mix(rimCol, voidBlack, smoothstep(0.28, 0.60, facing));
            float lanceAlpha = clamp(max(coreMask * 0.995, shadowVeil) * tailFade * edgeFade * beadMask * energy * ColorModulator.a, 0.0, 1.0);
            if (lanceAlpha <= 0.003) discard;
            fragColor = vec4(lanceColor * ColorModulator.rgb, lanceAlpha);
            return;
        }

        float outsideCore = smoothstep(coreRad * 0.76, coreRad * 1.05, dist);
        float dRim = (dist - coreRad * 1.02 - stippleCentered * 0.08) / 0.22;
        float rimGlow = exp(-(dRim * dRim)) * axialPulse;
        float dAura = max(dist - coreRad * 0.96 - stippleCentered * 0.12, 0.0) / 0.60;
        float outerAura = exp(-(dAura * dAura)) * outsideCore * (0.80 + 0.24 * flowSoft) * 0.44;
        float fineDot = pow(clamp(sprayFine, 1.0e-5, 1.0), 4.2) * outsideCore * (rimGlow + outerAura) * glintScale;

        float grayAura = clamp(max(rimGlow * 0.90, outerAura * 0.88) + tipApex * 0.40 * outsideCore, 0.0, 1.0);
        vec3 auraCol = demonGlowRamp(grayAura, smoothstep(0.35, 0.78, flowSoft));
        auraCol += mix(sparkCrimson * 1.45, sparkViolet, smoothstep(0.35, 0.72, flowSoft)) * (fineDot * 0.85 + tipApex * 0.35 * outsideCore);

        float auraAlpha = clamp(max(rimGlow * 0.86, outerAura + fineDot * 0.60) * outsideCore * tailFade * edgeFade * beadMask * beadBoost * energy * ColorModulator.a, 0.0, 1.0);
        if (auraAlpha <= 0.003) discard;

        fragColor = vec4(auraCol * (1.0 + 0.30 * rimGlow) * ColorModulator.rgb, auraAlpha);
        return;
    }

    // =========================================================================
    // HUMAN VERSION (Fern's Rapid Barrage — Normal Blend MADHOUSE Indigo Halo + Pure White Core)
    // =========================================================================
    float coreAA = clamp(distAA * 1.35 + 0.03, 0.03, 0.10);
    float core = 1.0 - smoothstep(0.40 - coreAA * 0.5, 0.40 + coreAA, dist);

    float dShoulder = max(dist - 0.36 - stippleCentered * 0.08, 0.0) / 0.28;
    float shoulder = exp(-(dShoulder * dShoulder)) * axialPulse;

    float dIndigo = max(dist - 0.34 - stippleCentered * 0.12, 0.0) / 0.62;
    float indigoHalo = exp(-pow(max(dIndigo, 1.0e-5), 1.65));

    float grainBand = smoothstep(0.36, 0.50, dist) * (1.0 - smoothstep(0.75, 1.10, dist));
    float lum = clamp(
        max(core * 0.99, max(shoulder * 0.78, indigoHalo * 0.52))
        + stippleCentered * 0.24 * grainBand + diamondGlint * 0.48 + tipApex * 0.40 + decay * 0.25 * beadMask,
        0.0, 1.0
    );
    vec3 holyTheme = madhouseBeamRamp(lum);

    float fineDot = pow(clamp(sprayFine, 1.0e-5, 1.0), 4.4) * grainBand * glintScale;
    holyTheme = mix(holyTheme, vec3(0.88, 0.94, 1.00), clamp(fineDot * 0.55 + diamondGlint * 0.35, 0.0, 0.65));

    float density = max(core * 0.995, max(shoulder * 0.90, indigoHalo * 0.80)) + diamondGlint * 0.40 + tipApex * 0.30;
    float alpha = clamp(density * tailFade * edgeFade * beadMask * beadBoost * max(energy, energy * 1.20 * beadMask) * ColorModulator.a, 0.0, 0.995);

    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(holyTheme * ColorModulator.rgb, alpha);
}
