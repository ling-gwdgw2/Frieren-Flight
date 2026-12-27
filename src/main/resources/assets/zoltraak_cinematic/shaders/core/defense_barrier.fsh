#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Frieren / Studio MADHOUSE Prismatic Crystal Glass Defensive Magic Shader
// Single-pass analytic hex-apothem SDF (UV0.x = apothem [0..1], UV0.y = per-cell hash [0..1])
// with cut-crystal bevel normal tilt, thin-film prismatic Fresnel, fwidth-AA cel-ink seams,
// rigid barrier-local coordinates (zero texture swimming), and 0-loop analytic radial glass fractures.

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec4 BarrierState;  // x = life (0..1), y = hitAge (ticks), z = shatter (0..1), w = isDome (0/1)
uniform vec4 BarrierOrigin; // xyz = barrier center in worldPos space, w = barrier radius
uniform vec4 ImpactPos;     // xyz = world-space offset of impact from barrier center, w = impactActive (0/1)
uniform vec4 BarrierRight;  // xyz = world-space barrier right axis, w = seam width scale (for FP comfort)
uniform vec4 BarrierUp;     // xyz = world-space barrier up axis, w = shimmer amplitude

in vec2 uv;
in vec4 vertexColor; // r = cellHit, g = deployFlash, b = cellStress, a = cellVis (fade * fpAtten)
in vec3 worldPos;
in vec3 viewPosition;

out vec4 fragColor;

const float PI = 3.14159265;
const float TWO_PI = 6.28318530;

float atan2Safe(float y, float x) {
    if (x > 0.0) {
        return atan(y / x);
    } else if (x == 0.0) {
        if (y > 0.0) return PI * 0.5;
        if (y < 0.0) return -PI * 0.5;
        return 0.0;
    } else {
        if (y >= 0.0) return atan(y / x) + PI;
        return atan(y / x) - PI;
    }
}

void main() {
    // 1. View-space surface normal, derivatives & polygonal apothem AA footprint (uniform control flow)
    vec3 vDx = dFdx(viewPosition);
    vec3 vDy = dFdy(viewPosition);
    vec3 vCross = cross(vDx, vDy);
    float vLen = length(vCross);
    vec3 viewNormal = vLen > 1.0e-4 ? (vCross / vLen) : vec3(0.0, 0.0, 1.0);

    float viewLen = length(viewPosition);
    vec3 viewDir = viewLen > 1.0e-4 ? (-viewPosition / viewLen) : vec3(0.0, 0.0, 1.0);
    if (dot(viewNormal, viewDir) < 0.0) {
        viewNormal = -viewNormal;
    }

    float facing = clamp(dot(viewNormal, viewDir), 0.0, 1.0);
    float fwFacing = clamp(fwidth(facing), 0.0, 0.45);
    float u = clamp(uv.x, 0.0, 1.0);
    float cellHash = uv.y;
    float fwU = clamp(fwidth(u), 0.002, 0.24);
    float pixelFootprint = clamp(length(fwidth(worldPos)), 0.0, 0.45);
    float aaSpread = clamp(fwFacing * 1.2 + pixelFootprint * 1.1, 0.0, 0.60);

    // Compute analytic outward bevel direction along grad(u) in view space
    vec3 gradU = dFdx(u) * vDx + dFdy(u) * vDy;
    float gradULen = length(gradU);
    vec3 bevelOut = gradULen > 1.0e-6 ? (gradU / gradULen) : vec3(0.0, 1.0, 0.0);

    // 2. Unpack barrier state & rigid barrier-local coordinates (preserves Forge 1.20.1 IViewRotMat adaptation verbatim)
    float sec = mod(GameTime * 1200.0, 240.0);
    float t = sec * 1.10;

    float life = clamp(BarrierState.x, 0.0, 1.0);
    float hitAge = max(BarrierState.y, 0.0);
    float shatter = clamp(BarrierState.z, 0.0, 1.0);
    float isDome = BarrierState.w;
    float damage = clamp(1.0 - life, 0.0, 1.0);
    float barrierRadius = max(BarrierOrigin.w, 1.0);

    vec3 localPos = worldPos - BarrierOrigin.xyz;

    // 3rd-person Dome back-hemisphere depth separation (rotation-invariant on both NeoForge 1.21.1 & Forge 1.20.1; 0 in 1st-person)
    float camDistToCenter = length(BarrierOrigin.xyz);
    float cameraOutside = smoothstep(barrierRadius - 0.15, barrierRadius + 0.35, camDistToCenter);
    vec3 radialRaw = worldPos - BarrierOrigin.xyz;
    float radialLen = length(radialRaw);
    vec3 radialOut = radialLen > 1.0e-4 ? (radialRaw / radialLen) : vec3(0.0, 1.0, 0.0);
    float toCamLen = length(worldPos);
    vec3 toCamWorld = toCamLen > 1.0e-4 ? (-worldPos / toCamLen) : vec3(0.0, 0.0, 1.0);
    float radialViewDot = dot(radialOut, toCamWorld);
    float backWallMask = isDome * cameraOutside * (1.0 - smoothstep(-0.24, 0.06, radialViewDot)) * (1.0 - shatter);

    vec3 bRightRaw = BarrierRight.xyz;
    float brLen = length(bRightRaw);
    vec3 bRight = brLen > 1.0e-4 ? (bRightRaw / brLen) : vec3(1.0, 0.0, 0.0);
    vec3 bUpRaw = BarrierUp.xyz;
    float buLen = length(bUpRaw);
    vec3 bUp = buLen > 1.0e-4 ? (bUpRaw / buLen) : vec3(0.0, 1.0, 0.0);
    vec3 bNormRaw = cross(bRight, bUp);
    float bnLen = length(bNormRaw);
    vec3 bNorm = bnLen > 1.0e-4 ? (bNormRaw / bnLen) : vec3(0.0, 0.0, 1.0);

    vec3 barrierLocal = vec3(dot(localPos, bRight), dot(localPos, bUp), dot(localPos, bNorm));
    vec3 impactDeltaWorld = localPos - ImpactPos.xyz;
    float impactDist = length(impactDeltaWorld);
    float impactActive = clamp(ImpactPos.w, 0.0, 1.0);

    float seamWidthScale = clamp(BarrierRight.w, 0.35, 1.35);
    float shimmerScale = clamp(BarrierUp.w, 0.0, 1.5);
    float thirdPersonMask = smoothstep(0.70, 0.95, shimmerScale);

    // Exact hexagonal macro-radius for the 61-cell Directional shield outer perimeter aura (ring 4 = 4.0)
    float hexAxA = abs(barrierLocal.y) / 0.45;
    float hexAxB = abs(barrierLocal.x * 0.57735027 - barrierLocal.y * 0.33333333) / 0.30;
    float hexAxC = abs(barrierLocal.x * 0.57735027 + barrierLocal.y * 0.33333333) / 0.30;
    float hexMacroNorm = max(hexAxA, max(hexAxB, hexAxC));
    float dirOuterRim = (1.0 - isDome) * smoothstep(3.25, 4.40, hexMacroNorm) * thirdPersonMask;

    float cellHit = clamp(vertexColor.r, 0.0, 1.0);
    float cellFlash = clamp(vertexColor.g, 0.0, 1.0);
    float cellStress = clamp(vertexColor.b, 0.0, 1.0);
    float cellVis = clamp(vertexColor.a, 0.0, 1.0);

    if (cellVis <= 0.002) {
        discard;
    }

    // 3. Analytic 3-zone crystal tile mask: Clear Optical Core (<0.90) -> Fine Cut-Crystal Bevel (0.90..0.965) -> Razor Cel-Ink Seam (0.962..1.00)
    float bevelIn = smoothstep(0.89 - fwU, 0.935 + fwU, u);
    float bevelOutMask = 1.0 - smoothstep(0.955 - fwU, 0.988 + fwU, u);
    float bevelZone = bevelIn * bevelOutMask;

    float edgeDist = max(1.0 - u, 0.0);
    float haloSigma = (0.048 * seamWidthScale) + fwU * 1.25;
    float seamHalo = exp(-(edgeDist * edgeDist) / max(haloSigma * haloSigma, 1.0e-5));
    float inkStart = clamp(0.962 - 0.014 * seamWidthScale - fwU * 1.15, 0.78, 0.984);
    float inkCore = smoothstep(inkStart, 0.995, u);

    // Tilt surface normal outward along the narrow chamfer so every hex edge catches razor diamond-cut specular reflections
    vec3 shadeNormal = viewNormal + bevelOut * (0.34 * bevelZone);

    // 4. Zero-Loop Analytic Radial Star-Web & Per-Plate Crystalline Cleavage Fractures (10x faster than 54-iter Voronoi)
    float crackLine = 0.0;
    float crackCore = 0.0;
    float criticalPulse = 0.0;
    float stressTotal = clamp(max(cellStress, smoothstep(0.12, 0.88, damage) * 0.72 + shatter * 0.80), 0.0, 1.0);

    if (stressTotal > 0.03) {
        // Compute local tangent 2D coordinates around impact point (stretch-free on both flat shield and curved dome)
        float impU;
        float impV;
        if (isDome > 0.5) {
            vec3 impAxisRaw = ImpactPos.xyz;
            float impAxisLen = length(impAxisRaw);
            vec3 impAxis = impAxisLen > 1.0e-4 ? (impAxisRaw / impAxisLen) : vec3(0.0, 0.0, 1.0);
            vec3 refAxis = abs(impAxis.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
            vec3 tU = normalize(cross(impAxis, refAxis));
            vec3 tV = normalize(cross(impAxis, tU));
            impU = dot(impactDeltaWorld, tU);
            impV = dot(impactDeltaWorld, tV);
        } else {
            impU = dot(impactDeltaWorld, bRight);
            impV = dot(impactDeltaWorld, bUp);
        }

        // A. Radial glass fracture spokes + concentric tempered-glass stress rings around impact point
        float starCrack = 0.0;
        if (impactActive > 0.01 || damage > 0.14) {
            float rImp = length(vec2(impU, impV));
            float phiImp = atan2Safe(impV, impU);
            float reach = barrierRadius * (0.36 + 0.72 * stressTotal);
            float radialMask = 1.0 - smoothstep(reach * 0.35, reach, rImp);

            if (radialMask > 0.005) {
                float spokeCoord = fract(phiImp * (9.0 / TWO_PI) + 0.11 * sin(rImp * 4.2 + cellHash * TWO_PI));
                float dSpoke = abs(spokeCoord - 0.5) * 2.0 * max(rImp, 0.12) * (TWO_PI / 18.0);
                float spokeW = mix(0.009, 0.022, stressTotal) + pixelFootprint * 0.95;
                float spokeLine = (1.0 - smoothstep(0.0, spokeW, dSpoke)) * smoothstep(0.03, 0.16, rImp);

                float ringCoord = fract(rImp * 2.35 + 0.16 * sin(phiImp * 5.0 + 1.1));
                float dRing = abs(ringCoord - 0.5) * 2.0 * (1.0 / 2.35);
                float ringW = mix(0.007, 0.018, stressTotal) + pixelFootprint * 0.85;
                float ringLine = (1.0 - smoothstep(0.0, ringW, dRing)) * smoothstep(0.28, 0.78, stressTotal) * 0.72;

                starCrack = max(spokeLine, ringLine) * radialMask * stressTotal;
            }
        }

        // B. Per-plate crystalline cleavage chord (splits individual hex tiles with opposing broken-glass specular tilt)
        float cleaveAng = cellHash * PI;
        vec2 cleaveN = vec2(cos(cleaveAng), sin(cleaveAng));
        float tileProj = dot(barrierLocal.xy + barrierLocal.zy * isDome * 0.45, cleaveN);
        float cellOffset = (cellHash - 0.5) * 0.42;
        float signedCleave = fract(tileProj * 1.75 + cellOffset) - 0.5;
        float dCleave = abs(signedCleave) * (1.0 / 1.75);
        float cleaveW = mix(0.008, 0.022, stressTotal) + pixelFootprint * 0.90;
        float cellGate = smoothstep(0.75 - stressTotal * 0.82, 0.92 - stressTotal * 0.75, cellHash);
        float plateGate = mix(cellGate, 1.0, smoothstep(0.62, 0.95, stressTotal));
        float cleaveLine = (1.0 - smoothstep(0.0, cleaveW, dCleave)) * plateGate * stressTotal * (1.0 - u * 0.15);

        float combinedCrack = max(starCrack, cleaveLine);
        crackLine = combinedCrack;
        crackCore = smoothstep(0.42, 0.90, combinedCrack);
        criticalPulse = smoothstep(0.66, 0.96, damage) * (0.5 + 0.5 * sin(t * 7.2 + cellHash * TWO_PI));

        // Broken-glass facet tilt across the cleavage chord so fractured shards catch distinct specular glints
        float shardSign = signedCleave >= 0.0 ? 1.0 : -1.0;
        vec3 shardTilt = vec3(cleaveN.x, cleaveN.y, 0.25) * (0.20 * shardSign * plateGate * stressTotal);
        shadeNormal += shardTilt;
    }

    float shadeLen = length(shadeNormal);
    shadeNormal = shadeLen > 1.0e-4 ? (shadeNormal / shadeLen) : viewNormal;

    // 5. Cut-crystal Blinn-Phong diamond specular highlights (overhead key light + grazing rim fill)
    float specExp1 = mix(54.0, 16.0, aaSpread);
    float specExp2 = mix(24.0, 9.0, aaSpread);
    float specAtten = 1.0 / (1.0 + aaSpread * 1.4);

    vec3 keyLight = normalize(vec3(-0.32, 0.82, 0.48));
    vec3 half1Raw = keyLight + viewDir;
    float h1Len = length(half1Raw);
    vec3 half1 = h1Len > 1.0e-4 ? (half1Raw / h1Len) : shadeNormal;
    float ndh1 = max(0.0, dot(shadeNormal, half1));
    float spec1 = pow(max(ndh1, 1.0e-5), specExp1) * step(1.0e-5, ndh1) * specAtten;

    vec3 fillLight = normalize(vec3(0.58, -0.22, 0.78));
    vec3 half2Raw = fillLight + viewDir;
    float h2Len = length(half2Raw);
    vec3 half2 = h2Len > 1.0e-4 ? (half2Raw / h2Len) : shadeNormal;
    float ndh2 = max(0.0, dot(shadeNormal, half2));
    float spec2 = pow(max(ndh2, 1.0e-5), specExp2) * step(1.0e-5, ndh2) * specAtten;

    // 6. Thin-film prismatic Fresnel iridescence & serene 3D mana breathing (zero planar stretch, zero LED flicker)
    float invFacing = clamp(1.0 - facing, 0.0, 1.0);
    float safeInv = max(invFacing, 1.0e-5);
    float invMask = step(1.0e-5, invFacing);
    float fresnel = pow(safeInv, 2.3) * invMask;
    float fresnelRim = pow(safeInv, 4.2) * invMask / (1.0 + fwFacing * 1.6);

    float manaBreath = 0.5 + 0.5 * sin(barrierLocal.y * 2.1 - t * 1.65 + length(barrierLocal) * 1.35 + cellHash * 2.2);
    float facetHum = 0.90 + 0.10 * sin(cellHash * TWO_PI + t * 0.90);
    float filmPhase = invFacing * 3.8 + cellHash * TWO_PI + barrierLocal.y * 0.55 - t * 0.65;
    float prismMix = 0.5 + 0.5 * cos(filmPhase);

    // 7. True surface-propagating impact shockwave ring + deflection resonance
    float waveDecay = exp(-hitAge * 0.25) * step(hitAge, 16.0) * impactActive;
    float waveFrontR = hitAge * 0.38;
    float waveDelta = (impactDist - waveFrontR) / 0.30;
    float impactWaveRing = exp(-(waveDelta * waveDelta)) * waveDecay;
    float trailMask = 1.0 - smoothstep(max(waveFrontR - 0.90, 0.0), waveFrontR + 0.14, impactDist);
    float trailRipple = max(0.0, sin((impactDist - waveFrontR) * 13.0)) * trailMask * waveDecay * 0.42;
    float impactEnergy = clamp(cellHit * 0.72 + impactWaveRing * 1.15 + trailRipple, 0.0, 1.65);

    // 8. Studio MADHOUSE / Frieren Crystal Glass Palette (#0D2975 deep sapphire -> #4DA6FF sky azure -> #AEE2FF ice -> #FFFFFF pure white)
    vec3 deepSapphire  = vec3(0.05, 0.16, 0.46);
    vec3 sapphireGlass = vec3(0.08, 0.26, 0.62);
    vec3 skyAzure      = vec3(0.18, 0.58, 1.00);
    vec3 iceCyan       = vec3(0.62, 0.89, 1.00);
    vec3 prismPearl    = vec3(0.82, 0.78, 1.00);
    vec3 pureWhite     = vec3(1.00, 1.00, 1.00);
    vec3 overloadTint  = vec3(0.90, 0.72, 1.00);

    // 3rd-person Dome rear-hemisphere depth separation (front crisp ice-white/azure; rear receding sapphire; 1st-person untouched)
    float backSeamAtten  = mix(1.0, 0.34, backWallMask);
    float backHaloAtten  = mix(1.0, 0.46, backWallMask);
    float backSpecAtten  = mix(1.0, 0.42, backWallMask);
    float backRimAtten   = mix(1.0, 0.35, backWallMask);
    float backFxAtten    = mix(1.0, 0.68, backWallMask);
    float backGlassAtten = mix(1.0, 0.62, backWallMask);

    vec3 rearTintBase = mix(sapphireGlass, deepSapphire, backWallMask * 0.75);
    vec3 glassTint = mix(rearTintBase, skyAzure, fresnel * 0.80 + manaBreath * 0.16 * shimmerScale);
    vec3 iridescent = mix(iceCyan, prismPearl, prismMix * 0.45);

    // Core optical glass + fine sky-azure cut-crystal bevel + Dome Fresnel silhouette + Directional perimeter rim
    vec3 color = glassTint * (0.80 + 0.24 * manaBreath * shimmerScale) * facetHum;
    color += skyAzure * (fresnel * 0.56 * backRimAtten + bevelZone * 0.22 * backHaloAtten + dirOuterRim * (0.32 + 0.36 * seamHalo));
    color += iridescent * (fresnelRim * 0.88 * backRimAtten + bevelZone * 0.16 * backSpecAtten + dirOuterRim * bevelZone * 0.22);
    color += pureWhite * (spec1 * (0.76 + 0.48 * bevelZone) * backSpecAtten) + skyAzure * (spec2 * (0.32 + 0.30 * bevelZone) * backSpecAtten);

    // Cel-shaded luminous seams (tight Sky Azure light aura + razor ice-white cel-ink border, receding to cool azure on rear dome wall)
    float seamBoost = 1.0 + cellFlash * 1.35 + impactEnergy * 0.95;
    vec3 haloColor = mix(skyAzure, iceCyan, 0.30 * (1.0 - backWallMask * 0.65));
    vec3 inkBase = mix(vec3(0.92, 0.98, 1.00), pureWhite, clamp(cellFlash + impactEnergy * 0.6, 0.0, 1.0));
    vec3 inkColor = mix(inkBase, mix(skyAzure, iceCyan, 0.52), backWallMask * 0.78);
    color += haloColor * (seamHalo * (0.68 + dirOuterRim * 0.30) * seamBoost * backHaloAtten);
    color += inkColor * (inkCore * (0.88 + dirOuterRim * 0.16) * seamBoost * backSeamAtten);

    // Deploy snap & impact deflection wash across the glass facet
    color += mix(iceCyan, pureWhite, 0.65) * (cellFlash * (0.44 + 0.44 * bevelZone) * backFxAtten);
    color += mix(iceCyan, pureWhite, 0.55) * (impactEnergy * (0.50 + 0.50 * seamHalo) * backFxAtten);

    // Analytic crystal fractures (blazing white-ice core with delicate lavender overload shimmer at <30% HP)
    vec3 crackMid = mix(iceCyan, overloadTint, criticalPulse * 0.72);
    vec3 crackHot = mix(pureWhite, vec3(1.0, 0.84, 0.96), criticalPulse * 0.45);
    color += (crackMid * (crackLine * 1.15) + crackHot * (crackCore * (1.25 + 0.55 * criticalPulse))) * backFxAtten;

    // 9. Ultra-clear optical crystal alpha: transparent panes, tight azure light halo, razor cel-ink seams & depth-separated rear dome wall
    float baseCenterAlpha = mix(0.07, 0.11, thirdPersonMask);
    float glassAlpha = (mix(baseCenterAlpha, 0.56, fresnel) + bevelZone * mix(0.05, 0.08, thirdPersonMask) + dirOuterRim * 0.10) * backGlassAtten;
    float seamAlpha = seamHalo * (0.30 + dirOuterRim * 0.14) * backHaloAtten + inkCore * 0.88 * backSeamAtten;
    float fxAlpha = (cellFlash * 0.58 + impactEnergy * 0.46 + spec1 * 0.34 * backSpecAtten + crackLine * 0.56 + crackCore * 0.35) * backFxAtten;
    float alpha = clamp(max(glassAlpha, seamAlpha) + fxAlpha, 0.0, 1.0) * cellVis;

    alpha *= ColorModulator.a;
    color *= ColorModulator.rgb;

    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(color, alpha);
}
