#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec2 vUv;
layout(location = 1) in vec4 vColor;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318530;

float sq(float x) {
    return x * x;
}

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valNoise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm2(vec2 p) {
    float v = 0.55 * valNoise2(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.04;
    v += 0.30 * valNoise2(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.06;
    v += 0.15 * valNoise2(p);
    return v;
}

float ridged2(vec2 p) {
    float n1 = 1.0 - abs(valNoise2(p) * 2.0 - 1.0);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.12 + vec2(4.7, 2.3);
    float n2 = 1.0 - abs(valNoise2(p) * 2.0 - 1.0);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.08 + vec2(9.1, 6.4);
    float n3 = 1.0 - abs(valNoise2(p) * 2.0 - 1.0);
    return n1 * 0.55 + n2 * 0.30 + n3 * 0.15;
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0e-5), 0.0, 1.0);
    return length(pa - ba * h);
}

// Crisp procedural anime rune glyph inside a local cell [-1, 1]^2
float arcaneRuneGlyph(vec2 cellUv, float glyphId, float pxW) {
    float h1 = hash11(glyphId * 13.7 + 1.3);
    float h2 = hash11(glyphId * 29.1 + 7.9);
    float h3 = hash11(glyphId * 47.3 + 3.1);

    float d = 1.0;
    // Central spine or chevron
    if (h1 > 0.32) {
        d = min(d, sdSegment(cellUv, vec2(0.0, -0.62), vec2(0.0, 0.62)));
    } else {
        d = min(d, sdSegment(cellUv, vec2(-0.46, -0.45), vec2(0.0, 0.55)));
        d = min(d, sdSegment(cellUv, vec2(0.46, -0.45), vec2(0.0, 0.55)));
    }
    // Crossbar / diagonal rune stroke
    if (h2 > 0.55) {
        d = min(d, sdSegment(cellUv, vec2(-0.48, 0.18), vec2(0.48, -0.22)));
    } else if (h2 > 0.25) {
        d = min(d, sdSegment(cellUv, vec2(-0.45, 0.0), vec2(0.45, 0.0)));
        d = min(d, sdSegment(cellUv, vec2(0.0, 0.0), vec2(0.42, 0.52)));
    } else {
        d = min(d, abs(length(cellUv) - 0.36));
    }
    // Accent serif or sacred dot
    if (h3 > 0.52) {
        d = min(d, sdSegment(cellUv, vec2(-0.38, 0.56), vec2(0.38, 0.56)));
    } else if (h3 > 0.22) {
        d = min(d, length(cellUv - vec2(0.0, -0.52)) - 0.11);
    }
    float cellPx = pxW * 24.0;
    float strokeW = max(pxW * 6.5, 0.10);
    float aa = max(cellPx * 0.65, 0.05);
    float glyph = 1.0 - smoothstep(max(0.01, strokeW - aa * 0.55), strokeW + aa, d);
    return glyph * (1.0 - smoothstep(0.018, 0.030, pxW) * 0.32);
}

vec3 hsv2rgb(float h) {
    vec3 p = abs(fract(vec3(h) + vec3(1.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0);
    return clamp(p - 1.0, 0.0, 1.0);
}

vec3 bloomPalette(float t) {
    if (t < 0.20) {
        // 0.08: Magenta-Pink Staff / Purple Shockwave
        return mix(vec3(0.92, 0.18, 0.96), vec3(1.06, 0.50, 1.00), clamp(t / 0.20, 0.0, 1.0));
    } else if (t < 0.32) {
        // 0.26: Electric Cyan-Blue Aura
        return mix(vec3(0.06, 0.52, 0.98), vec3(0.24, 0.78, 1.05), clamp((t - 0.20) / 0.12, 0.0, 1.0));
    } else if (t < 0.42) {
        // 0.37: Neon Green Sparkle Bloom (isolated from fiery gold -> cream-white range)
        return vec3(0.24, 0.96, 0.36);
    } else if (t < 0.60) {
        // 0.48: Fiery Crimson-Red Dome Corona & Ember Haze
        return mix(vec3(0.98, 0.14, 0.02), vec3(1.05, 0.42, 0.05), clamp((t - 0.42) / 0.18, 0.0, 1.0));
    } else if (t < 0.80) {
        // 0.68: Warm Molten Amber-Orange Ground Glow
        return mix(vec3(1.04, 0.46, 0.05), vec3(1.10, 0.78, 0.18), clamp((t - 0.60) / 0.20, 0.0, 1.0));
    } else if (t < 0.86) {
        // 0.84: Rich Sun-Gold Flash
        return vec3(1.10, 0.84, 0.28);
    } else {
        // 0.86..0.98: Continuous Sun-Gold -> Blinding Cream-White Flash
        return mix(vec3(1.10, 0.84, 0.28), vec3(1.14, 1.08, 0.92), clamp((t - 0.86) / 0.10, 0.0, 1.0));
    }
}

void main() {
    float progress = clamp(vColor.r, 0.0, 1.0);
    float seedVal = vColor.g;
    // mode encoding:
    // 0.00 = ground crimson arcane vortex magic circle (Polar SDF runes + log-polar spiral fire)
    // 0.50 = stacked sky fire vortex magic ring (SDF runes + log-polar flame tongues)
    // 0.72 = prismatic rainbow shockwave ring
    // 0.84 = directional cyan-blue mana absorption stream
    // 0.92 = roaring sheared plasma pillar (seed <= 0.38) / jagged anime lightning arc (0.38..0.72) / speed streak (> 0.72)
    // 0.98 = Gaussian bloom (seed < 0.28) / shock ring (0.28..0.58) / molten crater fractures (0.58..0.78) / flame arcs (>= 0.78)
    float mode = vColor.b;
    float fade = clamp(vColor.a, 0.0, 1.0);
    // GameTime wraps 0..1 per 24000 ticks (1200s); secPhase completes 1 exact TAU cycle per 240s (zero wrap snap)
    float sec = mod(GameTime * 1200.0, 240.0);
    float secPhase = sec * (TAU / 240.0);

    vec2 centeredUv = vUv * 2.0 - 1.0;
    float radialDist = length(centeredUv);
    vec2 uvDeriv = vec2(length(vec2(dFdx(vUv.x), dFdy(vUv.x))), length(vec2(dFdx(vUv.y), dFdy(vUv.y))));
    float pxW = clamp(max(fwidth(radialDist), max(uvDeriv.x, uvDeriv.y) * 2.0), 0.0025, 0.08);

    // MODE 5: Radial Gaussian Bloom / Shockwave Ring / Molten Crater Fracture Decal / Swirling Flame Arcs
    if (mode > 0.95) {
        vec2 cp = centeredUv;
        float cr = radialDist;
        if (cr > 1.0) discard;

        vec3 baseTint = bloomPalette(progress);
        float alpha = 0.0;
        vec3 col = baseTint;

        if (seedVal < 0.28) {
            // Pure soft Gaussian radial bloom glow
            float radialWindow = 1.0 - smoothstep(0.50, 0.96, cr);
            float gCore = exp(-cr * cr * 12.0) * 0.54;
            float gWide = exp(-cr * cr * 5.2) * 0.44;
            float intensity = (gCore + gWide) * radialWindow;
            col = mix(baseTint, vec3(1.10, 1.04, 0.90), clamp(gCore * 0.40, 0.0, 1.0));
            alpha = clamp(intensity * fade * ColorModulator.a, 0.0, 1.0);
        } else if (seedVal < 0.58) {
            // Crisp expanding shockwave / crater ripple ring
            float ringCore = exp(-sq((cr - 0.76) / max(pxW * 1.8, 0.015))) * 1.15;
            float ringBloom = exp(-sq((cr - 0.76) * 10.0)) * 0.28 * (1.0 - smoothstep(0.86, 1.0, cr));
            float arcAngle = 0.0;
            if (dot(cp, cp) > 1.0e-8) {
                arcAngle = atan(cp.y, cp.x);
            }
            float arcRot = arcAngle + 28.0 * secPhase + seedVal * TAU;
            float arcMod = 0.85 + 0.22 * valNoise2(vec2(cos(arcRot), sin(arcRot)) * 2.2 + vec2(cr * 4.0, seedVal * 5.0));
            col = mix(baseTint, vec3(1.10, 1.02, 0.86), clamp(ringCore * 0.40, 0.0, 1.0));
            alpha = clamp((ringCore + ringBloom) * arcMod * fade * ColorModulator.a, 0.0, 1.0);
        } else if (seedVal < 0.78) {
            // Molten Crater Fracture & Superheated Magma Fissure Ground Decal
            float ang = 0.0;
            if (dot(cp, cp) > 1.0e-8) {
                ang = atan(cp.y, cp.x);
            }
            vec2 dir = vec2(cos(ang), sin(ang));
            float nWarp = fbm2(dir * (2.8 + cr * 4.0) + vec2(progress * 0.6));
            vec2 crackP = cp * (4.2 + cr * 2.6) + vec2(cos(ang * 3.0), sin(ang * 5.0)) * 0.24;
            float crackPrimary = pow(max(ridged2(crackP + vec2(nWarp * 1.15)), 1.0e-4), 4.6);
            float crackFine = pow(max(ridged2(crackP * 2.15 - vec2(nWarp * 0.85)), 1.0e-4), 5.2) * 0.72;
            float fissureMask = (crackPrimary + crackFine) * (1.0 - smoothstep(0.14, 0.94, cr)) * smoothstep(0.03, 0.12, cr);
            float craterCore = exp(-cr * cr * 9.5) * (1.25 - progress * 0.68);
            float emberPulse = 0.82 + 0.18 * sin(134.0 * secPhase + nWarp * 9.0);
            float edgeFade = 1.0 - smoothstep(0.76, 1.0, cr);

            vec3 deepLava = vec3(0.95, 0.16, 0.02);
            vec3 moltenOrange = vec3(1.10, 0.54, 0.06);
            vec3 whiteMagma = vec3(1.22, 1.06, 0.68);

            col = mix(deepLava, moltenOrange, clamp(fissureMask * 1.15, 0.0, 1.0));
            col = mix(col, whiteMagma, clamp(craterCore * 0.85 + pow(max(fissureMask, 1.0e-4), 1.6) * 0.75 * (1.0 - progress * 0.55), 0.0, 1.0));
            alpha = clamp((fissureMask * 1.15 * emberPulse + craterCore * 0.72) * edgeFade * fade * ColorModulator.a, 0.0, 1.0);
        } else {
            // Crisp swirling golden-orange flame ribbons confined strictly to outer dome perimeter
            float angle = 0.0;
            if (dot(cp, cp) > 1.0e-8) {
                angle = atan(cp.y, cp.x);
            }
            vec2 angDir = vec2(cos(angle), sin(angle));
            float arcOrbit = 16.0 * secPhase + seedVal * TAU;
            float wNoise = fbm2(angDir * 3.2 + vec2(cos(arcOrbit), sin(arcOrbit)) * 1.25);
            float ringEnv = smoothstep(0.62, 0.72, cr) * (1.0 - smoothstep(0.84, 0.96, cr));
            float arc1 = smoothstep(0.55, 0.92, sin(angle * 2.0 + cr * 5.0 - 78.0 * secPhase - seedVal * TAU + wNoise * 2.4) * 0.5 + 0.5);
            float arc2 = smoothstep(0.62, 0.96, sin(angle * 3.0 - cr * 7.0 - 105.0 * secPhase - seedVal * TAU + wNoise * 1.8) * 0.5 + 0.5);
            float crest = exp(-sq((cr - 0.77 + (wNoise - 0.5) * 0.03) * 34.0)) * (0.35 + 0.80 * arc1);
            float flame = ringEnv * (arc1 * 0.72 + arc2 * 0.50) + crest;
            col = mix(baseTint, vec3(1.12, 0.90, 0.34), clamp(crest * 0.78 + arc1 * 0.28, 0.0, 1.0));
            alpha = clamp(flame * fade * ColorModulator.a, 0.0, 1.0);
        }

        if (alpha < 0.003) discard;
        fragColor = vec4(col * ColorModulator.rgb, alpha);
        return;
    }

    // MODE 4: Roaring Anime Plasma Pillar (seed <= 0.38) / Jagged Lightning Arc (0.38..0.72) / Speed Streak (> 0.72)
    if (mode > 0.89) {
        float u = clamp(vUv.x, 0.0, 1.0);
        float sv = vUv.y * 2.0 - 1.0;
        float d = abs(sv);
        if (d > 1.0) discard;

        // 4a. Jagged Anime Sakuga Lightning / Mana Discharge Arc (0.38 < seedVal <= 0.72)
        if (seedVal > 0.38 && seedVal <= 0.72) {
            float stepT = floor(sec * 20.0 + seedVal * 31.0);
            float endPin = sin(u * PI);
            float j1 = (valNoise2(vec2(u * 8.5 + stepT * 1.73, seedVal * 19.0)) - 0.5) * 0.88;
            float j2 = (valNoise2(vec2(u * 22.0 - stepT * 2.41, seedVal * 43.0)) - 0.5) * 0.34;
            float boltCenter = (j1 + j2) * endPin;
            float distBolt = abs(sv - boltCenter);

            // Secondary thinner forked sub-arc
            float subCenter = boltCenter + (valNoise2(vec2(u * 14.0 + stepT * 3.1, seedVal * 71.0)) - 0.5) * 0.58 * endPin;
            float distSub = abs(sv - subCenter);

            float boltCore = exp(-sq(distBolt * 14.0));
            float subCore = exp(-sq(distSub * 22.0)) * 0.52 * smoothstep(0.18, 0.55, u) * (1.0 - smoothstep(0.55, 0.95, u));
            float boltHalo = exp(-sq(distBolt * 3.8)) * 0.48 * (1.0 - smoothstep(0.65, 1.0, d));
            float flicker = 0.72 + 0.28 * hash11(stepT + seedVal * 17.0);
            float lenEnv = smoothstep(0.0, 0.08, u) * (1.0 - smoothstep(0.92, 1.0, u));

            vec3 arcCrimson = mix(vec3(1.02, 0.28, 0.05), vec3(1.00, 0.35, 0.82), progress * 0.65);
            vec3 arcGold = vec3(1.14, 0.86, 0.30);
            vec3 arcWhite = vec3(1.25, 1.18, 1.02);

            vec3 col = arcCrimson * boltHalo + arcGold * (boltCore * 0.65 + subCore) + arcWhite * pow(max(boltCore, 1.0e-4), 1.8);
            float alpha = clamp((boltCore * 1.15 + subCore + boltHalo) * lenEnv * flicker * fade * ColorModulator.a, 0.0, 1.0);
            if (alpha < 0.004) discard;
            fragColor = vec4(col * ColorModulator.rgb, alpha);
            return;
        }

        // 4b. Radial Speed Streak / Horizontal Flare Slash (seedVal > 0.72)
        if (seedVal > 0.72) {
            float lenProfile = sin(u * PI) * smoothstep(0.0, 0.22, u);
            float whiteCore = exp(-sq(d * 6.5));
            float goldSheath = exp(-sq(d * 2.8)) * 0.82;
            float softBloom = exp(-sq(d * 1.45)) * 0.42 * (1.0 - smoothstep(0.68, 1.0, d));

            vec3 outerBloomCol = mix(vec3(0.98, 0.26, 0.03), vec3(1.00, 0.30, 0.46), progress * 0.50);
            vec3 midGoldCol = vec3(1.04, 0.72, 0.14);
            vec3 hotCoreCol = vec3(1.14, 1.08, 0.88);

            vec3 col = outerBloomCol * softBloom + midGoldCol * goldSheath + hotCoreCol * whiteCore;
            float alpha = clamp((softBloom + goldSheath * 0.82 + whiteCore) * lenProfile * fade * ColorModulator.a, 0.0, 1.0);
            if (alpha < 0.003) discard;
            fragColor = vec4(col * ColorModulator.rgb, alpha);
            return;
        }

        // 4c. Roaring Anime Plasma Pillar (seedVal <= 0.38): smooth tapered endcaps + sheared bristles + twin helical filaments
        float endCap = smoothstep(0.0, 0.045, u) * (1.0 - smoothstep(0.955, 1.0, u));
        // Dual-phase clock (sec * 2.0 = 480 exact cycles/240s) eliminates 240s wraparound jump
        float pClock = sec * 2.0;
        float ph0 = fract(pClock);
        float ph1 = fract(pClock + 0.5);
        float pBlend = abs(ph0 * 2.0 - 1.0);
        float ridge0 = ridged2(vec2(u * 11.0 - ph0 * 9.0, sv * 3.8 + u * 2.2));
        float ridge1 = ridged2(vec2(u * 11.0 - ph1 * 9.0 + 13.7, sv * 3.8 + u * 2.2 + 5.3));
        float ridgeFlow = mix(ridge0, ridge1, pBlend);
        float fiber0 = valNoise2(vec2(u * 26.0 - ph0 * 14.0, sv * 14.0));
        float fiber1 = valNoise2(vec2(u * 26.0 - ph1 * 14.0 + 9.1, sv * 14.0 + 7.7));
        float fineFibers = mix(fiber0, fiber1, pBlend);
        float wisp = ridgeFlow * 0.65 + fineFibers * 0.35;

        // Pulsing jagged plasma core + sheared fiery outer bristles
        float coreWarp = (wisp - 0.5) * 0.095 * smoothstep(0.06, 0.34, d);
        float dCore = max(0.0, d - coreWarp);
        float dBristle = max(0.0, d - (wisp - 0.46) * 0.20 * smoothstep(0.14, 0.52, d));

        float whiteCore = exp(-sq(dCore * 6.4));
        float goldSheath = exp(-sq(dCore * 2.9)) * (0.78 + 0.34 * ridgeFlow);
        float bristles = pow(max(clamp(wisp * 1.15, 0.0, 1.0), 1.0e-4), 2.3) * smoothstep(0.16, 0.34, d) * exp(-max(0.0, d - 0.26) * 3.8);
        float softBloom = exp(-sq(dBristle * 1.52)) * 0.44 * (1.0 - smoothstep(0.68, 1.0, d));

        // Twin counter-twisting helical energy strands racing down the vertical sky column
        float helixPhase = u * 18.0 - 611.0 * secPhase;
        float helixY1 = sin(helixPhase) * 0.34;
        float helixY2 = sin(helixPhase + PI) * 0.34;
        float helixArc = (exp(-sq((sv - helixY1) * 15.0)) + exp(-sq((sv - helixY2) * 15.0))) * 0.48 * (0.65 + 0.35 * ridgeFlow);

        vec3 outerBloomCol = mix(vec3(1.00, 0.18, 0.02), vec3(1.04, 0.28, 0.48), progress * 0.52);
        vec3 midGoldCol = vec3(1.10, 0.78, 0.16);
        vec3 hotCoreCol = vec3(1.24, 1.18, 0.96);

        vec3 col = outerBloomCol * (softBloom + bristles * 0.72)
                 + midGoldCol * (goldSheath + bristles * 0.42 + helixArc * 0.65)
                 + hotCoreCol * (whiteCore + helixArc * 0.58);
        float alpha = clamp((softBloom + bristles * 0.56 + goldSheath * 0.84 + whiteCore + helixArc * 0.62) * endCap * fade * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.003) discard;
        fragColor = vec4(col * ColorModulator.rgb, alpha);
        return;
    }

    // MODE 3: Directional Mana-Gathering Energy Streams rushing INTO the staff orb (u: 0=tail -> 1=head)
    if (mode > 0.78) {
        float u = clamp(vUv.x, 0.0, 1.0);
        float v = abs(vUv.y * 2.0 - 1.0);

        float flow = u * 3.8 - progress * 8.0 + seedVal * TAU;
        float wave = (valNoise2(vec2(flow * 1.6, v * 2.8)) - 0.5) * 0.12 * (1.0 - u * 0.65);
        float d = clamp(v + wave, 0.0, 1.0);

        float outerBloom = exp(-sq(d * 2.1)) * (1.0 - smoothstep(0.68, 1.0, v)) * 0.36;
        float body = 1.0 - smoothstep(0.12, 0.56, d);
        float coreLine = exp(-sq(d * 5.8));

        float tailTaper = smoothstep(0.0, 0.32, u);
        float headCore = smoothstep(0.35, 0.90, u);
        float tipClose = 1.0 - smoothstep(0.88, 1.0, u);
        float streamEnv = tailTaper * tipClose * (0.48 + 0.52 * headCore);

        vec3 deepBlueBloom = vec3(0.02, 0.36, 0.96);
        vec3 electricCyan = vec3(0.12, 0.80, 1.04);
        vec3 brightAquaWhite = vec3(0.76, 0.98, 1.06);

        vec3 col = deepBlueBloom * outerBloom
                 + mix(deepBlueBloom, electricCyan, clamp(body * (0.65 + 0.35 * headCore), 0.0, 1.0)) * 0.86
                 + mix(electricCyan, brightAquaWhite, headCore) * coreLine * (0.58 + 0.42 * headCore);
        float alpha = clamp((outerBloom * 0.55 + body * 0.78 + coreLine * 0.64) * streamEnv * fade * ColorModulator.a, 0.0, 1.0);
        if (alpha < 0.004) discard;
        fragColor = vec4(col * ColorModulator.rgb, alpha);
        return;
    }

    vec2 p = centeredUv;
    float r = radialDist;
    if (r > 1.0) discard;

    float angle = 0.0;
    if (dot(p, p) > 1.0e-8) {
        angle = atan(p.y, p.x);
    }
    vec3 color = vec3(0.0);
    float alpha = 0.0;
    vec2 angDir = vec2(cos(angle), sin(angle));

    if (mode > 0.62) {
        // MODE 2: Crisp Prismatic Rainbow Shockwave Ring around staff with subtle aura
        float outerRing = exp(-sq((r - 0.76) / max(pxW * 1.7, 0.013)));
        float innerHair = exp(-sq((r - 0.68) / max(pxW * 1.3, 0.010))) * 0.78;
        float softBloom = exp(-sq((r - 0.74) * 9.5)) * 0.24 * (1.0 - smoothstep(0.86, 1.0, r));
        float rbOrb = 38.0 * secPhase + seedVal * TAU;
        float arcNoise = valNoise2(angDir * 3.5 + vec2(cos(rbOrb), sin(rbOrb)) * 1.15);
        float intensity = (outerRing * 1.25 + innerHair + softBloom) * (0.88 + 0.20 * arcNoise);

        vec3 rainbow = hsv2rgb(fract(angle / TAU + 0.25)) * 1.04;
        color = mix(rainbow, vec3(1.06, 1.02, 0.96), clamp((outerRing + innerHair) * 0.34, 0.0, 1.0));
        alpha = clamp(intensity * fade * ColorModulator.a, 0.0, 1.0);
    } else if (mode > 0.25) {
        // MODE 1: Studio MADHOUSE 100% Transparent 4-Archetype Sky Explosion Circles (Zero Muddy Fill!)
        float tier = floor(clamp(seedVal, 0.0, 0.999) * 4.0);
        float rot = 14.0 * secPhase + seedVal * TAU;
        float aRot = angle - rot;
        float rOuter = 0.82;
        float rInner = 0.285;
        float wHair = max(pxW * 0.92, 0.0046);
        float wFire = max(pxW * 1.55, 0.010);

        // Bounded periodic object-space coordinates: 1x fbm2 + 1x valNoise2 (2x faster & zero wrap snap!)
        float crRot = cos(rot), srRot = sin(rot);
        vec2 q = vec2(p.x * crRot + p.y * srRot, -p.x * srRot + p.y * crRot);
        float dOrb1 = 15.0 * secPhase + seedVal * TAU;
        vec2 drift1 = vec2(cos(dOrb1), sin(dOrb1)) * 1.65;
        float curveWave = valNoise2(q * 3.0 + drift1);
        float flameTex = clamp(fbm2(q * 3.8 + drift1), 0.0, 1.0);

        // 1. Razor-clean inner focal glint only (inter-line sky background stays 100% transparent!)
        float centerPin = exp(-r * r * 170.0) * 0.88;
        float innerRimHalo = exp(-sq((r - rInner) / 0.032)) * (0.34 + 0.36 * flameTex);
        float innerWarp = (curveWave - 0.5) * 0.009;
        float innerCore = exp(-sq(abs(r - (rInner + innerWarp)) / (wFire * 1.05))) * 1.55;

        // 2. Blazing Razor Outer Fire Ring + Crisp Double Hairline Bezels + Sweeping Tangential Flame Horns
        float outerWarp = (curveWave - 0.5) * 0.010 + sin(aRot * 7.0) * 0.003;
        float outerCore = exp(-sq(abs(r - (rOuter + outerWarp)) / (wFire * 1.02))) * 1.52;
        float outerCorona = exp(-sq((r - rOuter) / 0.038)) * (0.36 + 0.48 * flameTex) * (1.0 - smoothstep(0.86, 0.995, r));
        float outerBezel = exp(-sq((r - 0.854) / wHair)) * 0.62;
        float innerBezel = exp(-sq((r - 0.784) / wHair)) * 0.56;

        float nOuterWhips = 7.0;
        float whipPhase = (aRot - 2.35 * log(max(r / rOuter, 0.65)) + (curveWave - 0.5) * 0.07) * nOuterWhips;
        float dWhip = abs(fract(whipPhase / TAU + 0.5) - 0.5) * (TAU / nOuterWhips) * r;
        float whipSpan = smoothstep(0.79, 0.84, r) * (1.0 - smoothstep(0.89, 0.99, r));
        float whipW = mix(max(0.024, pxW * 1.8), max(0.005, pxW * 0.85), clamp((r - 0.81) / 0.18, 0.0, 1.0));
        float outerWhips = exp(-sq(dWhip / whipW)) * whipSpan * (0.68 + 0.45 * flameTex);

        // 3. Four Distinct Sacred Geometry Archetypes Across the 8 Sky Tiers (zero duplicate copy-paste look!)
        float geomWindow = smoothstep(rInner, rInner + 0.018, r) * (1.0 - smoothstep(rOuter - 0.012, rOuter + 0.012, r));
        float crispGeometry = 0.0;
        float spiralAccent = 0.0;
        float runeMin = 0.64;
        float runeMax = 0.735;

        if (tier < 0.5) {
            // Archetype 0 (Top Crown Astrolabe): 12-Point Dual Star + 3 Intersecting Solar Rings + Sweeping Flame Ribbons
            float sec12 = TAU / 12.0;
            float k12a = mod(aRot + sec12 * 0.5, sec12) - sec12 * 0.5;
            float k12b = mod(aRot + sec12, sec12) - sec12 * 0.5;
            float star12 = exp(-sq(abs(r * cos(k12a) - 0.72) / wHair)) * 0.88
                         + exp(-sq(abs(r * cos(k12b) - 0.58) / wHair)) * 0.70;
            float orbCircles = 0.0;
            for (int ci = 0; ci < 3; ci++) {
                float ca = rot + float(ci) * (TAU / 3.0);
                vec2 cOff = vec2(cos(ca), sin(ca)) * 0.23;
                orbCircles += exp(-sq(abs(length(p - cOff) - 0.575) / wHair)) * 0.68;
            }
            float midRing = exp(-sq((r - 0.56) / wHair)) * 0.68;
            crispGeometry = (star12 + min(orbCircles, 1.15) + midRing) * geomWindow;

            float rSpanNorm = clamp((r - rInner) / (rOuter - rInner), 0.0, 1.0);
            float armPhase = (aRot - 2.05 * log(max(r / rInner, 0.35)) + (curveWave - 0.5) * 0.06) * 6.0;
            float dArm = abs(fract(armPhase / TAU + 0.5) - 0.5) * (TAU / 6.0) * r;
            float armW = max(0.010 + 0.014 * sin(rSpanNorm * PI), pxW * 1.6);
            spiralAccent = exp(-sq(dArm / armW)) * (0.72 + 0.38 * flameTex) * geomWindow;
        } else if (tier < 1.5) {
            // Archetype 1 (Double-Stroke Hexagram Arcane Seal): Crisp Gothic 6-Point Star + Nested Circumscribed Rings
            float sec6 = TAU / 6.0;
            float k6a = mod(aRot + sec6 * 0.5, sec6) - sec6 * 0.5;
            float k6b = mod(aRot + sec6, sec6) - sec6 * 0.5;
            float hexA = exp(-sq(abs(r * cos(k6a) - 0.705) / wHair)) * 0.92
                       + exp(-sq(abs(r * cos(k6a) - 0.665) / wHair)) * 0.52;
            float hexB = exp(-sq(abs(r * cos(k6b) - 0.545) / wHair)) * 0.78;
            float nestedRings = exp(-sq((r - 0.55) / wHair)) * 0.64 + exp(-sq((r - 0.41) / wHair)) * 0.52;
            crispGeometry = (hexA + hexB + nestedRings) * geomWindow;
        } else if (tier < 2.5) {
            // Archetype 2 (Sacred Octagram Vernier Gear): 8-Point Compass Star + Precision 32-Tick Astrolabe Vernier Ring
            float sec8 = TAU / 8.0;
            float k8a = mod(aRot + sec8 * 0.5, sec8) - sec8 * 0.5;
            float k8b = mod(aRot + sec8, sec8) - sec8 * 0.5;
            float octStar = exp(-sq(abs(r * cos(k8a) - 0.72) / wHair)) * 0.88
                          + exp(-sq(abs(r * cos(k8b) - 0.56) / wHair)) * 0.72;
            float tickBand = smoothstep(0.47, 0.49, r) * (1.0 - smoothstep(0.57, 0.59, r));
            float tickPhase = fract((aRot * 32.0) / TAU + 0.5) - 0.5;
            float dTick = abs(tickPhase) * (TAU / 32.0) * r;
            float vernierTicks = exp(-sq(dTick / wHair)) * tickBand * 0.84;
            float gearTracks = (exp(-sq((r - 0.48) / wHair)) + exp(-sq((r - 0.58) / wHair))) * 0.64;
            crispGeometry = (octStar + vernierTicks + gearTracks) * geomWindow;
        } else {
            // Archetype 3 (Lower Focus Aperture): Triple Nested Aperture Rings + 12 Inward Targeting Needles
            float tripleAp = exp(-sq((r - 0.44) / wHair)) * 0.78
                           + exp(-sq((r - 0.56) / (wHair * 1.15))) * 0.92
                           + exp(-sq((r - 0.61) / wHair)) * 0.55;
            float nNeedles = 12.0;
            float nPhase = fract((aRot * nNeedles) / TAU + 0.5) - 0.5;
            float dNeedle = abs(nPhase) * (TAU / nNeedles) * r;
            float needleSpan = smoothstep(0.10, 0.18, r) * (1.0 - smoothstep(0.54, 0.62, r));
            float needles = exp(-sq(dNeedle / (wHair * 1.05))) * needleSpan * 0.86;
            crispGeometry = tripleAp * geomWindow + needles;

            float rSpanNorm = clamp((r - rInner) / (rOuter - rInner), 0.0, 1.0);
            float armPhase = (aRot + 1.85 * log(max(r / rInner, 0.35))) * 6.0;
            float dArm = abs(fract(armPhase / TAU + 0.5) - 0.5) * (TAU / 6.0) * r;
            float armW = max(0.009 + 0.010 * sin(rSpanNorm * PI), pxW * 1.4);
            spiralAccent = exp(-sq(dArm / armW)) * 0.64 * geomWindow;
        }

        // 4. Counter-Rotating Orbital Arcane Rune Ring (r ~ 0.64..0.735) with razor golden-white calligraphy
        float runeMid = (runeMin + runeMax) * 0.5;
        float runeHalf = (runeMax - runeMin) * 0.5;
        float runeBand = smoothstep(runeMin - pxW * 1.4, runeMin + 0.008, r)
                       * (1.0 - smoothstep(runeMax - 0.008, runeMax + pxW * 1.4, r));
        float runeGlyph = 0.0;
        if (runeBand > 0.001) {
            float runeCount = tier < 0.5 ? 28.0 : 24.0;
            float runeAng = angle + 11.0 * secPhase - seedVal * TAU;
            float sectorPos = fract(runeAng / TAU) * runeCount;
            float glyphId = mod(floor(sectorPos), runeCount) + floor(seedVal * 19.0) * 31.0;
            vec2 runeCellUv = vec2((fract(sectorPos) * 2.0 - 1.0) * 1.55, ((r - runeMid) / runeHalf) * 1.10);
            float runePulse = 0.84 + 0.16 * sin(runeAng * 3.0 - 115.0 * secPhase);
            runeGlyph = arcaneRuneGlyph(runeCellUv, glyphId, pxW) * runeBand * runePulse * geomWindow;
        }
        float runeTrackBorders = (exp(-sq((r - 0.634) / wHair)) + exp(-sq((r - 0.742) / wHair))) * 0.42 * geomWindow;
        float runeGlow = runeGlyph * 1.28 + runeTrackBorders;

        // 4-Layer Studio MADHOUSE Cel-Glow Composition (100% transparent empty sky between lines!)
        float lineCore = clamp(innerCore * 0.72 + outerCore * 0.70 + crispGeometry * 0.62 + runeGlyph * 0.90 + centerPin * 0.70, 0.0, 1.5);
        float fireIntensity = centerPin + innerCore + innerRimHalo + outerCore + outerCorona
                            + outerBezel + innerBezel + outerWhips + spiralAccent + crispGeometry + runeGlow;
        float hotWeight = clamp(lineCore * 0.78 + runeTrackBorders * 0.55 + spiralAccent * 0.45, 0.0, 1.0);
        float whiteWeight = clamp(innerCore * 0.46 + outerCore * 0.40 + runeGlyph * 0.62 + crispGeometry * 0.34 + centerPin * 0.62, 0.0, 1.0);

        vec3 crimsonVelvet = vec3(0.92, 0.10, 0.02);
        vec3 fieryOrange   = vec3(1.12, 0.42, 0.04);
        vec3 lemonGold     = vec3(1.24, 0.92, 0.24);
        vec3 whiteFlame    = vec3(1.34, 1.24, 0.90);

        color = mix(crimsonVelvet, fieryOrange, clamp(outerCorona * 0.85 + innerRimHalo * 0.85 + spiralAccent * 0.85 + outerWhips * 0.90, 0.0, 1.0));
        color = mix(color, lemonGold, hotWeight);
        color = mix(color, whiteFlame, whiteWeight);
        alpha = clamp(fireIntensity * fade * ColorModulator.a, 0.0, 1.0);
    } else {
        // MODE 0: Ground Crimson Arcane Vortex Seal — 100% Transparent Inter-Line Space & Razor Sacred Geometry
        float rot = -13.0 * secPhase + seedVal * TAU;
        float aRot = angle - rot;
        float rOuter = 0.84;
        float rInner = 0.24;
        float wHair = max(pxW * 0.92, 0.0046);
        float wFire = max(pxW * 1.55, 0.010);

        // Bounded periodic object-space coordinates: 1x fbm2 + 1x valNoise2 (2x faster!)
        float crRot = cos(rot), srRot = sin(rot);
        vec2 q = vec2(p.x * crRot + p.y * srRot, -p.x * srRot + p.y * crRot);
        float dOrb1 = 13.0 * secPhase + seedVal * TAU;
        vec2 drift1 = vec2(cos(-dOrb1), sin(-dOrb1)) * 1.55;
        float curveWave = valNoise2(q * 3.0 + drift1);
        float flameTex = clamp(fbm2(q * 3.8 + drift1), 0.0, 1.0);

        float diskMask = 1.0 - smoothstep(0.88, 0.99, r);
        float centerPin = exp(-r * r * 48.0) * 0.95;

        // Blazing razor outer & inner rings (no muddy fill!)
        float outerWarp = (curveWave - 0.5) * 0.010;
        float gOutCore = exp(-sq((r - (rOuter + outerWarp)) / (wFire * 1.04))) * 1.48;
        float gOutHalo = exp(-sq((r - rOuter) / 0.036)) * (0.38 + 0.48 * flameTex) * diskMask;
        float gInCore  = exp(-sq((r - (rInner + (curveWave - 0.5) * 0.008)) / (wFire * 1.04))) * 1.35;
        float gMidRing = exp(-sq((r - 0.56) / wHair)) * 0.68;

        // Outer tangential licking flame tips
        float nWhips = 6.0;
        float dWhip = abs(fract(((aRot + 2.2 * log(max(r / rOuter, 0.65)) + (curveWave - 0.5) * 0.07) * nWhips) / TAU + 0.5) - 0.5) * (TAU / nWhips) * r;
        float whipSpan = smoothstep(0.80, 0.85, r) * (1.0 - smoothstep(0.89, 0.99, r));
        float gOutWhips = exp(-sq(dWhip / max(0.015, pxW * 1.6))) * whipSpan * (0.70 + 0.45 * flameTex);

        // Sleek 5-arm converging pinwheel flame filaments
        float nArms = 5.0;
        float armPhase = (aRot + 2.10 * log(max(r / rInner, 0.16)) + (curveWave - 0.5) * 0.06) * nArms;
        float dArm = abs(fract(armPhase / TAU + 0.5) - 0.5) * (TAU / nArms) * r;
        float armW = max(mix(0.008, 0.016, smoothstep(0.08, 0.55, r)), pxW * 1.5);
        float swirlArms = (exp(-sq(dArm / (armW * 0.55))) * 0.92 + exp(-sq(dArm / (armW * 1.60))) * (0.28 + 0.34 * flameTex)) * diskMask;

        // Seamless hexagram reaching rOuter + 3 full intersecting eccentric sacred rings
        float sec6 = TAU / 6.0;
        float k6 = mod(aRot + sec6 * 0.5, sec6) - sec6 * 0.5;
        float k6b = mod(aRot + sec6, sec6) - sec6 * 0.5;
        float geomWin = smoothstep(0.18, 0.25, r) * (1.0 - smoothstep(0.82, 0.86, r));
        float gChord1 = exp(-sq(abs(r * cos(k6) - 0.71) / wHair)) * 0.86;
        float gChord2 = exp(-sq(abs(r * cos(k6b) - 0.54) / wHair)) * 0.68;
        float gOrbArc = 0.0;
        for (int ci = 0; ci < 3; ci++) {
            float ca = rot + float(ci) * (TAU / 3.0);
            vec2 cOff = vec2(cos(ca), sin(ca)) * 0.24;
            gOrbArc += exp(-sq(abs(length(p - cOff) - 0.585) / wHair)) * 0.64;
        }
        float crispGeom = (gChord1 + gChord2 + min(gOrbArc, 1.05) + gMidRing) * geomWin;

        // Counter-rotating orbital arcane rune ring (r ~ 0.64..0.74) between inner & outer rings
        float gRuneMin = 0.64;
        float gRuneMax = 0.74;
        float gRuneMid = 0.69;
        float gRuneHalf = 0.05;
        float gRuneBand = smoothstep(gRuneMin - pxW * 1.4, gRuneMin + 0.009, r)
                        * (1.0 - smoothstep(gRuneMax - 0.009, gRuneMax + pxW * 1.4, r));
        float gRuneGlyph = 0.0;
        if (gRuneBand > 0.001) {
            float gRuneCount = 24.0;
            float gRuneAng = angle - 10.0 * secPhase + seedVal * TAU;
            float gSectorPos = fract(gRuneAng / TAU) * gRuneCount;
            float gGlyphId = mod(floor(gSectorPos), gRuneCount) + floor(seedVal * 23.0) * 29.0;
            vec2 gRuneUv = vec2((fract(gSectorPos) * 2.0 - 1.0) * 1.55, ((r - gRuneMid) / gRuneHalf) * 1.10);
            float gRunePulse = 0.84 + 0.16 * sin(gRuneAng * 3.0 + 107.0 * secPhase);
            gRuneGlyph = arcaneRuneGlyph(gRuneUv, gGlyphId, pxW) * gRuneBand * gRunePulse * geomWin * diskMask;
        }
        float gRuneBorders = (exp(-sq((r - 0.634) / wHair)) + exp(-sq((r - 0.746) / wHair))) * 0.42 * geomWin;
        float gRuneGlow = gRuneGlyph * 1.28 + gRuneBorders;

        float fireIntensity = (centerPin + gOutCore + gOutHalo + gInCore + swirlArms + crispGeom + gRuneGlow) * diskMask + gOutWhips;
        float hotW = clamp(gOutCore * 0.72 + gInCore * 0.68 + crispGeom * 0.62 + gRuneGlyph * 0.88 + gRuneBorders * 0.48
                           + centerPin * 0.72 + exp(-sq(dArm / max(0.007, pxW * 1.0))) * 0.42, 0.0, 1.0);
        float whiteW = clamp(gOutCore * 0.42 + gInCore * 0.36 + gRuneGlyph * 0.60 + crispGeom * 0.32 + centerPin * 0.60, 0.0, 1.0);

        vec3 crimsonVelvet = vec3(0.92, 0.10, 0.02);
        vec3 fieryOrange   = vec3(1.12, 0.42, 0.04);
        vec3 lemonGold     = vec3(1.24, 0.92, 0.24);
        vec3 whiteFlame    = vec3(1.34, 1.24, 0.90);

        color = mix(crimsonVelvet, fieryOrange, clamp(gOutHalo * 0.85 + swirlArms * 0.85 + gOutWhips * 0.90, 0.0, 1.0));
        color = mix(color, lemonGold, hotW);
        color = mix(color, whiteFlame, whiteW);
        alpha = clamp(fireIntensity * fade * ColorModulator.a, 0.0, 1.0);
    }

    if (alpha < 0.004) discard;
    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
