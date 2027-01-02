#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// 3D Volumetric Raymarched Anime Mushroom Cloud & Pyroclastic Fireball

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 vUv;
layout(location = 1) in vec4 vColor;
layout(location = 2) in vec3 vLocalPos;
layout(location = 3) in vec3 vViewPos;
layout(location = 4) in vec3 vCamToFragWorld;

layout(location = 0) out vec4 fragColor;

float ign(vec2 fragCoord, float frameOffset) {
    vec2 p = fragCoord + vec2(frameOffset * 5.588238);
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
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

    float n000 = hash33(i + vec3(0.0, 0.0, 0.0)).x;
    float n100 = hash33(i + vec3(1.0, 0.0, 0.0)).x;
    float n010 = hash33(i + vec3(0.0, 1.0, 0.0)).x;
    float n110 = hash33(i + vec3(1.0, 1.0, 0.0)).x;
    float n001 = hash33(i + vec3(0.0, 0.0, 1.0)).x;
    float n101 = hash33(i + vec3(1.0, 0.0, 1.0)).x;
    float n011 = hash33(i + vec3(0.0, 1.0, 1.0)).x;
    float n111 = hash33(i + vec3(1.0, 1.0, 1.0)).x;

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

// Shared base SDF for 3-Phase Anime Mushroom Cloud: Pressurized Ignition -> Toroidal Anvil Cap + Fire Stem + Base Surge (0 noise hashes)
float evalMushroomBaseSdf(
    vec3 p, float progress, float grow, float rise,
    out float capY, out float torusR, out float torusTube, out float stemRadius
) {
    // 1. Rising Mushroom Cap (starts as blazing pressurized fireball sphere, towers into deeply undercut volcanic anvil)
    capY = mix(-0.18, 0.48, rise);
    float capRadXZ = mix(0.42, 0.66, grow);
    float capRadY = mix(0.38, 0.26, smoothstep(0.14, 0.72, progress));
    vec3 capP = p - vec3(0.0, capY, 0.0);
    float dCapDome = (length(vec3(capP.x / capRadXZ, capP.y / capRadY, capP.z / capRadXZ)) - 1.0) * min(capRadXZ, capRadY);
    torusR = capRadXZ * 0.64;
    torusTube = mix(0.11, 0.21, smoothstep(0.08, 0.62, progress));
    float dCapRing = sdTorus(capP + vec3(0.0, 0.065 * rise, 0.0), vec2(torusR, torusTube));
    float dCap = smin(dCapDome, dCapRing, 0.13);

    // 2. Central Rising Pyroclastic Fire Stem connecting crater floor to mushroom underside bowl
    float stemTop = capY + 0.04;
    float stemBottom = -0.45;
    float stemY = clamp(p.y, stemBottom, stemTop);
    float stemNormH = clamp((p.y - stemBottom) / max(stemTop - stemBottom, 0.05), 0.0, 1.0);
    float invStemH = 1.0 - stemNormH;
    float stemFlare = 1.0 + 0.50 * (invStemH * invStemH) + 0.20 * (stemNormH * stemNormH * stemNormH);
    stemRadius = mix(0.24, 0.125, smoothstep(0.06, 0.72, progress)) * stemFlare;
    float dStem = length(vec3(p.x, p.y - stemY, p.z)) - stemRadius;

    // 3. Rolling Pyroclastic Ground Base Surge Torus hugging terrain seamlessly
    float progClamp = clamp(progress, 0.0, 1.0);
    float surgeGrow = progClamp > 1.0e-6 ? pow(max(progClamp, 1.0e-4), 0.46) : 0.0;
    float surgeR = mix(0.22, 0.70, surgeGrow);
    float surgeTube = mix(0.11, 0.145, smoothstep(0.0, 0.38, progress)) * (1.0 - 0.36 * smoothstep(0.66, 1.0, progress));
    float dSurge = sdTorus(p - vec3(0.0, -0.35, 0.0), vec2(surgeR, surgeTube));

    float sdfBase = smin(dCap, dStem, 0.14);
    return smin(sdfBase, dSurge, 0.13);
}

// Exact curved poloidal roll around cap torus + buoyant stem rise + outward base surge roll
vec3 advectMushroomPos(
    vec3 p, vec2 radDirXZ, vec2 toroPos, float axisSafe,
    float capWeight, float stemWeight, float surgeWeight, float ph
) {
    float rollAng = ph * 1.24;
    float cRoll = cos(rollAng);
    float sRoll = sin(rollAng);
    vec2 rotToro = vec2(
        toroPos.x * cRoll - toroPos.y * sRoll,
        toroPos.x * sRoll + toroPos.y * cRoll
    );
    vec2 deltaToro = rotToro - toroPos;
    vec3 capDisp = vec3(radDirXZ * (deltaToro.x * axisSafe), deltaToro.y) * capWeight;
    vec3 stemDisp = vec3(0.0, -ph * 0.42 * stemWeight, 0.0);
    vec3 surgeDisp = vec3(radDirXZ * (-ph * 0.28 * axisSafe), -ph * 0.06) * surgeWeight;
    return p + capDisp + stemDisp + surgeDisp;
}

// Fast 2-octave cauliflower billow (16 hashes per phase, zero coordinate tearing)
float evalPyroBillow(vec3 p) {
    float w1 = worleyBillow3(p);
    float d2 = snoise3(p * 2.30 + vec3(7.3, 13.1, 4.7));
    return clamp(w1 * 0.74 + d2 * 0.26, 0.0, 1.0);
}

// Evaluates volumetric cauliflower density & magma crevice heat ONLY when inside the SDF skin envelope
float evalMushroomSkin(
    vec3 p, float sdfBase, float capY, float torusR, float torusTube, float stemRadius,
    float progress, float grow, float rise, float seedShift, float sec,
    out float heat, out float billow
) {
    float rBound = length(p);
    vec3 capP = p - vec3(0.0, capY, 0.0);

    // 2-phase variance-preserved toroidal curl-roll advection + buoyant stem rise (zero shear at any sec)
    float rXZ = length(p.xz);
    vec2 radDirXZ = rXZ > 1.0e-5 ? (p.xz / rXZ) : vec2(1.0, 0.0);
    float axisSafe = smoothstep(0.02, 0.16, rXZ);
    vec2 toroPos = vec2(rXZ - torusR, capP.y + 0.065 * rise);
    float toroDist = length(toroPos);
    float capNorm = toroDist / max(torusTube * 2.15, 0.26);
    float capWeight = exp(-capNorm * capNorm) * smoothstep(-0.32, -0.06, capP.y + 0.065 * rise);
    float surgeNorm = (p.y + 0.35) / 0.18;
    float surgeWeight = exp(-surgeNorm * surgeNorm) * smoothstep(0.14, 0.34, rXZ);
    float stemWeight = clamp(1.0 - capWeight, 0.0, 1.0) * (1.0 - surgeWeight * 0.75);

    // sec * 0.50 completes 120.0 exact integer cycles per 240s wrap (zero temporal discontinuity)
    float flowClock = progress * 1.45 + sec * 0.50;
    float ph0 = fract(flowClock);
    float ph1 = fract(flowClock + 0.5);
    float phBlend = abs(ph0 * 2.0 - 1.0);

    float qScale = 3.85 - 0.65 * progress;
    vec3 q0Base = advectMushroomPos(p, radDirXZ, toroPos, axisSafe, capWeight, stemWeight, surgeWeight, ph0) * qScale + vec3(seedShift);
    vec3 q1Base = advectMushroomPos(p, radDirXZ, toroPos, axisSafe, capWeight, stemWeight, surgeWeight, ph1) * qScale + vec3(seedShift) + vec3(13.7, 7.3, 19.1);
    vec3 warp0 = sin(q0Base.yzx * 1.15 + vec3(0.0, 2.094, 4.189)) * 0.26;
    vec3 warp1 = sin(q1Base.yzx * 1.15 + vec3(1.57, 3.665, 5.760)) * 0.26;
    float f0 = evalPyroBillow(q0Base + warp0);
    float f1 = evalPyroBillow(q1Base + warp1);
    float w0 = 1.0 - phBlend;
    float invStd = inversesqrt(max(w0 * w0 + phBlend * phBlend, 0.5));
    float f = clamp(0.5 + (mix(f0, f1, phBlend) - 0.5) * mix(1.0, invStd, 0.72), 0.0, 1.0);
    float lobe = smoothstep(0.12, 0.82, f);

    // Sculpted cauliflower knuckles push outward while pinched crevices carve inward
    float displacedSdf = sdfBase - (lobe - 0.38) * mix(0.22, 0.31, grow);

    // Smooth sphere boundary + sub-ground feathering (zero hard clip on terrain or sphere edge)
    float boundSoft = 1.0 - smoothstep(0.76, 0.96, rBound);
    float groundSoft = smoothstep(-0.54, -0.36, p.y + (f - 0.5) * 0.10);
    float baseDensity = (1.0 - smoothstep(-0.08, 0.10, displacedSdf)) * boundSoft * groundSoft;

    // Late-stage wispy turbulent smoke dissolution
    float erodeCut = smoothstep(0.52, 0.98, progress) * 0.68;
    float erodeMask = smoothstep(erodeCut * 0.58, erodeCut + 0.26, f);
    float density = baseDensity * mix(1.0, erodeMask, smoothstep(0.48, 0.84, progress));

    // Incandescent ignition fireball + glowing core stem + searing Worley magma fissures inside dark ash folds
    // Calibrated so sculpted volcanic ash billows & crimson magma cracks emerge vividly within ~10-16 ticks even under Photon HDR bloom!
    float crevice = pow(max(1.0 - lobe, 1.0e-4), 2.45);
    float distCore = length(p - vec3(0.0, mix(-0.14, 0.20, rise * 0.60), 0.0));
    float coreScale = max(0.15, mix(0.44, 0.20, progress));
    float coreHeat = exp(-pow(max(distCore / coreScale, 1.0e-4), 1.95)) * (1.36 - 0.96 * progress);
    float stemNormR = length(p.xz) / max(stemRadius * 1.15, 0.06);
    float stemHeat = exp(-(stemNormR * stemNormR)) * (1.0 - smoothstep(-0.44, capY + 0.16, p.y) * 0.42) * (1.15 - 0.84 * progress);
    float fissureHeat = crevice * (1.0 - smoothstep(-0.12, 0.05, displacedSdf)) * (1.95 - 1.38 * progress);
    float ignitionBurst = exp(-progress * 11.0) * 1.85 * (1.0 - smoothstep(-0.05, 0.13, displacedSdf));

    heat = clamp(coreHeat + stemHeat * 0.55 + fissureHeat + ignitionBurst, 0.0, 2.4);
    billow = lobe;
    return density;
}

void main() {
    float rayLen = length(vCamToFragWorld);
    if (rayLen < 0.0001) discard;
    vec3 rd = vCamToFragWorld / rayLen;

    float localLen = length(vLocalPos);
    if (localLen < 0.0001) discard;
    vec3 localUnit = vLocalPos / localLen;

    float boundR = max(vUv.x, 0.1);
    float seedNorm = vUv.y;
    float progress = clamp(vColor.r, 0.0, 1.0);
    float heatFlash = clamp(vColor.g, 0.0, 1.0);
    bool isInside = vColor.b > 0.5;
    float fade = clamp(vColor.a, 0.0, 1.0);

    // GameTime wraps 0..1 per 24000 ticks (1200s); convert to bounded real seconds
    float sec = mod(GameTime * 1200.0, 240.0);

    vec3 pStart;
    float maxTravel;
    float tEnt = 0.0;

    if (isInside) {
        if (gl_FrontFacing) discard;
        vec3 pExit = localUnit;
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
        vec3 pEnter = localUnit;
        float b = dot(pEnter, rd);
        if (b >= -0.001) discard;
        tEnt = length(vViewPos) / boundR;
        pStart = pEnter;
        maxTravel = -2.0 * b;
    }

    // Adaptive Sphere-Tracing: leaps across empty air with 0 noise hashes, concentrating fine steps strictly inside the cloud skin!
    const int MAX_ITERS = 30;
    float fineStep = maxTravel / 36.0;
    // Pure spatial IGN dither (frameOffset = 0.0) eliminates frame-to-frame smoke strobing without TAA
    float jitter = ign(gl_FragCoord.xy, 0.0);
    float travel = fineStep * jitter;
    float seedShift = 3.7 + seedNorm * 29.0;
    float grow = progress > 1.0e-6 ? pow(max(progress, 1.0e-4), 0.36) : 0.0;
    float rise = smoothstep(0.08, 0.92, progress);

    vec3 lightDir = normalize(vec3(0.40, 0.88, 0.25));
    // Henyey-Greenstein forward scattering + anime backlit rim boost
    float cosTheta = dot(rd, lightDir);
    float hgPhase = 0.74 + 0.44 * (0.55 / pow(max(1.30 - 1.10 * cosTheta, 0.15), 1.5));

    vec4 sum = vec4(0.0);

    for (int i = 0; i < MAX_ITERS; i++) {
        if (sum.a > 0.96 || travel >= maxTravel) break;
        vec3 p = pStart + rd * travel;

        if (length(p) > 0.96 || p.y < -0.58) {
            travel += fineStep * 1.5;
            continue;
        }

        float capY, torusR, torusTube, stemRadius;
        float sdfBase = evalMushroomBaseSdf(p, progress, grow, rise, capY, torusR, torusTube, stemRadius);

        // Conservative 0-hash empty-space leap (max outward billow displacement + transition < 0.30)
        if (sdfBase > 0.30) {
            travel += max(fineStep * 1.35, (sdfBase - 0.22) * 0.85);
            continue;
        }

        float heat, billow;
        float den = evalMushroomSkin(p, sdfBase, capY, torusR, torusTube, stemRadius, progress, grow, rise, seedShift, sec, heat, billow);

        if (den > 0.014) {
            // Temporally rock-solid 0-hash directional SDF self-shadowing + sculpted cauliflower knuckle relief
            float dCapY, dTorusR, dTorusTube, dStemR;
            float sdfLit = evalMushroomBaseSdf(p + lightDir * 0.12, progress, grow, rise, dCapY, dTorusR, dTorusTube, dStemR);
            float macroShadow = clamp((sdfLit - sdfBase) * 4.5, -0.38, 0.58);
            float knuckleLit = (billow - 0.42) * 0.58;
            float rawShadow = clamp(0.38 + macroShadow + knuckleLit + clamp(p.y * 0.42 + 0.14, -0.12, 0.42), 0.06, 1.30);

            // Studio MADHOUSE / Nakamura 3-Band Volumetric Cel-Shading (Charcoal-Indigo -> Terracotta -> Cream-Amber)
            float bandMid = smoothstep(0.24, 0.36, rawShadow);
            float bandTop = smoothstep(0.64, 0.78, rawShadow);
            float litFactor = mix(rawShadow, bandMid * 0.48 + bandTop * 0.62, 0.62);

            // Intense molten underside fire-bounce lighting up the concave bowl under the mushroom cap & base surge
            float underDist = length(p - vec3(0.0, -0.22, 0.0));
            float underBowl = 1.0 - smoothstep(capY - 0.16, capY + 0.08, p.y);
            float underFire = clamp(exp(-underDist * 2.0) * (0.72 + 0.45 * underBowl) * (1.38 - 0.88 * progress), 0.0, 1.15);

            // Backlit silhouette rim-glow along outer translucent edge of smoke knuckles
            float rimEdge = smoothstep(0.0, 0.22, sdfBase + 0.08) * (1.0 - smoothstep(0.55, 0.96, progress));

            vec3 deepIndigoAsh = vec3(0.055, 0.042, 0.066);
            vec3 warmTerracotta = vec3(0.56, 0.35, 0.26);
            vec3 sunlitCream = vec3(0.92, 0.78, 0.58);
            vec3 deepCrimsonFlame = vec3(1.02, 0.14, 0.02) * (1.00 + 0.24 * heatFlash);
            vec3 moltenGold = vec3(1.08, 0.74, 0.14) * (1.02 + 0.28 * heatFlash);
            vec3 whiteIncandescent = vec3(1.18, 1.10, 0.86) * (1.04 + 0.30 * heatFlash);

            vec3 smokeCol = mix(deepIndigoAsh, warmTerracotta, bandMid);
            smokeCol = mix(smokeCol, sunlitCream * hgPhase, bandTop * 0.78);
            smokeCol = mix(smokeCol, smokeCol * (0.75 + 0.35 * litFactor), 0.35);
            smokeCol += vec3(1.02, 0.38, 0.06) * underFire * 0.76 + vec3(0.96, 0.44, 0.12) * rimEdge * 0.22;

            vec3 sampleRgb = mix(smokeCol, deepCrimsonFlame, smoothstep(0.24, 0.62, heat));
            sampleRgb = mix(sampleRgb, moltenGold, smoothstep(0.62, 1.18, heat));
            sampleRgb = mix(sampleRgb, whiteIncandescent, smoothstep(1.18, 1.85, heat));

            float nearLo = min(0.6, boundR * 0.15);
            float nearHi = min(2.2, boundR * 0.45);
            float nearEyeFade = smoothstep(nearLo, nearHi, (travel + tEnt) * boundR);
            float sigma = mix(11.8, 6.4, smoothstep(0.35, 1.0, progress));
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
