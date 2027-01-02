#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Supersonic Pressure Dome, Inner Ignition Shell & Ground Mach Vapor Collar
//   - Early Backface Discard BEFORE 3D noise (~50% GPU fragment savings)
//   - Clean Crystal-Clear Optical Center + Razor-Sharp Fresnel Condensation Rim

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 vUv;
layout(location = 1) in vec3 vEyeNormal;
layout(location = 2) in vec3 vViewDir;
layout(location = 3) in vec3 vLocalDir;
layout(location = 4) in vec4 vColor;

layout(location = 0) out vec4 fragColor;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float valNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);

    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash13(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash13(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash13(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash13(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash13(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash13(i + vec3(1.0, 1.0, 1.0));

    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);

    return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
}

float fbm3(vec3 p) {
    float sum = 0.54 * valNoise3(p);
    p = p * 2.05 + vec3(13.1, 7.7, 19.3);
    sum += 0.30 * valNoise3(p);
    p = p * 2.07 + vec3(5.3, 17.9, 11.1);
    sum += 0.16 * valNoise3(p);
    return sum;
}

float ridgedPlasma(vec3 p) {
    float n1 = 1.0 - abs(valNoise3(p) * 2.0 - 1.0);
    float n2 = 1.0 - abs(valNoise3(p * 2.15 + vec3(4.2, -3.1, 6.7)) * 2.0 - 1.0);
    return clamp(n1 * 0.62 + n2 * 0.38, 0.0, 1.0);
}

void main() {
    float eyeLen = length(vEyeNormal);
    vec3 E = vec3(0.0, 0.0, 1.0);
    if (eyeLen > 0.0001) {
        E = vEyeNormal / eyeLen;
    }
    float viewLen = length(vViewDir);
    vec3 V = vec3(0.0, 0.0, 1.0);
    if (viewLen > 0.0001) {
        V = vViewDir / viewLen;
    }
    float dirLen = length(vLocalDir);
    vec3 L = vec3(0.0, 1.0, 0.0);
    if (dirLen > 0.0001) {
        L = vLocalDir / dirLen;
    }

    float progress = clamp(vColor.r, 0.0, 1.0);
    bool isBlack = vColor.g > 0.5;
    float shellKind = vColor.b; // 0.0 = outer shockwave dome, 0.5 = inner ignition flash dome, 1.0 = ground Mach vapor collar
    float fade = clamp(vColor.a, 0.0, 1.0);

    float rawDot = dot(E, V);
    float ndotv = clamp(abs(rawDot), 0.0, 1.0);
    // Unconditional derivative BEFORE early discard
    float ndotvAA = clamp(fwidth(ndotv), 0.002, 0.075);

    // Allow both faces for the low open ground Mach collar, early backface discard for closed hemispheres (~50% GPU saved)
    float frontOnly = smoothstep(-0.04, 0.12, rawDot);
    if (shellKind <= 0.8 && frontOnly < 0.02) discard;

    float sec = mod(GameTime * 1200.0, 240.0);
    float animTime = sec * 1.45 + progress * 4.2;
    float elev = clamp(vUv.y, 0.0, 1.0);

    // =========================================================================
    // MODE 1 (shellKind > 0.8): Ground-Hugging Mach Condensation Vapor Collar
    // =========================================================================
    if (shellKind > 0.8) {
        float skirtProfile = sin(elev * 3.14159265);
        float skirtFeather = pow(max(skirtProfile, 1.0e-4), 1.35);
        vec3 flowPos = L * 4.2 + vec3(0.0, -animTime * 0.72, 0.0);
        float surfNoise = fbm3(flowPos);
        float ridgeVal = ridgedPlasma(L * 6.4 - vec3(0.0, animTime * 1.05, 0.0));
        float ridge = ridgeVal * ridgeVal;
        float grazeW = max(0.11, ndotvAA * 1.6);
        float grazeNorm = ndotv / grazeW;
        float edgeSheen = exp(-(grazeNorm * grazeNorm)) * 0.65;
        float vaporBand = smoothstep(0.24, 0.84, surfNoise + ridge * 0.28);
        float collarAlpha = clamp(skirtFeather * (0.34 + 0.76 * vaporBand + edgeSheen * 0.55) * (0.90 - 0.30 * progress) * fade * ColorModulator.a, 0.0, 1.0);
        if (collarAlpha < 0.004) discard;

        vec3 collarCol;
        if (isBlack) {
            vec3 voidAsh      = vec3(0.035, 0.045, 0.110);
            vec3 deepCobalt   = vec3(0.153, 0.310, 0.522); // #274F85
            vec3 indigoViolet = vec3(0.502, 0.447, 0.820); // #8072D1
            vec3 iceCyan      = vec3(0.718, 0.922, 0.976); // #B7EBF9
            collarCol = mix(voidAsh, mix(deepCobalt, indigoViolet, clamp(vaporBand, 0.0, 1.0)), clamp(vaporBand * 0.90, 0.0, 1.0));
            collarCol = mix(collarCol, iceCyan, clamp(ridge * 0.72 + edgeSheen * 0.68, 0.0, 1.0));
        } else {
            vec3 deepUltra   = vec3(0.106, 0.204, 0.408); // #1B3468
            vec3 cobaltMist  = vec3(0.278, 0.384, 0.788); // #4762C9
            vec3 iceVapor    = vec3(0.718, 0.922, 0.976); // #B7EBF9
            vec3 pureWhite   = vec3(1.000, 1.000, 1.000); // #FFFFFF
            collarCol = mix(deepUltra, cobaltMist, clamp(vaporBand * 0.85, 0.0, 1.0));
            collarCol = mix(collarCol, iceVapor, clamp(ridge * 0.72 + edgeSheen * 0.65, 0.0, 1.0));
            collarCol = mix(collarCol, pureWhite, clamp(edgeSheen * 0.80 + (1.0 - progress) * 0.25, 0.0, 1.0));
        }
        fragColor = vec4(collarCol * ColorModulator.rgb, collarAlpha);
        return;
    }

    float flowScale = 3.4;
    if (shellKind > 0.3) {
        flowScale = 4.6;
    }
    vec3 flowPos = L * flowScale + vec3(0.0, -animTime * 0.58, 0.0);
    float surfNoise = fbm3(flowPos);
    float ridgeBase = max(ridgedPlasma(L * 5.6 + vec3(surfNoise * 1.2, -animTime * 1.0, surfNoise * 0.8)), 0.0);
    float ridge = ridgeBase * ridgeBase * ridgeBase;
    float fineArc = pow(max(ridgedPlasma(L * 10.5 - vec3(animTime * 1.4, surfNoise * 1.5, -animTime * 0.7)), 1.0e-4), 5.6);

    // Clean optical Fresnel normal perturbation (subtle so shockwave bubble reads crystal-clean)
    float perturbedDot = clamp(ndotv + (surfNoise - 0.5) * 0.10 * (1.0 - 0.40 * progress), 0.0, 1.0);
    float fresnelBase = max(1.0 - perturbedDot, 1.0e-4);
    float fresnelBroad = pow(fresnelBase, 3.8);
    float fresnelSharp = pow(fresnelBase, 6.2);
    float grazeW = max(0.085, ndotvAA * 1.35);
    float grazeScaled = perturbedDot / grazeW;
    float grazingEdge = exp(-(grazeScaled * grazeScaled));
    float silhouette = (fresnelBroad * 0.34 + fresnelSharp * 0.92 + grazingEdge * 0.96) * frontOnly;

    // Travelling supersonic compression bands sweeping top-to-ground
    float pressurePhase = elev * 14.0 - progress * 24.0 + surfNoise * 1.8;
    float wb1 = max(0.0, cos(pressurePhase));
    float wb2 = wb1 * wb1;
    float wb4 = wb2 * wb2;
    float waveBand = wb4 * wb2 * wb1;
    float dShock = (elev - mix(0.92, 0.08, clamp(progress * 1.65, 0.0, 1.0))) * 7.8;
    float shockFront = exp(-dShock * dShock);
    float dBase = (elev - 0.06) * 15.0;
    float baseContactRim = exp(-dBase * dBase) * (1.0 - 0.35 * progress);

    float intensity = 0.0;
    float alpha = 0.0;
    vec3 color = vec3(0.0);

    if (shellKind > 0.3) {
        // MODE 2: Early plasma ignition containment shell fracturing cleanly into sharp energy filaments
        float domeFeather = smoothstep(0.0, 0.14, elev);
        float breakup = smoothstep(0.16, 0.84, surfNoise + ridge * 0.45 - progress * 0.65);
        float plasmaVeins = ridge * 1.20 + fineArc * 1.55;
        intensity = (silhouette * 0.72 + plasmaVeins * 1.00 + baseContactRim * 0.52) * domeFeather * mix(1.0, breakup, smoothstep(0.15, 0.55, progress));
        alpha = clamp(intensity * fade * ColorModulator.a, 0.0, 1.0);

        if (isBlack) {
            vec3 abyssVoid    = vec3(0.020, 0.012, 0.039); // #05030A
            vec3 deepCobalt   = vec3(0.110, 0.192, 0.420); // #1C316B
            vec3 periwinkle   = vec3(0.412, 0.482, 0.757); // #697BC1
            vec3 indigoViolet = vec3(0.502, 0.447, 0.820); // #8072D1
            vec3 iceCyan      = vec3(0.718, 0.922, 0.976); // #B7EBF9
            vec3 sparkLav     = vec3(0.867, 0.886, 1.000); // #DDE2FF
            color = mix(abyssVoid, deepCobalt, clamp(fresnelBroad * frontOnly + waveBand * 0.36, 0.0, 1.0));
            color = mix(color, mix(periwinkle, indigoViolet, clamp(ridge, 0.0, 1.0)), clamp(silhouette * 0.90 + ridge * 1.05, 0.0, 1.0));
            color = mix(color, mix(iceCyan, sparkLav, smoothstep(0.35, 0.80, surfNoise)), clamp(fineArc * 1.15 + grazingEdge * 0.85, 0.0, 1.0));
        } else {
            vec3 royalUltra  = vec3(0.149, 0.212, 0.545); // #26368B
            vec3 cobalt      = vec3(0.278, 0.384, 0.788); // #4762C9
            vec3 iceRim      = vec3(0.718, 0.922, 0.976); // #B7EBF9
            vec3 pureWhite   = vec3(1.000, 1.000, 1.000); // #FFFFFF
            color = mix(royalUltra, cobalt, clamp(silhouette * 0.88 + waveBand * 0.40, 0.0, 1.0));
            color = mix(color, iceRim, clamp(ridge * 0.82, 0.0, 1.0));
            color = mix(color, pureWhite, clamp(plasmaVeins * 0.90 + grazingEdge * 0.88, 0.0, 1.0));
        }
    } else {
        // MODE 3: Outer Supersonic Pressure Dome (crystal-clear interior, razor-sharp Fresnel shock bubble)
        float domeFeather = smoothstep(0.0, 0.14, elev);
        float tendrils = (ridge * 0.50 + fineArc * 0.95) * (0.18 + 0.82 * fresnelBroad);
        float shellRipple = (waveBand * 0.30 + shockFront * 0.68) * (0.30 + 0.70 * surfNoise) * (0.28 + 0.72 * fresnelBroad);
        intensity = (silhouette * 0.84 + tendrils * 0.72 + shellRipple + baseContactRim * 0.72) * domeFeather;
        alpha = clamp(intensity * fade * ColorModulator.a, 0.0, 1.0);

        if (isBlack) {
            vec3 voidShadow   = vec3(0.020, 0.012, 0.039); // #05030A
            vec3 deepCobalt   = vec3(0.153, 0.310, 0.522); // #274F85
            vec3 indigoViolet = vec3(0.502, 0.447, 0.820); // #8072D1
            vec3 iceCyan      = vec3(0.718, 0.922, 0.976); // #B7EBF9
            vec3 sparkLav     = vec3(0.867, 0.886, 1.000); // #DDE2FF
            color = mix(voidShadow, mix(deepCobalt, indigoViolet, clamp(silhouette, 0.0, 1.0)), clamp(silhouette * 0.92 + shellRipple, 0.0, 1.0));
            color = mix(color, mix(iceCyan, sparkLav, smoothstep(0.45, 0.92, grazingEdge + baseContactRim)), clamp(tendrils * 1.05 + grazingEdge * 0.92 + baseContactRim * 0.78, 0.0, 1.0));
        } else {
            vec3 royalUltra  = vec3(0.149, 0.212, 0.545); // #26368B
            vec3 cobalt      = vec3(0.278, 0.384, 0.788); // #4762C9
            vec3 iceRim      = vec3(0.718, 0.922, 0.976); // #B7EBF9
            vec3 pureWhite   = vec3(1.000, 1.000, 1.000); // #FFFFFF
            color = mix(royalUltra, cobalt, clamp(silhouette * 0.88 + shellRipple, 0.0, 1.0));
            color = mix(color, iceRim, clamp(tendrils * 0.68 + baseContactRim * 0.58, 0.0, 1.0));
            color = mix(color, pureWhite, clamp(tendrils * 0.88 + grazingEdge * 0.94 + baseContactRim * 0.76, 0.0, 1.0));
        }
    }

    if (alpha < 0.004) discard;
    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
