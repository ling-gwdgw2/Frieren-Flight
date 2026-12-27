#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// 3D Volumetric Raymarched Anime Mushroom Cloud & Pyroclastic Fireball

uniform vec4 ColorModulator;
uniform float GameTime;

in vec2 vUv;
in vec4 vColor;
in vec3 vLocalPos;
in vec3 vViewPos;
in vec3 vCamToFragWorld;

out vec4 fragColor;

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

// Shared base SDF for Rising Toroidal Cap + Fire Stem + Ground Base Surge (0 noise hashes)
float evalMushroomBaseSdf(
    vec3 p, float progress, float grow, float rise,
    out float capY, out float torusR, out float torusTube, out float stemRadius
) {
    // 1. Rising Mushroom Cap (starts low wide fireball, buoys upward into flattened toroidal anvil cap)
    capY = mix(-0.18, 0.38, rise);
    float capRadXZ = mix(0.34, 0.62, grow);
    float capRadY = mix(0.32, 0.23, smoothstep(0.14, 0.72, progress));
    vec3 capP = p - vec3(0.0, capY, 0.0);
    float dCapDome = (length(vec3(capP.x / capRadXZ, capP.y / capRadY, capP.z / capRadXZ)) - 1.0) * min(capRadXZ, capRadY);
    torusR = capRadXZ * 0.62;
    torusTube = mix(0.12, 0.20, smoothstep(0.10, 0.65, progress));
    float dCapRing = sdTorus(capP + vec3(0.0, 0.05 * rise, 0.0), vec2(torusR, torusTube));
    float dCap = smin(dCapDome, dCapRing, 0.14);

    // 2. Central Rising Pyroclastic Fire Stem connecting crater floor to mushroom underside
    float stemTop = capY + 0.06;
    float stemBottom = -0.44;
    float stemY = clamp(p.y, stemBottom, stemTop);
    float stemNormH = clamp((p.y - stemBottom) / max(stemTop - stemBottom, 0.05), 0.0, 1.0);
    float invStemH = 1.0 - stemNormH;
    float stemFlare = 1.0 + 0.45 * (invStemH * invStemH) + 0.22 * (stemNormH * stemNormH * stemNormH);
    stemRadius = mix(0.24, 0.14, smoothstep(0.05, 0.75, progress)) * stemFlare;
    float dStem = length(vec3(p.x, p.y - stemY, p.z)) - stemRadius;

    // 3. Rolling Pyroclastic Ground Base Surge Torus hugging terrain seamlessly
    float progClamp = clamp(progress, 0.0, 1.0);
    float surgeGrow = progClamp > 1.0e-6 ? pow(progClamp, 0.46) : 0.0;
    float surgeR = mix(0.22, 0.68, surgeGrow);
    float surgeTube = mix(0.11, 0.14, smoothstep(0.0, 0.40, progress)) * (1.0 - 0.35 * smoothstep(0.65, 1.0, progress));
    float dSurge = sdTorus(p - vec3(0.0, -0.35, 0.0), vec2(surgeR, surgeTube));

    float sdfBase = smin(dCap, dStem, 0.16);
    return smin(sdfBase, dSurge, 0.14);
}

// Exact curved poloidal roll around cap torus + buoyant stem rise + outward base surge roll
vec3 advectMushroomPos(
    vec3 p, vec2 radDirXZ, vec2 toroPos, float axisSafe,
    float capWeight, float stemWeight, float surgeWeight, float ph
) {
    float rollAng = ph * 1.18;
    float cRoll = cos(rollAng);
    float sRoll = sin(rollAng);
    vec2 rotToro = vec2(
        toroPos.x * cRoll - toroPos.y * sRoll,
        toroPos.x * sRoll + toroPos.y * cRoll
    );
    vec2 deltaToro = rotToro - toroPos;
    vec3 capDisp = vec3(radDirXZ * (deltaToro.x * axisSafe), deltaToro.y) * capWeight;
    vec3 stemDisp = vec3(0.0, -ph * 0.40 * stemWeight, 0.0);
    vec3 surgeDisp = vec3(radDirXZ * (-ph * 0.26 * axisSafe), -ph * 0.06) * surgeWeight;
    return p + capDisp + stemDisp + surgeDisp;
}

// Fast 2-octave cauliflower billow (16 hashes per phase, zero coordinate tearing)
float evalPyroBillow(vec3 p) {
    float w1 = worleyBillow3(p);
    float d2 = snoise3(p * 2.25 + vec3(7.3, 13.1, 4.7));
    return clamp(w1 * 0.72 + d2 * 0.28, 0.0, 1.0);
}

// Multi-part Anime Mushroom Cloud SDF: Rising Toroidal Cap + Fire Stem + Ground Base Surge
float evalMushroomField(vec3 p, float progress, float grow, float rise, float seedShift, float sec, out float heat, out float billow, out float outSdfBase) {
    float rBound = length(p);
    if (rBound > 0.96 || p.y < -0.58) {
        heat = 0.0;
        billow = 0.0;
        outSdfBase = 1.0;
        return 0.0;
    }

    float capY, torusR, torusTube, stemRadius;
    float sdfBase = evalMushroomBaseSdf(p, progress, grow, rise, capY, torusR, torusTube, stemRadius);
    outSdfBase = sdfBase;

    // Exact conservative SDF early-out: max outward noise displacement is (1.0 - 0.38) * 0.30 = 0.186,
    // and density is strictly 0 when displacedSdf >= 0.12 (0.186 + 0.12 = 0.306 < 0.32).
    if (sdfBase > 0.32) {
        heat = 0.0;
        billow = 0.0;
        return 0.0;
    }

    vec3 capP = p - vec3(0.0, capY, 0.0);

    // 2-phase variance-preserved toroidal curl-roll advection + buoyant stem rise (zero shear at any sec)
    float rXZ = length(p.xz);
    vec2 radDirXZ = rXZ > 1.0e-5 ? (p.xz / rXZ) : vec2(1.0, 0.0);
    float axisSafe = smoothstep(0.02, 0.16, rXZ);
    vec2 toroPos = vec2(rXZ - torusR, capP.y + 0.05 * rise);
    float toroDist = length(toroPos);
    float capNorm = toroDist / max(torusTube * 2.15, 0.26);
    float capWeight = exp(-capNorm * capNorm) * smoothstep(-0.32, -0.06, capP.y + 0.05 * rise);
    float surgeNorm = (p.y + 0.35) / 0.18;
    float surgeWeight = exp(-surgeNorm * surgeNorm) * smoothstep(0.14, 0.34, rXZ);
    float stemWeight = clamp(1.0 - capWeight, 0.0, 1.0) * (1.0 - surgeWeight * 0.75);

    // sec * 0.50 completes 120.0 exact integer cycles per 240s wrap (zero temporal discontinuity)
    float flowClock = progress * 1.40 + sec * 0.50;
    float ph0 = fract(flowClock);
    float ph1 = fract(flowClock + 0.5);
    float phBlend = abs(ph0 * 2.0 - 1.0);

    float qScale = 3.70 - 0.65 * progress;
    vec3 q0Base = advectMushroomPos(p, radDirXZ, toroPos, axisSafe, capWeight, stemWeight, surgeWeight, ph0) * qScale + vec3(seedShift);
    vec3 q1Base = advectMushroomPos(p, radDirXZ, toroPos, axisSafe, capWeight, stemWeight, surgeWeight, ph1) * qScale + vec3(seedShift) + vec3(13.7, 7.3, 19.1);
    // Evaluate each phase independently and blend scalar outputs (eliminates phase-wrap coordinate strobing)
    vec3 warp0 = sin(q0Base.yzx * 1.15 + vec3(0.0, 2.094, 4.189)) * 0.26;
    vec3 warp1 = sin(q1Base.yzx * 1.15 + vec3(1.57, 3.665, 5.760)) * 0.26;
    float f0 = evalPyroBillow(q0Base + warp0);
    float f1 = evalPyroBillow(q1Base + warp1);
    float w0 = 1.0 - phBlend;
    float invStd = inversesqrt(max(w0 * w0 + phBlend * phBlend, 0.5));
    float f = clamp(0.5 + (mix(f0, f1, phBlend) - 0.5) * mix(1.0, invStd, 0.70), 0.0, 1.0);
    float lobe = smoothstep(0.10, 0.84, f);

    // Cauliflower knuckles push outward while pinched crevices carve inward
    float displacedSdf = sdfBase - (lobe - 0.38) * mix(0.22, 0.30, grow);

    // Smooth sphere boundary + sub-ground feathering (zero hard clip on terrain or sphere edge)
    float boundSoft = 1.0 - smoothstep(0.76, 0.96, rBound);
    float groundSoft = smoothstep(-0.54, -0.36, p.y + (f - 0.5) * 0.10);
    float baseDensity = (1.0 - smoothstep(-0.10, 0.12, displacedSdf)) * boundSoft * groundSoft;

    // Late-stage wispy turbulent smoke dissolution
    float erodeCut = smoothstep(0.50, 0.98, progress) * 0.68;
    float erodeMask = smoothstep(erodeCut * 0.60, erodeCut + 0.28, f);
    float density = baseDensity * mix(1.0, erodeMask, smoothstep(0.46, 0.82, progress));

    // Incandescent core plasma & pinched Worley magma fissures glowing violently from inside ash folds
    float crevice = pow(max(1.0 - lobe, 1.0e-5), 2.1);
    float distCore = length(p - vec3(0.0, mix(-0.16, 0.20, rise * 0.65), 0.0));
    float coreScale = max(0.16, mix(0.46, 0.22, progress));
    float coreHeat = exp(-pow(max(distCore / coreScale, 1.0e-5), 1.85)) * (1.65 - 1.05 * progress);
    float stemNormR = length(p.xz) / max(stemRadius * 1.15, 0.06);
    float stemHeat = exp(-(stemNormR * stemNormR)) * (1.0 - smoothstep(-0.44, capY + 0.22, p.y) * 0.35) * (1.25 - 0.88 * progress);
    float fissureHeat = crevice * (1.0 - smoothstep(-0.16, 0.06, displacedSdf)) * (1.95 - 1.35 * progress);
    float ignitionBurst = exp(-progress * 6.5) * 2.15 * (1.0 - smoothstep(-0.06, 0.14, displacedSdf));

    heat = clamp(coreHeat + stemHeat * 0.58 + fissureHeat + ignitionBurst, 0.0, 2.8);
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

    const int STEPS = 24;
    float stepSize = maxTravel / float(STEPS);
    // Pure spatial IGN dither (frameOffset = 0.0) eliminates frame-to-frame smoke strobing without TAA
    float jitter = ign(gl_FragCoord.xy, 0.0);
    float travel = stepSize * jitter;
    float seedShift = 3.7 + seedNorm * 29.0;
    float grow = progress > 1.0e-6 ? pow(progress, 0.38) : 0.0;
    float rise = smoothstep(0.08, 0.92, progress);

    vec3 lightDir = normalize(vec3(0.40, 0.88, 0.25));
    // Henyey-Greenstein forward scattering bias for glowing anime smoke rims
    float cosTheta = dot(rd, lightDir);
    float hgPhase = 0.72 + 0.42 * (0.55 / pow(max(1.30 - 1.10 * cosTheta, 0.15), 1.5));

    vec4 sum = vec4(0.0);

    for (int i = 0; i < STEPS; i++) {
        if (sum.a > 0.96 || travel >= maxTravel) break;
        vec3 p = pStart + rd * travel;

        float heat, billow, sdfBase;
        float den = evalMushroomField(p, progress, grow, rise, seedShift, sec, heat, billow, sdfBase);

        if (den > 0.014) {
            // Temporally rock-solid 0-hash directional SDF self-shadowing + local cauliflower knuckle relief
            float dCapY, dTorusR, dTorusTube, dStemR;
            float sdfLit = evalMushroomBaseSdf(p + lightDir * 0.12, progress, grow, rise, dCapY, dTorusR, dTorusTube, dStemR);
            float macroShadow = clamp((sdfLit - sdfBase) * 4.2, -0.35, 0.55);
            float knuckleLit = (billow - 0.42) * 0.52;
            float rawShadow = clamp(0.40 + macroShadow + knuckleLit + clamp(p.y * 0.40 + 0.14, -0.10, 0.40), 0.08, 1.25);

            // Stylized anime cel-stepped luminance shelving mixed with smooth volumetric lighting
            float celShelf = smoothstep(0.26, 0.40, rawShadow) * 0.46 + smoothstep(0.62, 0.76, rawShadow) * 0.54;
            float litFactor = mix(rawShadow, celShelf * 1.12, 0.50);

            // Internal underside fire-bounce illuminating bottom of mushroom cap & base surge
            float underFire = clamp(exp(-length(p - vec3(0.0, -0.25, 0.0)) * 2.2) * (1.30 - 0.85 * progress), 0.0, 1.0);

            // Anime volcanic ash & blackbody magma palette (crimson/tangerine/lemon-gold/cream-white)
            vec3 darkVolcanicAsh = vec3(0.08, 0.055, 0.055);
            vec3 warmLitSmoke = vec3(0.76, 0.58, 0.44) * litFactor * hgPhase + vec3(1.06, 0.44, 0.08) * underFire * 0.82;
            vec3 deepCrimsonFlame = vec3(1.06, 0.18, 0.03) * (1.05 + 0.35 * heatFlash);
            vec3 moltenGold = vec3(1.22, 0.86, 0.18) * (1.10 + 0.45 * heatFlash);
            vec3 whiteIncandescent = vec3(1.42, 1.32, 1.02) * (1.15 + 0.55 * heatFlash);

            vec3 smokeCol = mix(darkVolcanicAsh, warmLitSmoke, clamp(litFactor * 0.78, 0.0, 1.0));
            vec3 sampleRgb = mix(smokeCol, deepCrimsonFlame, smoothstep(0.20, 0.58, heat));
            sampleRgb = mix(sampleRgb, moltenGold, smoothstep(0.56, 1.12, heat));
            sampleRgb = mix(sampleRgb, whiteIncandescent, smoothstep(1.10, 1.85, heat));

            float nearLo = min(0.6, boundR * 0.15);
            float nearHi = min(2.2, boundR * 0.45);
            float nearEyeFade = smoothstep(nearLo, nearHi, (travel + tEnt) * boundR);
            float sigma = mix(9.6, 5.4, smoothstep(0.35, 1.0, progress));
            float sampleAlpha = 1.0 - exp(-max(den * nearEyeFade * stepSize * sigma, 0.0));
            float oneMinusA = 1.0 - sum.a;
            sum.rgb += sampleRgb * sampleAlpha * oneMinusA;
            sum.a += sampleAlpha * oneMinusA;
        }

        travel += stepSize;
    }

    float finalAlpha = clamp(sum.a * fade * ColorModulator.a, 0.0, 1.0);
    if (finalAlpha < 0.004) discard;

    vec3 straightRgb = sum.rgb / max(sum.a, 0.001);
    fragColor = vec4(straightRgb * ColorModulator.rgb, finalAlpha);
}
