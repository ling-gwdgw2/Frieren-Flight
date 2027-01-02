#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Unified Studio MADHOUSE 2-Pass Great Demon Zoltraak Pillar (Qual's Cataclysmic Surgical Dark Beam):
//   Shared Frieren/Qual Cold Crystalline Border Family (Zero Magenta):
//     Pass 1 Normal Blend (uv.y in [2,3] 3D Fresnel Void Pillar #05030A + uv.y in [0,1] Cobalt-Navy shadow veil)
//     Pass 2 Additive Blend (uv.y in [4,5]): Inner Crackling Indigo-Violet Sparks (#697BC1/#8072D1/#DDE2FF) + Outer Luminous Ice-Cyan Sheath (#B7EBF9) + Deep Cobalt-Teal Aura (#274F85)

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
    // Unconditional screen-space derivatives BEFORE discard and non-uniform branching
    vec3 crossP = cross(dFdx(viewPosition), dFdy(viewPosition));
    float uvYAA = clamp(fwidth(uv.y), 0.002, 0.05);
    float beamSpan = max(span, 1.0);
    float distBase = max(uv.x, 0.0) * beamSpan;
    float metersPerPx = max(fwidth(distBase), 0.001);

    float x = uv.x;
    if (x < 0.0) discard;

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

    vec3 voidBlack      = vec3(0.020, 0.012, 0.039); // #05030A Pitch Void Black
    vec3 abyssIndigo    = vec3(0.055, 0.067, 0.165); // #0E112A Abyssal Seam
    vec3 deepBedBlue    = vec3(0.082, 0.133, 0.420); // #15226B Saturated Dark Royal Blue Crystal Bed
    vec3 deepCobaltTeal = vec3(0.118, 0.255, 0.490); // #1E417D Tight Outer Cobalt-Teal Rim
    vec3 royalIndigo    = vec3(0.200, 0.255, 0.680); // #3341AD Electric Royal Indigo
    vec3 periwinkle     = vec3(0.380, 0.460, 0.800); // #6175CC Periwinkle-Cobalt
    vec3 indigoViolet   = vec3(0.455, 0.390, 0.835); // #7463D5 Cold Indigo-Violet
    vec3 aquaIceCyan    = vec3(0.450, 0.855, 0.980); // #73DAFA Saturated Glacial Aqua-Cyan
    vec3 iceCyan        = vec3(0.678, 0.925, 0.990); // #ADECFC Luminous Ice-Cyan Sheath
    vec3 sparkLavender  = vec3(0.880, 0.905, 1.000); // #E0E7FF Crisp White-Lavender Crystal Glitter

    // =========================================================================
    // PASS 2 (ADDITIVE): Studio MADHOUSE 2-Layer Reversed Border
    //   1) Inner High-Contrast Crystalline Sparkle Crust hugging the Void Pillar
    //   2) Outer Luminous Aqua/Ice-Cyan Tube (#73DAFA -> #ADECFC) + Tight Cobalt-Indigo Fringe
    // =========================================================================
    if (uv.y >= 4.0) {
        float ySigned = (uv.y - 4.0) * 2.0 - 1.0;
        float yAbs = abs(ySigned);
        float sideSeed = -2.35;
        if (ySigned >= 0.0) {
            sideSeed = 2.35;
        }
        float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
        float rCap = clamp(sqrt(dxCap * dxCap + yAbs * yAbs), 0.0, 1.0);
        float grainScale = 1.0 / (1.0 + uvYAA * 18.0);
        float mouthBloom = smoothstep(0.0, 6.5, distBase);

        float macroKeep = 1.0 - smoothstep(0.45, 1.40, metersPerPx);
        float midKeep   = 1.0 - smoothstep(0.14, 0.42, metersPerPx);
        float fineKeep  = 1.0 - smoothstep(0.05, 0.18, metersPerPx);

        float macroOct1 = noise2D(vec2(distBase * 0.08 - age * 0.48, sideSeed + 1.9));
        float macroOct2 = noise2D(vec2(distBase * 0.14 - age * 0.76 + 4.5, -sideSeed * 1.15 + 2.1));
        float billowMacro = mix(0.50, macroOct1 * 0.68 + macroOct2 * 0.32, macroKeep);
        float billowMid   = mix(0.50, noise2D(vec2(distBase * 0.18 - age * 0.90 + 6.4, -sideSeed * 1.45 + 2.8)), midKeep);
        float billowFine  = mix(0.50, noise2D(vec2(distBase * 0.42 - age * 1.55 + 3.1, ySigned * 2.6)), fineKeep);
        float billowWave  = billowMacro * 0.64 + billowMid * 0.26 + billowFine * 0.10;
        float surge       = smoothstep(0.18, 0.84, billowWave);

        float flowSoft = fbm2(vec2(distBase * 0.42 - age * 1.55, ySigned * 4.6));
        float sprayMed = noise2D(vec2(distBase * 6.5 - age * 3.6, ySigned * 68.0 + flowSoft * 0.8));
        float sprayFine = noise2D(vec2(distBase * 16.0 - age * 6.2 + 6.1, ySigned * 156.0));
        float stipple = mix(0.50, sprayMed * 0.46 + sprayFine * 0.54, grainScale);
        float stippleCentered = stipple - 0.50;

        float crackKeep = grainScale * (1.0 - smoothstep(0.10, 0.36, metersPerPx));
        float biteWave = noise2D(vec2(distBase * 2.6 - age * 2.4, ySigned * 18.0 + sideSeed));
        float crackGrain = clamp(sprayFine * 0.60 + sprayMed * 0.40, 0.0, 1.0);
        float sparkleSharp = pow(max(crackGrain, 1.0e-4), 3.4);
        float sparklePin = pow(max(sprayFine, 1.0e-4), 5.0);

        float pinchMult = mix(1.0, 0.54, decayPinch);
        // Ruler-straight architectural void boundary (wobble <= 0.003)
        float beamRadius = (0.300 + 0.003 * (flowSoft - 0.50)) * pinchMult;
        float dist = rCap / max(beamRadius, 0.01);

        float outsideCore = smoothstep(0.74, 0.86, dist);

        // Band 1: Inner High-Contrast Crystalline Sparkle Crust hugging the Void Pillar
        float crackSpan = mix(0.088, 0.132, surge) * mix(0.78, 1.0, mouthBloom);
        float dCrack = (dist - 0.92 - (biteWave - 0.50) * 0.055 * crackKeep - stippleCentered * 0.065 * crackKeep) / crackSpan;
        float crackEnv = exp(-(dCrack * dCrack)) * outsideCore;
        float crackMod = mix(0.64, 0.14 + 1.48 * sparkleSharp + 0.96 * sparklePin, crackKeep);
        float innerCrackRim = crackEnv * crackMod * (0.92 + 0.40 * ignitionPulse + 0.28 * decayPinch);

        vec3 innerBase = mix(royalIndigo, indigoViolet, smoothstep(0.28, 0.78, sprayMed * 0.60 + billowWave * 0.40));
        vec3 innerCol = mix(innerBase, periwinkle, smoothstep(0.20, 0.64, crackMod));
        innerCol = mix(innerCol, sparkLavender, clamp((sparkleSharp * 0.85 + sparklePin * 0.80) * crackKeep + ignitionPulse * 0.30, 0.0, 0.96));

        // Band 2: Outer Luminous Aqua/Ice-Cyan Tube wrapping tightly outside the crackling crust
        float iceSpan = mix(0.088, 0.134, surge) * mix(0.76, 1.0, mouthBloom);
        float dIce = (dist - 1.11 - (billowFine - 0.50) * 0.055 - stippleCentered * 0.035 * crackKeep) / iceSpan;
        float iceBand = exp(-(dIce * dIce)) * smoothstep(0.92, 1.04, dist) * (0.86 + 0.36 * ignitionPulse + 0.24 * decayPinch);
        vec3 iceCol = mix(aquaIceCyan, iceCyan, smoothstep(0.26, 0.84, iceBand));

        // Band 3: Compact Cobalt-Indigo Fringe strictly hugging the outside of the Ice-Cyan tube
        float auraSpan = mix(0.24, 0.46, surge) * mix(0.60, 1.0, mouthBloom);
        float dAura = max(dist - 1.12 - (billowFine - 0.50) * 0.08, 0.0) / auraSpan;
        float outerAura = exp(-(dAura * dAura)) * smoothstep(0.96, 1.12, dist) * (0.76 + 0.22 * billowWave) * 0.36;
        vec3 auraCol = demonOuterRamp(clamp(outerAura * 0.92, 0.0, 1.0), smoothstep(0.32, 0.82, billowWave));

        float dShock = (dist - 1.14) / 0.42;
        float shockAura = ignitionPulse * exp(-(dShock * dShock)) * outsideCore;

        float innerCrystalZone = outsideCore * (1.0 - smoothstep(1.04, 1.16, dist));
        float fineDot = sparklePin * innerCrystalZone * crackKeep;

        float wInner = innerCrackRim * 0.96;
        float wIce = iceBand * 0.94;
        float wAura = outerAura * 0.64 + shockAura * 0.40;
        float wSum = max(wInner + wIce + wAura, 1.0e-5);
        vec3 col = (innerCol * wInner + iceCol * wIce + auraCol * wAura) / wSum;
        col += mix(indigoViolet, sparkLavender, smoothstep(0.35, 0.75, sprayFine)) * (fineDot * 0.60 + shockAura * 0.34);

        float edgeCut = 1.0 - smoothstep(0.84, 0.99, rCap);
        float decayBreakup = mix(1.0, clamp(innerCrackRim + iceBand + outerAura * 1.15 + flowSoft * 0.30, 0.0, 1.0), decayPinch * 0.64);
        float rawAlpha = max(max(innerCrackRim * 0.88, iceBand * 0.84), outerAura * 0.72 + fineDot * 0.64 + shockAura * 0.48) * outsideCore * decayBreakup;
        float alpha = clamp(rawAlpha * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;

        float crestBoost = 1.0 + 0.14 * innerCrackRim * outsideCore + 0.10 * iceBand + 0.18 * shockAura;
        fragColor = vec4(col * crestBoost * ColorModulator.rgb, alpha);
        return;
    }

    // =========================================================================
    // PASS 1A (NORMAL BLEND): 3D Cylindrical Abyssal Column + Crackling Cold Indigo Fresnel Rim
    // =========================================================================
    if (uv.y >= 2.0) {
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
        float fbmFlow = fbm2(vec2(distBase * 0.42 - age * 0.95, cylRing.x * 2.2 + cylRing.y * 1.7 + 5.3));
        float fineGrain = noise2D(vec2(distBase * 4.2 - age * 3.8, cylRing.x * 16.0 - cylRing.y * 14.0));
        float crackKeepCyl = 1.0 - smoothstep(0.10, 0.36, metersPerPx);

        // Subtle laminar abyssal shear veins strictly near grazing silhouette
        float shearPhase = theta * 6.0 + fbmFlow * 0.50;
        float sh = max(0.0, 0.5 + 0.5 * sin(shearPhase));
        float sh2 = sh * sh;
        float striations = (sh2 * sh2) * (0.42 + 0.58 * fbmFlow);

        float rimWarp = (fbmFlow - 0.50) * 0.028 + decayPinch * 0.18 - (fineGrain - 0.50) * 0.11 * crackKeepCyl;
        float effFacing = clamp(facing - rimWarp, 0.0, 1.0);
        float coreAA = clamp(uvYAA * 1.6, 0.025, 0.085);
        float voidCore = smoothstep(0.22 - coreAA * 0.4, 0.42 + coreAA * 0.4, effFacing);
        float fresnelRim = pow(max(1.0 - effFacing, 1.0e-4), 2.8);
        float sharpRim = pow(max(1.0 - effFacing, 1.0e-4), 5.0);
        float surfaceVeins = striations * (0.10 + 0.90 * fresnelRim) * (0.46 + 0.62 * decayPinch);

        vec3 rimCol = mix(abyssIndigo, deepBedBlue, clamp(fresnelRim * 1.35 + surfaceVeins * 0.60, 0.0, 1.0));
        rimCol = mix(rimCol, mix(royalIndigo, indigoViolet, smoothstep(0.30, 0.78, fbmFlow)), clamp(sharpRim * 1.18 + surfaceVeins * 0.44 + ignitionPulse * 0.56, 0.0, 1.0));
        rimCol = mix(rimCol, mix(sparkLavender, iceCyan, smoothstep(0.45, 0.85, fineGrain)), clamp(sharpRim * fineGrain * 0.72 * (0.45 + 0.55 * crackKeepCyl) + ignitionPulse * sharpRim * 0.48, 0.0, 0.84));

        vec3 color = mix(rimCol, voidBlack, clamp(voidCore * (1.0 - ignitionPulse * 0.18), 0.0, 1.0));

        float decayFilamentMask = mix(1.0, clamp(voidCore * 1.10 + fresnelRim * 0.95 + striations * 0.68, 0.0, 1.0), decayPinch);
        float volAlpha = clamp(max(voidCore * 0.995, fresnelRim * 0.95 + surfaceVeins * 0.36) * energy * decayFilamentMask * ColorModulator.a, 0.0, 1.0);
        if (volAlpha < 0.003) discard;

        fragColor = vec4(color * ColorModulator.rgb, volAlpha);
        return;
    }

    // =========================================================================
    // PASS 1B (NORMAL BLEND): Saturated Dark Royal Blue Crystal Bed + Tight Cobalt-Teal Backdrop
    // =========================================================================
    float ySigned = uv.y * 2.0 - 1.0;
    float yAbs = abs(ySigned);
    float sideSeed = -2.35;
    if (ySigned >= 0.0) {
        sideSeed = 2.35;
    }
    float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
    float rCap = clamp(sqrt(dxCap * dxCap + yAbs * yAbs), 0.0, 1.0);
    float grainScale = 1.0 / (1.0 + uvYAA * 16.0);
    float mouthBloom = smoothstep(0.0, 6.5, distBase);

    float macroKeep = 1.0 - smoothstep(0.45, 1.40, metersPerPx);
    float midKeep   = 1.0 - smoothstep(0.14, 0.42, metersPerPx);
    float fineKeep  = 1.0 - smoothstep(0.05, 0.18, metersPerPx);

    float macroOct1 = noise2D(vec2(distBase * 0.08 - age * 0.48, sideSeed + 1.9));
    float macroOct2 = noise2D(vec2(distBase * 0.14 - age * 0.76 + 4.5, -sideSeed * 1.15 + 2.1));
    float billowMacro = mix(0.50, macroOct1 * 0.68 + macroOct2 * 0.32, macroKeep);
    float billowMid   = mix(0.50, noise2D(vec2(distBase * 0.18 - age * 0.90 + 6.4, -sideSeed * 1.45 + 2.8)), midKeep);
    float billowFine  = mix(0.50, noise2D(vec2(distBase * 0.42 - age * 1.55 + 3.1, ySigned * 2.6)), fineKeep);
    float billowWave  = billowMacro * 0.64 + billowMid * 0.26 + billowFine * 0.10;
    float surge       = smoothstep(0.18, 0.84, billowWave);

    float fbmShadow = fbm2(vec2(distBase * 0.50 - age * 1.25, ySigned * 5.0));
    float sprayFine = noise2D(vec2(distBase * 9.0 - age * 5.0, ySigned * 96.0));
    float crackKeepVeil = grainScale * (1.0 - smoothstep(0.10, 0.36, metersPerPx));
    float sparkleBed = pow(max(sprayFine, 1.0e-4), 3.4);

    float pinchMult = mix(1.0, 0.54, decayPinch);
    float beamRadius = (0.300 + 0.004 * (fbmShadow - 0.50)) * pinchMult;
    float dist = rCap / max(beamRadius, 0.01);

    float voidCore = 1.0 - smoothstep(0.78, 1.01, dist);
    float dCrystalBed = max(dist - 0.94, 0.0) / mix(0.22, 0.34, surge);
    float crystalBed = exp(-(dCrystalBed * dCrystalBed)) * (0.86 + 0.14 * billowWave);

    float veilSpan = mix(0.30, 0.56, surge) * mix(0.55, 1.0, mouthBloom);
    float dVeil = max(dist - 1.10 - (billowFine - 0.50) * 0.08, 0.0) / veilSpan;
    float shadowVeil = exp(-(dVeil * dVeil)) * (0.78 + 0.20 * billowWave) * mix(0.48, 0.90, surge);
    float edgeCut = 1.0 - smoothstep(0.84, 0.99, rCap);

    vec3 bedCol = mix(deepBedBlue, mix(royalIndigo, indigoViolet, smoothstep(0.30, 0.80, billowWave)), smoothstep(0.18, 0.72, crystalBed));
    bedCol = mix(bedCol, sparkLavender, clamp(sparkleBed * crystalBed * crackKeepVeil * 0.65, 0.0, 0.68));
    vec3 outerBackCol = mix(deepCobaltTeal, royalIndigo, smoothstep(0.34, 0.82, billowWave));
    vec3 veilCol = mix(outerBackCol, bedCol, smoothstep(0.15, 0.75, crystalBed));

    vec3 color = mix(veilCol, voidBlack, clamp(voidCore * 0.985, 0.0, 1.0));
    float envAlpha = max(voidCore * 0.985, max(crystalBed * 0.82, shadowVeil * 0.54));
    float alpha = clamp(envAlpha * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
