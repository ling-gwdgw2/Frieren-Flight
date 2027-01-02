#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Ground Crater Scorch, Radial Anime Blast Petals, Vitrified Fissures & Dual Mach Rings

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec3 viewPosition;

layout(location = 0) out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = rot * p * 2.02;
        a *= 0.5;
    }
    return v;
}

float ridged(vec2 p) {
    float n1 = 1.0 - abs(noise(p) * 2.0 - 1.0);
    float n2 = 1.0 - abs(noise(p * 2.15 + vec2(5.2, 3.7)) * 2.0 - 1.0);
    return n1 * 0.60 + n2 * 0.40;
}

void main() {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float rAA = max(fwidth(r), 0.002);
    if (r > 1.0) discard;

    float progress = clamp(vertexColor.r, 0.0, 1.0);
    bool isBlack = vertexColor.g > 0.5;
    bool isSurface = vertexColor.b > 0.5;
    float fade = clamp(vertexColor.a, 0.0, 1.0);

    float texAlpha = texture(Sampler0, uv).a;
    float sec = mod(GameTime * 1200.0, 240.0);
    float secPhase = sec * (6.28318530 / 240.0);
    vec2 secDrift = vec2(cos(14.0 * secPhase), sin(14.0 * secPhase)) * 0.40;
    float timeAnim = progress * 5.6;
    float viewDist = length(viewPosition);

    vec3 finalColor = vec3(0.0);
    float finalAlpha = 0.0;

    if (isSurface) {
        // MODE 1: Crisp MADHOUSE crater fracture scorch, radial anime blast petals & dual Mach rings
        float angle = 0.0;
        if (dot(p, p) > 1.0e-8) {
            angle = atan(p.y, p.x);
        }
        vec2 polarWarp = vec2(cos(angle), sin(angle)) * (2.6 + r * 3.8);
        float fNoise = fbm(polarWarp + vec2(timeAnim * 0.22, -progress * 0.34) + secDrift);

        // Dual razor-clean supersonic shockwave rings with fwidth(r) AA
        float wavePos1 = 0.18 + progress * 0.74;
        float baseSigma1 = 1.0 / 16.0;
        float effSigma1 = sqrt(baseSigma1 * baseSigma1 + rAA * rAA * 0.90);
        float qRing1 = (r - wavePos1 + (fNoise - 0.5) * 0.05) / effSigma1;
        float waveRing1 = exp(-qRing1 * qRing1) * clamp(baseSigma1 / effSigma1, 0.28, 1.0);

        float wavePos2 = 0.09 + progress * 0.54;
        float baseSigma2 = 1.0 / 22.0;
        float effSigma2 = sqrt(baseSigma2 * baseSigma2 + rAA * rAA * 0.90);
        float qRing2 = (r - wavePos2 + (fNoise - 0.5) * 0.04) / effSigma2;
        float waveRing2 = exp(-qRing2 * qRing2) * clamp(baseSigma2 / effSigma2, 0.28, 1.0) * 0.78;

        // Crisp radial anime blast petals / ground scorch streaks cutting outward from impact center
        float petalWave = 0.5 + 0.5 * sin(angle * 12.0 + sin(angle * 5.0) * 0.85);
        float petalSharp = pow(max(petalWave, 1.0e-4), 3.6);
        float petalReach = 0.32 + 0.56 * smoothstep(0.0, 0.55, progress);
        float blastPetals = petalSharp * smoothstep(0.05, 0.18, r) * (1.0 - smoothstep(petalReach * 0.55, petalReach, r))
                          * (1.0 - smoothstep(0.20, 0.85, progress)) * 0.85;

        // Vitrified branched mana crack fissures radiating from scorched crater hub
        vec2 crackCoord = p * (4.0 + r * 2.4) + vec2(cos(angle * 3.0), sin(angle * 5.0)) * 0.22;
        float branch = pow(max(ridged(crackCoord + vec2(fNoise * 1.1)), 1.0e-4), 4.6);
        float innerScorch = 1.0 - smoothstep(0.12, 0.58, r + (fNoise - 0.5) * 0.12);
        float fissureMask = branch * (1.0 - smoothstep(0.10, 0.86, r)) * smoothstep(0.04, 0.14, r);
        float craterGlow = exp(-r * r * 13.0) * (1.22 - progress * 0.75);

        float edgeFade = 1.0 - smoothstep(0.76, 1.0, r);

        if (isBlack) {
            vec3 scorchVoid   = vec3(0.020, 0.012, 0.039); // #05030A Void Black
            vec3 deepCobalt   = vec3(0.110, 0.192, 0.420); // #1C316B Deep Cobalt-Navy
            vec3 royalIndigo  = vec3(0.243, 0.275, 0.620); // #3E469E Cold Royal Indigo
            vec3 periwinkle   = vec3(0.412, 0.482, 0.757); // #697BC1 Periwinkle-Cobalt
            vec3 indigoViolet = vec3(0.502, 0.447, 0.820); // #8072D1 Cold Indigo-Violet
            vec3 iceCyan      = vec3(0.718, 0.922, 0.976); // #B7EBF9 Luminous Ice-Cyan
            vec3 sparkLav     = vec3(0.867, 0.886, 1.000); // #DDE2FF White-Lavender Spark

            vec3 outerAura = mix(deepCobalt, royalIndigo, smoothstep(0.25, 0.80, fNoise));
            finalColor = mix(scorchVoid, outerAura, clamp(innerScorch * 0.45 + waveRing1 * 0.35 + blastPetals * 0.45, 0.0, 1.0));
            finalColor = mix(finalColor, mix(periwinkle, indigoViolet, smoothstep(0.30, 0.75, fNoise)), clamp(fissureMask * 1.48 + waveRing2 * 0.74 + blastPetals * 0.65, 0.0, 1.0));
            finalColor = mix(finalColor, iceCyan, clamp(waveRing1 * 0.96, 0.0, 1.0));
            finalColor = mix(finalColor, sparkLav, clamp(craterGlow * 1.15 + fissureMask * waveRing2 + blastPetals * 0.35, 0.0, 1.0));
            finalAlpha = max(innerScorch * 0.88, max(waveRing1 * 0.90 + waveRing2 * 0.68, max(blastPetals * 0.80, fissureMask * 0.94 + craterGlow * 0.86))) * edgeFade * fade;
        } else {
            vec3 deepCobalt  = vec3(0.106, 0.204, 0.408); // #1B3468
            vec3 royalUltra  = vec3(0.149, 0.212, 0.545); // #26368B
            vec3 cobalt      = vec3(0.278, 0.384, 0.788); // #4762C9
            vec3 iceRim      = vec3(0.718, 0.922, 0.976); // #B7EBF9
            vec3 pureWhite   = vec3(1.000, 1.000, 1.000); // #FFFFFF

            float graySurf = clamp(craterGlow * 0.95 + waveRing1 * 0.74 + waveRing2 * 0.84 + fissureMask * 0.80 + blastPetals * 0.68 + innerScorch * 0.26, 0.0, 1.0);
            finalColor = mix(deepCobalt, royalUltra, smoothstep(0.12, 0.34, graySurf));
            finalColor = mix(finalColor, cobalt, smoothstep(0.32, 0.58, graySurf));
            finalColor = mix(finalColor, iceRim, smoothstep(0.56, 0.78, graySurf));
            finalColor = mix(finalColor, pureWhite, smoothstep(0.76, 0.92, graySurf));
            finalAlpha = (craterGlow * 0.95 + waveRing1 * 0.92 + waveRing2 * 0.72 + fissureMask * 0.84 + blastPetals * 0.76 + innerScorch * 0.32) * edgeFade * fade;
        }
    } else {
        // MODE 2: Turbulent plasma cloud burst (refined for Rapid / Barrage small bolts)
        vec2 radialDir = vec2(1.0, 0.0);
        if (r > 1.0e-4) {
            radialDir = p / r;
        }
        float coreFlash = exp(-r * r * 5.2) * exp(-progress * 7.5) * 3.0;
        vec2 warpCoord = p * 2.8 + vec2(fbm(p * 1.9 + vec2(timeAnim * 0.4) + secDrift)) * 0.9;
        float billow = fbm(warpCoord - radialDir * (progress * 1.6 * smoothstep(0.0, 0.22, r)));

        float smokeGrow = 0.0;
        if (progress > 1.0e-6) {
            smokeGrow = pow(max(progress, 1.0e-4), 0.45);
        }
        float smokeRadius = 0.36 + 0.54 * smokeGrow;
        float smokeShape = 1.0 - smoothstep(smokeRadius - 0.36, smokeRadius, r - (billow - 0.45) * 0.28);
        float edgeMask = 1.0 - smoothstep(0.74, 0.98, r);
        float swirlRim = smoothstep(0.35, 0.92, 1.0 - billow) * smokeShape * (1.0 - progress * 0.70);

        vec2 sparkUv = p * (7.5 / (1.0 + progress * 1.35));
        vec2 sparkCell = floor(sparkUv);
        vec2 sparkFrac = fract(sparkUv) - 0.5;
        vec2 sparkJitter = vec2(hash12(sparkCell), hash12(sparkCell + vec2(17.1, 31.7))) - 0.5;
        float sparkDist = length(sparkFrac - sparkJitter * 0.55);
        float embers = (1.0 - smoothstep(0.02, 0.16, sparkDist)) * step(0.72, hash12(sparkCell + 4.2))
                     * smoothstep(0.04, 0.22, r) * (1.0 - smoothstep(0.25, 0.88, r)) * (1.0 - progress);

        if (isBlack) {
            vec3 sootCol      = vec3(0.020, 0.012, 0.039);
            vec3 deepCobalt   = vec3(0.110, 0.192, 0.420);
            vec3 periwinkle   = vec3(0.412, 0.482, 0.757);
            vec3 indigoViolet = vec3(0.502, 0.447, 0.820);
            vec3 iceCyan      = vec3(0.718, 0.922, 0.976);
            vec3 sparkLav     = vec3(0.867, 0.886, 1.000);

            vec3 soot = mix(sootCol, mix(deepCobalt, indigoViolet, swirlRim), swirlRim * 0.78);
            finalColor = mix(soot, iceCyan, clamp(coreFlash * 0.55, 0.0, 1.0));
            finalColor = mix(finalColor, mix(periwinkle, sparkLav, smoothstep(0.30, 0.75, billow)), clamp(embers + coreFlash * 0.35, 0.0, 1.0));
            finalAlpha = max(smokeShape * 0.86, coreFlash * 0.72 + embers * 0.88) * edgeMask * fade;
        } else {
            vec3 royalUltra = vec3(0.149, 0.212, 0.545);
            vec3 cobalt     = vec3(0.278, 0.384, 0.788);
            vec3 iceRim     = vec3(0.718, 0.922, 0.976);
            vec3 pureWhite  = vec3(1.000, 1.000, 1.000);

            vec3 cloudCol = mix(royalUltra, cobalt, swirlRim * 0.85 + 0.15);
            finalColor = mix(cloudCol, pureWhite, clamp(coreFlash * 0.78, 0.0, 1.0));
            finalColor = mix(finalColor, mix(iceRim, pureWhite, smoothstep(0.30, 0.75, billow)), clamp(embers * 0.95, 0.0, 1.0));
            finalAlpha = (smokeShape * 0.62 + coreFlash * 0.88 + embers * 0.94) * edgeMask * fade;
        }
    }

    float distFade = mix(0.95, 1.0, clamp(viewDist * 0.15, 0.0, 1.0));
    finalAlpha *= mix(0.85, 1.0, texAlpha) * distFade * ColorModulator.a;
    if (finalAlpha < 0.004) discard;

    fragColor = vec4(finalColor * ColorModulator.rgb, clamp(finalAlpha, 0.0, 1.0));
}
