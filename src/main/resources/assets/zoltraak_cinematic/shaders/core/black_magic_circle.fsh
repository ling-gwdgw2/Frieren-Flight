#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// 100% Procedural Vector SDF Magic Circle (Qual Abyssal Magic — Faithful 6-Fold Geometry in Cold Indigo-Periwinkle & Ice-Cyan)
// Tuned to Unreal Engine VFX choreography: Core Ignition Flash -> Single Outer Angular Wipe ->
// Crisp Over-Bright Bloom Settle -> Slow Majestic Spin with high-contrast Negative Space.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vColor;

layout(location = 0) out vec4 fragColor;

const float PI        = 3.14159265;
const float TAU       = 6.28318530;
const float OMEGA_240 = TAU / 240.0;

float sq(float x) {
    return x * x;
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valNoise2(vec2 p) {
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
    float v = 0.55 * valNoise2(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.04;
    v += 0.30 * valNoise2(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.06;
    v += 0.15 * valNoise2(p);
    return v;
}

vec2 rotateVec(vec2 v, float angle) {
    float c = cos(angle);
    float s = sin(angle);
    return vec2(v.x * c - v.y * s, v.x * s + v.y * c);
}

float safeAtan2(vec2 v) {
    float a = 0.0;
    if (dot(v, v) > 1.0e-8) {
        a = atan(v.y, v.x);
    }
    return a;
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0e-5), 0.0, 1.0);
    return length(pa - ba * h);
}

float sdTrapezoid(vec2 p, float r1, float r2, float he) {
    vec2 k1 = vec2(r2, he);
    vec2 k2 = vec2(r2 - r1, 2.0 * he);
    p.x = abs(p.x);
    float cX = p.y < 0.0 ? r1 : r2;
    vec2 ca = vec2(p.x - min(p.x, cX), abs(p.y) - he);
    float k2Dot = max(dot(k2, k2), 1.0e-5);
    vec2 cb = p - k1 + k2 * clamp(dot(k1 - p, k2) / k2Dot, 0.0, 1.0);
    float s = (cb.x < 0.0 && ca.y < 0.0) ? -1.0 : 1.0;
    return s * sqrt(max(min(dot(ca, ca), dot(cb, cb)), 0.0));
}

float sdTriangleIsosceles(vec2 p, vec2 q) {
    p.x = abs(p.x);
    float qDot = max(dot(q, q), 1.0e-5);
    vec2 a = p - q * clamp(dot(p, q) / qDot, 0.0, 1.0);
    vec2 b = p - q * vec2(clamp(p.x / max(q.x, 1.0e-5), 0.0, 1.0), 1.0);
    float s = -sign(q.y);
    vec2 d = min(vec2(dot(a, a), s * (p.x * q.y - p.y * q.x)),
                 vec2(dot(b, b), s * (p.y - q.y)));
    return -sqrt(max(d.x, 0.0)) * sign(d.y);
}

float aaStroke(float d, float halfW, float pxW) {
    float boldW = halfW * 1.22;
    float w = max(boldW, pxW * 0.78);
    float aa = max(pxW * 0.78, 0.0018);
    float fade = clamp(boldW / max(w, 1.0e-5), 0.48, 1.0);
    return (1.0 - smoothstep(max(0.0, w - aa * 0.45), w + aa, abs(d))) * fade;
}

float strokeHalo(float d, float spread) {
    return exp(-abs(d) / max(spread, 0.006));
}

vec2 doubleCrestStroke(float d, float gap, float w, float pxW) {
    float absD = abs(d);
    float absDGap = abs(d + gap);
    if (absD > 0.11 && absDGap > 0.11) {
        return vec2(0.0);
    }
    float outerL = aaStroke(d, w, pxW);
    float innerL = aaStroke(d + gap, w * 0.88, pxW);
    float rimGlow = exp(-absD * 68.0) * 0.70 + exp(-absDGap * 74.0) * 0.46;
    return vec2(max(outerL, innerL * 0.96), rimGlow);
}

// Exact SDF to a circular arc of radius ra centered at origin, symmetric around +Y with half-aperture (sinA, cosA)
float sdArc(vec2 p, vec2 sc, float ra) {
    p.x = abs(p.x);
    float proj = sc.y * p.x > sc.x * p.y ? length(p - sc * ra) : abs(length(p) - ra);
    return proj;
}

// 12-archetype ancient arcane calligraphy alphabet in local cell [-1, 1]^2
// Uses a coprime stride (5 mod 12) so adjacent glyphs NEVER repeat the same silhouette
float celestialRuneGlyph(vec2 cellUv, float glyphId, float pxW) {
    float flipX = hash11(glyphId * 31.7 + 4.3) > 0.5 ? -1.0 : 1.0;
    vec2 u = vec2(cellUv.x * flipX, cellUv.y);
    int idx = int(mod(glyphId * 5.0 + floor(glyphId / 12.0) * 3.0, 12.0));
    float hDot = hash11(glyphId * 47.3 + 9.1);

    float d = 1.0;
    if (idx == 0) {
        d = min(d, sdArc(vec2(u.x, -(u.y + 0.04)), vec2(0.92, -0.39), 0.34));
        d = min(d, sdSegment(u, vec2(0.0, -0.52), vec2(0.0, 0.42)));
        d = min(d, sdArc(vec2(u.x, -(u.y - 0.48)), vec2(0.866, 0.50), 0.22));
    } else if (idx == 1) {
        d = min(d, sdArc(vec2(u.y - 0.22, -u.x), vec2(0.92, 0.39), 0.24));
        d = min(d, sdArc(vec2(u.y + 0.22, u.x), vec2(0.92, 0.39), 0.24));
        d = min(d, sdSegment(u, vec2(-0.34, 0.02), vec2(0.36, -0.02)));
    } else if (idx == 2) {
        d = min(d, sdArc(vec2(u.y, u.x + 0.14), vec2(0.766, 0.643), 0.44));
        d = min(d, sdArc(vec2(u.y, -u.x + 0.14), vec2(0.766, 0.643), 0.44));
        d = min(d, length(u) - 0.08);
        d = min(d, sdSegment(u, vec2(0.0, 0.36), vec2(0.0, 0.52)));
        d = min(d, sdSegment(u, vec2(0.0, -0.36), vec2(0.0, -0.52)));
    } else if (idx == 3) {
        d = min(d, sdSegment(u, vec2(0.0, -0.52), vec2(0.0, 0.48)));
        d = min(d, sdArc(vec2(u.x, -(u.y - 0.28)), vec2(0.96, 0.28), 0.36));
        d = min(d, sdSegment(u, vec2(-0.26, -0.26), vec2(0.26, -0.26)));
    } else if (idx == 4) {
        d = min(d, sdArc(vec2(u.y, -(u.x + 0.08)), vec2(0.94, -0.34), 0.36));
        d = min(d, sdSegment(u, vec2(0.28, -0.50), vec2(0.18, 0.50)));
        d = min(d, length(u - vec2(-0.04, 0.0)) - 0.075);
    } else if (idx == 5) {
        d = min(d, sdArc(u - vec2(0.0, 0.12), vec2(0.96, 0.28), 0.36));
        d = min(d, sdSegment(u, vec2(-0.34, 0.12), vec2(-0.38, -0.48)));
        d = min(d, sdSegment(u, vec2(0.34, 0.12), vec2(0.38, -0.48)));
        d = min(d, sdSegment(u, vec2(0.0, 0.44), vec2(0.0, -0.14)));
        d = min(d, length(u - vec2(0.0, -0.34)) - 0.07);
    } else if (idx == 6) {
        d = min(d, sdSegment(u, vec2(-0.32, -0.48), vec2(0.24, 0.48)));
        d = min(d, sdArc(u - vec2(0.06, 0.20), vec2(0.866, 0.50), 0.30));
        d = min(d, sdArc(vec2(u.x, -(u.y + 0.18)), vec2(0.80, 0.60), 0.30));
    } else if (idx == 7) {
        d = min(d, sdSegment(u, vec2(-0.36, 0.46), vec2(0.0, 0.02)));
        d = min(d, sdSegment(u, vec2(0.36, 0.46), vec2(0.0, 0.02)));
        d = min(d, sdSegment(u, vec2(-0.36, -0.46), vec2(0.0, -0.02)));
        d = min(d, sdSegment(u, vec2(0.36, -0.46), vec2(0.0, -0.02)));
        d = min(d, length(vec2(abs(u.x) - 0.36, u.y)) - 0.065);
    } else if (idx == 8) {
        d = min(d, abs(length(u - vec2(0.0, 0.08)) - 0.27));
        d = min(d, sdSegment(u, vec2(-0.46, 0.08), vec2(0.46, 0.08)));
        d = min(d, sdSegment(u, vec2(0.0, -0.19), vec2(0.0, -0.50)));
        d = min(d, sdSegment(u, vec2(-0.22, -0.48), vec2(0.22, -0.48)));
    } else if (idx == 9) {
        d = min(d, sdArc(vec2(u.y, u.x), vec2(0.95, -0.31), 0.38));
        d = min(d, sdArc(vec2(u.y, -(u.x - 0.06)), vec2(0.866, 0.50), 0.21));
        d = min(d, sdSegment(u, vec2(-0.36, -0.42), vec2(0.38, -0.42)));
    } else if (idx == 10) {
        d = min(d, sdSegment(u, vec2(-0.28, -0.46), vec2(-0.28, 0.44)));
        d = min(d, sdSegment(u, vec2(0.28, -0.46), vec2(0.28, 0.44)));
        d = min(d, sdSegment(u, vec2(-0.36, -0.16), vec2(0.36, 0.22)));
        d = min(d, sdArc(u - vec2(0.0, 0.24), vec2(0.766, 0.643), 0.34));
    } else {
        d = min(d, abs(length(u - vec2(0.0, 0.30)) - 0.17));
        d = min(d, sdSegment(u, vec2(0.0, 0.13), vec2(0.0, -0.48)));
        d = min(d, sdSegment(u, vec2(0.0, -0.12), vec2(-0.38, 0.12)));
        d = min(d, sdSegment(u, vec2(0.0, -0.12), vec2(0.38, 0.12)));
        d = min(d, sdSegment(u, vec2(-0.20, -0.46), vec2(0.20, -0.46)));
    }

    if (hDot > 0.64) {
        d = min(d, length(u - vec2(0.38, 0.42)) - 0.06);
    }

    float cellPx = pxW * 15.0;
    float strokeW = max(pxW * 4.8, 0.105);
    float aa = max(cellPx * 0.62, 0.040);
    float crispGlyph = 1.0 - smoothstep(max(0.01, strokeW - aa * 0.55), strokeW + aa, d);
    float distAtten = 1.0 - smoothstep(0.018, 0.036, pxW) * 0.25;
    return crispGlyph * distAtten;
}

float snapPop(float x) {
    float t = clamp(x, 0.0, 1.0);
    float fast = 1.0 - sq(1.0 - t) * (1.0 - t);
    float overshoot = sin(t * PI) * (1.0 - t) * 0.14;
    return clamp(fast + overshoot, 0.0, 1.14);
}

// Layer 0 (Back Frame — counter-rotating outer double rings, 28 runes & 36-tick vernier)
void evalLayer0(
    float rBase, float angBase, float stageT, float sec, float pxW, float fwTheta,
    inout float coreLine, inout float glowHalo, inout float sparkEnergy
) {
    if (rBase < 0.745) return;
    float phaseOuter = smoothstep(0.06, 0.14, stageT);
    if (phaseOuter <= 0.002) return;

    float dissolve = smoothstep(0.86, 1.00, stageT);
    float fireRecoil = 0.0;
    if (stageT > 0.75 && stageT < 0.86) {
        fireRecoil = sin(clamp((stageT - 0.75) / 0.11, 0.0, 1.0) * PI) * 0.030;
    }
    // Slow majestic counter-spin via scalar angle shift (100% identical to rotateVec, zero trig!)
    float r = rBase / (1.0 + fireRecoil);
    float ang = angBase + sec * (10.0 * OMEGA_240);

    // Single continuous 360-deg counter-clockwise Angular Wipe across outer rune band (stageT 0.09..0.46)
    float sweepProg = smoothstep(0.09, 0.46, stageT);
    float sweepMask = 1.0;
    float sweepSpark = 0.0;
    if (sweepProg < 0.999) {
        float sweepNorm = fract((ang + PI * 0.75) / TAU);
        sweepMask = max(smoothstep(sweepNorm - 0.045, sweepNorm + 0.008, sweepProg), smoothstep(0.96, 1.0, sweepProg));
        float sparkEnv = smoothstep(0.0, 0.05, sweepProg) * (1.0 - smoothstep(0.92, 1.0, sweepProg));
        if (sparkEnv > 0.001) {
            float rawDiff = abs(sweepNorm - sweepProg);
            float headDist = min(rawDiff, 1.0 - rawDiff);
            sweepSpark = exp(-sq(headDist * 26.0)) * sparkEnv * smoothstep(0.80, 0.99, r) * 2.6 * phaseOuter;
        }
    }

    float rimPop = snapPop(stageT / 0.18);
    float rOut1 = aaStroke(r - 0.978, 0.0056, pxW);
    float rOut2 = aaStroke(r - 0.948, 0.0044, pxW);
    float rIn1  = aaStroke(r - 0.834, 0.0050, pxW);
    float rIn2  = aaStroke(r - 0.814, 0.0032, pxW) * 0.82;
    float frameMask = mix(rimPop, sweepMask, 0.65);
    float outerRings = max(max(rOut1, rOut2), max(rIn1, rIn2)) * frameMask;

    float runeBandMask = smoothstep(0.842 - pxW, 0.852 + pxW, r) * (1.0 - smoothstep(0.934 - pxW, 0.944 + pxW, r));
    float outerRunes = 0.0;
    if (runeBandMask > 0.005) {
        float numGlyphs = 28.0;
        float normAng = fract((ang + PI) / TAU);
        float cellF = normAng * numGlyphs;
        float glyphId = floor(cellF);
        vec2 cellUv = vec2(fract(cellF) * 2.0 - 1.0, ((r - 0.844) / 0.094) * 2.0 - 1.0);
        float glyphLive = 1.0;
        if (dissolve > 0.001) {
            float gHash = hash11(glyphId * 7.3) * 0.75;
            glyphLive = 1.0 - smoothstep(gHash, gHash + 0.25, dissolve);
        }
        outerRunes = celestialRuneGlyph(cellUv * vec2(1.06, 1.08), glyphId + 7.0, pxW) * runeBandMask * sweepMask * glyphLive * 0.90;
    }

    float dialBand = smoothstep(0.954 - pxW, 0.962 + pxW, r) * (1.0 - smoothstep(0.986 - pxW, 0.994 + pxW, r));
    float vernier = 0.0;
    if (dialBand > 0.001) {
        float tickW = max(0.08, 36.0 * fwTheta * 0.70);
        float tickAA = clamp(0.08 / tickW, 0.22, 1.0);
        vernier = smoothstep(0.86 - tickW, 0.86 + tickW, cos((ang + sec * (8.0 * OMEGA_240)) * 36.0)) * dialBand * tickAA * sweepMask * 0.48;
    }

    float ringAura = (strokeHalo(r - 0.978, 0.013) * 0.62 + strokeHalo(r - 0.948, 0.011) * 0.44
                    + strokeHalo(r - 0.834, 0.012) * 0.54 + strokeHalo(r - 0.814, 0.010) * 0.36) * frameMask;

    float layerLines = max(max(outerRings, outerRunes), vernier);
    float circuitWave = 0.0;
    if (stageT > 0.75 && stageT < 0.865) {
        float fireT = clamp((stageT - 0.75) / 0.11, 0.0, 1.0);
        float fireEnv = sin(fireT * PI);
        float pulseR = mix(0.14, 0.98, fireT);
        circuitWave = exp(-sq((r - pulseR) / max(0.055, pxW * 2.4))) * fireEnv;
    }
    coreLine = max(coreLine, layerLines * (1.0 - dissolve * 0.65));
    glowHalo += (ringAura + outerRings * 0.48 + outerRunes * 0.62) * (1.0 - dissolve * 0.5);
    sparkEnergy += sweepSpark + circuitWave * layerLines * 1.15;
}

// Layer 1 (Mid Core — Phase-locked 6-fold geometry: hub, spokes, medallions, closed gothic star & inner pocket runes)
void evalLayer1(
    vec2 pBase, float r, float ang, float stageT, float sec, float pxW, float fwTheta,
    inout float coreLine, inout float glowHalo, inout float mistEnergy, inout float voidShadow, inout float sparkEnergy
) {
    float dissolve = smoothstep(0.86, 1.00, stageT);
    float overdrive = smoothstep(0.72, 0.78, stageT) * (1.0 - smoothstep(0.83, 0.86, stageT));
    vec2 p = pBase;

    // 0. Frame 1 Ignition Core Starburst Flash
    if (stageT <= 0.32) {
        float spawnFlash = exp(-sq((stageT - 0.035) / 0.11));
        if (spawnFlash > 0.005) {
            float coreBurst = exp(-sq(r / 0.24)) * 1.45;
            float crossRays = exp(-abs(sin(ang * 3.0)) * 22.0) * exp(-r * 2.4) * 0.95;
            sparkEnergy += (coreBurst + crossRays) * spawnFlash;
        }
    }

    // 1. Central Nested Diamond Hub
    float hubScale = snapPop(stageT / 0.14);
    float hubLines = 0.0;
    float hubGlow = 0.0;
    if (hubScale > 0.01 && r < 0.24) {
        float hubSpin = -sec * (16.0 * OMEGA_240) - overdrive * 0.48;
        vec2 ph = rotateVec(p, hubSpin) / hubScale;
        float hr = r / hubScale;
        float ha = ang + hubSpin;
        float hubOuter = aaStroke(hr - 0.148, 0.0056, pxW);
        float hubMid = aaStroke(hr - 0.124, 0.0038, pxW);
        float notchMask = smoothstep(-0.15, 0.25, cos(ha * 8.0));
        float hubNotchBand = smoothstep(0.094 - pxW, 0.102 + pxW, hr) * (1.0 - smoothstep(0.116 - pxW, 0.124 + pxW, hr));
        float hubGear = hubNotchBand * notchMask * 0.90;
        float dia1 = aaStroke((abs(ph.x) + abs(ph.y)) - 0.088, 0.0046, pxW);
        float dia2 = aaStroke((abs(ph.x) + abs(ph.y)) - 0.052, 0.0038, pxW);
        float diaDot = 1.0 - smoothstep(0.014, 0.024 + pxW, hr);
        hubLines = max(max(hubOuter, max(hubMid, hubGear)), max(max(dia1, dia2), diaDot));
        hubGlow = exp(-sq(hr / 0.095)) * 0.44 * hubScale;
        voidShadow = max(voidShadow, (1.0 - smoothstep(0.09, 0.17, hr)) * 0.52 * hubScale * (1.0 - dissolve));
    }

    // 2. 6 Curved-Waist Radial Spokes (terminating cleanly at r = 0.556 right beneath Layer 2 crests)
    float spokeReach = snapPop(clamp((stageT - 0.01) / 0.15, 0.0, 1.0));
    float spokeLines = 0.0;
    if (spokeReach > 0.005 && r > 0.14 && r < 0.62) {
        float spokeA = mod(ang, TAU / 6.0) - PI / 6.0;
        vec2 pSpoke = vec2(cos(spokeA), sin(spokeA)) * r;
        float maxX = mix(0.15, 0.556, clamp(spokeReach, 0.0, 1.0));
        if (pSpoke.x > 0.145 && pSpoke.x < maxX + 0.03 && abs(pSpoke.y) < 0.15) {
            float waistT = (pSpoke.x - 0.352) / 0.204;
            float halfW = 0.024 + 0.040 * sq(waistT);
            float sideEdge = aaStroke(abs(pSpoke.y) - halfW, 0.0040, pxW);
            float capMask = smoothstep(0.148, 0.165, pSpoke.x) * (1.0 - smoothstep(maxX - 0.015, maxX + 0.01, pSpoke.x));
            float tipBar = aaStroke(pSpoke.x - maxX, 0.0040, pxW) * (1.0 - smoothstep(halfW - pxW, halfW + pxW, abs(pSpoke.y)));
            spokeLines = max(sideEdge * capMask, tipBar) * smoothstep(0.0, 0.15, spokeReach);
        }
    }

    // 3. 6 Circular Medallions
    float medLines = 0.0;
    float medGlow = 0.0;
    if (stageT > 0.04 && r > 0.24 && r < 0.76) {
        float sectorNorm = fract((ang + PI / 6.0) / TAU) * 6.0;
        float sectorId = floor(sectorNorm);
        float localA = (fract(sectorNorm) - 0.5) * (TAU / 6.0);
        vec2 pMed = vec2(cos(localA), sin(localA)) * r;

        float medStart = 0.04 + sectorId * 0.018;
        float medProg = clamp((stageT - medStart) / 0.13, 0.0, 1.0);
        float medScale = snapPop(medProg);

        if (medScale > 0.01) {
            vec2 q = (pMed - vec2(0.505, 0.0)) / medScale;
            float qr = length(q);
            if (qr < 0.25) {
                float cradle1 = aaStroke(qr - 0.184, 0.0038, pxW) * 0.80;
                float cradle2 = aaStroke(qr - 0.166, 0.0028, pxW) * 0.62;
                float cradleMask = smoothstep(0.32, 0.39, pMed.x);

                float spinDir = mod(sectorId, 2.0) < 0.5 ? -1.0 : 1.0;
                vec2 qRot = rotateVec(q, (sec * (28.0 * OMEGA_240) + overdrive * 0.58) * spinDir + sectorId * 1.047);
                float qa = safeAtan2(qRot);

                float innerMed = 0.0;
                if (mod(sectorId, 2.0) > 0.5) {
                    float mOuter = aaStroke(qr - 0.138, 0.0052, pxW);
                    float mGearBand = smoothstep(0.094 - pxW, 0.102 + pxW, qr) * (1.0 - smoothstep(0.122 - pxW, 0.130 + pxW, qr));
                    float mTeeth = smoothstep(-0.10, 0.28, cos(qa * 10.0)) * mGearBand * 0.88;
                    float mRingIn = aaStroke(qr - 0.088, 0.0036, pxW);
                    float mDia1 = aaStroke((abs(qRot.x) + abs(qRot.y)) - 0.068, 0.0040, pxW);
                    float mDia2 = aaStroke((abs(qRot.x) + abs(qRot.y)) - 0.036, 0.0034, pxW);
                    innerMed = max(max(mOuter, max(mTeeth, mRingIn)), max(mDia1, mDia2));
                    medGlow += exp(-sq((qr - 0.138) / 0.028)) * 0.50 * medProg;
                } else {
                    float oRing1 = aaStroke(qr - 0.136, 0.0054, pxW);
                    float oRing2 = aaStroke(qr - 0.114, 0.0034, pxW) * 0.85;
                    float notchZone = smoothstep(0.096 - pxW, 0.104 + pxW, qr) * (1.0 - smoothstep(0.116 - pxW, 0.124 + pxW, qr));
                    float oNotches = smoothstep(0.35, 0.72, cos(qa * 12.0)) * notchZone * 0.82;
                    innerMed = max(max(oRing1, oRing2), oNotches);
                    medGlow += exp(-sq((qr - 0.130) / 0.028)) * 0.54 * medProg;
                }

                float medLive = 1.0;
                if (dissolve > 0.001) {
                    float mHash = hash11(sectorId * 5.7) * 0.65;
                    medLive = 1.0 - smoothstep(mHash, mHash + 0.35, dissolve);
                }
                medLines = max(max(cradle1, cradle2) * cradleMask, innerMed) * medLive;
            }
        }
    }

    // 4. Phase-Locked Closed 6-Pointed Gothic Ogive Star Arch + 6 Outer Pocket Rune Arches
    float starScale = clamp(snapPop(clamp((stageT - 0.04) / 0.18, 0.0, 1.0)), 0.0, 1.015);
    float starFrame = 0.0;
    float starHalo = 0.0;
    float innerPockets = 0.0;
    if (starScale > 0.01 && r < 0.825) {
        float rs = r / starScale;
        if (rs > 0.42 && rs < 0.822) {
            float localA = mod(ang + PI / 6.0, TAU / 6.0) - PI / 6.0;
            vec2 pFold = vec2(cos(localA), sin(localA)) * rs;
            float ay = abs(pFold.y);

            float archOuterRad = length(vec2(pFold.x - 0.355, ay + 0.265));
            float archOuterD = abs(archOuterRad - 0.5248);
            float archInnerD = abs(archOuterRad - 0.5040);
            float innerRingClip = 1.0 - smoothstep(0.806, 0.814, r);
            if (archOuterD < 0.095 || archInnerD < 0.085) {
                starFrame = max(aaStroke(archOuterD, 0.0050, pxW), aaStroke(archInnerD, 0.0030, pxW) * 0.76) * innerRingClip;
                starHalo = (exp(-archOuterD * 62.0) * 0.46 + exp(-archInnerD * 72.0) * 0.26) * innerRingClip;
            }

            float pocketReveal = smoothstep(0.14, 0.38, stageT);
            float outsideStar = smoothstep(0.532, 0.546, archOuterRad);
            float pocketMask = smoothstep(0.734 - pxW, 0.742 + pxW, rs) * (1.0 - smoothstep(0.796 - pxW, 0.804 + pxW, rs)) * outsideStar * innerRingClip;
            if (pocketReveal * pocketMask > 0.005) {
                float innerGlyphs = 24.0;
                float normA2 = fract((ang + PI) / TAU);
                float cF2 = normA2 * innerGlyphs;
                float gId2 = floor(cF2);
                vec2 cUv2 = vec2(fract(cF2) * 2.0 - 1.0, ((rs - 0.736) / 0.066) * 2.0 - 1.0);
                float gLive2 = 1.0;
                if (dissolve > 0.001) {
                    float gHash2 = hash11(gId2 * 11.1) * 0.75;
                    gLive2 = 1.0 - smoothstep(gHash2, gHash2 + 0.25, dissolve);
                }
                innerPockets = celestialRuneGlyph(cUv2 * vec2(1.04, 1.06), gId2 + 43.0, pxW) * pocketMask * pocketReveal * gLive2 * 0.88;
            }
        }
    }

    // 5. Crystal-clear Negative Space (no hazy disc clouding empty spaces; voidShadow stays strictly on hub core)
    mistEnergy += 0.0;

    float layerLines = max(max(hubLines, spokeLines), max(medLines, max(starFrame, innerPockets)));
    float circuitWave = 0.0;
    if (stageT > 0.75 && stageT < 0.865) {
        float fireT = clamp((stageT - 0.75) / 0.11, 0.0, 1.0);
        float fireEnv = sin(fireT * PI);
        float pulseR = mix(0.14, 0.98, fireT);
        circuitWave = exp(-sq((r - pulseR) / max(0.055, pxW * 2.4))) * fireEnv;
    }
    coreLine = max(coreLine, layerLines * (1.0 - dissolve * 0.65));
    glowHalo += (hubGlow + medGlow + spokeLines * 0.42 + starHalo + starFrame * 0.44 + innerPockets * 0.58) * (1.0 - dissolve * 0.5);
    sparkEnergy += circuitWave * layerLines * 1.25;
}

// Layer 2 (Front Lock)
void evalLayer2(
    float r, float ang, float stageT, float sec, float pxW, float fwTheta,
    inout float coreLine, inout float glowHalo, inout float sparkEnergy
) {
    float dissolve = smoothstep(0.86, 1.00, stageT);
    float recoilKick = 0.0;
    if (stageT > 0.75 && stageT < 0.86) {
        recoilKick = sin(clamp((stageT - 0.75) / 0.11, 0.0, 1.0) * PI);
    }

    float astroReveal = smoothstep(0.06, 0.24, stageT);
    float astroLayer = 0.0;
    if (astroReveal > 0.005 && r > 0.21 && r < 0.34) {
        float aAng = ang + sec * (12.0 * OMEGA_240);
        float collar = aaStroke(r - 0.275, 0.0034, pxW) * 0.72;
        float band = smoothstep(0.246 - pxW, 0.254 + pxW, r) * (1.0 - smoothstep(0.296 - pxW, 0.304 + pxW, r));
        float tW = max(0.08, 12.0 * fwTheta * 0.70);
        float tAA = clamp(0.08 / tW, 0.25, 1.0);
        float ticks = smoothstep(0.84 - tW, 0.84 + tW, cos(aAng * 12.0)) * band * tAA * 0.74;
        astroLayer = max(collar, ticks) * astroReveal;
    }

    float crestReveal = smoothstep(0.08, 0.28, stageT);
    float crestLine = 0.0;
    float crestGlow = 0.0;
    if (crestReveal > 0.005 && r > 0.50 && r < 0.82) {
        float slideIn = (1.0 - smoothstep(0.08, 0.30, stageT)) * 0.068 + recoilKick * 0.034;
        float spokeNorm = fract(ang / TAU) * 6.0;
        float spokeId = floor(spokeNorm);
        float localA = (fract(spokeNorm) - 0.5) * (TAU / 6.0);
        vec2 pFold = vec2(cos(localA), sin(localA)) * r;

        bool isVerticalAxis = (abs(spokeId - 1.0) < 0.5) || (abs(spokeId - 4.0) < 0.5);
        vec2 cRes = vec2(0.0);
        if (isVerticalAxis) {
            vec2 tp = vec2(pFold.y, pFold.x - (0.652 + slideIn));
            float dTrap = sdTrapezoid(tp, 0.058, 0.134, 0.058);
            cRes = doubleCrestStroke(dTrap, 0.019, 0.0054, pxW);
        } else {
            vec2 triP = vec2(pFold.y, pFold.x - (0.578 + slideIn));
            float dTri = sdTriangleIsosceles(triP, vec2(0.094, 0.132));
            cRes = doubleCrestStroke(dTri, 0.018, 0.0052, pxW);
        }
        crestLine = cRes.x * crestReveal;
        crestGlow = cRes.y * crestReveal * (1.15 + recoilKick * 0.70);
    }

    float bracketReveal = smoothstep(0.24, 0.46, stageT);
    float bracketLine = 0.0;
    if (bracketReveal > 0.005 && r > 0.79 && r < 0.86) {
        float bAng = ang + sec * (9.0 * OMEGA_240);
        float c6 = cos(bAng * 6.0);
        float bW = max(0.06, 6.0 * fwTheta * 0.75);
        float bGate = smoothstep(0.22 - bW, 0.22 + bW, c6);
        float bArc = aaStroke(r - 0.824, 0.0036, pxW) * bGate;
        float nodeB = max(0.0, c6);
        float node2 = nodeB * nodeB;
        float nodeDot = (node2 * node2 * node2) * (1.0 - smoothstep(0.0, 0.009 + pxW, abs(r - 0.824)));
        bracketLine = max(bArc * 0.74, nodeDot * 0.84) * bracketReveal;
    }

    float lockRing = 0.0;
    if (stageT > 0.44 && stageT < 0.585) {
        float lockT = clamp((stageT - 0.44) / 0.14, 0.0, 1.0);
        float lockWaveR = mix(0.20, 0.99, lockT);
        lockRing = exp(-sq((r - lockWaveR) / max(0.026, pxW * 1.8))) * sin(lockT * PI) * 0.90;
    }

    float firePulse = 0.0;
    if (recoilKick > 0.001) {
        firePulse = exp(-sq((r - (0.35 + recoilKick * 0.48)) / max(0.040, pxW * 2.2))) * recoilKick * 0.98;
    }

    float layerLines = max(max(astroLayer, crestLine * 1.10), bracketLine);
    coreLine = max(coreLine, layerLines * (1.0 - dissolve * 0.60));
    glowHalo += (crestGlow + astroLayer * 0.18 + bracketLine * 0.20) * (1.0 - dissolve * 0.5);
    sparkEnergy += (lockRing + firePulse) * (1.0 - dissolve);
}

void main() {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float pxW = clamp(fwidth(r), 0.003, 0.026);
    float fwTheta = clamp(length(fwidth(p)) / max(r, 0.10), 0.004, 0.25);
    if (r > 1.015) discard;

    float modeRaw = vColor.b;
    bool fpEdgeOnly = (modeRaw < 0.49);
    if (fpEdgeOnly && r < 0.555) discard;

    float sec = mod(GameTime * 1200.0, 240.0);
    float stageT = clamp(vColor.r, 0.0, 1.0);
    float centerKeep = clamp(vColor.g, 0.0, 1.0);
    float layerBand = fpEdgeOnly ? modeRaw : (modeRaw - 0.50);
    float ang = safeAtan2(p);

    float coreLine = 0.0;
    float glowHalo = 0.0;
    float mistEnergy = 0.0;
    float sparkEnergy = 0.0;
    float voidShadow = 0.0;

    if (layerBand < 0.12) {
        evalLayer0(r, ang, stageT, sec, pxW, fwTheta, coreLine, glowHalo, sparkEnergy);
    } else if (layerBand < 0.24) {
        evalLayer1(p, r, ang, stageT, sec, pxW, fwTheta, coreLine, glowHalo, mistEnergy, voidShadow, sparkEnergy);
    } else if (layerBand < 0.36) {
        evalLayer2(r, ang, stageT, sec, pxW, fwTheta, coreLine, glowHalo, sparkEnergy);
    } else {
        evalLayer0(r, ang, stageT, sec, pxW, fwTheta, coreLine, glowHalo, sparkEnergy);
        evalLayer1(p, r, ang, stageT, sec, pxW, fwTheta, coreLine, glowHalo, mistEnergy, voidShadow, sparkEnergy);
        evalLayer2(r, ang, stageT, sec, pxW, fwTheta, coreLine, glowHalo, sparkEnergy);
    }

    float innerCut = fpEdgeOnly ? smoothstep(0.56, 0.76, r) : 1.0;
    float radialCenterFade = mix(centerKeep, 1.0, smoothstep(0.16, 0.74, r));
    float firstPersonMask = radialCenterFade * innerCut;

    // Unified Studio MADHOUSE Demon Magic Circle (Qual — Cold Indigo-Periwinkle & Ice-Cyan Rim):
    //   Crystal-clear negative space (zero milky saucer!) + Cold Indigo-Violet / Periwinkle inner runes (#8072D1/#697BC1)
    //   transitioning smoothly to Luminous Ice-Cyan (#B7EBF9) along the outer rings & hot highlights (zero magenta!)
    //   Void Black (#05030A) hub core contrast
    float flashNorm = clamp(stageT / 0.24, 0.0, 2.0);
    float overBright = 1.0 + 0.82 * exp(-sq(flashNorm));
    float preFireSurge = 1.0 + 0.22 * exp(-sq((stageT - 0.75) / 0.06));
    float shimmer = 0.96 + 0.04 * sin(sec * (107.0 * OMEGA_240) + r * 5.5);

    vec3 voidBlack     = vec3(0.020, 0.012, 0.039); // #05030A Void Black hub
    vec3 deepCobalt    = vec3(0.110, 0.192, 0.420); // #1C316B Deep Cobalt-Navy
    vec3 royalIndigo   = vec3(0.243, 0.275, 0.620); // #3E469E Cold Royal Indigo
    vec3 periwinkle    = vec3(0.412, 0.482, 0.757); // #697BC1 Periwinkle-Cobalt
    vec3 indigoViolet  = vec3(0.502, 0.447, 0.820); // #8072D1 Cold Indigo-Violet
    vec3 iceCyan       = vec3(0.718, 0.922, 0.976); // #B7EBF9 Luminous Ice-Cyan Rim
    vec3 sparkWhiteIce = vec3(0.867, 0.918, 1.000); // #DDEAFF Crisp Electric White-Lavender

    float haloClamped = clamp(glowHalo, 0.0, 1.0);
    float lineCore = clamp(coreLine, 0.0, 1.0);
    float sparkBoost = clamp(sparkEnergy, 0.0, 1.0);
    float outerRimMix = smoothstep(0.58, 0.92, r);

    vec3 outerFringe = mix(royalIndigo, deepCobalt, outerRimMix);
    vec3 midBodyCol = mix(indigoViolet, periwinkle, outerRimMix);
    vec3 strokeGlowCol = mix(outerFringe, midBodyCol, smoothstep(0.08, 0.54, haloClamped));
    strokeGlowCol = mix(strokeGlowCol, iceCyan, smoothstep(0.46, 0.88, haloClamped) * (0.45 + 0.55 * outerRimMix));

    vec3 innerLineCol = mix(indigoViolet, sparkWhiteIce, smoothstep(0.26, 0.82, lineCore));
    vec3 rimLineCol = mix(periwinkle, iceCyan, smoothstep(0.20, 0.76, lineCore));
    vec3 lineCol = mix(innerLineCol, rimLineCol, outerRimMix);
    lineCol = mix(lineCol, sparkWhiteIce, smoothstep(0.76, 0.98, lineCore) * 0.55);

    vec3 baseCol = mix(voidBlack, strokeGlowCol, smoothstep(0.04, 0.35, haloClamped));
    vec3 finalColor = mix(baseCol, lineCol, smoothstep(0.20, 0.72, lineCore));
    finalColor += mix(indigoViolet, iceCyan, smoothstep(0.25, 0.75, sparkBoost + outerRimMix * 0.35)) * sparkBoost * 0.90;
    finalColor = mix(finalColor, iceCyan, clamp((overBright - 1.0) * 0.38, 0.0, 0.70));
    finalColor *= shimmer * clamp(overBright * preFireSurge, 1.0, 1.42);

    float circleCut = 1.0 - smoothstep(0.990 - pxW, min(1.014, 0.990 + pxW), r);
    float tightHaloAlpha = smoothstep(0.06, 0.78, haloClamped) * 0.84;
    float brightAlpha = max(lineCore * 0.995, max(tightHaloAlpha, sparkBoost * 0.92));
    float totalAlpha = max(voidShadow * (1.0 - brightAlpha * 0.65), brightAlpha) * firstPersonMask;
    totalAlpha *= circleCut * vColor.a * ColorModulator.a;
    if (totalAlpha < 0.012) discard;

    fragColor = vec4(finalColor * ColorModulator.rgb, clamp(totalAlpha, 0.0, 1.0));
}
