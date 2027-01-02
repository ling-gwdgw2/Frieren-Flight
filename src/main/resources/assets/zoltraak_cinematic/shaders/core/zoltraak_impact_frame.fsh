#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Unified Studio MADHOUSE Post-Processing Pipeline (MC 26.4 Vulkan / Renderpearl + Iris/Shaderpacks):
//   1. Real-Time 3D Dynamic World Terrain Lighting across Zoltraak Beams, Fern/Corrupted Barrage,
//      Defense Barriers & Domes, Qual Boss Auras, and Qual Sealing Stone Unsealing Ritual Pillars
//   2. Depth-Aware Volumetric Anime HDR Bloom & Atmospheric Light Wrap (preserves Void Black #050208 cores)
//   3. 2-Frame High-Contrast B&W Sakuga Impact Frame Snap with Radial Speedlines

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform ImpactFrameParams {
    mat4 InverseProjectionMat; // offset   0 (64B)
    vec4 BeamStart;            // offset  64: xyz = eye-space primary circle/beam start, w = circleLightPower (0..1.5)
    vec4 BeamEnd;              // offset  80: xyz = eye-space primary beam front/end,    w = beamLightPower (0..1.5)
    vec4 BlastPoint;           // offset  96: xyz = eye-space primary impact center,     w = impactLightPower (0..1.5)
    vec4 LightStyle;           // offset 112: x = isBlack (0/1), y = scale (1.0..6.0), z = bloomScale (0..2), w = lightFlags
    vec4 LightTiming;          // offset 128: x = impactProgress (0..1, <0 if none), y = fpReduce (0/1), z = voidCoreRadius, w = distFactor
    vec4 AuxLight0Pos;         // offset 144: xyz = eye-space pos, w = maxRadius (<=0 disabled)
    vec4 AuxLight0Col;         // offset 160: rgb = pre-scaled terrain light color, w = volumetric bloom strength
    vec4 AuxLight1Pos;         // offset 176
    vec4 AuxLight1Col;         // offset 192
    vec4 AuxLight2Pos;         // offset 208
    vec4 AuxLight2Col;         // offset 224
    vec4 AuxLight3Pos;         // offset 240
    vec4 AuxLight3Col;         // offset 256
    vec4 AuxSegStart;          // offset 272: xyz = eye-space start, w = maxRadius (<=0 disabled)
    vec4 AuxSegEnd;            // offset 288: xyz = eye-space end,   w = volumetric bloom strength
    vec4 AuxSegCol;            // offset 304: rgb = pre-scaled terrain light color, w = isDarkFlag (0/1)
    vec4 ImpactScreen;         // offset 320: xy = projected impact UV, z = inFrontWeight (0..1), w = aspect
    vec4 ImpactParams;         // offset 336: x = phase (0..1), y = strength (0..1), z = isBlack (0/1), w = seed
};

layout(location = 0) in vec2 vUv;
layout(location = 0) out vec4 fragColor;

const float SKY_DEPTH_MIN = 1.0e-6;
const float SKY_DEPTH_MAX = 0.99995;

vec3 applySoftTerrainLight(vec3 baseSrgb, vec3 glow) {
    if (dot(glow, glow) <= 1.0e-7) {
        return baseSrgb;
    }
    // Protect bright emissive spell pixels from clipping while vividly lighting dark grass, trees, water & stone
    float peakCh = max(baseSrgb.r, max(baseSrgb.g, baseSrgb.b));
    float emissiveProtect = 1.0 - smoothstep(0.74, 1.08, peakCh);
    vec3 safeGlow = glow * (0.20 + 0.80 * emissiveProtect);

    vec3 baseLin = pow(max(baseSrgb, vec3(1.0e-4)), vec3(2.2));
    vec3 litAlbedo = baseLin * (vec3(1.0) + safeGlow * 2.35) + safeGlow * (0.065 + 0.16 * baseLin);
    vec3 delta = max(litAlbedo - baseLin, vec3(0.0));
    vec3 compressedDelta = delta / (vec3(1.0) + delta * 0.78);
    vec3 outLin = baseLin + compressedDelta * (vec3(1.0) - baseLin * 0.30);
    return clamp(pow(max(outLin, vec3(1.0e-4)), vec3(1.0 / 2.2)), vec3(0.0), vec3(1.0));
}

// Analytical depth-aware closest distance between camera ray (0 -> rayDir * maxRayDist) and 3D segment (a -> b)
vec2 raySegmentClosestDist(vec3 rayDir, float maxRayDist, vec3 a, vec3 b) {
    vec3 v = b - a;
    float vv = dot(v, v);
    if (vv <= 1.0e-5) {
        float s0 = clamp(dot(a, rayDir), 0.15, maxRayDist);
        return vec2(length(rayDir * s0 - a), s0);
    }
    float dv = dot(rayDir, v);
    float da = dot(rayDir, a);
    float va = dot(v, a);
    float denom = vv - dv * dv;
    float u = denom > 1.0e-4 ? clamp((dv * da - va) / denom, 0.0, 1.0) : clamp(-va / vv, 0.0, 1.0);
    float s = clamp(dot(a + v * u, rayDir), 0.15, maxRayDist);
    // Refine once after depth-clamping s so walls in front of the beam accurately occlude the bloom
    u = clamp(dot(rayDir * s - a, v) / vv, 0.0, 1.0);
    s = clamp(dot(a + v * u, rayDir), 0.15, maxRayDist);
    float dist = length(rayDir * s - (a + v * u));
    return vec2(dist, s);
}

vec3 evalAuxPointTerrain(vec3 pos, vec3 surfN, vec3 rayDir, vec4 lightPosRad, vec4 lightColBloom) {
    float maxR = lightPosRad.w;
    if (maxR <= 0.05) {
        return vec3(0.0);
    }
    vec3 toL = lightPosRad.xyz - pos;
    float distSq = dot(toL, toL);
    if (distSq >= maxR * maxR) {
        return vec3(0.0);
    }
    float dist = sqrt(max(distSq, 0.0));
    float rangeMask = 1.0 - smoothstep(maxR * 0.42, maxR, dist);
    if (rangeMask <= 0.004) {
        return vec3(0.0);
    }
    vec3 lDir = toL / max(dist, 0.01);
    float rawDot = dot(surfN, lDir);
    float nDotL = max(rawDot, 0.0);
    float lambert = nDotL * 0.80 + 0.20 * smoothstep(-0.28, 0.34, rawDot);

    vec3 halfRaw = lDir - rayDir;
    float halfLen = length(halfRaw);
    float spec = 0.0;
    if (halfLen > 1.0e-5) {
        vec3 halfVec = halfRaw / halfLen;
        float sp1 = max(dot(surfN, halfVec), 0.0);
        float sp2 = sp1 * sp1;
        float sp4 = sp2 * sp2;
        float sp8 = sp4 * sp4;
        spec = (sp8 * sp8) * nDotL * 0.22;
    }

    float rNorm = dist / max(maxR * 0.28, 1.4);
    float atten = (1.0 / (1.0 + rNorm * rNorm * 0.78)) * rangeMask;
    return lightColBloom.rgb * ((lambert + spec) * atten);
}

vec3 evalAuxSegTerrain(vec3 pos, vec3 surfN, vec3 rayDir, vec4 segStartRad, vec4 segEndBloom, vec4 segColDark) {
    float maxR = segStartRad.w;
    if (maxR <= 0.05) {
        return vec3(0.0);
    }
    vec3 a = segStartRad.xyz;
    vec3 ab = segEndBloom.xyz - a;
    float abLenSq = dot(ab, ab);
    float u = abLenSq > 1.0e-4 ? clamp(dot(pos - a, ab) / abLenSq, 0.0, 1.0) : 0.0;
    vec3 closest = a + ab * u;
    vec3 toL = closest - pos;
    float distSq = dot(toL, toL);
    if (distSq >= maxR * maxR) {
        return vec3(0.0);
    }
    float dist = sqrt(max(distSq, 0.0));
    float rangeMask = 1.0 - smoothstep(maxR * 0.42, maxR, dist);
    if (rangeMask <= 0.004) {
        return vec3(0.0);
    }
    vec3 lDir = toL / max(dist, 0.01);
    float rawDot = dot(surfN, lDir);
    float nDotL = max(rawDot, 0.0);
    float lambert = nDotL * 0.82 + 0.18 * smoothstep(-0.25, 0.30, rawDot);
    float rNorm = dist / max(maxR * 0.25, 1.6);
    float atten = (1.0 / (1.0 + pow(max(rNorm, 1.0e-4), 1.48) * 0.78)) * rangeMask;
    return segColDark.rgb * (lambert * atten);
}

vec3 evalAuxPointBloom(vec3 rayDir, float maxRayDist, vec4 lightPosRad, vec4 lightColBloom) {
    float maxR = lightPosRad.w;
    float bloomStr = lightColBloom.w;
    if (maxR <= 0.05 || bloomStr <= 0.005) {
        return vec3(0.0);
    }
    float s = clamp(dot(lightPosRad.xyz, rayDir), 0.15, maxRayDist);
    vec3 diff = rayDir * s - lightPosRad.xyz;
    float haloR = clamp(maxR * 0.22, 1.4, 5.2);
    float maxBloomD = haloR * 5.8;
    float dSq = dot(diff, diff);
    if (dSq >= maxBloomD * maxBloomD) {
        return vec3(0.0);
    }
    float d = sqrt(max(dSq, 0.0));
    float glow = exp(-d / haloR) * 0.24 + exp(-dSq / max(haloR * haloR * 0.30, 0.25)) * 0.16;
    float nearFade = smoothstep(0.35, 1.6, s);
    return lightColBloom.rgb * (glow * bloomStr * nearFade);
}

vec3 evalAuxSegBloom(vec3 rayDir, float maxRayDist, vec4 segStartRad, vec4 segEndBloom, vec4 segColDark) {
    float maxR = segStartRad.w;
    float bloomStr = segEndBloom.w;
    if (maxR <= 0.05 || bloomStr <= 0.005) {
        return vec3(0.0);
    }
    vec2 res = raySegmentClosestDist(rayDir, maxRayDist, segStartRad.xyz, segEndBloom.xyz);
    float d = res.x;
    float s = res.y;
    float tightR = clamp(maxR * 0.085, 0.75, 2.4);
    float wideR = clamp(maxR * 0.24, 2.0, 5.8);
    float tightGlow = exp(-(d * d) / max(tightR * tightR, 0.12));
    float wideGlow = exp(-d / wideR);
    float darkMask = segColDark.w > 0.5 ? smoothstep(0.16, 0.45, d) : 1.0;
    float nearFade = smoothstep(0.4, 1.8, s);
    return segColDark.rgb * ((tightGlow * 0.26 + wideGlow * 0.22) * bloomStr * darkMask * nearFade);
}

vec3 computeZoltraakTerrainLight(
    vec3 rayDir, vec3 pos, vec3 dX, vec3 dY, float sceneDist, bool isActualSky,
    vec3 pStart, float circlePow, vec3 pEnd, float beamPow, vec3 pBlast, float impactPow,
    float isBlack, float scale, float bloomScale, float impactProg, float primaryDistFactor
) {
    if (isActualSky || sceneDist >= 210.0 || dot(dX, dX) > 225.0 || dot(dY, dY) > 225.0) {
        return vec3(0.0);
    }
    vec3 grad = cross(dX, dY);
    float gradLen = length(grad);
    if (gradLen <= 1.0e-6) {
        return vec3(0.0);
    }
    vec3 surfN = grad / gradLen;
    if (dot(surfN, rayDir) > 0.0) {
        surfN = -surfN;
    }

    float viewFade = 1.0 - smoothstep(95.0, 210.0, sceneDist);
    vec3 totalGlow = vec3(0.0);

    // A. Primary Zoltraak / Black Zoltraak / Great Zoltraak Beam, Circle & Impact Lighting
    if (primaryDistFactor > 0.005 && (circlePow + beamPow + impactPow) > 0.01) {
        vec3 humanCircleCol = vec3(0.360, 0.820, 1.240);
        vec3 humanBeamCol   = vec3(0.300, 0.620, 1.280);
        vec3 humanBlastCol  = vec3(0.720, 0.940, 1.380);

        vec3 demonCircleCol = vec3(0.520, 0.520, 1.260);
        vec3 demonBeamCol   = vec3(0.460, 0.500, 1.260);
        vec3 demonBlastCol  = vec3(0.580, 0.680, 1.320);

        vec3 circleTint = mix(humanCircleCol, demonCircleCol, isBlack);
        vec3 beamTint   = mix(humanBeamCol, demonBeamCol, isBlack);
        vec3 blastTint  = mix(humanBlastCol, demonBlastCol, isBlack);

        vec3 primaryGlow = vec3(0.0);

        if (circlePow > 0.01) {
            vec3 toCirc = pStart - pos;
            float distCirc = length(toCirc);
            float maxR = 13.0 * scale;
            float rangeMask = 1.0 - smoothstep(maxR * 0.45, maxR, distCirc);
            if (rangeMask > 0.004) {
                vec3 lDir = toCirc / max(distCirc, 0.01);
                float rawDot = dot(surfN, lDir);
                float nDotL = max(rawDot, 0.0);
                float lambert = nDotL * 0.80 + 0.20 * smoothstep(-0.28, 0.32, rawDot);
                float rNorm = distCirc / max(3.6 * scale, 1.5);
                float atten = (1.0 / (1.0 + rNorm * rNorm * 0.80)) * rangeMask;
                primaryGlow += circleTint * (lambert * atten * circlePow * 0.88);
            }
        }

        if (beamPow > 0.01) {
            vec3 ab = pEnd - pStart;
            float abLenSq = dot(ab, ab);
            float segU = abLenSq > 1.0e-4 ? clamp(dot(pos - pStart, ab) / abLenSq, 0.0, 1.0) : 0.0;
            vec3 closestOnBeam = pStart + ab * segU;
            vec3 toBeam = closestOnBeam - pos;
            float distBeam = length(toBeam);
            float maxBeamR = 20.0 * scale;
            float rangeMask = 1.0 - smoothstep(maxBeamR * 0.42, maxBeamR, distBeam);
            if (rangeMask > 0.004) {
                vec3 lDir = toBeam / max(distBeam, 0.01);
                float rawDot = dot(surfN, lDir);
                float nDotL = max(rawDot, 0.0);
                float lambert = nDotL * 0.82 + 0.18 * smoothstep(-0.25, 0.30, rawDot);

                vec3 halfRaw = lDir - rayDir;
                float halfLen = length(halfRaw);
                float spec = 0.0;
                if (halfLen > 1.0e-5) {
                    vec3 halfVec = halfRaw / halfLen;
                    float sp1 = max(dot(surfN, halfVec), 0.0);
                    float sp2 = sp1 * sp1;
                    float sp4 = sp2 * sp2;
                    float sp8 = sp4 * sp4;
                    spec = (sp8 * sp8) * nDotL * 0.28;
                }

                float rNorm = distBeam / max(4.4 * scale, 2.0);
                float atten = (1.0 / (1.0 + pow(max(rNorm, 1.0e-4), 1.48) * 0.78)) * rangeMask;
                float nearCore = 1.0 - smoothstep(1.2 * scale, 7.5 * scale, distBeam);
                vec3 coreShiftCol = mix(beamTint, mix(vec3(0.72, 0.92, 1.32), vec3(0.66, 0.86, 1.30), isBlack), nearCore * 0.42);
                primaryGlow += coreShiftCol * ((lambert + spec) * atten * beamPow * 1.18);
            }
        }

        if (impactPow > 0.01) {
            vec3 toBlast = pBlast - pos;
            float distBlast = length(toBlast);
            float maxBlastR = 26.0 * scale;
            float rangeMask = 1.0 - smoothstep(maxBlastR * 0.45, maxBlastR, distBlast);
            if (rangeMask > 0.004) {
                vec3 lDir = toBlast / max(distBlast, 0.01);
                float rawDot = dot(surfN, lDir);
                float nDotL = max(rawDot, 0.0);
                float lambert = nDotL * 0.80 + 0.20 * smoothstep(-0.25, 0.32, rawDot);
                float rNorm = distBlast / max(5.2 * scale, 2.2);
                float atten = (1.0 / (1.0 + rNorm * rNorm * 0.75)) * rangeMask;

                float waveRing = 0.0;
                if (impactProg >= 0.0 && impactProg < 0.75) {
                    float sp = pow(max(impactProg, 1.0e-4), 0.52);
                    float waveR = (2.4 + 13.5 * sp) * scale;
                    float waveW = max(1.4, (1.1 + 1.8 * sp) * scale);
                    float wd = (distBlast - waveR) / waveW;
                    waveRing = exp(-(wd * wd)) * (1.0 - smoothstep(0.18, 0.75, impactProg)) * rangeMask;
                }

                float blastWeight = max(atten * impactPow * 1.35, waveRing * impactPow * 0.95);
                primaryGlow += blastTint * (lambert * blastWeight);
            }
        }

        totalGlow += primaryGlow * (primaryDistFactor * clamp(bloomScale, 0.25, 2.0));
    }

    // B. Auxiliary Multi-Effect Lights
    totalGlow += evalAuxPointTerrain(pos, surfN, rayDir, AuxLight0Pos, AuxLight0Col);
    totalGlow += evalAuxPointTerrain(pos, surfN, rayDir, AuxLight1Pos, AuxLight1Col);
    totalGlow += evalAuxPointTerrain(pos, surfN, rayDir, AuxLight2Pos, AuxLight2Col);
    totalGlow += evalAuxPointTerrain(pos, surfN, rayDir, AuxLight3Pos, AuxLight3Col);
    totalGlow += evalAuxSegTerrain(pos, surfN, rayDir, AuxSegStart, AuxSegEnd, AuxSegCol);

    return totalGlow * viewFade;
}

vec3 computeVolumetricAnimeBloom(
    vec3 rayDir, float sceneDist, bool isActualSky,
    vec3 pStart, float circlePow, vec3 pEnd, float beamPow, vec3 pBlast, float impactPow,
    float isBlack, float scale, float bloomScale, float fpReduce, float voidCoreR, float primaryDistFactor
) {
    float maxRayDist = isActualSky ? 240.0 : min(sceneDist + 0.65, 240.0);
    vec3 bloom = vec3(0.0);

    // A. Primary Zoltraak / Black Zoltraak / Great Zoltraak Volumetric Bloom
    if (bloomScale > 0.02 && primaryDistFactor > 0.005 && (circlePow + beamPow + impactPow) > 0.01) {
        vec3 humanHaloCol   = vec3(0.220, 0.440, 0.960);
        vec3 humanCoreHalo  = vec3(0.660, 0.900, 1.000);
        vec3 demonHaloCol   = vec3(0.300, 0.400, 0.880);
        vec3 demonCoreHalo  = vec3(0.640, 0.840, 1.000);

        vec3 outerTint = mix(humanHaloCol, demonHaloCol, isBlack);
        vec3 innerTint = mix(humanCoreHalo, demonCoreHalo, isBlack);
        vec3 primaryBloom = vec3(0.0);

        if (beamPow > 0.01) {
            vec2 segRes = raySegmentClosestDist(rayDir, maxRayDist, pStart, pEnd);
            float dBeam = segRes.x;
            float sBeam = segRes.y;

            float fpFade = mix(1.0, smoothstep(0.9, 3.2, sBeam), fpReduce);
            float tightR = 1.45 * scale;
            float wideR  = 4.20 * scale;

            float tightGlow = exp(-(dBeam * dBeam) / max(tightR * tightR, 0.15));
            float wideGlow  = exp(-dBeam / max(wideR, 0.4));

            float darkSafeMask = 1.0;
            if (isBlack > 0.5) {
                float safeCoreR = max(voidCoreR, 0.25);
                darkSafeMask = smoothstep(safeCoreR * 0.78, safeCoreR * 1.38, dBeam);
            }

            vec3 beamScatter = innerTint * (tightGlow * 0.34) + outerTint * (wideGlow * 0.28);
            primaryBloom += beamScatter * (beamPow * darkSafeMask * fpFade);
        }

        if (circlePow > 0.01) {
            float sCirc = clamp(dot(pStart, rayDir), 0.15, maxRayDist);
            float dCirc = length(rayDir * sCirc - pStart);
            float fpFade = mix(1.0, smoothstep(0.6, 2.4, sCirc) * 0.55, fpReduce);
            float cHaloR = 2.65 * scale;
            float cGlow = exp(-dCirc / max(cHaloR, 0.35)) * 0.24;
            vec3 circCol = mix(vec3(0.360, 0.820, 1.000), vec3(0.502, 0.560, 0.960), isBlack);
            primaryBloom += circCol * (cGlow * circlePow * fpFade);
        }

        if (impactPow > 0.01) {
            float sBlast = clamp(dot(pBlast, rayDir), 0.15, maxRayDist);
            float dBlast = length(rayDir * sBlast - pBlast);
            float bInnerR = 3.2 * scale;
            float bOuterR = 8.5 * scale;
            float bInner = exp(-(dBlast * dBlast) / max(bInnerR * bInnerR, 0.25));
            float bOuter = exp(-dBlast / max(bOuterR, 0.6));
            vec3 blastScatter = innerTint * (bInner * 0.42) + outerTint * (bOuter * 0.32);
            primaryBloom += blastScatter * impactPow;
        }

        bloom += primaryBloom * (clamp(bloomScale, 0.0, 2.0) * primaryDistFactor);
    }

    // B. Multi-Effect Volumetric Bloom
    bloom += evalAuxPointBloom(rayDir, maxRayDist, AuxLight0Pos, AuxLight0Col);
    bloom += evalAuxPointBloom(rayDir, maxRayDist, AuxLight1Pos, AuxLight1Col);
    bloom += evalAuxPointBloom(rayDir, maxRayDist, AuxLight2Pos, AuxLight2Col);
    bloom += evalAuxPointBloom(rayDir, maxRayDist, AuxLight3Pos, AuxLight3Col);
    bloom += evalAuxSegBloom(rayDir, maxRayDist, AuxSegStart, AuxSegEnd, AuxSegCol);

    return bloom;
}

void main() {
    vec3 rawScene = texture(SceneSampler, vUv).rgb;
    vec3 color = rawScene;

    float circlePow = max(BeamStart.w, 0.0);
    float beamPow   = max(BeamEnd.w, 0.0);
    float impactPow = max(BlastPoint.w, 0.0);
    float isBlackLight = step(0.5, LightStyle.x);
    float scale = max(LightStyle.y, 0.5);
    float bloomScale = clamp(LightStyle.z, 0.0, 2.0);
    float worldGlowFlag = LightStyle.w;
    float impactProg = LightTiming.x;
    float fpReduce = clamp(LightTiming.y, 0.0, 1.0);
    float voidCoreR = max(LightTiming.z, 0.15);
    float distFactor = clamp(LightTiming.w, 0.0, 1.0);

    float anyAux = max(max(AuxLight0Pos.w, AuxLight1Pos.w), max(max(AuxLight2Pos.w, AuxLight3Pos.w), AuxSegStart.w));
    bool hasAnyLight = ((circlePow + beamPow + impactPow) > 0.01 && distFactor > 0.005) || (anyAux > 0.05);
    bool enableTerrainLight = (worldGlowFlag > 0.5);
    bool enableVolumetricBloom = (worldGlowFlag > -0.5) && (worldGlowFlag < 1.5);

    // Uniform-guarded single-pass InverseProjectionMat reconstruction (supports Reverse-Z & Forward-Z, Vulkan [0,1] & OpenGL [-1,1])
    if (hasAnyLight && (enableTerrainLight || enableVolumetricBloom)) {
        float rawDepth = texture(DepthSampler, vUv).r;
        bool isBadDepth = isnan(rawDepth) || isinf(rawDepth);
        bool isSkyDepth = !isBadDepth && (rawDepth <= SKY_DEPTH_MIN || rawDepth >= SKY_DEPTH_MAX);
        #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
        float sampleZ = rawDepth;
        #else
        float sampleZ = rawDepth * 2.0 - 1.0;
        #endif
        if (isBadDepth || isSkyDepth) {
            sampleZ = 1.0;
        }

        vec4 sClip = vec4(vUv * 2.0 - 1.0, sampleZ, 1.0);
        vec4 sEye = InverseProjectionMat * sClip;
        bool validEyeW = abs(sEye.w) >= 1.0e-6;
        float safeEyeW = validEyeW ? sEye.w : 1.0;
        vec3 eyeDiv = sEye.xyz / safeEyeW;
        float eyeDivLen = length(eyeDiv);
        vec3 rayDir = eyeDivLen > 1.0e-6 ? (eyeDiv / eyeDivLen) : vec3(0.0, 0.0, -1.0);

        float sceneDist = 0.05;
        if (isSkyDepth) {
            sceneDist = 1.0e9;
        } else if (!isBadDepth && validEyeW && eyeDiv.z < 0.0) {
            sceneDist = eyeDivLen;
        }
        bool isActualSky = (sceneDist >= 360.0);

        // 1. Dynamic 3D World Terrain Lighting across ALL active spells/bosses/seals
        if (enableTerrainLight) {
            vec3 scenePos = rayDir * min(sceneDist, 240.0);
            vec3 sceneDx = dFdx(scenePos);
            vec3 sceneDy = dFdy(scenePos);
            if (validEyeW) {
                vec3 terrainGlow = computeZoltraakTerrainLight(
                    rayDir, scenePos, sceneDx, sceneDy, sceneDist, isActualSky,
                    BeamStart.xyz, circlePow, BeamEnd.xyz, beamPow, BlastPoint.xyz, impactPow,
                    isBlackLight, scale, bloomScale, impactProg, distFactor
                );
                color = applySoftTerrainLight(color, terrainGlow);
            }
        }

        // 2. Depth-Aware Volumetric Anime HDR Bloom & Atmospheric Light Wrap
        if (validEyeW && enableVolumetricBloom) {
            vec3 animeBloom = computeVolumetricAnimeBloom(
                rayDir, sceneDist, isActualSky,
                BeamStart.xyz, circlePow, BeamEnd.xyz, beamPow, BlastPoint.xyz, impactPow,
                isBlackLight, scale, bloomScale, fpReduce, voidCoreR, distFactor
            );
            vec3 compressed = animeBloom / (vec3(1.0) + animeBloom * 0.55);
            color = clamp(color + compressed * (vec3(1.0) - color * 0.45), vec3(0.0), vec3(1.0));
        }
    }

    // 3. 2-Frame High-Contrast B&W Sakuga Impact Frame Snap with Radial Speedlines
    float phase = clamp(ImpactParams.x, 0.0, 1.0);
    float strength = clamp(ImpactParams.y, 0.0, 1.0);
    float isBlackImpact = step(0.5, ImpactParams.z);
    float seed = ImpactParams.w;

    if (strength > 0.004 && phase > 0.0 && phase < 0.999) {
        float lumaScene = dot(rawScene, vec3(0.299, 0.587, 0.114));
        float edge = clamp(length(vec2(dFdx(lumaScene), dFdy(lumaScene))) * 10.5, 0.0, 1.0);
        float luma = dot(color, vec3(0.299, 0.587, 0.114));
        float inFront = clamp(ImpactScreen.z, 0.0, 1.0);
        float aspect = max(ImpactScreen.w, 0.25);
        vec2 centerUv = mix(vec2(0.5, 0.5), ImpactScreen.xy, inFront);

        vec2 toCore = (vUv - centerUv) * vec2(aspect, 1.0);
        float radCore = length(toCore);
        float ang = 0.0;
        if (dot(toCore, toCore) > 1.0e-8) {
            ang = atan(toCore.y, toCore.x);
        }

        float frameFlip = step(0.52, phase);
        float rayShift = seed * 1.37 + frameFlip * 2.41;
        float r1 = max(0.0, 0.5 + 0.5 * sin(ang * 32.0 + rayShift));
        float r2 = max(0.0, 0.5 + 0.5 * sin(ang * 17.0 - rayShift * 1.4 + 0.8));
        float r1p = r1 * r1;
        float r2p = r2 * r2;
        float speedLines = (r1p * r1p * 0.68 + r2p * r2p * 0.42) * smoothstep(0.14, 0.88, radCore);

        float coreBlast = exp(-radCore * 2.8) * (0.45 + 0.55 * inFront);
        float vigOuter = smoothstep(0.32, 1.18, radCore);

        float threshBase = luma + coreBlast * 0.62 + speedLines * 0.34 - edge * 0.36 - vigOuter * 0.14;
        float bw1 = smoothstep(0.34, 0.46, threshBase);
        float rim1 = clamp(bw1 * (1.0 - bw1) * 4.0 + edge * 0.55, 0.0, 1.0);

        vec3 humanInk = vec3(0.015, 0.022, 0.055);
        vec3 humanWhite = vec3(1.000, 1.000, 1.000);
        vec3 humanAccent = vec3(0.350, 0.720, 1.000);
        vec3 frame1Human = mix(humanInk, humanWhite, bw1) + humanAccent * (rim1 * 0.32);

        float demonField = (1.0 - luma) + speedLines * 0.30 - coreBlast * 0.72 + edge * 0.32;
        float bwDemon1 = smoothstep(0.36, 0.50, demonField);
        float rimDemon1 = clamp(bwDemon1 * (1.0 - bwDemon1) * 4.0 + edge * 0.55, 0.0, 1.0);
        vec3 demonInk = vec3(0.012, 0.010, 0.028);
        vec3 demonFlash = vec3(0.945, 0.975, 1.000);
        vec3 demonAccent = vec3(0.502, 0.520, 0.960);
        vec3 frame1Demon = mix(demonInk, demonFlash, bwDemon1) + demonAccent * (rimDemon1 * 0.38);

        vec3 beat1Col = mix(frame1Human, frame1Demon, isBlackImpact);

        float bw2Human = smoothstep(0.42, 0.58, (1.0 - luma) * 0.55 + coreBlast * 0.85 + speedLines * 0.24);
        vec3 beat2Human = mix(humanInk, vec3(0.92, 0.97, 1.00), bw2Human);
        float bw2Demon = smoothstep(0.38, 0.54, luma * 0.75 + coreBlast * 0.65 + speedLines * 0.28);
        vec3 beat2Demon = mix(demonInk, vec3(0.82, 0.92, 1.00), bw2Demon);
        vec3 beat2Col = mix(beat2Human, beat2Demon, isBlackImpact);

        float env1 = smoothstep(0.0, 0.08, phase) * (1.0 - smoothstep(0.46, 0.56, phase));
        float env2 = smoothstep(0.48, 0.56, phase) * (1.0 - smoothstep(0.70, 1.00, phase));

        color = mix(color, beat1Col, clamp(env1 * strength * 0.86, 0.0, 0.86));
        color = mix(color, beat2Col, clamp(env2 * strength * 0.58, 0.0, 0.60));
    }

    fragColor = vec4(clamp(color, vec3(0.0), vec3(1.0)), 1.0);
}
