#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

uniform vec4 ColorModulator;

in vec2 uv;
in float age;
in float energy;
in float dark;
in float luminous;

out vec4 fragColor;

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

void main() {
    float x = uv.x;
    float y = abs(uv.y * 2.0 - 1.0);

    // 1. Flowing side ripples
    float wave = noise2D(vec2(x * 38.0 - age * 0.65, y * 8.5));
    float dist = y + 0.045 * (wave - 0.5) + 0.015 * sin(x * 160.0 - age * 1.5);
    float distAA = clamp(fwidth(dist), 0.004, 0.045);

    // 2. Edge glow fade
    float attached = 1.0 - step(0.1, abs(luminous - 0.5));
    float edgeLight = mix(luminous, smoothstep(0.15, 0.45, x), attached);

    // 3. Plume core and glowing edge (explicit squaring avoids GLSL 1.50 signed-base pow UB)
    float core = 1.0 - smoothstep(0.65 - distAA, 0.82 + distAA, dist);
    float crestW = max(1.0 / 14.0, distAA * 1.15);
    float crestDelta = (dist - 0.78) / crestW;
    float crestGlow = exp(-(crestDelta * crestDelta));
    float ridgeW = max(1.0 / 36.0, distAA * 0.90);
    float ridgeDelta = (dist - 0.76) / ridgeW;
    float hotRidge = exp(-(ridgeDelta * ridgeDelta)) * clamp((1.0 / 36.0) / ridgeW, 0.35, 1.0);

    // 4. Tiny edge sparks
    vec2 cell = max(fwidth(uv) * 1.25, vec2(0.001));
    float spark = step(0.58, hash12(floor(uv / cell) + floor(age * 0.45))) *
                  smoothstep(0.65, 0.76, dist) * (1.0 - smoothstep(0.82, 0.98, dist));

    // 5. Measured Studio MADHOUSE Palette: Human (#FFFFFF / #6376C5->#414CA5->#313984) vs Demon (#050208 / #8A2BE2->#C86DD7 / #2E0854->#5C164E)
    vec3 lightBody   = vec3(1.000, 1.000, 1.000); // #FFFFFF Pure White Core
    vec3 cyanGlow    = vec3(0.388, 0.463, 0.773); // #6376C5 Periwinkle-Cobalt Rim
    vec3 azureOuter  = vec3(0.192, 0.224, 0.518); // #313984 Deep Royal Indigo
    vec3 goldSpark   = vec3(0.784, 0.859, 0.914); // #C8DBE9 Ice-Periwinkle Ridge

    vec3 darkBody    = vec3(0.020, 0.008, 0.031); // #050208 Void Black Core
    vec3 indigoOuter = vec3(0.180, 0.031, 0.329); // #2E0854 Deep Indigo
    vec3 violetGlow  = vec3(0.541, 0.169, 0.886); // #8A2BE2 Electric Violet
    vec3 orchidRim   = vec3(0.784, 0.427, 0.843); // #C86DD7 Bright Orchid
    vec3 sparkViolet = vec3(0.878, 0.639, 1.000); // #E0A3FF Bright Violet
    vec3 sparkCrims  = vec3(0.600, 0.000, 0.302); // #99004D Crimson-Magenta

    vec3 bodyCol  = mix(lightBody, darkBody, dark);
    vec3 outerCol = mix(azureOuter, indigoOuter, dark);
    vec3 glowCol  = mix(cyanGlow, mix(violetGlow, orchidRim, smoothstep(0.35, 0.85, crestGlow)), dark);
    vec3 ridgeCol = mix(goldSpark, mix(sparkCrims * 1.40, sparkViolet, smoothstep(0.35, 0.78, wave)), dark);

    vec3 color = mix(outerCol, bodyCol, clamp(core, 0.0, 1.0));
    color = mix(color, glowCol, clamp(crestGlow * edgeLight, 0.0, 1.0));
    color = mix(color, ridgeCol, clamp(max(hotRidge, spark * 0.95) * edgeLight, 0.0, 1.0));

    // 6. Alpha Composition
    float alpha = max(core * 0.97, max(crestGlow * 0.86, spark) * edgeLight) * energy;
    alpha *= mix(1.0, smoothstep(0.0, 0.15, x), attached) * ColorModulator.a;
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, clamp(alpha, 0.0, 1.0));
}
