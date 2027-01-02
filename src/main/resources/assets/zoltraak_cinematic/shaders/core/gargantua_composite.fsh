#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Pass 4: Analytic World Lensing, Anamorphic Flares & Filmic Tonemapping

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D HdrSampler;
uniform sampler2D BloomSampler;

layout(std140) uniform GargantuaCompositeParams {
    mat4 InverseProjectionMat;
    vec4 HoleCentre;
    vec4 SpinAxis;
    vec4 HoleState;
    vec4 DiskShape;
    vec4 DiskU;
};

layout(location = 0) in vec2 vUv;
layout(location = 0) out vec4 fragColor;

const float SKY_DEPTH_MIN = 1.0e-6;
const float SKY_DEPTH_MAX = 0.99995;

vec3 saturateVec3(vec3 x) {
    return clamp(x, vec3(0.0), vec3(1.0));
}

// Standard uniform cubic B-spline basis weights
vec4 cubic(float x) {
    float x2 = x * x;
    float x3 = x2 * x;
    vec4 w;
    w.x =   -x3 + 3.0 * x2 - 3.0 * x + 1.0;
    w.y =  3.0 * x3 - 6.0 * x2       + 4.0;
    w.z = -3.0 * x3 + 3.0 * x2 + 3.0 * x + 1.0;
    w.w =  x3;
    return w / 6.0;
}

vec3 bicubicBloom(sampler2D tex, vec2 coord) {
    vec2 res = vec2(textureSize(tex, 0));
    vec2 invRes = 1.0 / max(res, vec2(1.0));
    coord = clamp(coord, 0.001, 0.999) * res - 0.5;

    float fx = fract(coord.x);
    float fy = fract(coord.y);
    coord.x -= fx;
    coord.y -= fy;

    vec4 xcubic = cubic(fx);
    vec4 ycubic = cubic(fy);

    vec4 c = vec4(coord.x - 0.5, coord.x + 1.5, coord.y - 0.5, coord.y + 1.5);
    vec4 s = vec4(xcubic.x + xcubic.y, xcubic.z + xcubic.w, ycubic.x + ycubic.y, ycubic.z + ycubic.w);
    vec4 offset = c + vec4(xcubic.y, xcubic.w, ycubic.y, ycubic.w) / max(s, vec4(1.0e-5));

    vec3 sample0 = texture(tex, clamp(vec2(offset.x, offset.z) * invRes, 0.0005, 0.9995)).rgb;
    vec3 sample1 = texture(tex, clamp(vec2(offset.y, offset.z) * invRes, 0.0005, 0.9995)).rgb;
    vec3 sample2 = texture(tex, clamp(vec2(offset.x, offset.w) * invRes, 0.0005, 0.9995)).rgb;
    vec3 sample3 = texture(tex, clamp(vec2(offset.y, offset.w) * invRes, 0.0005, 0.9995)).rgb;

    float sx = s.x / max(s.x + s.y, 1.0e-5);
    float sy = s.z / max(s.z + s.w, 1.0e-5);

    return mix(mix(sample3, sample2, sx), mix(sample1, sample0, sx), sy);
}

vec3 computeWorldTerrainGlow(
    vec3 rayDir, float sceneDistance, bool isActualSky, vec3 centre, vec3 axis,
    float rg, float uScale, float openFactor, float crit, float blastProg, bool isBlasting, float sedov, float diskBrightness
) {
    vec3 pos = rayDir * min(sceneDistance, 300.0);
    vec3 dX = dFdx(pos);
    vec3 dY = dFdy(pos);
    if (dot(dX, dX) > 225.0 || dot(dY, dY) > 225.0) {
        return vec3(0.0);
    }
    vec3 grad = cross(dX, dY);
    float gradLen = length(grad);
    if (isActualSky || sceneDistance >= 210.0 || gradLen <= 1.0e-6) {
        return vec3(0.0);
    }

    vec3 toHole = centre - pos;
    float dist = length(toHole);
    if (!isBlasting && dist >= 100.0) {
        return vec3(0.0);
    }

    vec3 surfN = grad / gradLen;
    if (dot(surfN, rayDir) > 0.0) {
        surfN = -surfN;
    }

    vec3 lightDir = toHole / max(dist, 0.01);

    // Point-Light Lambert: directional cosine shading so surfaces facing away stay naturally shadowed
    float rawDot = dot(surfN, lightDir);
    float nDotL = max(rawDot, 0.0);
    float lambert = pow(max(nDotL, 1.0e-4), 1.05) * step(1.0e-4, nDotL) * 0.94 + 0.06 * smoothstep(-0.15, 0.25, rawDot);

    vec3 halfRaw = lightDir - rayDir;
    float halfLen = length(halfRaw);
    float spec = 0.0;
    if (halfLen > 1.0e-5) {
        vec3 halfVec = halfRaw / halfLen;
        float nDotH = max(dot(surfN, halfVec), 0.0);
        spec = pow(max(nDotH, 1.0e-4), 28.0) * step(1.0e-4, nDotH) * nDotL * 0.28;
    }

    float eqAlign = 1.0 - abs(dot(lightDir, axis));
    vec3 diskCoreGold = vec3(1.12, 0.86, 0.58);
    vec3 outerFieryAmber = vec3(1.15, 0.62, 0.30);
    vec3 tint = mix(outerFieryAmber, diskCoreGold, smoothstep(0.25, 0.85, eqAlign));

    // 100-block physical point-light falloff
    float rangeMask = 1.0 - smoothstep(68.0, 100.0, dist);
    float rNorm = dist / max(rg * 6.5, 3.0);
    float atten = (1.0 / (1.0 + rNorm * rNorm * 1.15)) * rangeMask * (1.0 - smoothstep(65.0, 210.0, sceneDistance));

    if (isBlasting) {
        float blastRange = 1.0 - smoothstep(85.0, 125.0, dist);
        float waveWorldR = max((0.42 + 12.2 * sedov) * uScale, rg * 1.0);
        float ringWidth = mix(2.2, 6.8, sedov);
        float waveDiff = (dist - waveWorldR) / max(ringWidth, 1.0);
        float waveRing = exp(-(waveDiff * waveDiff)) * blastRange;
        float shockDecay = 1.0 - smoothstep(0.36, 0.80, blastProg);
        vec3 shockTint = mix(vec3(1.42, 1.16, 0.80), vec3(1.28, 0.54, 0.22), smoothstep(0.10, 0.68, blastProg));
        tint = mix(tint, shockTint, clamp(waveRing * 0.85 + 0.35, 0.0, 1.0));
        float blastPower = openFactor * (0.65 + 1.35 * waveRing * shockDecay) * shockDecay * diskBrightness;
        return tint * ((lambert * 0.68 + spec) * max(atten * (1.0 - smoothstep(0.0, 0.72, blastProg)), waveRing * 0.65) * blastPower);
    }

    float power = openFactor * (1.0 + crit * 0.55) * diskBrightness;
    return tint * ((lambert * 0.68 + spec) * atten * power);
}

// Soft tonemapped linear light integration prevents post-tonemap yellow clipping on bright blocks
vec3 applySoftTerrainLight(vec3 baseSrgb, vec3 glow) {
    if (dot(glow, glow) <= 1.0e-7) {
        return baseSrgb;
    }
    vec3 baseLin = pow(max(baseSrgb, vec3(1.0e-4)), vec3(2.2)) * step(vec3(1.0e-4), baseSrgb);
    vec3 litAlbedo = baseLin * (vec3(1.0) + glow * 1.85) + glow * (0.045 + 0.12 * baseLin);
    vec3 delta = max(litAlbedo - baseLin, vec3(0.0));
    vec3 compressedDelta = delta / (vec3(1.0) + delta * 0.85);
    vec3 outLin = baseLin + compressedDelta * (vec3(1.0) - baseLin * 0.38);
    return clamp(pow(max(outLin, vec3(1.0e-4)), vec3(1.0 / 2.2)) * step(vec3(1.0e-4), outLin), vec3(0.0), vec3(1.0));
}

void main() {
    float rg = max(HoleCentre.w, 0.0001);
    vec3 sceneColour = texture(SceneSampler, vUv).rgb;

    float openFactor = clamp(HoleState.x, 0.0, 1.0);
    if (openFactor <= 0.0005) {
        fragColor = vec4(sceneColour, 1.0);
        return;
    }

    vec4 clip = vec4(vUv * 2.0 - 1.0, 1.0, 1.0);
    vec4 eye = InverseProjectionMat * clip;
    if (abs(eye.w) < 1.0e-6) {
        fragColor = vec4(sceneColour, 1.0);
        return;
    }

    vec3 rayDir = normalize(eye.xyz / eye.w);

    vec3 centre = HoleCentre.xyz;
    float holeDistance = length(centre);
    float along = dot(centre, rayDir);
    vec3 impactVec = rayDir * along - centre;
    float impact = length(impactVec);

    bool isBlasting = (HoleState.y > 1.002);
    float blastProg = isBlasting ? clamp((HoleState.y - 1.005) / 0.995, 0.0, 1.0) : 0.0;
    float crit = isBlasting ? 1.0 : clamp(HoleState.y, 0.0, 1.0);
    float sedov = isBlasting ? pow(max(blastProg, 1.0e-4), 0.54) : 0.0;
    float vignetteCrit = clamp(HoleState.z, 0.0, 1.0);
    float swallowed = clamp(HoleState.w, 0.0, 10.0);

    // Universal Reverse-Z (sky <= 1e-6) & Forward-Z (sky >= 0.99995) + Vulkan [0,1] / OpenGL [-1,1] depth reconstruction
    float depth = texture(DepthSampler, vUv).r;
    float sceneDistance = 1.0e9;
    bool isActualSky = (depth <= SKY_DEPTH_MIN || depth >= SKY_DEPTH_MAX);
    if (!isActualSky) {
        if (isnan(depth) || isinf(depth)) {
            sceneDistance = 0.05;
        } else {
            float clampedDepth = clamp(depth, SKY_DEPTH_MIN, SKY_DEPTH_MAX);
            #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
            float sceneClipZ = clampedDepth;
            #else
            float sceneClipZ = clampedDepth * 2.0 - 1.0;
            #endif
            vec4 sceneClip = vec4(vUv * 2.0 - 1.0, sceneClipZ, 1.0);
            vec4 sceneEye = InverseProjectionMat * sceneClip;
            if (abs(sceneEye.w) > 1.0e-6 && (sceneEye.z / sceneEye.w) < 0.0) {
                sceneDistance = length(sceneEye.xyz / sceneEye.w);
                if (sceneDistance >= 350.0) {
                    isActualSky = true;
                }
            } else {
                sceneDistance = 0.05;
            }
        }
    }
    float uScale = max(rg * 1.65, 0.05);
    float impactR = impact / uScale;

    vec3 axis = normalize(SpinAxis.xyz + DiskU.xyz * 1.0e-6);
    float lensMult = (SpinAxis.w >= 0.05) ? 1.0 : 0.0;
    float aberrationMode = SpinAxis.w;

    float worldGlowFlag = DiskShape.x;
    float diskSizeCfg = DiskShape.y;
    float lensFlareFlag = DiskShape.z;
    float diskBrightness = clamp(DiskShape.w, 0.0, 2.0);
    float cinematicWeight = clamp(DiskU.w, 0.0, 1.0);

    vec3 rawScene = sceneColour;
    vec3 terrainGlow = vec3(0.0);
    if (worldGlowFlag > 0.5) {
        terrainGlow = computeWorldTerrainGlow(
            rayDir, sceneDistance, isActualSky, centre, axis, rg, uScale, openFactor, crit, blastProg, isBlasting, sedov, diskBrightness
        );
    }

    float massScale = 1.0 + min(swallowed * 0.014, 0.22);
    bool isOpening = (!isBlasting && openFactor < 0.999);
    float openGrowth = isBlasting ? openFactor : smoothstep(0.0, 0.88, openFactor);
    float minScale = isBlasting ? 0.35 : 0.16;
    float baseScale = mix(minScale, 1.0, openGrowth) * massScale;
    float riftT = isOpening ? clamp(openFactor / 0.38, 0.0, 1.0) : 0.0;
    float riftPinch = isOpening ? (sin(riftT * 3.14159265) * (1.0 - smoothstep(0.34, 0.52, openFactor))) : 0.0;
    float discScale = clamp(diskSizeCfg / 22.0, 0.45, 1.80) * baseScale;
    float horizonR = 0.48 * baseScale;
    float photonR = 0.72 * baseScale;
    float boundRadius = max(7.5, 6.2 * discScale + 1.5);
    float shockR = 0.42 * baseScale + 12.2 * sedov;
    float holeDistUnits = holeDistance / uScale;

    float bloomBound = boundRadius * 2.4;
    if (!isBlasting) {
        if (holeDistUnits > bloomBound && (along <= 0.0 || impactR >= bloomBound)) {
            vec3 outCol = (worldGlowFlag > 0.5) ? applySoftTerrainLight(rawScene, terrainGlow) : rawScene;
            if (vignetteCrit > 0.01) {
                float vigDist = smoothstep(0.45, 1.38, length(vUv * 2.0 - 1.0));
                outCol *= (1.0 - 0.34 * vignetteCrit * vignetteCrit * vigDist);
            }
            fragColor = vec4(outCol, 1.0);
            return;
        }

        bool foregroundOccluded = (!isActualSky && along > 0.0 && holeDistUnits > boundRadius && sceneDistance < (along - boundRadius * uScale));
        if (foregroundOccluded) {
            vec3 outCol = (worldGlowFlag > 0.5) ? applySoftTerrainLight(rawScene, terrainGlow) : rawScene;
            if (vignetteCrit > 0.01) {
                float vigDist = smoothstep(0.45, 1.38, length(vUv * 2.0 - 1.0));
                outCol *= (1.0 - 0.34 * vignetteCrit * vignetteCrit * vigDist);
            }
            fragColor = vec4(outCol, 1.0);
            return;
        }
    } else if (blastProg >= 0.045) {
        float jetStretchCull = pow(max(clamp(blastProg / 0.20, 0.0, 1.0), 1.0e-4), 0.42);
        float jetCullBound = (blastProg < 0.62) ? (mix(2.5, 24.0, jetStretchCull) * baseScale + 3.0) : 0.0;
        float blastCullBound = max(max(bloomBound, jetCullBound), shockR * 1.32 + max(4.5, 0.14 * holeDistUnits));
        if (holeDistUnits > blastCullBound) {
            bool outOfBlast = (along <= 0.0 || impactR >= blastCullBound * 1.15);
            bool occludedInFront = (!isActualSky && along > 0.0 && sceneDistance < (along - blastCullBound * uScale));
            if (outOfBlast || occludedInFront) {
                vec3 outCol = (worldGlowFlag > 0.5) ? applySoftTerrainLight(rawScene, terrainGlow) : rawScene;
                if (vignetteCrit > 0.01) {
                    float vigDist = smoothstep(0.45, 1.38, length(vUv * 2.0 - 1.0));
                    outCol *= (1.0 - 0.34 * vignetteCrit * vignetteCrit * vigDist);
                }
                fragColor = vec4(outCol, 1.0);
                return;
            }
        }
    }

    vec4 hdrSample = texture(HdrSampler, vUv);
    vec3 hdrColor = hdrSample.rgb;
    float transmittance = clamp(hdrSample.a, 0.0, 1.0);

    // Analytic Schwarzschild gravitational lensing + Relativistic gravity-snap shockwave distortion
    float lensFrontFade = smoothstep(-0.25 * boundRadius, 0.35 * boundRadius, along / uScale);
    float edgeFade = (1.0 - smoothstep(boundRadius * 0.24, boundRadius * 0.96, impactR)) * lensFrontFade;
    float rSafe = max(impactR, photonR * 0.92);
    float vacuumFreeze = isBlasting ? 0.0 : smoothstep(0.86, 1.0, crit);
    float gravWeight = isBlasting ? (1.0 - smoothstep(0.0, 0.14, blastProg)) * 1.45 : (1.0 + 0.55 * crit * crit + 0.75 * vacuumFreeze);
    float bendAngle = (1.35 * horizonR / (rSafe * rSafe + 0.08)
                     + 0.48 * (horizonR * horizonR) / max(rSafe * rSafe * rSafe, 0.02))
                     * edgeFade * openFactor * lensMult * gravWeight;
    vec3 radialUnit = (impact > 1.0e-5) ? (impactVec / impact) : vec3(1.0, 0.0, 0.0);
    vec3 lensedRaw = rayDir - radialUnit * bendAngle;
    float lensedRawLen = length(lensedRaw);
    vec3 lensedD = rayDir;
    if (lensedRawLen > 1.0e-5) {
        lensedD = lensedRaw / lensedRawLen;
    }

    float aspect = abs(InverseProjectionMat[0][0]) / max(abs(InverseProjectionMat[1][1]), 1.0e-5);
    vec2 lensScale = vec2(1.0 / max(aspect, 0.1), 1.0);
    float volumeRadius = isBlasting ? shockR : boundRadius;
    bool hitTerrainInVolume = !isActualSky && sceneDistance < along + volumeRadius * uScale;
    float frontLimit = isBlasting ? along : holeDistance;

    vec3 lensedBg;
    if (hitTerrainInVolume && sceneDistance < frontLimit) {
        lensedBg = (worldGlowFlag > 0.5) ? applySoftTerrainLight(rawScene, terrainGlow) : rawScene;
    } else {
        float warpStrength = hitTerrainInVolume ? 0.014 : 0.026;
        vec2 lensOffset = (lensedD.xy - rayDir.xy) * lensScale * (warpStrength * openFactor * lensMult);

        if (riftPinch > 0.001 && along > 0.0) {
            float riftR = mix(0.35, 2.1, riftT) * massScale;
            float riftWidth = max(mix(0.45, 1.25, riftT) * massScale, 0.25);
            float riftDelta = (impactR - riftR) / riftWidth;
            float pinchPull = exp(-(riftDelta * riftDelta) * 1.35) * riftPinch * lensMult;
            lensOffset += radialUnit.xy * lensScale * (pinchPull * 0.036);
        }

        if (isBlasting && along > 0.0) {
            float waveWidth = mix(0.32, 1.65, sedov);
            float waveDelta = (impactR - shockR) / max(waveWidth, 0.16);
            float waveEnv = smoothstep(0.005, 0.04, blastProg) * (1.0 - smoothstep(0.30, 0.80, blastProg));
            float gravWave = -waveDelta * exp(-waveDelta * waveDelta * 1.45) * waveEnv * openFactor * lensMult;
            lensOffset += radialUnit.xy * lensScale * (gravWave * 0.042);
        }

        vec2 warpedUv = clamp(vUv + lensOffset, 0.001, 0.999);

        float sampleDepth = texture(DepthSampler, warpedUv).r;
        bool sampleIsSky = (sampleDepth <= SKY_DEPTH_MIN || sampleDepth >= SKY_DEPTH_MAX);
        if (!sampleIsSky && !isnan(sampleDepth) && !isinf(sampleDepth)) {
            #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
            float sampleClipZ = sampleDepth;
            #else
            float sampleClipZ = sampleDepth * 2.0 - 1.0;
            #endif
            vec4 sClip = vec4(warpedUv * 2.0 - 1.0, sampleClipZ, 1.0);
            vec4 sEye = InverseProjectionMat * sClip;
            if (abs(sEye.w) > 1.0e-6 && length(sEye.xyz / sEye.w) < max(holeDistance - boundRadius * uScale * 0.5, 2.0)) {
                warpedUv = vUv;
                lensOffset = vec2(0.0);
            }
        }

        vec3 bg;
        bool hasLensWarp = dot(lensOffset, lensOffset) > 1.0e-12;
        bool useBlastDispersion = isBlasting && dot(lensOffset, lensOffset) > 1.0e-7;
        bool useRiftDispersion = (riftPinch > 0.04) && dot(lensOffset, lensOffset) > 1.0e-7;
        if ((aberrationMode > 1.5 || useBlastDispersion || useRiftDispersion) && hasLensWarp) {
            bg.r = texture(SceneSampler, clamp(vUv + lensOffset * 0.88, 0.001, 0.999)).r;
            bg.g = texture(SceneSampler, warpedUv).g;
            bg.b = texture(SceneSampler, clamp(vUv + lensOffset * 1.12, 0.001, 0.999)).b;
        } else if (hasLensWarp) {
            bg = texture(SceneSampler, warpedUv).rgb;
        } else {
            bg = rawScene;
        }

        if (worldGlowFlag > 0.5) {
            bg = applySoftTerrainLight(bg, terrainGlow);
        }
        lensedBg = bg;
    }

    vec3 behindEffect = lensedBg * transmittance;

    // Reconstruct multi-octave bloom via B-spline bicubic filter
    vec3 bloom = bicubicBloom(BloomSampler, vUv);

    // Protect bare event horizon shadow interior while alive, then lift mask seamlessly at core annihilation
    float shadowMaskAlive = isBlasting ? (1.0 - smoothstep(0.0, 0.055, blastProg)) : 1.0;
    float hdrPeak = max(hdrColor.r, max(hdrColor.g, hdrColor.b));
    float bareShadowMask = clamp(1.0 - transmittance, 0.0, 1.0) * (1.0 - smoothstep(0.002, 0.06, hdrPeak)) * shadowMaskAlive;
    float shadowRim = smoothstep(0.20 * baseScale, 0.92 * baseScale, impactR);
    bloom *= mix(1.0, shadowRim * shadowRim * 0.22, bareShadowMask);

    // Screen-projected equatorial major axis perpendicular to spin axis
    vec2 eq2D = vec2(axis.y, -axis.x);
    float eqLen = length(eq2D);
    vec2 diskDir2D = vec2(1.0, 0.0);
    if (eqLen > 1.0e-4) {
        diskDir2D = eq2D / eqLen;
    }

    // Depth occlusion gate for analytic singularity-plane overlays
    bool singularityVisible = isActualSky || (sceneDistance >= (along - 0.25 * baseScale * uScale));

    // Optional anamorphic equatorial flare streak outside the shadow
    if (lensFlareFlag > 0.5 && along > 0.0 && singularityVisible) {
        vec2 relVec = (impactVec.xy / max(uScale, 0.05));
        float alongDisk = abs(dot(relVec, diskDir2D));
        float perpDisk = abs(dot(relVec, vec2(-diskDir2D.y, diskDir2D.x)));
        float blastOuterBlend = isBlasting ? smoothstep(0.0, 0.04, blastProg) : 0.0;
        float outerOnly = mix(smoothstep(0.85 * baseScale, 1.35 * baseScale, impactR), 1.0, blastOuterBlend);
        float flareScale = 1.0 + 0.35 * crit;
        if (isBlasting) {
            float fProg = blastProg / 0.14;
            flareScale = 1.65 * exp(-(fProg * fProg)) * (1.0 - smoothstep(0.18, 0.45, blastProg));
        }
        float flareExtend = isBlasting ? max(discScale, shockR * 0.38) : discScale;
        float streakProfile = exp(-perpDisk * 6.5 / max(baseScale, 0.5)) * exp(-alongDisk * 0.55 / max(flareExtend, 0.5)) * outerOnly;
        bloom += vec3(1.25, 0.96, 0.68) * (streakProfile * 0.35 * flareScale * openFactor * diskBrightness * (1.0 + 0.35 * cinematicWeight));
    }

    // Act 1 Opening Spacetime Rift Pinch
    if (riftPinch > 0.001 && along > 0.0 && singularityVisible) {
        float riftRingR = mix(0.18, 1.55, pow(max(riftT, 1.0e-4), 0.72)) * massScale;
        float riftRingW = max(mix(0.14, 0.38, riftT) * massScale, 0.08);
        float riftRingDiff = (impactR - riftRingR) / riftRingW;
        float riftRing = exp(-(riftRingDiff * riftRingDiff) * 2.2);
        float pinpointSpan = max(mix(0.08, 0.55, riftT) * massScale * massScale, 0.05);
        float pinpoint = exp(-(impactR * impactR) / pinpointSpan) * (1.0 - smoothstep(0.35, 0.85, riftT));
        vec2 slitDir = diskDir2D;
        vec2 rel2D = impactVec.xy / max(uScale, 0.05);
        float slitAlong = abs(dot(rel2D, slitDir));
        float slitPerp = abs(dot(rel2D, vec2(-slitDir.y, slitDir.x)));
        float slitStreak = exp(-slitPerp * 11.0 / max(massScale, 0.5)) * exp(-slitAlong * 1.15 / max(mix(0.45, 2.2, riftT), 0.25));
        vec3 riftTint = mix(vec3(0.80, 1.06, 1.65), vec3(1.55, 1.16, 0.72), smoothstep(0.18, 0.85, riftT));
        bloom += riftTint * ((riftRing * 1.45 + pinpoint * 2.10 + slitStreak * 1.05) * riftPinch * max(diskBrightness, 0.35) * 3.10);
    }

    // Filmic tone mapping & warm channel color grading pipeline
    vec3 color = (hdrColor + bloom * 0.075) * 2.0;

    // Power-Reinhard (p = 1.5)
    color = pow(max(color, vec3(1.0e-4)), vec3(1.5)) * step(vec3(1.0e-4), color);
    color = color / (vec3(1.0) + color);
    color = pow(max(color, vec3(1.0e-4)), vec3(1.0 / 1.5)) * step(vec3(1.0e-4), color);

    // Hermite S-curve contrast
    color = mix(color, color * color * (3.0 - 2.0 * color), vec3(1.0));

    // Highlight-preserving warm channel grading
    float preGradeLuma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    vec3 gradePow = mix(vec3(1.02, 1.12, 1.28), vec3(1.00, 1.03, 1.06), smoothstep(0.42, 0.90, preGradeLuma));
    color = pow(max(color, vec3(1.0e-4)), gradePow) * step(vec3(1.0e-4), color);
    vec3 preLift = saturateVec3(color * 1.02);

    // Smooth filmic gamma lift
    vec3 lifted = pow(max(preLift, vec3(1.0e-4)), vec3(0.55));
    float peakPre = max(preLift.r, max(preLift.g, preLift.b));
    float boundaryFeather = 1.0 - smoothstep(boundRadius * 0.95, boundRadius * 2.25, impactR);
    float insideVolumeLift = 1.0 - smoothstep(boundRadius * 0.85, boundRadius * 1.15, holeDistUnits);
    boundaryFeather = max(boundaryFeather, insideVolumeLift);
    if (isBlasting) {
        boundaryFeather = mix(boundaryFeather, 1.0, smoothstep(0.0, 0.03, blastProg));
    }
    float toeMask = smoothstep(0.0005, 0.045, peakPre);
    vec3 gradedHole = mix(preLift, lifted, toeMask) * smoothstep(0.0, 0.0012, peakPre) * boundaryFeather;

    float holePresence = clamp(max(gradedHole.r, max(gradedHole.g, gradedHole.b)), 0.0, 1.0);
    vec3 composite = behindEffect * (1.0 - holePresence * 0.85) + gradedHole;

    // Act 4 brief 4-frame Sakuga Blue-White Impact Snap
    if (isBlasting && blastProg < 0.038 && singularityVisible) {
        float impT = clamp(blastProg / 0.038, 0.0, 1.0);
        float impEnv = sin(impT * 3.14159265) * pow(max(1.0 - impT, 1.0e-4), 0.65);
        float impR = impactR / 1.55;
        float radialGlint = 0.05;
        if (along > 0.0) {
            radialGlint = exp(-(impR * impR));
        }
        float impLuma = dot(composite, vec3(0.2126, 0.7152, 0.0722));
        vec3 sakugaTint = mix(vec3(0.06, 0.10, 0.18), vec3(0.95, 1.02, 1.18), smoothstep(0.18, 0.72, impLuma));
        composite = mix(composite, sakugaTint, impEnv * 0.42 * (0.35 + 0.65 * radialGlint));
        composite = composite * (1.0 + impEnv * 0.28) + vec3(0.55, 0.72, 1.05) * (impEnv * radialGlint * 0.42);
    }

    composite = clamp(composite, vec3(0.0), vec3(1.0));

    vec3 finalOut = composite;
    if (openFactor < 0.9999) {
        vec3 finalScene = (worldGlowFlag > 0.5) ? applySoftTerrainLight(rawScene, terrainGlow) : rawScene;
        float revealWeight = openFactor;
        if (!isBlasting) {
            float coreEmergence = 1.0 - smoothstep(0.35 * massScale, boundRadius * 1.15, impactR);
            float rapidReveal = smoothstep(0.0, 0.32, openFactor);
            revealWeight = mix(smoothstep(0.0, 0.72, openFactor), rapidReveal, coreEmergence);
        }
        finalOut = mix(finalScene, composite, clamp(revealWeight, 0.0, 1.0));
    }

    // Act 3 optical periphery compression + final 5-tick Vacuum Freeze inhale
    if (vignetteCrit > 0.01) {
        float vigDist = smoothstep(0.45, 1.38, length(vUv * 2.0 - 1.0));
        float vigVacuum = smoothstep(0.86, 1.0, vignetteCrit);
        float vigStrength = 0.34 * vignetteCrit * vignetteCrit + 0.24 * vigVacuum;
        finalOut *= (1.0 - clamp(vigStrength, 0.0, 0.58) * vigDist);
    }

    fragColor = vec4(clamp(finalOut, vec3(0.0), vec3(1.0)), 1.0);
}
