#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;

in vec2 uv;
in vec4 vertexColor;
in vec3 viewPosition;

out vec4 fragColor;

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
    vec2 secDrift = vec2(cos(14.0 * secPhase), sin(14.0 * secPhase)) * 0.45;
    float timeAnim = progress * 5.8;
    float viewDist = length(viewPosition);

    vec3 finalColor = vec3(0.0);
    float finalAlpha = 0.0;

    if (isSurface) {
        // MODE 1: Organic crater fracture scorch, superheated mana fissures & dual supersonic shock rings
        float angle = 0.0;
        if (dot(p, p) > 1.0e-8) {
            angle = atan(p.y, p.x);
        }
        vec2 polarWarp = vec2(cos(angle), sin(angle)) * (2.6 + r * 3.8);
        float fNoise = fbm(polarWarp + vec2(timeAnim * 0.24, -progress * 0.36) + secDrift);

        // Dual supersonic shockwave rings with screen-space fwidth(r) anti-aliasing
        float wavePos1 = 0.20 + progress * 0.72;
        float baseSigma1 = 1.0 / 14.0;
        float effSigma1 = sqrt(baseSigma1 * baseSigma1 + rAA * rAA * 0.90);
        float qRing1 = (r - wavePos1 + (fNoise - 0.5) * 0.07) / effSigma1;
        float waveRing1 = exp(-qRing1 * qRing1) * clamp(baseSigma1 / effSigma1, 0.28, 1.0);

        float wavePos2 = 0.10 + progress * 0.54;
        float baseSigma2 = 1.0 / 19.0;
        float effSigma2 = sqrt(baseSigma2 * baseSigma2 + rAA * rAA * 0.90);
        float qRing2 = (r - wavePos2 + (fNoise - 0.5) * 0.05) / effSigma2;
        float waveRing2 = exp(-qRing2 * qRing2) * clamp(baseSigma2 / effSigma2, 0.28, 1.0) * 0.75;

        // Asymmetric branched Voronoi-like crack filaments radiating out from scorched crater hub
        vec2 crackCoord = p * (3.8 + r * 2.2) + vec2(cos(angle * 3.0), sin(angle * 5.0)) * 0.25;
        float branch = pow(max(ridged(crackCoord + vec2(fNoise * 1.2)), 1.0e-5), 4.2);
        float innerScorch = 1.0 - smoothstep(0.12, 0.62, r + (fNoise - 0.5) * 0.14);
        float fissureMask = branch * (1.0 - smoothstep(0.10, 0.88, r)) * smoothstep(0.04, 0.14, r);
        float craterGlow = exp(-r * r * 12.0) * (1.2 - progress * 0.75);

        float edgeFade = 1.0 - smoothstep(0.76, 1.0, r);

        if (isBlack) {
            vec3 scorchVoid   = vec3(0.020, 0.008, 0.031); // #050208 Void Black
            vec3 deepIndigo   = vec3(0.180, 0.031, 0.329); // #2E0854
            vec3 deepMagenta  = vec3(0.361, 0.086, 0.306); // #5C164E
            vec3 elecViolet   = vec3(0.541, 0.169, 0.886); // #8A2BE2
            vec3 brightOrchid = vec3(0.784, 0.427, 0.843); // #C86DD7
            vec3 sparkViolet  = vec3(0.878, 0.639, 1.000); // #E0A3FF
            vec3 sparkCrimson = vec3(0.600, 0.000, 0.302); // #99004D

            vec3 outerAura = mix(deepIndigo, deepMagenta, smoothstep(0.25, 0.80, fNoise));
            finalColor = mix(scorchVoid, outerAura, clamp(innerScorch * 0.45 + waveRing1 * 0.35, 0.0, 1.0));
            finalColor = mix(finalColor, elecViolet, clamp(fissureMask * 1.45 + waveRing2 * 0.72, 0.0, 1.0));
            finalColor = mix(finalColor, brightOrchid, clamp(waveRing1 * 0.95, 0.0, 1.0));
            finalColor = mix(finalColor, sparkCrimson * 1.35, clamp(fissureMask * 0.48 * smoothstep(0.45, 0.85, fNoise), 0.0, 0.65));
            finalColor = mix(finalColor, sparkViolet, clamp(craterGlow * 1.15 + fissureMask * waveRing2, 0.0, 1.0));
            finalAlpha = max(innerScorch * 0.88, max(waveRing1 * 0.88 + waveRing2 * 0.65, fissureMask * 0.92 + craterGlow * 0.85)) * edgeFade * fade;
        } else {
            vec3 royalIndigo = vec3(0.192, 0.224, 0.518); // #313984
            vec3 periwinkle  = vec3(0.388, 0.463, 0.773); // #6376C5
            vec3 iceRim      = vec3(0.675, 0.784, 0.902); // #ACC8E6
            vec3 pureWhite   = vec3(1.000, 1.000, 1.000); // #FFFFFF

            float graySurf = clamp(craterGlow * 0.95 + waveRing1 * 0.72 + waveRing2 * 0.82 + fissureMask * 0.78 + innerScorch * 0.28, 0.0, 1.0);
            finalColor = mix(royalIndigo, periwinkle, smoothstep(0.24, 0.56, graySurf));
            finalColor = mix(finalColor, iceRim, smoothstep(0.56, 0.78, graySurf));
            finalColor = mix(finalColor, pureWhite, smoothstep(0.76, 0.92, graySurf));
            finalAlpha = (craterGlow * 0.95 + waveRing1 * 0.90 + waveRing2 * 0.70 + fissureMask * 0.82 + innerScorch * 0.35) * edgeFade * fade;
        }
    } else {
        // MODE 2: Turbulent plasma cloud burst (kept refined for Rapid / Barrage small bolts, zero square pixels)
        vec2 radialDir = r > 1.0e-4 ? p / r : vec2(1.0, 0.0);
        float coreFlash = exp(-r * r * 5.2) * exp(-progress * 7.5) * 3.0;
        vec2 warpCoord = p * 2.8 + vec2(fbm(p * 1.9 + vec2(timeAnim * 0.4) + secDrift)) * 0.9;
        float billow = fbm(warpCoord - radialDir * (progress * 1.6 * smoothstep(0.0, 0.22, r)));

        float smokeGrow = progress > 1.0e-6 ? pow(progress, 0.45) : 0.0;
        float smokeRadius = 0.36 + 0.54 * smokeGrow;
        float smokeShape = 1.0 - smoothstep(smokeRadius - 0.36, smokeRadius, r - (billow - 0.45) * 0.28);
        float edgeMask = 1.0 - smoothstep(0.74, 0.98, r);
        float swirlRim = smoothstep(0.35, 0.92, 1.0 - billow) * smokeShape * (1.0 - progress * 0.70);

        // Smooth circular sparkle micro-embers using radial scaling (eliminates center pinwheel singularity)
        vec2 sparkUv = p * (7.5 / (1.0 + progress * 1.35));
        vec2 sparkCell = floor(sparkUv);
        vec2 sparkFrac = fract(sparkUv) - 0.5;
        vec2 sparkJitter = vec2(hash12(sparkCell), hash12(sparkCell + vec2(17.1, 31.7))) - 0.5;
        float sparkDist = length(sparkFrac - sparkJitter * 0.55);
        float embers = (1.0 - smoothstep(0.02, 0.16, sparkDist)) * step(0.72, hash12(sparkCell + 4.2))
                     * smoothstep(0.04, 0.22, r) * (1.0 - smoothstep(0.25, 0.88, r)) * (1.0 - progress);

        if (isBlack) {
            vec3 sootCol      = vec3(0.020, 0.008, 0.031); // #050208
            vec3 deepIndigo   = vec3(0.180, 0.031, 0.329); // #2E0854
            vec3 elecViolet   = vec3(0.541, 0.169, 0.886); // #8A2BE2
            vec3 brightOrchid = vec3(0.784, 0.427, 0.843); // #C86DD7
            vec3 sparkViolet  = vec3(0.878, 0.639, 1.000); // #E0A3FF
            vec3 sparkCrimson = vec3(0.600, 0.000, 0.302); // #99004D

            vec3 soot = mix(sootCol, mix(deepIndigo, elecViolet, swirlRim), swirlRim * 0.78);
            finalColor = mix(soot, brightOrchid, clamp(coreFlash * 0.55, 0.0, 1.0));
            finalColor = mix(finalColor, mix(sparkCrimson * 1.35, sparkViolet, smoothstep(0.30, 0.75, billow)), clamp(embers + coreFlash * 0.35, 0.0, 1.0));
            finalAlpha = max(smokeShape * 0.86, coreFlash * 0.72 + embers * 0.88) * edgeMask * fade;
        } else {
            vec3 royalIndigo = vec3(0.192, 0.224, 0.518); // #313984
            vec3 periwinkle  = vec3(0.388, 0.463, 0.773); // #6376C5
            vec3 iceRim      = vec3(0.675, 0.784, 0.902); // #ACC8E6
            vec3 pureWhite   = vec3(1.000, 1.000, 1.000); // #FFFFFF

            vec3 cloudCol = mix(royalIndigo, periwinkle, swirlRim * 0.85 + 0.15);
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
