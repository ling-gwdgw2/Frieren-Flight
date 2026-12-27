#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Phase 3 Anime Cinema Post-Processor for Explosion Magic:
// - Dynamic World Terrain Firelight + Sweeping Shockwave Ring (DepthSampler + dFdx/dFdy normals)
// - Atmospheric Sky Eclipse (Chant/Strike Tension) & Horizon Mie Forward-Scattering Glow
// - Radial Air-Compression Shockwave Screen Refraction & Prismatic RGB Chromatic Aberration
// - Screen-Space Radial God Rays & High-Contrast Sakuga Impact Frames

uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

in vec2 vUv;
out vec4 fragColor;

uniform mat4 InverseProjectionMat;
uniform vec4 BlastOrigin;  // xyz = eye-space detonation pos, w = visualRadius
uniform vec4 SkyApex;      // xyz = eye-space sky ring apex, w = chargeIntensity (0..1, >0 while charging)
uniform vec4 BlastTiming;  // x = normTime (0..220), y = dt (t - 28), z = blastProgress (0..1, <0 if not detonated), w = bloomScale
uniform vec4 BlastScreen;  // xy = projected blast UV, z = inFrontWeight (0..1), w = flashStrength
uniform vec4 BlastFlags;   // x = worldGlow (0/1), y = chromaticAberration (0/1), z = impactFrames (0/1), w = distFactor (0..1)

const float SKY_DEPTH_THRESHOLD = 0.9999;

float ign(vec2 fragCoord, float frameShift) {
    vec2 p = fragCoord + vec2(frameShift * 5.588238);
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

vec3 applySoftTerrainLight(vec3 baseSrgb, vec3 glow) {
    if (dot(glow, glow) <= 1.0e-7) {
        return baseSrgb;
    }
    // Protect already-emissive bright fireball/beam pixels from washing out
    float peakCh = max(baseSrgb.r, max(baseSrgb.g, baseSrgb.b));
    float emissiveProtect = 1.0 - smoothstep(0.72, 1.12, peakCh);
    vec3 safeGlow = glow * (0.22 + 0.78 * emissiveProtect);

    vec3 baseLin = pow(max(baseSrgb, vec3(1.0e-5)), vec3(2.2));
    vec3 litAlbedo = baseLin * (vec3(1.0) + safeGlow * 2.15) + safeGlow * (0.045 + 0.14 * baseLin);
    vec3 delta = max(litAlbedo - baseLin, vec3(0.0));
    vec3 compressedDelta = delta / (vec3(1.0) + delta * 0.82);
    vec3 outLin = baseLin + compressedDelta * (vec3(1.0) - baseLin * 0.35);
    return clamp(pow(max(outLin, vec3(1.0e-8)), vec3(1.0 / 2.2)), vec3(0.0), vec3(1.0));
}

// Reconstructs eye-space distance from DepthSampler; treats invalid/NaN/near-plane depth as foreground (never sky)
float sampleSceneDist(vec2 sampleUv) {
    float d = texture(DepthSampler, sampleUv).r;
    if (isnan(d) || isinf(d) || d <= 0.0001) {
        return 0.05;
    }
    if (d >= SKY_DEPTH_THRESHOLD) {
        return 1.0e9;
    }
    vec4 sClip = vec4(sampleUv * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);
    vec4 sEye = InverseProjectionMat * sClip;
    if (abs(sEye.w) > 1.0e-6 && (sEye.z / sEye.w) < 0.0) {
        return length(sEye.xyz / sEye.w);
    }
    return 0.05;
}

vec3 computeExplosionTerrainGlow(
    vec3 rayDir, vec3 pos, vec3 dX, vec3 dY, float sceneDist, bool isActualSky, vec3 blastCenter, vec3 skyApex, vec3 upAxis,
    float visualR, float chargeInt, float normT, float dt, float blastProg, float bloomScale
) {
    if (isActualSky || sceneDist >= 220.0 || dot(dX, dX) > 225.0 || dot(dY, dY) > 225.0) {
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

    float viewFade = 1.0 - smoothstep(95.0, 220.0, sceneDist);
    vec3 totalGlow = vec3(0.0);

    // 1. Sky Vortex Ring / Pillar Down-Light (fades out together with the 8 sky rings & vertical pillar at t = 26..50)
    float skyPillarFade = (normT >= 0.0 && normT < 50.0) ? (1.0 - smoothstep(26.0, 50.0, normT)) * 0.92 : 0.0;
    float skyActivity = max(chargeInt * 0.65, skyPillarFade);
    if (skyActivity > 0.01) {
        vec3 skyLightPos = mix(blastCenter, skyApex, 0.58);
        vec3 toSky = skyLightPos - pos;
        float distSky = length(toSky);
        float skyRange = 1.0 - smoothstep(visualR * 2.4, visualR * 4.8, distSky);
        if (skyRange > 0.005) {
            vec3 lDir = toSky / max(distSky, 0.01);
            float nDotL = max(dot(surfN, lDir), 0.0);
            float rNorm = distSky / max(visualR * 1.45, 6.0);
            float atten = (1.0 / (1.0 + rNorm * rNorm * 0.95)) * skyRange;
            totalGlow += vec3(1.12, 0.48, 0.10) * ((nDotL * 0.85 + 0.15) * atten * skyActivity * 0.85);
        }
    }

    // 2. Pre-Detonation Pillar Impact & Full Detonation Fireball + Sweeping Shockwave Light Ring
    if (normT >= 17.5 && blastProg < 0.96) {
        float fireLiftFrac = blastProg >= 0.0 ? (0.36 + 0.28 * blastProg) : 0.14;
        vec3 fireLightPos = blastCenter + upAxis * (visualR * fireLiftFrac);
        vec3 toFire = fireLightPos - pos;
        float distFire = length(toFire);
        float maxRange = max(96.0, visualR * 5.2);
        float rangeMask = 1.0 - smoothstep(maxRange * 0.55, maxRange, distFire);

        if (rangeMask > 0.005) {
            vec3 lDir = toFire / max(distFire, 0.01);
            float rawDot = dot(surfN, lDir);
            float nDotL = max(rawDot, 0.0);
            float lambert = pow(max(nDotL, 1.0e-5), 1.05) * 0.92 + 0.08 * smoothstep(-0.18, 0.25, rawDot);
            vec3 halfRaw = lDir - rayDir;
            float halfLen = length(halfRaw);
            float spec = 0.0;
            if (halfLen > 1.0e-5) {
                vec3 halfVec = halfRaw / halfLen;
                float sp1 = max(dot(surfN, halfVec), 0.0);
                float sp2 = sp1 * sp1;
                float sp4 = sp2 * sp2;
                float sp8 = sp4 * sp4;
                spec = (sp8 * sp8 * sp8) * nDotL * 0.30;
            }

            float rNorm = distFire / max(visualR * 1.35, 6.0);
            float atten = (1.0 / (1.0 + rNorm * rNorm * 0.85)) * rangeMask;

            if (dt < 0.0) {
                // Pre-detonation ground compression glow right before boom (t = 17.5 .. 28)
                float preP = smoothstep(17.5, 28.0, normT);
                vec3 preTint = vec3(1.24, 0.84, 0.32);
                totalGlow += preTint * ((lambert * 0.78 + spec) * atten * preP * 1.15);
            } else {
                // Cataclysmic detonation firelight + sweeping terrain shockwave ring
                float fireDecay = (1.0 - smoothstep(0.18, 0.88, blastProg));
                float flashBoost = exp(-dt * 0.12) * 0.95;
                float dtNorm = clamp(dt / 36.0, 0.0, 1.0);
                float sedov = dtNorm > 1.0e-6 ? pow(dtNorm, 0.54) : 0.0;
                float waveWorldR = visualR * (0.45 + 3.25 * sedov);
                float ringWidth = max(2.6, visualR * mix(0.14, 0.36, sedov));
                float waveDiff = (distFire - waveWorldR) / ringWidth;
                float waveRing = exp(-waveDiff * waveDiff) * (1.0 - smoothstep(18.0, 44.0, dt)) * rangeMask;

                vec3 fireTint = mix(vec3(1.32, 0.96, 0.42), vec3(1.18, 0.38, 0.08), smoothstep(0.06, 0.56, blastProg));
                vec3 waveTint = vec3(1.42, 1.18, 0.72);
                vec3 combTint = mix(fireTint, waveTint, clamp(waveRing * 0.80, 0.0, 1.0));

                float power = (0.95 + flashBoost) * fireDecay + waveRing * 1.25;
                totalGlow += combTint * ((lambert * 0.76 + spec) * max(atten * fireDecay, waveRing * 0.72) * power);
            }
        }
    }

    return totalGlow * viewFade * clamp(bloomScale, 0.25, 2.0);
}

void main() {
    vec3 rawScene = texture(SceneSampler, vUv).rgb;

    float visualR = max(BlastOrigin.w, 4.0);
    float chargeInt = clamp(SkyApex.w, 0.0, 1.0);
    float normT = BlastTiming.x;
    float dt = BlastTiming.y;
    float blastProg = BlastTiming.z;
    float bloomScale = clamp(BlastTiming.w, 0.0, 2.0);

    vec2 blastUv = BlastScreen.xy;
    float inFront = clamp(BlastScreen.z, 0.0, 1.0);
    float flashStrength = clamp(BlastScreen.w, 0.0, 1.0);

    float worldGlowFlag = BlastFlags.x;
    float caFlag = BlastFlags.y;
    float impactFlag = BlastFlags.z;
    float distFactor = clamp(BlastFlags.w, 0.0, 1.0);

    vec4 clip = vec4(vUv * 2.0 - 1.0, 1.0, 1.0);
    vec4 eye = InverseProjectionMat * clip;
    float safeEyeW = abs(eye.w) > 1.0e-6 ? eye.w : 1.0;
    vec3 eyeDiv = eye.xyz / safeEyeW;
    float eyeDivLen = length(eyeDiv);
    vec3 rayDir = eyeDivLen > 1.0e-6 ? (eyeDiv / eyeDivLen) : vec3(0.0, 0.0, -1.0);

    float sceneDist = sampleSceneDist(vUv);
    bool isActualSky = (sceneDist >= 360.0);

    // Evaluate screen-space surface derivatives in uniform control flow before any per-pixel branches
    vec3 scenePos = rayDir * min(sceneDist, 260.0);
    vec3 sceneDx = dFdx(scenePos);
    vec3 sceneDy = dFdy(scenePos);

    if (abs(eye.w) < 1.0e-6) {
        fragColor = vec4(rawScene, 1.0);
        return;
    }

    vec3 blastCenter = BlastOrigin.xyz;
    vec3 skyApex = SkyApex.xyz;
    vec3 apexDelta = skyApex - blastCenter;
    vec3 upAxis = length(apexDelta) > 0.01 ? normalize(apexDelta) : vec3(0.0, 1.0, 0.0);

    float along = dot(blastCenter, rayDir);
    vec3 impactVec = rayDir * along - blastCenter;
    float impactDist = length(impactVec);
    float aspect = InverseProjectionMat[0][0] / max(InverseProjectionMat[1][1], 1.0e-5);
    vec2 aspectScale = vec2(1.0 / max(aspect, 0.1), 1.0);

    // 1. Radial Air-Compression Shockwave Screen Refraction + Prismatic Chromatic Aberration
    vec2 uvOffset = vec2(0.0);
    float shockCaWeight = 0.0;
    float shockGuardWeight = 0.0;
    float shockDepthMin = max(along - visualR * 1.05, 1.8);
    float refrGuardDepth = max(along - visualR * 1.05, 1.5);

    if (dt >= 0.0 && dt < 36.0 && along > 0.0) {
        float sp = clamp(dt / 36.0, 0.0, 1.0);
        float sedov = sp > 1.0e-6 ? pow(sp, 0.56) : 0.0;
        float shockWorldR = visualR * (0.48 + 2.85 * sedov);
        float waveWidth = max(1.8, visualR * mix(0.14, 0.34, sedov));
        float waveDelta = (impactDist - shockWorldR) / waveWidth;
        float waveEnv = smoothstep(0.0, 0.06, sp) * (1.0 - smoothstep(0.26, 0.96, sp)) * distFactor;
        float waveBell = exp(-waveDelta * waveDelta * 1.45) * waveEnv;
        float waveForce = -waveDelta * waveBell;

        float shockOuterR = shockWorldR + waveWidth;
        float shockFrontHalf = sqrt(max(0.0, shockOuterR * shockOuterR - impactDist * impactDist));
        shockDepthMin = max(along - min(shockFrontHalf, shockWorldR * 1.05), 1.8);
        shockGuardWeight = smoothstep(0.0, 0.08, waveBell);
        refrGuardDepth = mix(refrGuardDepth, shockDepthMin, shockGuardWeight);

        bool behindShock = isActualSky || (sceneDist > shockDepthMin);
        if (behindShock && abs(waveForce) > 1.0e-4) {
            vec3 radUnit = impactDist > 1.0e-4 ? (impactVec / impactDist) : vec3(1.0, 0.0, 0.0);
            uvOffset = radUnit.xy * aspectScale * (waveForce * 0.036);
            shockCaWeight = abs(waveForce);
        }
    }

    // Subtle depth-guarded vertical heat-shimmer rising above the blast crater during aftermath (dt = 8..95)
    // Decoupled from caFlag so disabling RGB chromatic aberration preserves crater heat haze
    if (dt >= 8.0 && dt < 95.0 && along > 0.0 && distFactor > 0.01) {
        float heatTimeEnv = smoothstep(8.0, 20.0, dt) * (1.0 - smoothstep(48.0, 95.0, dt));
        float plumeH = dot(impactVec, upAxis);
        vec3 horizVec = impactVec - upAxis * plumeH;
        float plumeRad = length(horizVec);
        float hMin = -visualR * 0.25;
        float hMax = visualR * 2.35;
        float hMask = smoothstep(hMin, visualR * 0.15, plumeH) * (1.0 - smoothstep(visualR * 1.15, hMax, plumeH));
        float hNorm = clamp((plumeH - hMin) / max(hMax - hMin, 1.0), 0.0, 1.0);
        float plumeMaxR = visualR * mix(1.45, 1.05, hNorm);
        float rMask = 1.0 - smoothstep(plumeMaxR * 0.35, plumeMaxR, plumeRad);
        float plumeFrontHalf = sqrt(max(0.0, plumeMaxR * plumeMaxR - plumeRad * plumeRad));
        float fgMargin = max(along - min(plumeFrontHalf, visualR * 1.05), 1.5);
        float fgDepthFade = isActualSky ? 1.0 : smoothstep(fgMargin, fgMargin + max(visualR * 0.40, 3.0), sceneDist);
        float heatMask = heatTimeEnv * hMask * rMask * fgDepthFade * distFactor;
        if (heatMask > 0.004) {
            float combinedGuard = mix(fgMargin, min(fgMargin, shockDepthMin), shockGuardWeight);
            refrGuardDepth = mix(refrGuardDepth, combinedGuard, smoothstep(0.004, 0.08, heatMask));
            float invVisR = 1.0 / max(visualR, 4.0);
            float px = horizVec.x * invVisR;
            float py = plumeH * invVisR;
            float pz = horizVec.z * invVisR;
            float riseT = dt * 0.34;
            float wave1 = sin(py * 14.0 - riseT * 2.1 + sin(px * 7.5 + pz * 5.2 + riseT * 0.7) * 1.6);
            float wave2 = sin(py * 25.0 - riseT * 3.4 - px * 11.0 + cos(pz * 9.0 - riseT * 1.1) * 1.3);
            float shimmerX = wave1 * 0.62 + wave2 * 0.38;
            float shimmerY = cos(py * 18.0 - riseT * 2.6 + px * 8.5) * 0.35;
            uvOffset += vec2(shimmerX, shimmerY) * aspectScale * (heatMask * 0.0032);
        }
    }

    // Subtle screen-edge radial CA punch right on detonation
    vec2 centeredScreen = vUv - 0.5;
    float detBurstCa = (dt >= 0.0 && dt < 14.0) ? exp(-dt * 0.24) * distFactor * 0.0085 : 0.0;

    // Continuous foreground rejection threshold (prevents warping/CA from bleeding foreground objects onto background/sky)
    float minSampleDist = max(0.0, sceneDist - 1.5);
    if (isActualSky) {
        minSampleDist = refrGuardDepth;
    } else if (sceneDist >= refrGuardDepth) {
        minSampleDist = max(refrGuardDepth, sceneDist - 1.5);
    }

    vec2 warpedUv = clamp(vUv + uvOffset, 0.001, 0.999);
    if (dot(uvOffset, uvOffset) > 1.0e-9) {
        if (sampleSceneDist(warpedUv) < minSampleDist) {
            warpedUv = vUv;
            uvOffset = vec2(0.0);
        }
    }

    vec3 color;
    if (caFlag > 0.5 && (shockCaWeight > 0.015 || detBurstCa > 0.0005)) {
        vec2 caVec = uvOffset * 0.32 + centeredScreen * detBurstCa;
        vec2 uvR = clamp(warpedUv - caVec, 0.001, 0.999);
        vec2 uvB = clamp(warpedUv + caVec, 0.001, 0.999);
        if (sampleSceneDist(uvR) < minSampleDist) {
            uvR = warpedUv;
        }
        if (sampleSceneDist(uvB) < minSampleDist) {
            uvB = warpedUv;
        }
        color.r = texture(SceneSampler, uvR).r;
        color.g = texture(SceneSampler, warpedUv).g;
        color.b = texture(SceneSampler, uvB).b;
    } else if (dot(uvOffset, uvOffset) > 1.0e-9) {
        color = texture(SceneSampler, warpedUv).rgb;
    } else {
        color = rawScene;
    }

    // 2. Dynamic World Terrain Firelight & Sweeping Shockwave Illumination
    if (worldGlowFlag > 0.5 && !isActualSky) {
        vec3 terrainGlow = computeExplosionTerrainGlow(
            rayDir, scenePos, sceneDx, sceneDy, sceneDist, isActualSky, blastCenter, skyApex, upAxis,
            visualR, chargeInt, normT, dt, blastProg, bloomScale
        );
        color = applySoftTerrainLight(color, terrainGlow);
    }

    // 3. Atmospheric Sky Eclipse (Chant / Pre-Strike / Vacuum Implosion) & Horizon Mie Forward-Scattering Glow
    if (isActualSky) {
        float skyLuma = dot(color, vec3(0.299, 0.587, 0.114));
        // Protect warm glowing magic rings/beams & solar glare while letting bright blue daytime sky eclipse dramatically!
        float warmth = max(color.r - color.b, 0.0);
        float fireProtect = smoothstep(0.22, 0.58, warmth) * smoothstep(0.40, 0.82, skyLuma);
        float sunProtect = smoothstep(0.92, 0.99, skyLuma);
        float eclipseSkyMask = clamp(1.0 - max(fireProtect, sunProtect), 0.0, 1.0);

        // Dramatic pre-detonation crimson-indigo sky eclipse (deepens further during t=18.8..28 Vacuum Implosion)
        float eclipseCharge = smoothstep(0.28, 1.0, chargeInt) * 0.48;
        float eclipseStrike = (normT >= 0.0 && dt < 1.0) ? (0.48 + 0.26 * smoothstep(14.0, 27.6, normT)) : 0.0;
        float eclipseFade = (dt >= 0.0) ? (1.0 - smoothstep(0.0, 14.0, dt)) * 0.54 : 0.0;
        float eclipseAmt = clamp(max(eclipseCharge, max(eclipseStrike, eclipseFade)), 0.0, 0.74) * distFactor * eclipseSkyMask;
        if (eclipseAmt > 0.004) {
            vec3 eclipseCol = color * vec3(0.50, 0.28, 0.44) + vec3(0.085, 0.014, 0.028);
            color = mix(color, eclipseCol, eclipseAmt);
        }

        // Warm Mie forward-scattering golden-crimson horizon glow after detonation
        if (dt >= 0.0 && blastProg < 0.88) {
            vec3 scatterTarget = blastCenter + upAxis * (visualR * 0.72);
            float scatterLen = length(scatterTarget);
            vec3 scatterDir = scatterLen > 1.0e-4 ? (scatterTarget / scatterLen) : vec3(0.0, 1.0, 0.0);
            float cosPhi = clamp(dot(rayDir, scatterDir), 0.0, 1.0);
            float c2 = cosPhi * cosPhi;
            float c4 = c2 * c2;
            float c5 = c4 * cosPhi;
            float c9 = c5 * c4;
            float mie = c5 * 0.58 + (c9 * c9) * 0.42;
            float mieLife = smoothstep(0.0, 6.0, dt) * (1.0 - smoothstep(0.28, 0.88, blastProg));
            vec3 mieCol = mix(vec3(1.10, 0.44, 0.08), vec3(1.24, 0.86, 0.34), c4);
            color += mieCol * (mie * mieLife * 0.34 * bloomScale * distFactor);
        }
    }

    // 4. Screen-Space Radial God Rays (12 IGN-dithered taps streaming outward from blast core, dt = 0..22)
    if (dt >= 0.0 && dt < 22.0 && inFront > 0.02 && bloomScale > 0.05) {
        float rayEnv = smoothstep(0.0, 1.5, dt) * (1.0 - smoothstep(4.5, 22.0, dt)) * inFront * distFactor;
        vec2 deltaRay = (blastUv - vUv);
        float uvDist = length(deltaRay * vec2(aspect, 1.0));
        float rayReach = clamp(1.0 - uvDist * 0.68, 0.0, 1.0);
        if (rayEnv * rayReach > 0.008) {
            vec2 stepUv = deltaRay * (0.28 / 12.0);
            float dither = ign(gl_FragCoord.xy, fract(dt * 0.85) * 64.0);
            vec2 sampleUv = vUv + stepUv * dither;
            vec3 shaftAccum = vec3(0.0);
            float decay = 1.0;
            for (int i = 0; i < 12; i++) {
                float inBounds = smoothstep(0.0, 0.03, sampleUv.x) * (1.0 - smoothstep(0.97, 1.0, sampleUv.x))
                               * smoothstep(0.0, 0.03, sampleUv.y) * (1.0 - smoothstep(0.97, 1.0, sampleUv.y));
                if (inBounds > 0.001) {
                    vec3 tap = texture(SceneSampler, clamp(sampleUv, 0.002, 0.998)).rgb;
                    float tapLuma = max(tap.r, max(tap.g, tap.b));
                    float brightPass = smoothstep(0.58, 1.0, tapLuma);
                    shaftAccum += tap * brightPass * decay * inBounds;
                }
                decay *= 0.88;
                sampleUv += stepUv;
            }
            shaftAccum /= 12.0;
            vec3 rayTint = mix(vec3(1.15, 0.56, 0.14), vec3(1.25, 1.10, 0.72), rayReach);
            color += shaftAccum * rayTint * (rayEnv * rayReach * 0.88 * bloomScale);
        }
    }

    // 5. Pre-Detonation Breath-Holding Vignette Tension (t = 17..28)
    if (normT >= 17.0 && dt < 0.0) {
        float holdP = smoothstep(17.0, 27.5, normT);
        float vig = smoothstep(0.38, 1.28, length(centeredScreen * 2.0));
        color *= (1.0 - 0.34 * holdP * vig * distFactor);
    }

    // 6. Upgraded 2-Beat Anime Sakuga "Nakamura Impact Frame" Snap (dt = 0..4.5)
    if (impactFlag > 0.5 && flashStrength > 0.01 && dt >= 0.0 && dt < 4.5) {
        float luma = dot(color, vec3(0.299, 0.587, 0.114));
        vec2 toCore = (vUv - blastUv) * vec2(aspect, 1.0);
        float radCore = length(toCore);
        float ang = 0.0;
        if (dot(toCore, toCore) > 1.0e-8) {
            ang = atan(toCore.y, toCore.x);
        }
        // Jagged 2-frequency anime impact speed needles radiating from detonation epicenter
        float beatStep = floor(dt * 3.0);
        float ray1 = max(0.0, 0.5 + 0.5 * sin(ang * 24.0 + beatStep * 1.9));
        float ray2 = max(0.0, 0.5 + 0.5 * sin(ang * 58.0 - beatStep * 2.7 + radCore * 4.0));
        float needleA = ray1 * ray1 * ray1 * ray1;
        float needleB = ray2 * ray2 * ray2;
        float rays = (needleA * 0.70 + needleB * 0.45) * smoothstep(0.08, 0.72, radCore);

        if (dt < 1.8) {
            // Beat 1 (0..1.8 ticks): Crisp 3-tone Ink-Void Black / Crimson-Scarlet silhouette / Blinding Cream-White snap
            float snapEnv = sin(clamp(dt / 1.8, 0.0, 1.0) * 3.14159265) * flashStrength * distFactor;
            float val = luma + exp(-radCore * 2.2) * 0.50 + rays * 0.34;
            float crimsonBand = smoothstep(0.28, 0.44, val);
            float whiteBand = smoothstep(0.46, 0.62, val);
            vec3 inkVoid = vec3(0.03, 0.008, 0.025);
            vec3 crimsonEdge = vec3(0.86, 0.09, 0.04);
            vec3 blindingCore = vec3(1.24, 1.16, 0.96);
            vec3 impactFrameCol = mix(inkVoid, crimsonEdge, crimsonBand);
            impactFrameCol = mix(impactFrameCol, blindingCore, whiteBand);
            color = mix(color, impactFrameCol, clamp(snapEnv * 0.84, 0.0, 0.86));
        } else {
            // Beat 2 (1.8..4.5 ticks): Crisp golden-white exposure release back into full color & god rays
            float relP = clamp((dt - 1.8) / 2.7, 0.0, 1.0);
            float relEnv = (1.0 - relP) * (1.0 - relP) * flashStrength * distFactor;
            float coreBloom = mix(0.30, 0.96, inFront * exp(-radCore * 1.55));
            color = mix(color, vec3(1.10, 0.96, 0.74), clamp(relEnv * coreBloom * 0.56, 0.0, 0.58));
        }
    }

    fragColor = vec4(clamp(color, vec3(0.0), vec3(1.0)), 1.0);
}
