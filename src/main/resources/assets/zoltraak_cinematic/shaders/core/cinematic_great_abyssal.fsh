#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE 2-Pass Great Demon Zoltraak Beam (Qual's Cataclysmic Dark Beam):
//   Smooth commanding Void Black Core (#050208) + True 3D Fresnel Rim + Fine Stippled Grain
//   Pass 1 Normal Blend (uv.y in [2,3] 3D Fresnel Cylinder + uv.y in [0,1] Deep Indigo/Magenta shadow veil)
//   Pass 2 Additive Blend (uv.y in [4,5]): Electric Violet (#8A2BE2 -> #C86DD7) Rim + Deep Indigo/Magenta Aura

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
    // Unconditional screen-space derivatives BEFORE discard and non-uniform branching (GLSL 1.50 §8.8)
    vec3 crossP = cross(dFdx(viewPosition), dFdy(viewPosition));
    float uvYAA = clamp(fwidth(uv.y), 0.002, 0.05);

    float x = uv.x;
    if (x < 0.0) discard;

    float beamSpan = max(span, 1.0);
    float distBase = x * beamSpan;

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
        float ySigned = (uv.y - 4.0) * 2.0 - 1.0;
        float yAbs = abs(ySigned);
        float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
        float rCap = clamp(sqrt(dxCap * dxCap + yAbs * yAbs), 0.0, 1.0);
        float grainScale = 1.0 / (1.0 + uvYAA * 14.0);

        float flowSoft = fbm2(vec2(distBase * 0.55 - age * 1.5, rCap * 5.4));
        float sprayMed = noise2D(vec2(distBase * 3.8 - age * 3.2, rCap * 44.0 + flowSoft * 1.3));
        float sprayFine = noise2D(vec2(distBase * 9.5 - age * 5.4 + 6.1, rCap * 104.0));
        float stipple = mix(0.50, sprayMed * 0.52 + sprayFine * 0.48, grainScale);
        float stippleCentered = stipple - 0.50;

        float pinchMult = mix(1.0, 0.54, decayPinch);
        float beamRadius = (0.285 + 0.014 * (flowSoft - 0.5)) * pinchMult;
        float dist = rCap / max(beamRadius, 0.01);

        float outsideCore = smoothstep(0.82, 1.05, dist);

        float dRim = (dist - 1.04 - stippleCentered * 0.14) / 0.25;
        float rimGlow = exp(-(dRim * dRim)) * (0.94 + 0.42 * ignitionPulse + 0.30 * decayPinch);

        float dAura = max(dist - 0.98 - stippleCentered * 0.18, 0.0) / 1.18;
        float outerAura = exp(-(dAura * dAura)) * outsideCore * (0.82 + 0.26 * flowSoft) * 0.46;

        float dShock = (dist - 1.15) / 0.50;
        float shockAura = ignitionPulse * exp(-(dShock * dShock)) * outsideCore;

        float grainBand = outsideCore * (1.0 - smoothstep(1.35, 2.35, dist));
        float fineDot = pow(clamp(sprayFine, 1.0e-5, 1.0), 4.4) * grainBand * grainScale;

        float grayAura = clamp(max(rimGlow * 0.90, outerAura * 0.88) + stippleCentered * 0.26 * grainBand + shockAura * 0.45, 0.0, 1.0);
        vec3 col = demonGlowRamp(grayAura, smoothstep(0.32, 0.78, flowSoft));
        col += mix(sparkCrimson * 1.45, sparkViolet, smoothstep(0.35, 0.72, sprayMed)) * (fineDot * 0.90 + shockAura * 0.45);

        float edgeCut = 1.0 - smoothstep(0.74, 0.96, rCap);
        float grainErode = clamp(1.0 + stippleCentered * 0.38 * smoothstep(1.15, 2.25, dist), 0.50, 1.25);
        float decayBreakup = mix(1.0, clamp(rimGlow * 1.15 + outerAura * 1.20 + flowSoft * 0.35, 0.0, 1.0), decayPinch * 0.65);
        float rawAlpha = max(rimGlow * 0.88, outerAura * grainErode + fineDot * 0.65 + shockAura * 0.55) * outsideCore * decayBreakup;
        float alpha = clamp(rawAlpha * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;

        fragColor = vec4(col * (1.0 + 0.35 * rimGlow * outsideCore + 0.22 * shockAura) * ColorModulator.rgb, alpha);
        return;
    }

    // =========================================================================
    // PASS 1A (NORMAL BLEND): 3D Cylindrical Abyssal Column + True Fresnel Rim
    // =========================================================================
    if (uv.y >= 2.0) {
        float crossLen = length(crossP);
        vec3 normal = crossLen > 0.0001 ? crossP / crossLen : vec3(0.0, 0.0, 1.0);
        float viewLen = length(viewPosition);
        vec3 viewDir = viewLen > 0.0001 ? -viewPosition / viewLen : vec3(0.0, 0.0, 1.0);
        float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);

        float theta = (uv.y - 2.0) * 6.2831853;
        vec2 cylRing = vec2(cos(theta), sin(theta));
        float fbmFlow = fbm2(vec2(distBase * 0.50 - age * 0.90, cylRing.x * 2.4 + cylRing.y * 1.8 + 5.3));
        float fineGrain = noise2D(vec2(distBase * 4.2 - age * 3.8, cylRing.x * 16.0 - cylRing.y * 14.0));

        float helixPhaseA = theta * 3.0 + distBase * 0.26 - age * 0.65;
        float hA = max(0.0, 0.5 + 0.5 * sin(helixPhaseA));
        float striations = (hA * hA * hA) * (0.45 + 0.55 * fbmFlow);

        float rimWarp = (fbmFlow - 0.5) * 0.06 + decayPinch * 0.20;
        float effFacing = clamp(facing - rimWarp, 0.0, 1.0);
        float coreAA = clamp(uvYAA * 1.8, 0.03, 0.10);
        float voidCore = smoothstep(0.24 - coreAA * 0.4, 0.46 + coreAA * 0.4, effFacing);
        float fresnelRim = pow(max(1.0 - effFacing, 1.0e-5), 2.7);
        float sharpRim = pow(max(1.0 - effFacing, 1.0e-5), 4.8);
        float surfaceVeins = striations * (0.14 + 0.86 * fresnelRim) * (0.50 + 0.65 * decayPinch);

        vec3 rimCol = mix(deepIndigo, elecViolet, clamp(fresnelRim * 1.35 + surfaceVeins * 0.70, 0.0, 1.0));
        rimCol = mix(rimCol, brightOrchid, clamp(sharpRim * 1.15 + surfaceVeins * 0.50 + ignitionPulse * 0.65, 0.0, 1.0));
        rimCol = mix(rimCol, mix(sparkCrimson * 1.35, sparkViolet, fineGrain), clamp(sharpRim * fineGrain * 0.60 + ignitionPulse * sharpRim * 0.55, 0.0, 0.85));

        vec3 color = mix(rimCol, voidBlack, clamp(voidCore * (1.0 - ignitionPulse * 0.20), 0.0, 1.0));

        float decayFilamentMask = mix(1.0, clamp(voidCore * 1.10 + fresnelRim * 0.95 + striations * 0.72, 0.0, 1.0), decayPinch);
        float volAlpha = clamp(max(voidCore * 0.995, fresnelRim * 0.94 + surfaceVeins * 0.42) * energy * decayFilamentMask * ColorModulator.a, 0.0, 1.0);
        if (volAlpha < 0.003) discard;

        fragColor = vec4(color * ColorModulator.rgb, volAlpha);
        return;
    }

    // =========================================================================
    // PASS 1B (NORMAL BLEND): Deep Indigo / Magenta Outer Shadow Veil
    // =========================================================================
    float ySigned = uv.y * 2.0 - 1.0;
    float yAbs = abs(ySigned);
    float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
    float rCap = clamp(sqrt(dxCap * dxCap + yAbs * yAbs), 0.0, 1.0);
    float grainScale = 1.0 / (1.0 + uvYAA * 14.0);
    float fbmShadow = fbm2(vec2(distBase * 0.60 - age * 1.2, ySigned * 5.4));
    float sprayFine = noise2D(vec2(distBase * 8.5 - age * 4.8, rCap * 88.0));
    float stipple = mix(0.50, sprayFine, grainScale) - 0.50;

    float pinchMult = mix(1.0, 0.54, decayPinch);
    float beamRadius = (0.285 + 0.014 * (fbmShadow - 0.5)) * pinchMult;
    float dist = rCap / max(beamRadius, 0.01);

    float voidCore = 1.0 - smoothstep(0.76, 1.00, dist);
    float dVeil = max(dist - 0.84 - stipple * 0.16, 0.0) / 1.02;
    float shadowVeil = exp(-(dVeil * dVeil)) * (0.82 + 0.25 * fbmShadow);
    float edgeCut = 1.0 - smoothstep(0.72, 0.95, rCap);

    vec3 veilCol = mix(deepIndigo, deepMagenta, smoothstep(0.32, 0.78, fbmShadow));
    vec3 color = mix(veilCol, voidBlack, clamp(voidCore * 0.98, 0.0, 1.0));
    float alpha = clamp(max(voidCore * 0.98, shadowVeil * 0.56) * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
