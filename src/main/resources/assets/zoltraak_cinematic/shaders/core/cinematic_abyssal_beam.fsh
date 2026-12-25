#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE 2-Pass Demon Dark Beam (Qual's Zoltraak):
//   Smooth commanding Void Black Core (#050208) in Normal Blend + Fresnel Rim + Fine Stippled Grain
//   Pass 1 Normal Blend (uv.y in [2,3] 3D Fresnel Cylinder + uv.y in [0,1] Deep Indigo/Magenta shadow wrap)
//   Pass 2 Additive Blend (uv.y in [4,5]): Electric Violet (#8A2BE2 -> #C86DD7) Rim + Deep Indigo/Magenta Aura + Stippled Grain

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

float smoothNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm2(vec2 p) {
    float v = 0.55 * smoothNoise(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.03;
    v += 0.30 * smoothNoise(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.07;
    v += 0.15 * smoothNoise(p);
    return v;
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
    // Unconditional screen-space derivatives before any branch or discard (GLSL 1.50 §8.8)
    vec3 crossP = cross(dFdx(viewPosition), dFdy(viewPosition));
    float uvYAA = clamp(fwidth(uv.y), 0.002, 0.05);

    float x = uv.x;
    if (x < 0.0) discard;

    float distBlocks = x * max(span, 0.25);
    float baseFade = smoothstep(0.0, 0.025, x);
    float muzzleEnd = min(1.5, max(0.32, span * 0.35));
    float muzzleStart = min(0.18, muzzleEnd * 0.25);
    float muzzleMask = smoothstep(muzzleStart, muzzleEnd, distBlocks);
    float decayPinch = 1.0 - smoothstep(0.0, 0.72, energy);

    // Firing ignition shock pulse racing swiftly down the beam right after shot (age = 14 ticks)
    float postShot = max(0.0, age - 14.0);
    float shockHead = postShot * 0.18;
    float dShock = (x - shockHead) / 0.095;
    float ignitionPulse = exp(-(dShock * dShock)) * exp(-postShot * 0.28) * smoothstep(0.0, 0.15, postShot);

    vec3 voidBlack    = vec3(0.020, 0.008, 0.031); // #050208
    vec3 deepIndigo   = vec3(0.180, 0.031, 0.329); // #2E0854
    vec3 deepMagenta  = vec3(0.361, 0.086, 0.306); // #5C164E
    vec3 elecViolet   = vec3(0.541, 0.169, 0.886); // #8A2BE2
    vec3 brightOrchid = vec3(0.784, 0.427, 0.843); // #C86DD7
    vec3 sparkViolet  = vec3(0.878, 0.639, 1.000); // #E0A3FF
    vec3 sparkCrimson = vec3(0.600, 0.000, 0.302); // #99004D

    // =========================================================================
    // PASS 2 (ADDITIVE): Smooth Electric Violet Rim + Stippled Indigo/Magenta Aura
    // =========================================================================
    if (uv.y >= 4.0) {
        float y = abs((uv.y - 4.0) * 2.0 - 1.0);
        float tipFade = 1.0 - smoothstep(0.86, 1.02, x);
        float grainScale = 1.0 / (1.0 + uvYAA * 14.0);

        float flowSoft = fbm2(vec2(distBlocks * 1.9 - age * 12.0, y * 5.6));
        float sprayMed = smoothNoise(vec2(distBlocks * 14.0 - age * 26.0, y * 48.0 + flowSoft * 1.3));
        float sprayFine = smoothNoise(vec2(distBlocks * 34.0 - age * 42.0 + 5.7, y * 112.0));
        float stipple = mix(0.50, sprayMed * 0.52 + sprayFine * 0.48, grainScale);
        float stippleCentered = stipple - 0.50;

        float pinchMult = mix(1.0, 0.56, decayPinch);
        float coreRadius = (0.315 + 0.012 * (flowSoft - 0.50)) * max(0.24, tipFade) * pinchMult;
        float coreDist = y / max(coreRadius, 0.01);

        // Strictly preserve pitch Void Black #050208 core interior
        float outsideCore = smoothstep(0.82, 1.04, coreDist);

        // Smooth Electric Violet Fresnel Rim + stippled dispersion shoulder + firing shock pulse
        float dRim = (coreDist - 1.02 - stippleCentered * 0.14) / 0.24;
        float rimGlow = exp(-(dRim * dRim)) * (0.94 + 0.24 * decayPinch + 0.45 * ignitionPulse);

        // Wide Deep Indigo / Deep Magenta stippled aura
        float dAura = max(coreDist - 0.96 - stippleCentered * 0.18, 0.0) / 1.12;
        float outerAura = exp(-(dAura * dAura)) * outsideCore * (0.82 + 0.26 * flowSoft) * (0.46 + 0.20 * ignitionPulse);

        // Fine stippled violet/crimson sparks in the halo shoulder
        float grainBand = outsideCore * (1.0 - smoothstep(1.35, 2.35, coreDist));
        float fineDot = pow(clamp(sprayFine, 1.0e-5, 1.0), 4.4) * grainBand * grainScale;

        float grayAura = clamp(max(rimGlow * 0.90, outerAura * 0.88) + stippleCentered * 0.26 * grainBand, 0.0, 1.0);
        vec3 col = demonGlowRamp(grayAura, smoothstep(0.32, 0.78, flowSoft));
        col += mix(sparkCrimson * 1.45, sparkViolet, smoothstep(0.35, 0.72, sprayMed)) * fineDot * 0.85;

        float edgeCut = 1.0 - smoothstep(0.76, 0.96, y);
        float grainErode = clamp(1.0 + stippleCentered * 0.38 * smoothstep(1.15, 2.20, coreDist), 0.50, 1.25);
        float decayBreakup = mix(1.0, clamp(rimGlow * 1.15 + outerAura * 1.20 + flowSoft * 0.35, 0.0, 1.0), decayPinch * 0.62);
        float rawAlpha = max(rimGlow * 0.88, outerAura * grainErode + fineDot * 0.65) * outsideCore * decayBreakup;
        float alpha = clamp(rawAlpha * energy * baseFade * tipFade * edgeCut * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;

        fragColor = vec4(col * (1.0 + 0.32 * rimGlow * outsideCore) * ColorModulator.rgb, alpha);
        return;
    }

    // =========================================================================
    // PASS 1A (NORMAL BLEND): True 3D Cylindrical Core + Smooth Fresnel Rim Light
    // =========================================================================
    if (uv.y >= 2.0) {
        float crossLen = length(crossP);
        vec3 normal = crossLen > 0.0001 ? crossP / crossLen : vec3(0.0, 0.0, 1.0);
        float viewLen = length(viewPosition);
        vec3 viewDir = viewLen > 0.0001 ? -viewPosition / viewLen : vec3(0.0, 0.0, 1.0);
        float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);

        float theta = (uv.y - 2.0) * 6.2831853;
        vec2 cylRing = vec2(cos(theta), sin(theta));
        float fbmFlow = fbm2(vec2(distBlocks * 1.2 - age * 3.4, cylRing.x * 2.2 + cylRing.y * 1.7 + 4.1));
        float fineGrain = smoothNoise(vec2(distBlocks * 9.5 - age * 8.2, cylRing.x * 16.0 - cylRing.y * 14.0));

        // Seamless pitch Void Black center (#050208) across front 70% of cylinder (zero flat-facet seams!) + Electric Violet Fresnel silhouette
        float fresnelWarp = (fbmFlow - 0.50) * 0.05 + decayPinch * 0.20;
        float effFacing = clamp(facing - fresnelWarp, 0.0, 1.0);
        float coreAA = clamp(uvYAA * 1.8, 0.03, 0.10);
        float voidCore = smoothstep(0.24 - coreAA * 0.4, 0.46 + coreAA * 0.4, effFacing) * muzzleMask;
        float fresnelRim = pow(max(1.0 - effFacing, 1.0e-5), 2.8);
        float sharpRim = pow(max(1.0 - effFacing, 1.0e-5), 5.0);

        vec3 rimColor = mix(deepIndigo, elecViolet, smoothstep(0.18, 0.68, fresnelRim + ignitionPulse * 0.30));
        rimColor = mix(rimColor, brightOrchid, smoothstep(0.56, 0.92, sharpRim + ignitionPulse * 0.28));
        rimColor = mix(rimColor, mix(sparkCrimson * 1.35, sparkViolet, fineGrain), clamp(sharpRim * fineGrain * 0.55, 0.0, 0.65));

        vec3 color = mix(rimColor, voidBlack, clamp(voidCore, 0.0, 1.0));

        float decayMask = mix(1.0, clamp(voidCore * 1.12 + fresnelRim * 0.95 + fbmFlow * 0.35, 0.0, 1.0), decayPinch * 0.72);
        float alpha = clamp(max(voidCore * 0.995, fresnelRim * 0.94) * energy * baseFade * decayMask * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;

        fragColor = vec4(color * ColorModulator.rgb, alpha);
        return;
    }

    // =========================================================================
    // PASS 1B (NORMAL BLEND): Rich Deep Indigo / Magenta Outer Shadow Aura
    // =========================================================================
    float y = abs(uv.y * 2.0 - 1.0);
    float tipFade = 1.0 - smoothstep(0.86, 1.02, x);
    float grainScale = 1.0 / (1.0 + uvYAA * 14.0);
    float fbmShadow = fbm2(vec2(distBlocks * 1.9 - age * 12.0, y * 5.2));
    float sprayFine = smoothNoise(vec2(distBlocks * 28.0 - age * 36.0, y * 92.0));
    float stipple = mix(0.50, sprayFine, grainScale) - 0.50;

    float pinchMult = mix(1.0, 0.56, decayPinch);
    float coreRadius = (0.315 + 0.012 * (fbmShadow - 0.5)) * max(0.24, tipFade) * pinchMult;
    float coreDist = y / max(coreRadius, 0.01);

    float dVeil = max(coreDist - 0.84 - stipple * 0.16, 0.0) / 0.98;
    float shadowVeil = exp(-(dVeil * dVeil)) * (0.82 + 0.25 * fbmShadow);
    float innerDark = (1.0 - smoothstep(0.78, 1.02, coreDist)) * muzzleMask;
    float edgeCut = 1.0 - smoothstep(0.76, 0.96, y);

    vec3 veilCol = mix(deepIndigo, deepMagenta, smoothstep(0.32, 0.78, fbmShadow));
    vec3 color = mix(veilCol, voidBlack, clamp(innerDark * 0.98, 0.0, 1.0));
    float alpha = clamp(max(innerDark * 0.97, shadowVeil * 0.56 * muzzleMask) * energy * baseFade * tipFade * edgeCut * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
