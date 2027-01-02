#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Unified Studio MADHOUSE 2-Pass Demon Dark Beam (Qual's Zoltraak — Infinite-Resolution Analytic 3D Ray-Capsule):
//   Shared Frieren/Qual Cold Crystalline Border Family (Zero Magenta):
//     rayMode in (1.5, 2.5) Pass 1 (Normal Blend): Analytic 3D Fresnel Void Black Core (#05030A) + Abyssal Indigo Seam + Cobalt-Teal Veil
//     rayMode >= 2.5        Pass 2 (Additive Blend): Inner Crackling Indigo-Violet Sparks (#697BC1/#8072D1/#DDE2FF) + Outer Luminous Ice-Cyan Sheath (#B7EBF9) + Deep Cobalt-Teal Aura (#274F85)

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
    float v = 0.56 * smoothNoise(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.03;
    v += 0.29 * smoothNoise(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.07;
    v += 0.15 * smoothNoise(p);
    return v;
}

vec3 demonOuterRamp(float lum, float violetShift) {
    vec3 deepCobaltTeal = vec3(0.153, 0.310, 0.522); // #274F85 outer cobalt-teal halo
    vec3 royalIndigo    = vec3(0.243, 0.275, 0.620); // #3E469E cold royal indigo
    vec3 periwinkle     = vec3(0.412, 0.482, 0.757); // #697BC1 electric periwinkle-cobalt
    vec3 indigoViolet   = vec3(0.502, 0.447, 0.820); // #8072D1 cold indigo-violet accent (H=249deg)
    vec3 iceCyan        = vec3(0.718, 0.922, 0.976); // #B7EBF9 luminous anime ice-cyan

    vec3 midCol = mix(periwinkle, indigoViolet, clamp(violetShift, 0.0, 1.0));
    vec3 col = mix(deepCobaltTeal, royalIndigo, smoothstep(0.14, 0.42, lum));
    col = mix(col, midCol, smoothstep(0.40, 0.72, lum));
    col = mix(col, iceCyan, smoothstep(0.72, 0.94, lum));
    return col;
}

void main() {
    // Unconditional screen-space derivatives before any branch or discard
    float viewLen = length(viewPosition);
    vec3 rd = vec3(0.0, 0.0, -1.0);
    if (viewLen > 1.0e-5) {
        rd = viewPosition / viewLen;
    }
    float rayAngAA = clamp(length(fwidth(rd)), 0.0005, 0.045);

    vec3 voidBlack      = vec3(0.020, 0.012, 0.039); // #05030A Pitch Void Black
    vec3 abyssIndigo    = vec3(0.055, 0.067, 0.165); // #0E112A Abyssal Seam
    vec3 deepBedBlue    = vec3(0.082, 0.133, 0.420); // #15226B Saturated Dark Royal Blue Crystal Bed
    vec3 deepCobaltTeal = vec3(0.118, 0.255, 0.490); // #1E417D Tight Outer Cobalt-Teal Rim
    vec3 royalIndigo    = vec3(0.200, 0.255, 0.680); // #3341AD Electric Royal Indigo
    vec3 periwinkle     = vec3(0.380, 0.460, 0.800); // #6175CC Periwinkle-Cobalt
    vec3 indigoViolet   = vec3(0.455, 0.390, 0.835); // #7463D5 Cold Indigo-Violet (H=249deg)
    vec3 aquaIceCyan    = vec3(0.450, 0.855, 0.980); // #73DAFA Saturated Glacial Aqua-Cyan (resists bloom blowout)
    vec3 iceCyan        = vec3(0.678, 0.925, 0.990); // #ADECFC Luminous Ice-Cyan Sheath
    vec3 sparkLavender  = vec3(0.880, 0.905, 1.000); // #E0E7FF Crisp White-Lavender Crystal Glitter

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

        // 1. Half-space clipping flush to the magic circle plane z >= 0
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

        // 2. Exact closest point between eye ray and 3D beam segment [A, B] inside [sMin, sMax]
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

        float rAA = clamp((rayAngAA * s) / R, 0.002, 0.055);
        float distBlocks = t;
        float x = clamp(t / max(L, 0.05), 0.0, 1.0);
        float mouthBloom = smoothstep(0.0, 2.8, distBlocks);
        float signedZ = dot(closestOnRay - A, W);
        float planeEdgeW = max(0.025, rayAngAA * s * 1.4);
        float planeMask = smoothstep(-planeEdgeW, 0.0, signedZ);
        float nearLensFade = smoothstep(0.18, 0.55, s);
        float fpComfort = mix(1.0, smoothstep(0.0, 2.40, distBlocks) * 0.72 + 0.28, fpReduce * 0.85);

        // Seam-free 3D azimuthal basis around W so Qual's dark shadow veil & violet aura billow asymmetrically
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

        float decayPinch = 1.0 - smoothstep(0.0, 0.72, energy);
        float pinchMult = mix(1.0, 0.54, decayPinch);
        float endOnFactor = abs(dw);
        float baseCoreR = mix(0.305, 0.330, endOnFactor * endOnFactor);

        // Pass 2 (Additive outer sheath) is strictly zero inside the void black core -> discard before any noise!
        if (rayMode >= 2.5 && r < (baseCoreR - 0.004) * pinchMult * 0.72) discard;

        bool deepVoidCore = (rayMode < 2.5) && (decayPinch < 0.01) && (r < (baseCoreR - 0.015) * pinchMult * 0.68);

        float postShot = max(0.0, age - 14.0);
        float shockHead = postShot * 0.20;
        float dShock = (x - shockHead) / 0.068;
        float ignitionPulse = exp(-(dShock * dShock)) * exp(-postShot * 0.30) * smoothstep(0.0, 0.14, postShot);

        // Analytic Nyquist Low-Pass Filter along distBlocks so far-range foreshortened billows stay silky (zero bristles!)
        float sinView = sqrt(max(1.0 - dw * dw, 0.02));
        float metersPerPx = (rayAngAA * s) / max(sinView, 0.14);
        float macroKeep = 1.0 - smoothstep(0.22, 0.65, metersPerPx);
        float midKeep   = 1.0 - smoothstep(0.055, 0.17, metersPerPx);
        float fineKeep  = 1.0 - smoothstep(0.020, 0.070, metersPerPx);

        float billowMacro = 0.50;
        float billowMid   = 0.50;
        float billowFine  = 0.50;
        float grainScale  = 1.0 / (1.0 + rAA * 18.0);
        float crackKeep   = grainScale * (1.0 - smoothstep(0.045, 0.18, metersPerPx));
        float flowSoft    = 0.50;
        float sprayMed    = 0.50;
        float sprayFine   = 0.50;
        float stipple     = 0.50;
        float biteWave    = 0.50;
        if (!deepVoidCore) {
            if (macroKeep > 0.002) {
                float macroOct1 = smoothNoise(vec2(distBlocks * 0.17 - age * 2.5, azA * 1.15 + 2.7));
                float macroOct2 = smoothNoise(vec2(distBlocks * 0.30 - age * 3.9 + 5.4, azB * 1.35 - 1.9));
                billowMacro = mix(0.50, macroOct1 * 0.68 + macroOct2 * 0.32, macroKeep);
            }
            if (midKeep > 0.002) {
                billowMid = mix(0.50, smoothNoise(vec2(distBlocks * 0.38 - age * 4.6 + 8.3, azB * 1.55 - 2.9)), midKeep);
            }
            if (fineKeep > 0.002) {
                billowFine = mix(0.50, smoothNoise(vec2(distBlocks * 0.88 - age * 7.4 + 3.9, azA * 2.4 + r * 2.8)), fineKeep);
            }
            flowSoft = fbm2(vec2(distBlocks * 1.45 - age * 11.5, r * 4.6 + azA * 0.85));
            if (grainScale > 0.02) {
                sprayMed = smoothNoise(vec2(distBlocks * 22.0 - age * 28.0, r * 68.0 + azB * 6.0 + flowSoft * 0.8));
                sprayFine = smoothNoise(vec2(distBlocks * 54.0 - age * 44.0 + 5.7, r * 154.0 + azA * 12.0));
                stipple = mix(0.50, sprayMed * 0.46 + sprayFine * 0.54, grainScale);
            }
            if (crackKeep > 0.002) {
                biteWave = smoothNoise(vec2(distBlocks * 7.5 - age * 14.0, azA * 5.0 + azB * 3.5));
            }
        }
        float billowWave = billowMacro * 0.64 + billowMid * 0.26 + billowFine * 0.10;
        float surge      = smoothstep(0.18, 0.84, billowWave);
        float stippleCentered = stipple - 0.50;

        float crackGrain = clamp(sprayFine * 0.60 + sprayMed * 0.40, 0.0, 1.0);
        float sparkleSharp = 0.0;
        float sparklePin = 0.0;
        if (!deepVoidCore && crackKeep > 0.002) {
            sparkleSharp = pow(max(crackGrain, 1.0e-4), 3.4);
            sparklePin = pow(max(sprayFine, 1.0e-4), 5.0);
        }

        float coreRadius = (baseCoreR + 0.003 * (flowSoft - 0.50)) * pinchMult;
        float coreDist = r / max(coreRadius, 0.01);

        // =====================================================================
        // PASS 2 (ADDITIVE, rayMode >= 2.5):
        //   Studio MADHOUSE 2-Layer Reversed Border (R = 1.16x Pass 1 -> coreDist = 0.86 is void edge):
        //     1) Inner High-Contrast Crystalline Sparkle Crust (coreDist ~ 0.84..1.04) over Pass 1's dark royal-blue bed
        //     2) Outer Luminous Aqua/Ice-Cyan Tube (#73DAFA -> #ADECFC, coreDist ~ 1.04..1.20)
        //     3) Tight Outer Cobalt-Indigo Fringe (zero far-floating snow/dust over bright clouds!)
        // =====================================================================
        if (rayMode >= 2.5) {
            float outsideCore = smoothstep(0.74, 0.86, coreDist);

            // Band 1: Inner High-Contrast Crystalline Electric Sparkle Crust hugging the jagged void edge
            float crackSpan = mix(0.088, 0.130, surge) * mix(0.78, 1.0, mouthBloom);
            float dCrack = (coreDist - 0.92 - (biteWave - 0.50) * 0.055 * crackKeep - stippleCentered * 0.065 * crackKeep) / crackSpan;
            float crackEnv = exp(-(dCrack * dCrack)) * outsideCore;
            // Deep troughs (0.14) let Pass 1's saturated dark indigo-blue bed show starkly between bright white-lavender crystals
            float crackMod = mix(0.64, 0.14 + 1.48 * sparkleSharp + 0.96 * sparklePin, crackKeep);
            float innerCrackRim = crackEnv * crackMod * (0.92 + 0.24 * decayPinch + 0.42 * ignitionPulse);

            vec3 innerBase = mix(royalIndigo, indigoViolet, smoothstep(0.28, 0.78, sprayMed * 0.60 + billowWave * 0.40));
            vec3 innerCol = mix(innerBase, periwinkle, smoothstep(0.20, 0.64, crackMod));
            innerCol = mix(innerCol, sparkLavender, clamp((sparkleSharp * 0.85 + sparklePin * 0.80) * crackKeep + ignitionPulse * 0.28, 0.0, 0.96));

            // Band 2: Outer Luminous Aqua/Ice-Cyan Sheath wrapping tightly outside the crackling crystal crust
            float iceSpan = mix(0.088, 0.132, surge) * mix(0.76, 1.0, mouthBloom);
            float dIce = (coreDist - 1.11 - (billowFine - 0.50) * 0.055 - stippleCentered * 0.035 * crackKeep) / iceSpan;
            float iceBand = exp(-(dIce * dIce)) * smoothstep(0.92, 1.04, coreDist) * (0.86 + 0.20 * decayPinch + 0.36 * ignitionPulse);
            vec3 iceCol = mix(aquaIceCyan, iceCyan, smoothstep(0.26, 0.84, iceBand));

            // Band 3: Compact Cobalt-Indigo Fringe strictly hugging the outside of the Ice-Cyan tube (no airy cloud snow!)
            float auraSpan = mix(0.22, 0.44, surge) * mix(0.60, 1.0, mouthBloom);
            float dAura = max(coreDist - 1.12 - (billowFine - 0.50) * 0.08, 0.0) / auraSpan;
            float outerAura = exp(-(dAura * dAura)) * smoothstep(0.96, 1.12, coreDist) * (0.76 + 0.22 * billowWave) * (0.34 + 0.18 * ignitionPulse);
            vec3 auraCol = demonOuterRamp(clamp(outerAura * 0.92, 0.0, 1.0), smoothstep(0.32, 0.82, billowWave));

            // Keep pinpoint crystal glitter STRICTLY inside Band 1 (never floating out past the Ice-Cyan tube)
            float innerCrystalZone = outsideCore * (1.0 - smoothstep(1.04, 1.16, coreDist));
            float fineDot = sparklePin * innerCrystalZone * crackKeep;

            float wInner = innerCrackRim * 0.96;
            float wIce = iceBand * 0.94;
            float wAura = outerAura * 0.64;
            float wSum = max(wInner + wIce + wAura, 1.0e-5);
            vec3 col = (innerCol * wInner + iceCol * wIce + auraCol * wAura) / wSum;
            col += mix(indigoViolet, sparkLavender, smoothstep(0.35, 0.75, sprayFine)) * fineDot * 0.60;

            float edgeCut = 1.0 - smoothstep(0.84, 0.99, r);
            float decayBreakup = mix(1.0, clamp(innerCrackRim + iceBand + outerAura * 1.15 + flowSoft * 0.30, 0.0, 1.0), decayPinch * 0.62);
            float rawAlpha = max(max(innerCrackRim * 0.88, iceBand * 0.84), outerAura * 0.72 + fineDot * 0.64) * outsideCore * decayBreakup;
            float alpha = clamp(rawAlpha * energy * planeMask * nearLensFade * fpComfort * edgeCut * ColorModulator.a, 0.0, 1.0);
            if (alpha < 0.003) discard;

            float crestBoost = 1.0 + 0.14 * innerCrackRim * outsideCore + 0.10 * iceBand;
            fragColor = vec4(col * crestBoost * ColorModulator.rgb, alpha);
            return;
        }

        // =====================================================================
        // PASS 1 (NORMAL BLEND, rayMode in (1.5, 2.5)):
        //   Exact Infinite-Resolution Analytic 3D Cylindrical Fresnel Void Core (#05030A)
        //   + Crackling Jagged Bite + Saturated Dark Royal Indigo-Cobalt Crystal Bed
        //   + Tight Deep Cobalt-Teal Outer Backdrop (preserves deep blue contrast over bright white clouds!)
        // =====================================================================
        float facing = sqrt(max(0.0, 1.0 - min(coreDist * coreDist, 1.0)));
        float crackTeeth = ((crackGrain - 0.50) * 0.135 + (biteWave - 0.50) * 0.085) * crackKeep;
        float fresnelWarp = (flowSoft - 0.50) * 0.025 + decayPinch * 0.16 - crackTeeth;
        float effFacing = clamp(facing - fresnelWarp, 0.0, 1.0);
        float coreAA = clamp(rAA * 1.8, 0.022, 0.080);

        float inCyl = 1.0 - smoothstep(0.96 - coreAA * 0.3, 1.02 + coreAA * 0.5, coreDist);
        float voidCore = smoothstep(0.24 - coreAA * 0.4, 0.44 + coreAA * 0.4, effFacing) * inCyl;
        float fresnelRim = pow(max(1.0 - effFacing, 1.0e-4), 2.8) * inCyl;
        float sharpRim = pow(max(1.0 - effFacing, 1.0e-4), 5.0) * inCyl;

        vec3 rimCol = mix(abyssIndigo, deepBedBlue, smoothstep(0.10, 0.48, fresnelRim + ignitionPulse * 0.25));
        rimCol = mix(rimCol, mix(royalIndigo, indigoViolet, smoothstep(0.32, 0.78, sprayMed)), smoothstep(0.42, 0.85, sharpRim + ignitionPulse * 0.25));
        rimCol = mix(rimCol, sparkLavender, clamp(sharpRim * (0.20 + 0.85 * sparkleSharp * crackKeep), 0.0, 0.78));

        // Saturated Dark Royal Indigo-Cobalt bed right outside the void core (coreDist 0.90..1.30)
        // + compact Deep Cobalt-Teal backdrop hugging the Ice-Cyan sheath (zero wide cloudy wash!)
        float dCrystalBed = max(coreDist - 0.94 - (biteWave - 0.50) * 0.07 * crackKeep, 0.0) / mix(0.22, 0.34, surge);
        float crystalBed = exp(-(dCrystalBed * dCrystalBed)) * (0.86 + 0.14 * billowWave);

        float veilSpan = mix(0.30, 0.56, surge) * mix(0.55, 1.0, mouthBloom);
        float dVeil = max(coreDist - 1.10 - (billowFine - 0.50) * 0.08, 0.0) / veilSpan;
        float shadowVeil = exp(-(dVeil * dVeil)) * (0.78 + 0.20 * billowWave) * mix(0.48, 0.90, surge);

        vec3 bedCol = mix(deepBedBlue, mix(royalIndigo, indigoViolet, smoothstep(0.30, 0.80, sprayMed * 0.55 + billowWave * 0.45)), smoothstep(0.18, 0.72, crystalBed));
        bedCol = mix(bedCol, sparkLavender, clamp(sparkleSharp * crystalBed * crackKeep * 0.65, 0.0, 0.68));
        vec3 outerBackCol = mix(deepCobaltTeal, royalIndigo, smoothstep(0.34, 0.82, billowWave));
        vec3 veilCol = mix(outerBackCol, bedCol, smoothstep(0.15, 0.75, crystalBed));

        vec3 cylCol = mix(rimCol, voidBlack, clamp(voidCore, 0.0, 1.0));
        vec3 color = mix(veilCol, cylCol, clamp(inCyl, 0.0, 1.0));

        float edgeCut = 1.0 - smoothstep(0.84, 0.99, r);
        float decayMask = mix(1.0, clamp(voidCore * 1.12 + fresnelRim * 0.95 + flowSoft * 0.32, 0.0, 1.0), decayPinch * 0.72);
        float envAlpha = max(voidCore * 0.995, max(fresnelRim * 0.95, max(crystalBed * 0.82, shadowVeil * 0.54)));
        float alpha = clamp(envAlpha * energy * planeMask * nearLensFade * fpComfort * edgeCut * decayMask * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;

        fragColor = vec4(color * ColorModulator.rgb, alpha);
        return;
    }

    // Legacy fallback (rayMode <= 1.5)
    float y = abs(uv.y * 2.0 - 1.0);
    float coreDist = y / 0.335;
    float innerDark = 1.0 - smoothstep(0.80, 1.01, coreDist);
    float dVeil = max(coreDist - 0.86, 0.0) / 0.55;
    float shadowVeil = exp(-(dVeil * dVeil));
    vec3 color = mix(deepBedBlue, voidBlack, innerDark);
    float alpha = clamp(max(innerDark * 0.98, shadowVeil * 0.58) * energy * (1.0 - smoothstep(0.78, 0.97, y)) * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;
    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
