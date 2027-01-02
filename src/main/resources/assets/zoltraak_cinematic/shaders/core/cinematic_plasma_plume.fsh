#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE Cel-Shaded Great Zoltraak Impact Backwash Plasma Plumes (Zero Pixel-Grid Artifacts)

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec2 uv;
layout(location = 1) in float age;
layout(location = 2) in float energy;
layout(location = 3) in float dark;
layout(location = 4) in float luminous;

layout(location = 0) out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash12(i), hash12(i + vec2(1.0, 0.0)), f.x),
        mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm2(vec2 p) {
    float v = 0.58 * noise2D(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.05;
    v += 0.28 * noise2D(p);
    p = mat2(0.80, -0.60, 0.60, 0.80) * p * 2.07;
    v += 0.14 * noise2D(p);
    return v;
}

void main() {
    float x = uv.x;
    float y = abs(uv.y * 2.0 - 1.0);

    // 1. Laminar high-velocity cel-shaded plasma ribbon undulation (smooth fBM, zero noisy pixel grid)
    float flow = fbm2(vec2(x * 7.5 - age * 0.52, y * 3.2));
    float streak = noise2D(vec2(x * 16.0 - age * 1.15, y * 10.0 + flow * 0.8));
    float tipPinch = mix(0.92, 0.36, smoothstep(0.45, 1.0, x));
    float dist = (y / max(tipPinch, 0.15)) + 0.075 * (flow - 0.50);
    float distAA = clamp(fwidth(dist), 0.004, 0.045);

    // 2. Smooth root & trailing tail feathering
    float attached = 1.0 - step(0.1, abs(luminous - 0.5));
    float edgeLight = mix(luminous, smoothstep(0.10, 0.42, x), attached);
    float rootFade = mix(1.0, smoothstep(0.0, 0.14, x), attached);
    float tailFade = 1.0 - smoothstep(0.68, 1.0, x);

    // 3. Clean 3-band MADHOUSE cel-shaded ribbon profile (crisp core -> shoulder -> feathered chromatic mist)
    float core = 1.0 - smoothstep(0.42 - distAA, 0.52 + distAA, dist);
    float shoulder = 1.0 - smoothstep(0.56 - distAA, 0.72 + distAA, dist);
    float mist = (1.0 - smoothstep(0.64, 0.96, dist)) * (0.68 + 0.32 * flow);

    // Subtle razor-thin bright filament sliding along ribbon shoulder
    float ridgeW = max(0.036, distAA * 1.15);
    float ridgeDelta = (dist - 0.56) / ridgeW;
    float hotRidge = exp(-(ridgeDelta * ridgeDelta)) * (0.65 + 0.35 * streak);

    // Smooth circular energy motes drifting along outer plume shoulder (true circular SDF, zero square cells)
    vec2 moteGrid = vec2(x * 18.0 - age * 0.85, uv.y * 5.0);
    vec2 moteCell = floor(moteGrid);
    vec2 moteFrac = fract(moteGrid) - 0.5;
    vec2 moteJitter = vec2(hash12(moteCell + 1.3), hash12(moteCell + 9.7)) - 0.5;
    float moteDist = length(moteFrac - moteJitter * 0.55);
    float moteGate = step(0.76, hash12(moteCell + 4.1));
    float motes = (1.0 - smoothstep(0.04, 0.18, moteDist)) * moteGate
                * smoothstep(0.46, 0.64, dist) * (1.0 - smoothstep(0.74, 0.96, dist));

    // 4. Unified Studio MADHOUSE Frieren Ep. 3 Shared Border Palettes (Zero Magenta)
    vec3 humanCore   = vec3(1.000, 1.000, 1.000); // #FFFFFF Pure White Core
    vec3 humanCyan   = vec3(0.718, 0.922, 0.976); // #B7EBF9 Luminous Ice-Cyan Shoulder
    vec3 humanCobalt = vec3(0.278, 0.384, 0.788); // #4762C9 Royal Periwinkle-Cobalt
    vec3 humanUltra  = vec3(0.106, 0.204, 0.408); // #1B3468 Deep Cobalt-Navy

    vec3 demonCore   = vec3(0.020, 0.012, 0.039); // #05030A Void Black Core
    vec3 demonCobalt = vec3(0.153, 0.310, 0.522); // #274F85 Deep Cobalt-Teal
    vec3 demonPeri   = vec3(0.412, 0.482, 0.757); // #697BC1 Periwinkle-Cobalt
    vec3 demonViolet = vec3(0.502, 0.447, 0.820); // #8072D1 Cold Indigo-Violet
    vec3 demonIce    = vec3(0.718, 0.922, 0.976); // #B7EBF9 Luminous Ice-Cyan Rim

    vec3 humanCol = mix(humanUltra, humanCobalt, clamp(shoulder * 0.85 + streak * 0.25, 0.0, 1.0));
    humanCol = mix(humanCol, humanCyan, clamp(hotRidge * 0.85 * edgeLight + motes * 0.90, 0.0, 1.0));
    humanCol = mix(humanCol, humanCore, clamp(core, 0.0, 1.0));

    vec3 demonEdge = mix(demonViolet, demonIce, clamp(hotRidge * 0.84, 0.0, 1.0));
    vec3 demonCol = mix(demonCobalt, demonEdge, clamp(shoulder * 0.90 * edgeLight, 0.0, 1.0));
    demonCol = mix(demonCol, mix(demonPeri, demonIce, streak), clamp(motes * 0.92 * edgeLight, 0.0, 1.0));
    demonCol = mix(demonCol, demonCore, clamp(core * 0.96, 0.0, 1.0));

    vec3 color = mix(humanCol, demonCol, dark);

    float alpha = max(core * 0.96, max(shoulder * 0.82 * edgeLight, max(mist * 0.56, motes * 0.88 * edgeLight)));
    alpha *= energy * rootFade * tailFade * ColorModulator.a;
    if (alpha < 0.004) discard;

    fragColor = vec4(color * ColorModulator.rgb, clamp(alpha, 0.0, 1.0));
}
