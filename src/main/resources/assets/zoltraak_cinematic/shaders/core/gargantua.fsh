#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Pass 1: Adaptive Schwarzschild Geodesic + Analytic Thin-Disk & Relativistic Hypernova Shader (First-Principles Clean-Room Shader)
// Integrates exact null geodesics (a = -1.5 * r_s * h^2 * x / r^5) via symplectic Velocity Verlet with
// zero-grain analytic equatorial plane crossings, 2-phase time-invariant Keplerian flow, and Analytic Act 4 Hypernova + Helical GRB Jets.
// Outputs RGBA16F: RGB = HDR Black Hole Radiance (scaled by 0.01), A = Background Transmittance (1.0 - alpha)

uniform sampler2D DepthSampler;
uniform sampler2D NoiseSampler;

in vec2 vUv;
out vec4 fragColor;

uniform mat4 InverseProjectionMat;
uniform vec4 HoleCentre;
uniform vec4 SpinAxis;
uniform vec4 HoleState;
uniform vec4 DiskShape;
uniform vec4 DiskU;

const float SKY_DEPTH_THRESHOLD = 0.9999;
const int MAX_GEODESIC_STEPS = 120;
const float PI = 3.14159265;
const float TWO_PI = 6.283185307;

float saturate(float x) {
    return clamp(x, 0.0, 1.0);
}

vec3 saturate(vec3 x) {
    return clamp(x, vec3(0.0), vec3(1.0));
}

float atan2(float y, float x) {
    if (x > 0.0) {
        return atan(y / x);
    } else if (x == 0.0) {
        if (y > 0.0) return PI / 2.0;
        if (y < 0.0) return -(PI / 2.0);
        return 0.0;
    } else {
        if (y >= 0.0) return atan(y / x) + PI;
        return atan(y / x) - PI;
    }
}

// 3D lattice value noise interpolated from the 512x512 NoiseSampler.b white-noise channel (used by Act 4 shock shell & polar jets)
float noise(in vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    vec2 uv0 = (p.xy + vec2(37.0, 17.0) * p.z) + f.xy;
    vec2 uv1 = uv0 + vec2(37.0, 17.0);
    float r0 = textureLod(NoiseSampler, (uv0 + 0.5) / 512.0, 0.0).b;
    float r1 = textureLod(NoiseSampler, (uv1 + 0.5) / 512.0, 0.0).b;
    return -1.0 + 2.0 * mix(r0, r1, f.z);
}

// Evaluates 3 seamless integer-period stretched orbital plasma layers at a bounded Keplerian phase shift (3 textureLod, zero +Z seam)
float evalDiskStreaks(float azimTurns, float rLog, float rLin, float phiShift) {
    // Broad luminous orbital gas bands (exact integer period 1.0 -> 360-deg seamless, 6:1 orbital elongation)
    vec2 uvBroad = vec2(azimTurns * 1.0 + phiShift, rLin * 0.26);
    float rBroad = textureLod(NoiseSampler, uvBroad, 0.0).r;
    float s0 = clamp((rBroad - 0.255) * 2.38, 0.0, 1.0);

    // Medium silky plasma filaments (integer period 2.0, subtle natural orbital drag)
    vec2 uvMid = vec2(azimTurns * 2.0 + phiShift * 1.35 - rLog * 0.12, rLin * 0.58 + 0.37);
    float gMid = textureLod(NoiseSampler, uvMid, 0.0).g;
    float s1 = clamp(gMid * 1.44, 0.0, 1.0);

    // Fine delicate glowing orbital striations (integer period 3.0)
    vec2 uvFine = vec2(azimTurns * 3.0 + phiShift * 1.85 - rLog * 0.18, rLin * 1.18 + 0.71);
    float rFine = textureLod(NoiseSampler, uvFine, 0.0).r;
    float s2 = clamp((rFine - 0.255) * 2.38, 0.0, 1.0);

    // Continuous cohesive Interstellar plasma with rich bright/dark orbital lanes (never punches empty cartoon holes)
    float baseGas = mix(0.30, 1.18, s0 * 0.54 + s1 * 0.46);
    float filaments = mix(0.56, 1.48, s1 * 0.52 + s2 * 0.48);
    return baseGas * filaments;
}

// Exact Analytic Accretion Disk Evaluator called ONLY at curved geodesic y = 0 crossings (6 textureLod total per crossing!)
// Features 2-phase time-invariant differential Keplerian advection, Interstellar blackbody coupling, and curved-ray Doppler beaming
void sampleAccretionDisk(
    vec3 pHit, vec3 rayDirHit, float rHit,
    float discInner, float discOuter, float baseScale,
    float timeSec, float crit, float vacuumFreeze,
    float blastProg, bool isBlasting, float diskSurvive,
    float aberrationMode, int crossingIdx,
    inout vec3 color, inout float alpha
) {
    if (diskSurvive <= 0.001) return;

    float rEff = rHit;
    if (isBlasting) {
        float shredT = clamp(blastProg / 0.065, 0.0, 1.0);
        float shredOut = pow(max(shredT, 1.0e-6), 0.72) * step(1.0e-6, shredT) * 1.15 * baseScale;
        rEff = max(rHit - shredOut, discInner * 0.5);
    }

    float discSpan = max(discOuter - discInner, 0.25);
    float uRad = (rEff - discInner) / discSpan;
    if (uRad <= 0.0 || uRad >= 1.0) {
        return;
    }

    // Crisp yet anti-aliased inner ISCO edge + silky golden-amber outer wing feather into daytime/night skies
    float innerRamp = smoothstep(0.0, 0.055, uRad);
    float outerFade = 1.0 - smoothstep(0.42, 1.0, uRad);
    float outerSoft = outerFade * outerFade * mix(0.68, 1.0, outerFade);
    float radEnv = innerRamp * mix(outerSoft, outerFade, 0.28);
    if (radEnv <= 1.0e-4) {
        return;
    }

    // 2-Phase Periodic Differential Keplerian Flow: inner ISCO visibly orbits ~5x faster than outer dust
    // while phase offsets remain strictly bounded in [-0.5, +0.5] so spirals NEVER wind into vinyl-record grooves at any gameTime
    float invBase = 1.0 / max(baseScale, 0.25);
    float rLog = log(max(rEff * invBase, 0.35));
    float rLin = (rEff - discInner) * invBase;
    float azimTurns = atan2(-pHit.x, -pHit.z) * (1.0 / TWO_PI);

    float critPow15 = pow(max(crit, 1.0e-6), 1.5) * step(1.0e-6, crit);
    float flowSpeed = (1.0 + 1.55 * critPow15) * (1.0 + 1.60 * vacuumFreeze);
    float flowClock = timeSec * 0.075 * flowSpeed;

    float omega = 1.35 / pow(max(uRad + 0.28, 0.15), 1.25);
    float phase0 = fract(flowClock);
    float phase1 = fract(flowClock + 0.5);
    float blendW = abs(2.0 * phase0 - 1.0);
    blendW = blendW * blendW * (3.0 - 2.0 * blendW);

    float shift0 = (phase0 - 0.5) * 0.16 * omega;
    float shift1 = (phase1 - 0.5) * 0.16 * omega;

    float tex0 = evalDiskStreaks(azimTurns, rLog, rLin, shift0);
    float tex1 = evalDiskStreaks(azimTurns, rLog, rLin, shift1);
    float diskTex = mix(tex0, tex1, blendW);

    // Subtle organic concentric orbital shear bands (Saturn/Interstellar ring rhythm, never hard dark gaps)
    float ringBand = 0.84 + 0.16 * sin(rLog * 13.5 + diskTex * 1.9) * cos(rLog * 6.2 - 0.7);
    float plasmaDensity = diskTex * ringBand;

    // Grazing-angle slab optical depth: crisp & translucent top-down, lush luminous limb brightening when viewed near edge-on
    float sinInc = abs(rayDirHit.y);
    float optPath = clamp(0.76 / max(sinInc, 0.30), 0.76, 2.35);

    // Calibrated radial blackbody radiance profile (~12-15% softer inner peak preserves swirling plasma filaments on approaching Doppler side)
    float radCore = 1.0 / (uRad * uRad * 13.5 + 0.068);
    float baseRadiance = radCore * 58.0 * radEnv * optPath;

    // Interstellar blackbody color temperature: blazing white-gold ISCO -> solar gold mid-disk -> warm golden-amber outer wings (daytime sky friendly)
    float innerHeat = 1.0 - smoothstep(0.0, 0.28, uRad);
    float outerCool = smoothstep(0.24, 0.92, uRad);
    vec3 thermalCol = mix(vec3(1.24, 0.88, 0.46), vec3(1.12, 1.04, 0.96), innerHeat);
    thermalCol = mix(thermalCol, vec3(1.30, 0.62, 0.18), outerCool);

    // Couple local filament density to blackbody temperature (dense hot streams glow whiter, thinner dust lanes glow warm golden-amber)
    float filamentTemp = smoothstep(0.30, 1.35, plasmaDensity);
    vec3 filamentTint = mix(vec3(1.20, 0.68, 0.28), vec3(1.10, 1.02, 0.92), filamentTemp);
    thermalCol *= filamentTint;

    if (crit > 0.01) {
        float innerCritMask = (1.0 - smoothstep(0.0, 0.65, uRad));
        thermalCol = mix(thermalCol, vec3(1.08, 1.24, 1.62), crit * crit * innerCritMask * 0.48);
    }

    // Physically exact curved-ray Relativistic Doppler Beaming (orbital tangent projected onto local photon direction toward camera)
    float rPlanar = max(length(pHit.xz), 1.0e-4);
    vec3 orbitalDir = vec3(-pHit.z, 0.0, pHit.x) / rPlanar;
    float losCos = clamp(dot(orbitalDir, -rayDirHit), -1.0, 1.0);
    float beta = mix(0.11, 0.40, pow(max(1.0 - uRad, 1.0e-5), 0.72)) * (1.0 + 0.14 * crit);
    float dopplerD = clamp(1.0 / max(1.0 - beta * losCos, 0.38), 0.52, 1.98);
    float dopplerBeam = clamp(dopplerD * dopplerD, 0.40, 2.38);

    float blueShift = clamp((dopplerD - 1.0) * 1.45, 0.0, 1.0);
    float redShift = clamp((1.0 - dopplerD) * 1.85, 0.0, 1.0);
    float chromaBoost = aberrationMode > 1.5 ? 1.35 : 1.0;
    vec3 dopplerTint = mix(vec3(1.0), vec3(0.80, 0.95, 1.30), clamp(blueShift * 0.68 * chromaBoost, 0.0, 0.90));
    dopplerTint = mix(dopplerTint, vec3(1.22, 0.64, 0.32), clamp(redShift * 0.74 * chromaBoost, 0.0, 0.90));

    vec3 emission = thermalCol * dopplerTint * (baseRadiance * plasmaDensity * dopplerBeam);

    // Secondary/tertiary gravitationally lensed crossings form the razor-thin Interstellar inner photon ring
    if (crossingIdx >= 1) {
        emission *= 1.12;
    }

    if (crit > 0.001) {
        float vacuumOuterDim = 1.0 - vacuumFreeze * 0.38 * smoothstep(0.18, 0.85, uRad);
        emission *= (1.0 + 1.25 * crit * crit) * vacuumOuterDim;
    }

    emission = max(vec3(0.0), emission) * diskSurvive;

    // Couple background sky opacity strictly to glowing plasma radiance + core density so faint outer dust melts cleanly into bright daytime skies
    float hitLuma = dot(emission, vec3(0.299, 0.587, 0.114));
    float lumaMask = smoothstep(4.0, 58.0, hitLuma);
    float coreDensity = mix(0.12, 0.88, 1.0 - smoothstep(0.0, 0.62, uRad));
    float hitAlpha = clamp(radEnv * plasmaDensity * 0.55 * optPath, 0.0, 0.92) * lumaMask * coreDensity * diskSurvive;

    color += (1.0 - alpha) * emission;
    alpha = clamp(alpha + (1.0 - alpha) * hitAlpha, 0.0, 1.0);
}

// Evaluates an analytic point on the expanding turbulent supernova nebula shell (Rayleigh-Taylor webs + Cherenkov limb, zero soap-bubble circle)
void evaluateSupernovaShellHit(
    vec3 pHit, vec3 rdLocal, float blastProg, float timeSec, float shellLife, bool isFrontWall,
    inout vec3 blastColor, inout float blastAlpha
) {
    vec3 dirU = normalize(pHit + vec3(1.0e-5));
    float spin = blastProg * 0.42;
    float cSpin = cos(spin);
    float sSpin = sin(spin);
    vec3 rotDir = vec3(dirU.x * cSpin - dirU.z * sSpin, dirU.y, dirU.x * sSpin + dirU.z * cSpin);

    // Domain-warped 3D ridged Rayleigh-Taylor plasma filaments (3 noise calls = 6 textureLod, 100% seamless on sphere)
    float n1 = noise(rotDir * 3.8 - vec3(0.0, blastProg * 1.9, timeSec * 0.08));
    float n2 = noise(rotDir * 8.4 + vec3(n1 * 1.35, -blastProg * 3.0, n1 * 0.95));
    float n3 = noise(rotDir * 17.5 - vec3(n2 * 0.85, blastProg * 4.4, n1 * 0.80));

    float r1 = 1.0 - abs(n1);
    float r2 = 1.0 - abs(n2);
    float r3 = 1.0 - abs(n3);
    float ridgeSum = clamp(r1 * 0.44 + r2 * 0.36 + r3 * 0.20, 0.0, 1.0);
    float webBase = smoothstep(0.32, 0.94, ridgeSum);
    float web = pow(max(webBase, 1.0e-6), 1.85) * step(1.0e-6, webBase);
    float veil = smoothstep(-0.32, 0.78, n1 * 0.62 + n2 * 0.38);

    // Polar energy concentration where GRB jets heat the north & south caps
    float polarBias = pow(max(abs(dirU.y), 1.0e-6), 3.2) * step(1.0e-6, abs(dirU.y));
    float eqBias = exp(-(dirU.y * dirU.y) * 9.5);

    // Organic Fresnel limb modulated by turbulent plasma webs + smooth edgeFeather at mu -> 0 so the exact sphere boundary
    // never forms a hard compass-circle cliff (the noise-warped outer Cherenkov halo takes over seamlessly past the limb)
    float mu = abs(dot(dirU, rdLocal));
    float invMu = clamp(1.0 - mu, 0.0, 1.0);
    float edgeFeather = smoothstep(0.0, 0.24, mu);
    float limbSoft = pow(max(invMu, 1.0e-6), 1.55) * step(1.0e-6, invMu) * edgeFeather;
    float limbCrest = pow(max(invMu, 1.0e-6), 3.0) * step(1.0e-6, invMu) * smoothstep(0.0, 0.34, mu);

    // Front wall stays crisper & slightly brighter; back wall adds deep translucent cosmic nebula volume
    float wallScale = isFrontWall ? 1.0 : 0.62;
    float plasmaDensity = (veil * 0.26 + web * 1.40) * mix(0.14 * edgeFeather, 1.0, limbSoft)
                        + web * limbCrest * 1.65
                        + (polarBias * 0.45 + eqBias * 0.30) * (0.35 + web * 0.95) * limbSoft;

    // Astrophysical Supernova Chromatic Cooling: Electric Cherenkov Cyan-Blue -> Incandescent Gold -> Warm Amber & Cosmic Indigo
    float cool = smoothstep(0.06, 0.78, blastProg);
    vec3 shockFrontCol = mix(vec3(0.56, 1.08, 2.15), vec3(1.52, 1.12, 0.56), cool);
    vec3 filamentHotCol = mix(vec3(1.65, 1.44, 1.12), vec3(1.48, 0.84, 0.34), cool);
    vec3 nebulaShadowCol = mix(vec3(0.52, 0.34, 1.05), vec3(0.95, 0.34, 0.18), cool);

    vec3 shellCol = mix(nebulaShadowCol, filamentHotCol, smoothstep(0.12, 0.72, web * 0.75 + veil * 0.25));
    shellCol = mix(shellCol, shockFrontCol, clamp(limbCrest * 0.82 + polarBias * 0.55, 0.0, 0.92));

    float energyAmp = mix(88.0, 18.0, smoothstep(0.04, 0.76, blastProg)) * shellLife * wallScale;
    vec3 emit = shellCol * (plasmaDensity * energyAmp);
    float wallAlpha = clamp(plasmaDensity * 0.24 * shellLife * wallScale, 0.0, 0.48);

    blastColor += (1.0 - blastAlpha * 0.65) * emit;
    blastAlpha = clamp(blastAlpha + (1.0 - blastAlpha) * wallAlpha, 0.0, 0.85);
}

// Evaluates the Brand-New Act 4 Analytic Relativistic Hypernova (zero soap-bubble outline, zero plastic ring, ~4x faster!):
// 1. Collapsing Singularity Magnetar Core + Diffraction Cross-Flare
// 2. Analytic Dual-Hemisphere Turbulent Supernova Nebula + Organic Rippled Cherenkov Halo
// 3. Shredded Accretion Disk Plasma Tsunami (torn spiral ribbons + supersonic radial ejecta streamers)
// 4. Helical Relativistic Gamma-Ray Burst (GRB) Polar Jets + Polar Shell Breakout Flares
void evaluateRelativisticDetonation(
    vec3 roLocal, vec3 rdLocal, float sceneDistUnits, float baseScale,
    float blastProg, float timeSec,
    inout vec3 color, inout float alpha
) {
    // Sedov-Taylor blast wave expansion from initial singularity breakaway out to full horizon sweep
    float sedov = pow(max(blastProg, 1.0e-4), 0.54);
    float shockR = 0.45 * baseScale + 12.2 * sedov;
    float shellDecay = 1.0 - smoothstep(0.26, 0.88, blastProg);
    float shellLife = smoothstep(0.0, 0.028, blastProg) * pow(max(shellDecay, 1.0e-6), 1.25) * step(1.0e-6, shellDecay);

    vec3 blastColor = vec3(0.0);
    float blastAlpha = 0.0;

    // 1. Singularity Collapse Flash -> Cooling Magnetar Remnant Star + 4-Point Diffraction Cross-Flare
    float coreFade = 1.0 - smoothstep(0.08, 0.52, blastProg);
    if (coreFade > 0.002) {
        float tCore = clamp(-dot(roLocal, rdLocal), 0.0, sceneDistUnits);
        vec3 pClosest = roLocal + rdLocal * tCore;
        float bCore = length(pClosest);
        float snapDelta = (blastProg - 0.018) / 0.045;
        float snapPeak = exp(-(snapDelta * snapDelta));

        float coreGrowT = clamp(blastProg * 3.2, 0.0, 1.0);
        float rCore = mix(0.11, 0.24, pow(max(coreGrowT, 1.0e-6), 0.55) * step(1.0e-6, coreGrowT)) * baseScale;
        float coreRatio = bCore / max(rCore, 0.03);
        float coreGlow = 1.0 / (coreRatio * coreRatio * coreRatio + 0.042);
        coreGlow *= (1.0 - smoothstep(0.30 * rCore, 4.2 * rCore, bCore));

        // 4-point optical star cross-glint aligned with equatorial plane and polar spin axis
        float axY = abs(pClosest.y) / max(baseScale, 0.25);
        float axXZ = length(pClosest.xz) / max(baseScale, 0.25);
        float spikeH = exp(-axY * 14.0) * exp(-axXZ * 0.95);
        float spikeV = exp(-axXZ * 14.0) * exp(-axY * 0.85);
        float starSpikes = (spikeH + spikeV) * (0.45 + 1.35 * snapPeak) * (1.0 - smoothstep(0.12, 0.42, blastProg));

        float coreWisp = noise(normalize(pClosest + vec3(1.0e-4)) * 5.2 - rdLocal * 0.45 - vec3(0.0, blastProg * 3.0, 0.0)) * 0.26 + 0.80;
        vec3 earlyBlueWhite = mix(vec3(0.76, 1.18, 2.05), vec3(1.56, 1.44, 1.28), smoothstep(0.0, 0.06, blastProg));
        vec3 magnetarCol = mix(vec3(0.88, 1.18, 1.85), vec3(1.52, 1.06, 0.54), smoothstep(0.14, 0.48, blastProg));
        vec3 coreCol = mix(earlyBlueWhite, magnetarCol, smoothstep(0.05, 0.16, blastProg));

        float coreAmp = (7.5 + 32.0 * snapPeak) * coreFade;
        blastColor += coreCol * (coreGlow * coreWisp * coreAmp + starSpikes * 85.0 * coreFade);
        blastAlpha = max(blastAlpha, clamp((1.0 - exp(-coreGlow * coreFade * 0.035)) * 0.65, 0.0, 0.78));
    }

    // 2. Analytic Dual-Hemisphere Turbulent Supernova Nebula Shell + Organic Rippled Outer Cherenkov Shock Halo
    float b = dot(roLocal, rdLocal);
    float cShell = dot(roLocal, roLocal) - shockR * shockR;
    float dShell = b * b - cShell;

    if (shellLife > 0.002 && dShell > 0.0) {
        float sShell = sqrt(dShell);
        float tFront = -b - sShell;
        float tBack = -b + sShell;
        if (tFront > 0.0 && tFront <= sceneDistUnits) {
            evaluateSupernovaShellHit(roLocal + rdLocal * tFront, rdLocal, blastProg, timeSec, shellLife, true, blastColor, blastAlpha);
        }
        if (tBack > 0.0 && tBack <= sceneDistUnits) {
            evaluateSupernovaShellHit(roLocal + rdLocal * tBack, rdLocal, blastProg, timeSec, shellLife, false, blastColor, blastAlpha);
        }
    }

    // Turbulent rippled outer shock halo (perturbs shockR +-8% by 3D spherical noise -> organic fractured Cherenkov arcs, zero solid white circle!)
    float tCenter = -b;
    if (shellLife > 0.002 && tCenter > 0.0 && tCenter <= sceneDistUnits) {
        vec3 pRim = roLocal + rdLocal * tCenter;
        float impact3D = length(pRim);
        float rimBand = mix(0.32, 1.15, sedov) * max(baseScale, 0.35);
        if (abs(impact3D - shockR) < rimBand * 1.45) {
            vec3 dirRim = pRim / max(impact3D, 1.0e-4);
            float rip1 = noise(dirRim * 4.6 - vec3(0.0, blastProg * 2.2, timeSec * 0.08));
            float rip2 = noise(dirRim * 11.2 + vec3(rip1 * 1.2, -blastProg * 3.5, 0.0));
            float warpedR = shockR * (1.0 + 0.068 * rip1 + 0.025 * rip2);
            float rimDist = (impact3D - warpedR) / max(rimBand * 0.32, 0.07);
            float rimK = rimDist > 0.0 ? 2.6 : 0.95;
            float arcMask = smoothstep(-0.28, 0.78, 1.0 - abs(rip2) * 0.72 + rip1 * 0.28);
            float rimProf = exp(-(rimDist * rimDist) * rimK) * (0.14 + 0.96 * arcMask * arcMask);
            if (rimProf > 0.002) {
                float cool = smoothstep(0.05, 0.74, blastProg);
                vec3 arcTint = mix(vec3(0.54, 1.06, 2.18), vec3(1.56, 1.06, 0.50), cool);
                vec3 outerWisp = mix(vec3(0.75, 0.45, 1.35), vec3(1.32, 0.52, 0.18), cool);
                vec3 rimCol = mix(outerWisp, arcTint, clamp(arcMask, 0.0, 1.0));
                float rimAmp = mix(44.0, 11.0, cool) * shellLife;
                blastColor += (1.0 - blastAlpha * 0.55) * rimCol * (rimProf * rimAmp);
                blastAlpha = max(blastAlpha, clamp(rimProf * 0.18 * shellLife, 0.0, 0.40));
            }
        }
    }

    // 3. Shredded Accretion Disk Plasma Tsunami (torn spiral filaments + supersonic radial blast streamers, zero flat plastic ring!)
    float eqDecay = 1.0 - smoothstep(0.24, 0.80, blastProg);
    float eqLife = smoothstep(0.008, 0.038, blastProg) * pow(max(eqDecay, 1.0e-6), 1.30) * step(1.0e-6, eqDecay);
    if (eqLife > 0.002 && abs(rdLocal.y) > 1.0e-4) {
        float tPlane = -roLocal.y / rdLocal.y;
        if (tPlane > 0.0 && tPlane <= sceneDistUnits) {
            vec3 pEq = roLocal + rdLocal * tPlane;
            float rPlanar = length(pEq.xz);
            float eqFrontBase = mix(0.85 * baseScale, shockR * 1.12, smoothstep(0.0, 0.18, blastProg));
            float eqSpan = mix(0.70, 2.85, sedov) * max(baseScale, 0.35);

            if (rPlanar > 0.22 * baseScale && rPlanar < eqFrontBase + eqSpan * 1.45) {
                float azimTurns = atan2(-pEq.x, -pEq.z) * (1.0 / TWO_PI);
                float rLog = log(max(rPlanar / max(baseScale, 0.25), 0.35));

                // Perturb tsunami leading edge organically so it billows outward like real shredded gas (never a rigid hula hoop!)
                float frontPerturb = textureLod(NoiseSampler, vec2(azimTurns * 2.0 - blastProg * 0.35, 0.25 + blastProg * 0.15), 0.0).r;
                float eqFront = eqFrontBase * (0.90 + 0.22 * frontPerturb);

                // Asymmetric blast profile: crisp front shock edge + wide sweeping plasma wake trailing inward
                float rNorm = (rPlanar - eqFront) / max(eqSpan, 0.25);
                float wakeK = rNorm > 0.0 ? 5.6 : 0.62;
                float wakeProf = exp(-(rNorm * rNorm) * wakeK) * smoothstep(0.22 * baseScale, 0.72 * baseScale, rPlanar);

                if (wakeProf > 0.004) {
                    // Torn Interstellar spiral ribbons stretched outward + supersonic radial ejecta rays (8x/14x azimuthal needles)
                    vec2 uvSpiral = vec2(azimTurns * 2.0 - rLog * 0.36 - blastProg * 0.48, rPlanar * 0.14 - blastProg * 0.55);
                    vec2 uvRays = vec2(azimTurns * 8.0 - rLog * 0.10 - blastProg * 0.20, rPlanar * 0.055 - blastProg * 1.35);
                    vec2 uvFine = vec2(azimTurns * 14.0 + 0.37, rPlanar * 0.095 - blastProg * 1.85);

                    vec2 rgSp = textureLod(NoiseSampler, uvSpiral, 0.0).rg;
                    float sp = clamp((rgSp.r - 0.255) * 2.38, 0.0, 1.0);
                    float ray1 = clamp(textureLod(NoiseSampler, uvRays, 0.0).g * 1.44, 0.0, 1.0);
                    float ray2 = clamp((textureLod(NoiseSampler, uvFine, 0.0).r - 0.255) * 2.38, 0.0, 1.0);

                    float streamers = pow(max(sp * 0.52 + ray1 * 0.32 + ray2 * 0.16, 1.0e-6), 1.65) * step(1.0e-6, sp + ray1);
                    float radialSpikes = pow(max(ray1 * 0.65 + ray2 * 0.35, 1.0e-6), 2.15) * step(1.0e-6, ray1 + ray2);
                    float ejectaTex = streamers * 1.35 + radialSpikes * 1.05;

                    float leadDelta = (rNorm + 0.04) / 0.28;
                    float leadingArc = exp(-(leadDelta * leadDelta)) * smoothstep(0.22, 0.85, sp * 0.6 + ray1 * 0.4);

                    float coolEq = smoothstep(0.06, 0.68, blastProg);
                    vec3 wakeDeep = mix(vec3(1.38, 0.58, 0.18), vec3(1.12, 0.34, 0.10), coolEq);
                    vec3 wakeGold = mix(vec3(1.64, 1.24, 0.66), vec3(1.42, 0.76, 0.28), coolEq);
                    vec3 shockCrest = mix(vec3(0.86, 1.28, 2.05), vec3(1.72, 1.46, 1.08), smoothstep(0.04, 0.32, blastProg));

                    vec3 eqCol = mix(wakeDeep, wakeGold, smoothstep(0.18, 0.88, ejectaTex));
                    eqCol = mix(eqCol, shockCrest, clamp(leadingArc * 0.72, 0.0, 0.85));

                    float optThick = clamp(0.45 / max(abs(rdLocal.y), 0.20), 0.45, 1.85);
                    float eqLumaScale = wakeProf * ejectaTex * optThick * 92.0 * eqLife;
                    blastColor += (1.0 - blastAlpha * 0.55) * eqCol * eqLumaScale;
                    blastAlpha = max(blastAlpha, clamp(wakeProf * ejectaTex * 0.28 * optThick * eqLife, 0.0, 0.62));
                }
            }
        }
    }

    // 4. Helical Relativistic Gamma-Ray Burst (GRB) Polar Jets + Polar Shell Breakout Cocoons (+-SpinAxis / +-Y)
    float jetDecay = 1.0 - smoothstep(0.18, 0.62, blastProg);
    float jetLife = smoothstep(0.0, 0.025, blastProg) * (jetDecay * jetDecay);
    if (jetLife > 0.002) {
        float rdXZ2 = dot(rdLocal.xz, rdLocal.xz);
        float tJet = (rdXZ2 > 1.0e-5) ? (-dot(roLocal.xz, rdLocal.xz) / rdXZ2) : -dot(roLocal, rdLocal);
        if (tJet > 0.0 && tJet <= sceneDistUnits) {
            vec3 pJet = roLocal + rdLocal * tJet;
            float yAbs = abs(pJet.y);
            float rJet = length(pJet.xz);
            float jetStretch = pow(max(clamp(blastProg / 0.20, 0.0, 1.0), 1.0e-5), 0.42);
            float jetLen = mix(2.5, 24.0, jetStretch) * baseScale;
            float pinchW = mix(1.32, 0.40, smoothstep(0.10, 0.58, blastProg));
            float coneW = (0.13 + 0.046 * yAbs) * baseScale * pinchW;
            float yTipFade = 1.0 - smoothstep(jetLen * 0.28, jetLen, yAbs);
            float yEnv = smoothstep(0.18 * baseScale, 1.25 * baseScale, yAbs) * (yTipFade * yTipFade);

            if (yEnv > 0.002 && rJet < coneW * 4.2) {
                float r2 = rJet * rJet;
                float c2 = max(coneW * coneW, 1.0e-4);
                float jetCore = exp(-r2 / (c2 * 0.20));
                float jetSheath = exp(-r2 / (c2 * 1.75));

                // Helical magnetic twist + racing relativistic shock knots along +-Y
                float jetPhi = atan2(pJet.x, pJet.z);
                float helix = 0.62 + 0.38 * sin(yAbs * 2.4 - blastProg * 34.0 + jetPhi * 2.0);
                float kp = 0.5 + 0.5 * sin(yAbs * 1.15 - blastProg * 42.0);
                float kp2 = kp * kp;
                float knotPulse = 0.72 + 0.45 * (kp2 * kp2);
                float jetTurb = noise(vec3(pJet.x * 1.5, yAbs * 0.85 - blastProg * 18.0, pJet.z * 1.5)) * 0.32 + 0.76;
                float jetCool = smoothstep(0.08, 0.56, blastProg);

                // Polar breakout bow-shock flare where each jet punches straight through shockR
                float breakDelta = (yAbs - shockR) / max(0.75 * baseScale, 0.25);
                float breakR = rJet / max(coneW * 2.8, 0.15);
                float breakoutCocoon = exp(-(breakDelta * breakDelta) * 1.65) * exp(-(breakR * breakR) * 0.95) * shellLife * 1.55;

                vec3 coreTint = mix(vec3(1.22, 1.62, 2.45), vec3(1.65, 1.44, 1.12), jetCool * 0.58);
                vec3 sheathTint = mix(vec3(0.42, 0.96, 2.28), vec3(1.48, 0.86, 0.38), jetCool);
                vec3 jetCol = coreTint * (jetCore * 2.15 * knotPulse)
                            + sheathTint * (jetSheath * jetTurb * helix * 1.15 + breakoutCocoon * 1.45);

                float jetAmp = mix(128.0, 30.0, jetCool) * jetLife * yEnv;
                blastColor += jetCol * jetAmp;
                blastAlpha = max(blastAlpha, clamp((jetCore * 0.65 + jetSheath * 0.32 + breakoutCocoon * 0.25) * yEnv * jetLife, 0.0, 0.78));
            }
        }
    }

    color += blastColor;
    alpha = clamp(alpha + blastAlpha * (1.0 - alpha), 0.0, 1.0);
}

void main() {
    float rg = max(HoleCentre.w, 0.0001);
    float openFactor = clamp(HoleState.x, 0.0, 1.0);
    if (openFactor <= 0.0005) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    vec4 clip = vec4(vUv * 2.0 - 1.0, 1.0, 1.0);
    vec4 eye = InverseProjectionMat * clip;
    if (abs(eye.w) < 1.0e-6) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    vec3 rayDir = normalize(eye.xyz / eye.w);
    vec3 centre = HoleCentre.xyz;
    float along = dot(centre, rayDir);

    bool isBlasting = (HoleState.y > 1.002);
    float blastProg = isBlasting ? clamp((HoleState.y - 1.005) / 0.995, 0.0, 1.0) : 0.0;
    float crit = isBlasting ? 1.0 : clamp(HoleState.y, 0.0, 1.0);
    float timeSec = HoleState.z;
    float swallowed = clamp(HoleState.w, 0.0, 10.0);

    float depth = texture(DepthSampler, vUv).r;
    float sceneDistance = 1.0e9;
    bool isActualSky = (depth >= SKY_DEPTH_THRESHOLD);
    if (!isActualSky) {
        vec4 sceneClip = vec4(vUv * 2.0 - 1.0, clamp(depth, 0.0, SKY_DEPTH_THRESHOLD) * 2.0 - 1.0, 1.0);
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

    float massScale = 1.0 + min(swallowed * 0.014, 0.22);
    float openGrowth = isBlasting ? openFactor : smoothstep(0.0, 0.88, openFactor);
    float minScale = isBlasting ? 0.35 : 0.16;
    float baseScale = mix(minScale, 1.0, openGrowth) * massScale;
    float outerScale = clamp(DiskShape.y / 22.0, 0.45, 1.80) * baseScale;
    float uScale = max(rg * 1.65, 0.05);
    float boundRadius = max(7.5, 6.2 * outerScale + 1.5);
    float sceneDistUnits = (!isActualSky) ? (sceneDistance / uScale) : 1.0e5;

    float sedov = isBlasting ? pow(max(blastProg, 1.0e-4), 0.54) : 0.0;
    float shockR = 0.45 * baseScale + 12.2 * sedov;
    float shellHalfThick = mix(0.16, 0.64, sedov);
    float jetStretchBound = isBlasting ? pow(max(clamp(blastProg / 0.20, 0.0, 1.0), 1.0e-5), 0.42) : 0.0;
    float jetBound = (isBlasting && blastProg < 0.62) ? (mix(2.5, 24.0, jetStretchBound) * baseScale + 2.5) : 0.0;
    float blastShellBound = max(shockR * 1.28 + shellHalfThick + 2.0, jetBound);
    float activeBound = isBlasting ? max(boundRadius, blastShellBound) : boundRadius;

    vec3 camPosEye = -centre / uScale;
    float holeDistUnits = length(camPosEye);
    float bProj = dot(camPosEye, rayDir);
    float cSphere = dot(camPosEye, camPosEye) - boundRadius * boundRadius;
    float disc = bProj * bProj - cSphere;
    float root = (disc >= 0.0) ? sqrt(disc) : -1.0;
    float tFar = -bProj + root;

    if (!isBlasting) {
        if (disc < 0.0 || tFar <= 0.0) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
        if (!isActualSky && along > 0.0 && sceneDistance < (along - boundRadius * uScale)) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
    } else if (holeDistUnits > activeBound) {
        float cActive = dot(camPosEye, camPosEye) - activeBound * activeBound;
        float discActive = bProj * bProj - cActive;
        float rootActive = (discActive >= 0.0) ? sqrt(discActive) : -1.0;
        if (discActive < 0.0 || (-bProj + rootActive) <= 0.0) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
        if (!isActualSky && along > 0.0 && sceneDistance < (along - activeBound * uScale)) {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
    }

    // Orthonormal basis mapping eye space into true world black-hole disk coordinates (discNormal = +Y)
    // Zero artificial elevation clamp -> 100% smooth continuous parallax when flying across the equatorial plane
    vec3 axis = normalize(SpinAxis.xyz);

    vec3 diskU;
    if (dot(DiskU.xyz, DiskU.xyz) > 0.25) {
        diskU = normalize(DiskU.xyz - axis * dot(DiskU.xyz, axis));
    } else {
        vec3 refVec = abs(axis.y) < 0.9 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
        diskU = normalize(cross(axis, refVec));
    }
    vec3 diskV = normalize(cross(axis, diskU));

    vec3 roLocal = vec3(dot(camPosEye, diskU), dot(camPosEye, axis), dot(camPosEye, diskV));
    vec3 rdLocal = normalize(vec3(dot(rayDir, diskU), dot(rayDir, axis), dot(rayDir, diskV)));

    float worldGlowFlag = clamp(DiskShape.x, 0.0, 1.0);
    float diskBrightness = clamp(DiskShape.w, 0.0, 2.0);
    float cinematicWeight = clamp(DiskU.w, 0.0, 1.0);
    float lensMult = (SpinAxis.w >= 0.05) ? 1.0 : 0.0;
    float aberrationMode = SpinAxis.w;

    float shadowAlive = isBlasting ? (1.0 - smoothstep(0.0, 0.030, blastProg)) : 1.0;
    float diskSurvive = isBlasting ? (1.0 - smoothstep(0.0, 0.065, blastProg)) : 1.0;

    vec3 color = vec3(0.0);
    float alpha = 0.0;

    float tNear = (disc >= 0.0) ? max(-bProj - root, 0.0) : 0.0;
    bool terrainBlocksVolume = (!isActualSky && tNear >= sceneDistUnits);

    if (diskSurvive > 0.002 && disc >= 0.0 && tFar > 0.0 && !terrainBlocksVolume) {
        float critPow16 = pow(max(crit, 1.0e-6), 1.6) * step(1.0e-6, crit);
        float vacuumFreeze = isBlasting ? 0.0 : smoothstep(0.86, 1.0, crit);
        float critPinch = isBlasting ? 0.78 : (mix(1.0, 0.78, critPow16) - 0.14 * vacuumFreeze);

        // Exact Schwarzschild metric scale: r_s = 0.42 * baseScale -> photon sphere 0.63 -> apparent shadow b_crit = 1.091 * baseScale
        float blastLensScale = isBlasting ? (1.0 - smoothstep(0.0, 0.14, blastProg)) : 1.0;
        float effLensMult = lensMult * blastLensScale;
        float rs = 0.42 * baseScale;
        float rPhoton = 1.5 * rs;
        float rHorizon = (effLensMult > 0.05) ? (rs * shadowAlive) : (0.68 * baseScale * shadowAlive);
        float discInner = 0.72 * baseScale;
        float discOuter = discInner + 5.25 * outerScale * critPinch;
        float exitBound = boundRadius * 1.04;

        // Quality tier scales adaptive geodesic curvature precision (ZERO grain even on LOW!)
        int cfgSteps = clamp(int(DiskShape.z + 0.5), 32, 128);
        float tierT = clamp((float(cfgSteps) - 32.0) / 96.0, 0.0, 1.0);
        int steps = clamp(int(mix(56.0, 116.0, tierT) + 0.5), 54, MAX_GEODESIC_STEPS);
        float stepFrac = mix(0.140, 0.072, tierT);
        float minStep = mix(0.048, 0.025, tierT) * max(baseScale, 0.25);
        float maxStep = mix(0.68, 0.36, tierT) * max(baseScale, 0.25);

        // Initialize ray at exact bounding-sphere entry with conserved specific angular momentum h^2 = |x x v|^2
        vec3 pos = roLocal + rdLocal * tNear;
        vec3 vel = rdLocal;
        vec3 hVec = cross(pos, vel);
        float h2 = dot(hVec, hVec);
        float gravK = 1.5 * rs * h2 * effLensMult;
        float minAccelR = max(0.40 * baseScale, 0.05);

        float traveled = tNear;
        bool hitShadow = false;
        bool hitTerrain = false;
        int crossingCount = 0;
        float minR = length(pos);
        vec3 minRPos = pos;
        vec3 minRDir = vel;

        for (int i = 0; i < MAX_GEODESIC_STEPS; i++) {
            if (i >= steps || alpha > 0.992) {
                break;
            }

            // Symplectic Velocity Verlet step under exact GR Binet acceleration a = -1.5 * r_s * h^2 * p / r^5
            float rNow = length(pos);
            float rSafe = max(rNow, minAccelR);
            float rSafe2 = rSafe * rSafe;
            vec3 acc = pos * (-gravK / (rSafe2 * rSafe2 * rSafe));

            float speedV = max(length(vel), 0.5);
            float targetArc = clamp((rNow - 0.85 * rs) * stepFrac, minStep, maxStep);
            float dt = targetArc / speedV;

            vec3 velHalf = vel + acc * (0.5 * dt);
            vec3 nextPos = pos + velHalf * dt;

            float nr = length(nextPos);
            float nrSafe = max(nr, minAccelR);
            float nrSafe2 = nrSafe * nrSafe;
            vec3 nextAcc = nextPos * (-gravK / (nrSafe2 * nrSafe2 * nrSafe));
            vec3 nextVel = velHalf + nextAcc * (0.5 * dt);

            vec3 seg = nextPos - pos;
            float segLen2 = max(dot(seg, seg), 1.0e-8);
            float segLen = sqrt(segLen2);
            vec3 segDir = seg / segLen;

            // Continuous closest-approach check to singularity for razor-sharp shadow silhouette & photon-ring tracking
            float tClosest = clamp(-dot(pos, seg) / segLen2, 0.0, 1.0);
            vec3 pClosest = pos + seg * tClosest;
            float rSegMin = length(pClosest);
            if (rSegMin < minR) {
                minR = rSegMin;
                minRPos = pClosest;
                minRDir = segDir;
            }

            bool segHitsHorizon = (shadowAlive > 0.001 && rSegMin < rHorizon);

            // 1. Exact Analytic Equatorial Plane Crossing (y = 0) -> 0 grain, 0 banding, 1-2 evaluations per pixel!
            // Strict sign-transition predicate prevents double-counting if a step lands exactly on y = 0.0
            bool crossedPlane = ((pos.y > 0.0 && nextPos.y <= 0.0) || (pos.y < 0.0 && nextPos.y >= 0.0));
            if (crossedPlane && (abs(nextPos.y - pos.y) > 1.0e-6)) {
                float tHit = clamp(-pos.y / (nextPos.y - pos.y), 0.0, 1.0);
                float hitTravel = traveled + segLen * tHit;
                bool beforeTerrain = (isActualSky || hitTravel < sceneDistUnits);
                bool beforeHorizon = (!segHitsHorizon || tHit < tClosest);
                if (beforeTerrain && beforeHorizon) {
                    vec3 pHit = pos + seg * tHit;
                    float rHit = length(pHit);
                    if (rHit >= discInner && rHit <= discOuter) {
                        sampleAccretionDisk(
                            pHit, segDir, rHit,
                            discInner, discOuter, baseScale,
                            timeSec, crit, vacuumFreeze,
                            blastProg, isBlasting, diskSurvive,
                            aberrationMode, crossingCount,
                            color, alpha
                        );
                        crossingCount++;
                    }
                }
            }

            // 2. Zero-Texture Soft Volumetric Edge-On Cushion (invisible top-down; gives lush continuous 3D thickness right through 0.0 deg edge-on)
            vec3 midPos = pos + seg * 0.5;
            float midY = abs(midPos.y);
            float cushionLimit = 0.34 * baseScale;
            if (!segHitsHorizon && midY < cushionLimit && (isActualSky || (traveled + segLen * 0.5) < sceneDistUnits)) {
                float grazing = 1.0 - abs(segDir.y);
                float edgeWeight = grazing * grazing * grazing;
                if (edgeWeight > 0.025) {
                    float rMidXZ = length(midPos.xz);
                    if (rMidXZ >= discInner * 0.90 && rMidXZ <= discOuter) {
                        float uMid = clamp((rMidXZ - discInner) / max(discOuter - discInner, 0.25), 0.0, 1.0);
                        float hSlab = (0.062 + 0.060 * (1.0 - uMid)) * baseScale;
                        float yRatio = midY / max(hSlab, 0.01);
                        float yProf = exp(-(yRatio * yRatio));
                        float rEnv = smoothstep(0.0, 0.07, uMid) * (1.0 - smoothstep(0.35, 1.0, uMid));
                        float cushionWave = 0.80 + 0.20 * sin(rMidXZ * 8.0 + atan2(-midPos.x, -midPos.z) * 2.0 + timeSec * 0.22);
                        float cushionRad = (1.0 / (uMid * uMid * 16.5 + 0.075)) * rEnv * yProf * cushionWave * edgeWeight * segLen * 14.5 * diskSurvive;
                        if (cushionRad > 0.02) {
                            vec3 orbDir = vec3(-midPos.z, 0.0, midPos.x) / max(rMidXZ, 1.0e-4);
                            float losC = clamp(dot(orbDir, -segDir), -1.0, 1.0);
                            float dC = clamp(1.0 / max(1.0 - 0.30 * losC, 0.45), 0.58, 1.75);
                            vec3 cushionTint = mix(vec3(1.14, 0.98, 0.80), vec3(1.30, 0.64, 0.20), smoothstep(0.08, 0.75, uMid));
                            float dopplerRad = cushionRad * dC * dC;
                            color += (1.0 - alpha) * cushionTint * dopplerRad;
                            float cushionAlpha = clamp(dopplerRad * 0.006 * smoothstep(6.0, 48.0, dopplerRad), 0.0, 0.32);
                            alpha = clamp(alpha + (1.0 - alpha) * cushionAlpha, 0.0, 1.0);
                        }
                    }
                }
            }

            if (segHitsHorizon) {
                hitShadow = true;
                break;
            }

            traveled += segLen;
            if (!isActualSky && traveled >= sceneDistUnits) {
                hitTerrain = true;
                break;
            }

            pos = nextPos;
            vel = nextVel;

            if (i > 4 && nr > exitBound && dot(pos, vel) > 0.0) {
                break;
            }
        }

        if (hitShadow) {
            // Event horizon absorbs 100% of background light while preserving crisp foreground accretion disk crossings
            alpha = mix(alpha, 1.0, shadowAlive);
        } else if (!hitTerrain && shadowAlive > 0.001 && effLensMult > 0.05) {
            // Hairline General-Relativistic Photon Ring + Airy Soft Outer Corona (0 texture fetches, tighter razor gleam)
            float invBase = 1.0 / max(baseScale, 0.25);
            float dPh = max(minR - rPhoton, 0.0) * invBase;
            float photonRing = exp(-(dPh * dPh) * 340.0) * 88.0;
            float softCorona = exp(-(dPh * dPh) * 5.6) * (1.0 - smoothstep(0.62, 2.15, dPh)) * 9.0;
            float haloTotal = photonRing + softCorona;
            if (haloTotal > 0.01) {
                float rMinXZ = length(minRPos.xz);
                float hazeDoppler = 1.0;
                vec3 hazeTintShift = vec3(1.0);
                if (rMinXZ > 1.0e-4) {
                    vec3 orbHaze = vec3(-minRPos.z, 0.0, minRPos.x) / rMinXZ;
                    float losHaze = clamp(dot(orbHaze, -minRDir), -1.0, 1.0);
                    hazeDoppler = 1.0 + losHaze * 0.28;
                    hazeTintShift = mix(vec3(1.12, 0.80, 0.58), vec3(0.86, 0.96, 1.22), losHaze * 0.5 + 0.5);
                }
                float critSq = crit * crit;
                vec3 ringTint = mix(vec3(1.22, 1.06, 0.86), vec3(0.90, 1.16, 1.66), critSq * 0.52);
                vec3 coronaTint = mix(vec3(1.18, 0.78, 0.46), vec3(0.86, 1.06, 1.56), critSq * 0.46);
                vec3 haloCol = (ringTint * photonRing + coronaTint * softCorona) * hazeTintShift * (1.0 + 0.95 * critSq) * hazeDoppler;
                color += (1.0 - alpha) * haloCol * shadowAlive;
            }
        }
    }

    float swallowedBoost = 1.0 + swallowed * 0.035;
    float cinematicBoost = 1.0 + cinematicWeight * 0.14 + worldGlowFlag * 0.04;
    float critEnergy = isBlasting ? 1.0 : (1.0 + crit * 0.95);
    float stateEnergy = openFactor * critEnergy * swallowedBoost * diskBrightness * cinematicBoost;
    color *= stateEnergy;

    // Act 4 Analytic Relativistic Hypernova: turbulent supernova nebula shell, shredded accretion tsunami, magnetar core & helical GRB jets
    if (isBlasting) {
        vec3 blastCol = vec3(0.0);
        float blastAlpha = 0.0;
        evaluateRelativisticDetonation(
            roLocal, rdLocal, sceneDistUnits, baseScale,
            blastProg, timeSec,
            blastCol, blastAlpha
        );
        color += blastCol * (openFactor * max(diskBrightness, 0.25) * cinematicBoost);
        alpha = clamp(alpha + blastAlpha * (1.0 - alpha), 0.0, 1.0);
    }

    vec3 encodedHdr = saturate(color * 0.0001) * 100.0;
    float transmittance = clamp(1.0 - alpha * openFactor, 0.0, 1.0);

    fragColor = vec4(encodedHdr, transmittance);
}
