#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec4 BarrierState;  // x = life (0..1), y = hitAge (ticks), z = shatter (0..1), w = isDome (0/1)
uniform vec4 BarrierOrigin; // xyz = barrier center in worldPos space, w = barrier radius
uniform vec4 ImpactPos;     // xyz = impact point in worldPos space, w = isPlate (0 = backing dome shell, 1 = hex plate)

in vec4 vertexColor;
in vec3 worldPos;
in vec3 viewPosition;

out vec4 fragColor;

// Hash and noise helpers for barrier arcs, impact sparks, and 3D crystal fractures
float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    return noise(p) * 0.55 + noise(p * 2.15) * 0.30 + noise(p * 4.41) * 0.15;
}

// 3D Voronoi cell-border distance + cell ID (stretch-free across dome curvature & any directional yaw/pitch)
vec2 voronoiCrack3D(vec3 p) {
    vec3 n = floor(p);
    vec3 f = fract(p);
    float d1 = 8.0;
    float d2 = 8.0;
    float bestId = 0.0;
    for (int k = -1; k <= 1; k++) {
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                vec3 g = vec3(float(i), float(j), float(k));
                vec3 o = hash33(n + g);
                vec3 r = g + o - f;
                float d = dot(r, r);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                    bestId = o.x;
                } else if (d < d2) {
                    d2 = d;
                }
            }
        }
    }
    float border = sqrt(max(d2, 1.0e-6)) - sqrt(max(d1, 1.0e-6));
    return vec2(border, bestId);
}

void main() {
    // 1. Surface normal, derivatives, and view direction (all derivatives in uniform control flow)
    vec3 vCross = cross(dFdx(viewPosition), dFdy(viewPosition));
    float vLen = length(vCross);
    vec3 viewNormal = vLen > 0.0001 ? vCross / vLen : vec3(0.0, 0.0, 1.0);

    float viewLen = length(viewPosition);
    vec3 viewDir = viewLen > 0.0001 ? -viewPosition / viewLen : vec3(0.0, 0.0, 1.0);

    float facing = clamp(abs(dot(viewNormal, viewDir)), 0.0, 1.0);
    float fwFacing = clamp(fwidth(facing), 0.0, 0.5);
    float pixelFootprint = clamp(length(fwidth(worldPos)), 0.0, 0.5);
    float aaSpread = clamp(fwFacing * 1.4 + pixelFootprint * 1.2, 0.0, 0.65);

    // 2. Real-time clock & HP / Impact uniform unpacking
    float sec = mod(GameTime * 1200.0, 240.0);
    float t = sec * 1.15;
    float detailFilter = 1.0 / (1.0 + pixelFootprint * 1.8);

    float life = clamp(BarrierState.x, 0.0, 1.0);
    float hitAge = max(BarrierState.y, 0.0);
    float shatter = clamp(BarrierState.z, 0.0, 1.0);
    float isDome = BarrierState.w;
    float damage = clamp(1.0 - life, 0.0, 1.0);
    float barrierRadius = max(BarrierOrigin.w, 1.0);
    vec3 localPos = worldPos - BarrierOrigin.xyz;
    float impactDist = length(worldPos - ImpactPos.xyz);

    // Gate sharp crystalline fractures & shockwaves to hex plates via explicit uniform flag (preserves 1st-person FP views)
    float plateMask = clamp(ImpactPos.w, 0.0, 1.0);

    // 3. HP-driven procedural 3D Voronoi crystal fractures & subtle shard facet tilt
    float crackGlow = 0.0;
    float crackCore = 0.0;
    float criticalPulse = 0.0;
    vec3 shadeNormal = viewNormal;

    if ((damage > 0.14 || shatter > 0.01) && plateMask > 0.01) {
        float impactStress = 1.0 - smoothstep(0.15, barrierRadius * 1.15, impactDist);
        float stressMask = clamp(smoothstep(0.14, 0.85, damage) * 0.78
                               + smoothstep(0.10, 0.65, damage) * impactStress * 0.62
                               + shatter * 0.65, 0.0, 1.0);

        float crackFreq = mix(2.15, 1.48, isDome);
        vec3 crackWarp = vec3(
            fbm(localPos.xy * 3.1) - 0.5,
            fbm(localPos.yz * 3.1) - 0.5,
            fbm(localPos.zx * 3.1) - 0.5
        ) * 0.18;
        vec2 vMain = voronoiCrack3D(localPos * crackFreq + crackWarp);
        float crackAA = clamp(pixelFootprint * crackFreq * 1.35, 0.012, 0.095);
        float crackW = mix(0.018, 0.058, stressMask) + crackAA;
        float mainEdge = (1.0 - smoothstep(0.0, crackW, vMain.x)) * stressMask;

        // Secondary spiderweb hairlines emerge when barrier drops below 50% HP
        float fineEdge = 0.0;
        if (stressMask > 0.42) {
            vec2 vFine = voronoiCrack3D(localPos * (crackFreq * 2.15) - crackWarp * 1.4);
            float fineAA = clamp(pixelFootprint * crackFreq * 2.4, 0.018, 0.12);
            float fineW = mix(0.014, 0.042, stressMask) + fineAA;
            fineEdge = (1.0 - smoothstep(0.0, fineW, vFine.x)) * smoothstep(0.42, 0.88, stressMask) * 0.68;
        }

        // Only open a subset of cell edges at light damage, expanding to full web near break
        float cellGate = smoothstep(0.88 - stressMask * 0.92, 0.96 - stressMask * 0.82, vMain.y);
        float activeCrack = max(mainEdge * mix(cellGate, 1.0, smoothstep(0.55, 0.92, stressMask)), fineEdge) * plateMask;

        crackCore = smoothstep(0.45, 0.92, activeCrack);
        crackGlow = activeCrack * (0.75 + 0.55 * stressMask) * detailFilter;
        criticalPulse = smoothstep(0.62, 0.95, damage) * (0.5 + 0.5 * sin(t * 7.5 + vMain.y * 6.28318));

        // Subtle broken-crystal facet tilt per Voronoi shard so cracked panels catch angled specular highlights
        vec3 shardJitter = (hash33(vec3(vMain.y * 17.3, vMain.y * 31.7, vMain.y * 47.1)) - 0.5) * (0.24 * stressMask * plateMask);
        vec3 tiltedRaw = viewNormal + shardJitter;
        float tiltedLen = length(tiltedRaw);
        if (tiltedLen > 0.0001) {
            shadeNormal = tiltedRaw / tiltedLen;
        }
    }

    // 4. Highlight reflection on hex plate facets (guarded against anti-parallel half-vectors and distant sparkle)
    float specExp1 = mix(36.0, 12.0, aaSpread);
    float specExp2 = mix(20.0, 8.0, aaSpread);
    float specAtten = 1.0 / (1.0 + aaSpread * 1.6);

    vec3 keyLight = normalize(vec3(-0.35, 0.75, 0.55));
    vec3 half1Raw = keyLight + viewDir;
    float half1Len = length(half1Raw);
    vec3 half1 = half1Len > 0.0001 ? half1Raw / half1Len : shadeNormal;
    float ndh1 = max(0.0, dot(shadeNormal, half1));
    float spec1 = pow(max(ndh1, 1.0e-5), specExp1) * step(1.0e-5, ndh1) * specAtten;

    vec3 fillLight = normalize(vec3(0.55, -0.25, 0.75));
    vec3 half2Raw = fillLight + viewDir;
    float half2Len = length(half2Raw);
    vec3 half2 = half2Len > 0.0001 ? half2Raw / half2Len : shadeNormal;
    float ndh2 = max(0.0, dot(shadeNormal, half2));
    float spec2 = pow(max(ndh2, 1.0e-5), specExp2) * step(1.0e-5, ndh2) * specAtten;

    // 5. Chromatic Fresnel bevel & fwidth-stabilized crystalline edge glow
    float invFacing = max(1.0 - facing, 0.0);
    float safeInv = max(invFacing, 1.0e-5);
    float invMask = step(1.0e-5, invFacing);
    float edgeR = pow(safeInv, 3.2) * invMask;
    float edgeG = pow(safeInv, 2.5) * invMask;
    float edgeB = pow(safeInv, 2.0) * invMask;
    float rimDamp = 1.0 / (1.0 + fwFacing * 1.8 + pixelFootprint * 1.2);
    float rimGlow = pow(safeInv, 4.8) * invMask * rimDamp;
    float crystalRim = smoothstep(0.60 - fwFacing * 0.75, 0.92 + fwFacing * 0.5, invFacing) * rimDamp;
    float bevelPhase = sin(dot(localPos, vec3(3.4, 2.9, 3.1)) + t * 1.6) * 0.5 + 0.5;
    vec3 bevelChroma = mix(vec3(0.28, 0.88, 1.0), vec3(0.76, 0.54, 1.0), bevelPhase * 0.55) * crystalRim * 0.36;

    // 6. Barrier pulse and crackling mana arcs (real-time GameTime calibration, anchored to barrier)
    float localDist = length(localPos.xz);
    float pulse1 = sin(localPos.y * 1.5 - t * 2.0 + localDist * 1.2);
    float pulse2 = cos(localDist * 2.5 - t * 2.8);
    float shimmer = 0.5 + 0.5 * (pulse1 * 0.55 + pulse2 * 0.45);

    vec2 arcCoord = localPos.xy * 2.8 + vec2(t * 0.6, -t * 0.4);
    float arcNoise = fbm(arcCoord);
    float arcBase = max(0.0, arcNoise - 0.58) * 2.38;
    float manaArcs = arcBase * arcBase * arcBase * 1.8 * detailFilter;

    // 7. True-origin expanding impact shockwave + localized strike sparks
    float hitFactor = smoothstep(0.12, 0.85, vertexColor.r);
    float waveDecay = exp(-hitAge * 0.24) * step(hitAge, 18.0);
    float waveFrontR = hitAge * 0.24;
    float waveDelta = (impactDist - waveFrontR) / 0.28;
    float impactWaveRing = exp(-(waveDelta * waveDelta)) * waveDecay;
    float trailMask = 1.0 - smoothstep(max(waveFrontR - 0.85, 0.0), waveFrontR + 0.12, impactDist);
    float trailOsc = max(0.0, sin((impactDist - waveFrontR) * 14.0)) * trailMask * waveDecay * 0.45;
    float ripple1 = sin(impactDist * 8.0 - t * 11.0) * hitFactor;
    float ripple2 = cos(impactDist * 15.0 - t * 17.0) * hitFactor;
    float hitRipple = max(0.0, ripple1 * 0.55 + ripple2 * 0.30) + (impactWaveRing * 1.15 + trailOsc) * plateMask;
    float sparkNoise = max(noise(localPos.xz * 5.0 + vec2(t * 2.6, -t * 2.0)), 1.0e-5);
    float hitSparks = pow(sparkNoise, 3.5) * max(hitFactor, impactWaveRing * 0.85) * 3.5 * detailFilter;

    // 8. Barrier color palette & dynamic fracture coloration
    vec3 darkBlue = vec3(0.02, 0.07, 0.22);
    vec3 cyan = vec3(0.06, 0.82, 1.0);

    vec3 basePlate = mix(darkBlue, cyan, edgeB * 0.75);
    vec3 baseColor = mix(basePlate, vertexColor.rgb, 0.50);
    vec3 rimColor = vec3(0.05 + 0.90 * edgeR, 0.65 + 0.35 * edgeG, 1.0);

    vec3 crackMidCol = mix(vec3(0.45, 0.94, 1.0), vec3(0.92, 0.56, 1.0), criticalPulse * 0.75);
    vec3 crackHotCol = mix(vec3(0.95, 0.99, 1.0), vec3(1.0, 0.76, 0.88), criticalPulse * 0.45);
    vec3 crackColor = crackMidCol * crackGlow * 1.35 + crackHotCol * crackCore * (1.25 + 0.65 * criticalPulse);

    vec3 color = baseColor * (0.80 + 0.25 * shimmer);
    color += rimColor * (edgeB * 0.85 + rimGlow * 0.70 + crystalRim * 0.24) + bevelChroma;
    color += vec3(0.85, 0.98, 1.0) * (spec1 * 0.85) + vec3(0.30, 0.75, 1.0) * (spec2 * 0.30);
    color += vec3(0.50, 0.90, 1.0) * manaArcs;
    color += vec3(0.85, 0.97, 1.0) * hitRipple;
    color += vec3(1.0, 1.0, 1.0) * hitSparks;
    color += crackColor;

    // 9. Keep center clearer to see through while keeping edges, ripples & fractures crisp
    float alpha = vertexColor.a * (0.24 + 0.76 * edgeB);
    alpha = clamp(alpha + hitFactor * 0.35 + manaArcs * 0.25 + hitRipple * 0.32 + spec1 * 0.40 + crackGlow * 0.58 + crackCore * 0.35, 0.0, 1.0);

    alpha *= ColorModulator.a;
    color *= ColorModulator.rgb;

    // GPU-safe single terminal discard at end of shader
    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(color, alpha);
}
