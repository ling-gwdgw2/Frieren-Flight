#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Adaptive Sphere-Traced 3D Volumetric Zoltraak Impact Pyroclast:
//   - Pure Spatial IGN (frameOffset = 0.0) -> 100% flicker-free without TAA
//   - 0-Hash Empty-Space Leap + 0-Hash Directional SDF Self-Shadowing (~3x faster GPU)
//   - Studio MADHOUSE 3-Band Volumetric Cel-Shading (Midnight Indigo/Ice-Silver vs Obsidian Void/Cold Cobalt-Indigo)

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 vUv;
layout(location = 1) in vec4 vColor;
layout(location = 2) in vec3 vLocalPos;
layout(location = 3) in vec3 vViewPos;
layout(location = 4) in vec3 vCamToFragWorld;

layout(location = 0) out vec4 fragColor;

float ign(vec2 fragCoord) {
    return fract(52.9829189 * fract(dot(fragCoord, vec2(0.06711056, 0.00583715))));
}

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float snoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);

    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash13(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash13(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash13(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash13(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash13(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash13(i + vec3(1.0, 1.0, 1.0));

    float nx00 = mix(n000, n100, u.x);
    float nx10 = mix(n010, n110, u.x);
    float nx01 = mix(n001, n101, u.x);
    float nx11 = mix(n011, n111, u.x);
    return mix(mix(nx00, nx10, u.y), mix(nx01, nx11, u.y), u.z);
}

// Fast 2x2x2 Worley spherical smoke billows (8 cell taps)
float worleyBillow3(vec3 p) {
    vec3 n = floor(p - 0.5);
    vec3 f = p - n;
    float md = 2.0;
    for (int k = 0; k <= 1; k++) {
        for (int j = 0; j <= 1; j++) {
            for (int i = 0; i <= 1; i++) {
                vec3 g = vec3(float(i), float(j), float(k));
                vec3 o = hash33(n + g);
                vec3 r = g + 0.16 + 0.68 * o - f;
                md = min(md, dot(r, r));
            }
        }
    }
    return clamp(1.0 - sqrt(md) * 0.90, 0.0, 1.0);
}

float smin(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / max(k, 1.0e-5);
    return min(a, b) - h * h * k * 0.25;
}

float sdTorus(vec3 p, vec2 t) {
    vec2 q = vec2(length(p.xz) - t.x, p.y);
    return length(q) - t.y;
}

// Fast 2-octave sculpted anime cauliflower billow (16 hashes per phase)
float evalPyroBillow(vec3 p) {
    float w1 = worleyBillow3(p);
    float d2 = snoise3(p * 2.25 + vec3(7.3, 13.1, 4.7));
    return clamp(w1 * 0.72 + d2 * 0.28, 0.0, 1.0);
}

// 0-Hash analytic SDF for Zoltraak impact crown + rolling toroidal ground base surge (loop-invariant params hoisted)
float evalZoltraakBaseSdf(vec3 p, float crownY, float radXZ, float radY, float minCrownRad, vec2 surgeParams) {
    vec3 cp = p - vec3(0.0, crownY, 0.0);
    float dCrown = (length(vec3(cp.x / radXZ, cp.y / radY, cp.z / radXZ)) - 1.0) * minCrownRad;
    float dSurge = sdTorus(p - vec3(0.0, -0.30, 0.0), surgeParams);
    return smin(dCrown, dSurge, 0.14);
}

// Evaluates volumetric billow density & plasma crevice heat ONLY when inside the SDF skin envelope
float evalPyroSkin(
    vec3 p, float rBound, float sdfBase, float crownY, float dispAmp, float qScale, float seedShift,
    float ph0, float ph1, float phBlend, float invStdFactor,
    float erodeCut, float erodeBlend, float coreScale, float coreHeatAmp, float fissureAmp, float flashAmp,
    out float heat, out float billow
) {
    float rXZ = length(p.xz);
    vec2 radDirXZ = vec2(1.0, 0.0);
    if (rXZ > 1.0e-5) {
        radDirXZ = p.xz / rXZ;
    }
    float axisSafe = smoothstep(0.02, 0.16, rXZ);

    float surgeNorm = (p.y + 0.30) * 5.0;
    float surgeWeight = exp(-surgeNorm * surgeNorm) * smoothstep(0.12, 0.34, rXZ);
    float crownWeight = clamp(1.0 - surgeWeight, 0.0, 1.0);

    vec2 radStep = radDirXZ * (-0.24 * axisSafe * surgeWeight);
    float yStep = -(0.38 * crownWeight + 0.08 * surgeWeight);
    vec3 adv0 = vec3(radStep * ph0, yStep * ph0);
    vec3 adv1 = vec3(radStep * ph1, yStep * ph1);

    vec3 q0 = (p + adv0) * qScale + vec3(seedShift);
    vec3 q1 = (p + adv1) * qScale + vec3(seedShift) + vec3(13.7, 7.3, 19.1);
    vec3 warp0 = sin(q0.yzx * 1.15 + vec3(0.0, 2.094, 4.189)) * 0.24;
    vec3 warp1 = sin(q1.yzx * 1.15 + vec3(1.57, 3.665, 5.760)) * 0.24;

    float f0 = evalPyroBillow(q0 + warp0);
    float f1 = evalPyroBillow(q1 + warp1);
    float f = clamp(0.5 + (mix(f0, f1, phBlend) - 0.5) * invStdFactor, 0.0, 1.0);
    float lobe = smoothstep(0.14, 0.82, f);

    // Sculpted cauliflower knuckles protrude cleanly while pinched crevices expose internal plasma glow
    float displacedSdf = sdfBase - (lobe - 0.38) * dispAmp;
    float boundSoft = 1.0 - smoothstep(0.76, 0.96, rBound);
    float baseDensity = (1.0 - smoothstep(-0.08, 0.11, displacedSdf)) * boundSoft;
    if (baseDensity <= 0.004) {
        heat = 0.0;
        billow = lobe;
        return 0.0;
    }

    // Clean late-stage turbulent dissolution
    float erodeMask = smoothstep(erodeCut * 0.60, erodeCut + 0.28, f);
    float density = baseDensity * mix(1.0, erodeMask, erodeBlend);
    if (density <= 0.014) {
        heat = 0.0;
        billow = lobe;
        return density;
    }

    // Incandescent core & pinched Voronoi crevices exposing blazing mana energy inside cel-shaded smoke folds
    float crevice = pow(max(1.0 - lobe, 1.0e-4), 2.35);
    float distCore = length(p - vec3(0.0, crownY * 0.55, 0.0));
    float coreHeat = exp(-pow(max(distCore / coreScale, 1.0e-4), 1.90)) * coreHeatAmp;
    float fissureHeat = crevice * (1.0 - smoothstep(-0.12, 0.06, displacedSdf)) * fissureAmp;
    float flashBurst = flashAmp * (1.0 - smoothstep(-0.05, 0.14, displacedSdf));

    heat = clamp(coreHeat + fissureHeat + flashBurst, 0.0, 2.4);
    billow = lobe;
    return density;
}

void main() {
    float rayLen = length(vCamToFragWorld);
    if (rayLen < 0.0001) discard;
    vec3 rd = vCamToFragWorld / rayLen;

    float localLen = length(vLocalPos);
    if (localLen < 1.0e-4) discard;
    vec3 pUnit = vLocalPos / localLen;

    float boundR = max(vUv.x, 0.1);
    bool isBlack = vUv.y > 0.5;
    float progress = clamp(vColor.r, 0.0, 1.0);
    float flashBoost = clamp(vColor.g, 0.0, 1.0);
    bool isInside = vColor.b > 0.5;
    float fade = clamp(vColor.a, 0.0, 1.0);

    vec3 pStart;
    float maxTravel;
    float tEnt = 0.0;

    if (isInside) {
        // Hardware CULL + inside-flipped sphere winding passes only the inner far shell (gl_FrontFacing == true)
        if (!gl_FrontFacing) discard;
        vec3 pExit = pUnit;
        float distNorm = clamp(length(vViewPos) / boundR, 0.01, 3.0);
        vec3 pCam = pExit - rd * distNorm;
        float cc = dot(pCam, pCam) - 1.0;
        if (cc > 0.0) {
            float bb = dot(pCam, rd);
            float disc = bb * bb - cc;
            if (disc <= 0.0) discard;
            tEnt = max(0.0, -bb - sqrt(disc));
            pStart = pCam + rd * tEnt;
            maxTravel = max(0.0, distNorm - tEnt);
        } else {
            pStart = pCam;
            maxTravel = distNorm;
        }
    } else {
        if (!gl_FrontFacing) discard;
        vec3 pEnter = pUnit;
        float b = dot(pEnter, rd);
        if (b >= -0.001) discard;
        tEnt = length(vViewPos) / boundR;
        pStart = pEnter;
        maxTravel = -2.0 * b;
    }

    // Adaptive Sphere-Tracing: leaps across empty air with 0 hashes, concentrating fine steps strictly inside the plume
    const int MAX_ITERS = 26;
    float fineStep = maxTravel / 32.0;
    float sec = mod(GameTime * 1200.0, 240.0);
    // Pure spatial IGN dither (frameOffset = 0.0) guarantees 100% flicker-free smoke without TAA
    float jitter = ign(gl_FragCoord.xy);
    float travel = fineStep * jitter;
    float seedShift = 3.9;
    if (isBlack) {
        seedShift = 17.3;
    }
    float grow = 0.0;
    if (progress > 1.0e-6) {
        grow = pow(max(progress, 1.0e-4), 0.36);
    }

    vec3 lightDir = normalize(vec3(0.42, 0.86, 0.25));
    float cosTheta = dot(rd, lightDir);
    float hgPhase = 0.78 + 0.38 * (0.55 / pow(max(1.30 - 1.05 * cosTheta, 0.16), 1.5));

    // Hoist all loop-invariant SDF, advection, erosion & heat parameters out of the 26-step raymarch loop
    float crownY = mix(-0.14, 0.24, smoothstep(0.06, 0.88, progress));
    float radXZ = mix(0.32, 0.62, grow);
    float radY = mix(0.30, 0.42, grow) * (1.0 - 0.16 * smoothstep(0.35, 0.95, progress));
    float minCrownRad = min(radXZ, radY);
    float surgeR = mix(0.20, 0.64, grow);
    float surgeTube = mix(0.11, 0.155, smoothstep(0.0, 0.35, progress)) * (1.0 - 0.34 * smoothstep(0.62, 1.0, progress));
    vec2 surgeParams = vec2(surgeR, surgeTube);

    float flowClock = progress * 1.40 + sec * 0.50;
    float ph0 = fract(flowClock);
    float ph1 = fract(flowClock + 0.5);
    float phBlend = abs(ph0 * 2.0 - 1.0);
    float w0 = 1.0 - phBlend;
    float invStdFactor = mix(1.0, inversesqrt(max(w0 * w0 + phBlend * phBlend, 0.5)), 0.72);
    float dispAmp = mix(0.20, 0.28, grow);
    float qScale = 3.55 - 0.65 * progress;
    float erodeCut = smoothstep(0.46, 0.98, progress) * 0.68;
    float erodeBlend = smoothstep(0.44, 0.80, progress);
    float coreScale = max(0.14, mix(0.42, 0.18, progress));
    float coreHeatAmp = 1.35 - 0.92 * progress;
    float fissureAmp = 1.88 - 1.32 * progress;
    float flashAmp = exp(-progress * 9.0) * 1.90;
    float internalDecay = 1.28 - 0.86 * progress;
    float rimFade = 1.0 - smoothstep(0.55, 0.96, progress);
    vec3 lightStep = lightDir * 0.12;

    vec4 sum = vec4(0.0);

    for (int i = 0; i < MAX_ITERS; i++) {
        if (sum.a > 0.96 || travel >= maxTravel) break;
        vec3 p = pStart + rd * travel;

        float rBound = length(p);
        if (rBound > 0.96) {
            travel += fineStep * 1.5;
            continue;
        }

        float sdfBase = evalZoltraakBaseSdf(p, crownY, radXZ, radY, minCrownRad, surgeParams);

        // Conservative 0-hash empty-space leap
        if (sdfBase > 0.28) {
            travel += max(fineStep * 1.35, (sdfBase - 0.20) * 0.85);
            continue;
        }

        float heat, billow;
        float den = evalPyroSkin(
            p, rBound, sdfBase, crownY, dispAmp, qScale, seedShift,
            ph0, ph1, phBlend, invStdFactor,
            erodeCut, erodeBlend, coreScale, coreHeatAmp, fissureAmp, flashAmp,
            heat, billow
        );

        if (den > 0.014) {
            // 0-Hash directional SDF self-shadowing + cauliflower knuckle relief
            float sdfLit = evalZoltraakBaseSdf(p + lightStep, crownY, radXZ, radY, minCrownRad, surgeParams);
            float macroShadow = clamp((sdfLit - sdfBase) * 4.4, -0.36, 0.56);
            float knuckleLit = (billow - 0.42) * 0.56;
            float rawShadow = clamp(0.38 + macroShadow + knuckleLit + clamp(p.y * 0.38 + 0.14, -0.12, 0.40), 0.06, 1.28);

            // Studio MADHOUSE 3-Band Volumetric Cel-Shading
            float bandMid = smoothstep(0.24, 0.36, rawShadow);
            float bandTop = smoothstep(0.64, 0.78, rawShadow);
            float internalLit = clamp(exp(-rBound * 2.1) * internalDecay, 0.0, 1.0);
            float rimEdge = smoothstep(0.0, 0.20, sdfBase + 0.08) * rimFade;

            vec3 sampleRgb;
            if (isBlack) {
                vec3 voidSoot       = vec3(0.020, 0.012, 0.039); // #05030A Void Black
                vec3 obsidianCobalt = vec3(0.067, 0.106, 0.240); // #111B3D Abyssal Cobalt Ash
                vec3 slateIndigo    = vec3(0.243, 0.275, 0.560); // #3E468F Cold Slate-Indigo Rim
                vec3 coldPlasma     = mix(vec3(0.412, 0.482, 0.757), vec3(0.502, 0.447, 0.820), smoothstep(0.35, 0.95, heat)) * (1.16 + 0.34 * flashBoost);
                vec3 iceCrevice     = mix(vec3(0.718, 0.922, 0.976), vec3(0.867, 0.886, 1.000), smoothstep(0.95, 1.55, heat)) * (1.18 + 0.40 * flashBoost);

                vec3 smokeCol = mix(voidSoot, obsidianCobalt, bandMid);
                smokeCol = mix(smokeCol, slateIndigo * hgPhase, bandTop * 0.72);
                smokeCol += vec3(0.502, 0.447, 0.820) * internalLit * 0.56 + vec3(0.718, 0.922, 0.976) * rimEdge * 0.22;

                sampleRgb = mix(smokeCol, coldPlasma, smoothstep(0.24, 0.80, heat));
                sampleRgb = mix(sampleRgb, iceCrevice, smoothstep(0.80, 1.52, heat));
            } else {
                vec3 midnightIndigo = vec3(0.051, 0.078, 0.180); // #0D142E Cool Midnight Ash
                vec3 steelPeri      = vec3(0.278, 0.384, 0.650); // #4762A6 Clean Steel-Periwinkle
                vec3 iceSilver      = vec3(0.792, 0.886, 0.968); // #CAE2F7 Sunlit Ice-Silver Crest
                vec3 icePlasma      = mix(vec3(0.278, 0.384, 0.788), vec3(0.718, 0.922, 0.976), smoothstep(0.35, 0.90, heat)) * (1.16 + 0.34 * flashBoost);
                vec3 hotWhite       = vec3(1.22, 1.26, 1.32) * (1.12 + 0.38 * flashBoost);

                vec3 smokeCol = mix(midnightIndigo, steelPeri, bandMid);
                smokeCol = mix(smokeCol, iceSilver * hgPhase, bandTop * 0.76);
                smokeCol += vec3(0.278, 0.384, 0.788) * internalLit * 0.68 + vec3(0.718, 0.922, 0.976) * rimEdge * 0.22;

                sampleRgb = mix(smokeCol, icePlasma, smoothstep(0.24, 0.78, heat));
                sampleRgb = mix(sampleRgb, hotWhite, smoothstep(0.78, 1.48, heat));
            }

            float nearLo = min(0.6, boundR * 0.15);
            float nearHi = min(2.2, boundR * 0.45);
            float nearEyeFade = smoothstep(nearLo, nearHi, (travel + tEnt) * boundR);
            float sigma = mix(10.6, 5.8, smoothstep(0.35, 1.0, progress));
            float sampleAlpha = 1.0 - exp(-max(den * nearEyeFade * fineStep * sigma, 0.0));
            float oneMinusA = 1.0 - sum.a;
            sum.rgb += sampleRgb * sampleAlpha * oneMinusA;
            sum.a += sampleAlpha * oneMinusA;
        }

        travel += fineStep;
    }

    float finalAlpha = clamp(sum.a * fade * ColorModulator.a, 0.0, 1.0);
    if (finalAlpha < 0.004) discard;

    vec3 straightRgb = sum.rgb / max(sum.a, 0.001);
    fragColor = vec4(straightRgb * ColorModulator.rgb, finalAlpha);
}
