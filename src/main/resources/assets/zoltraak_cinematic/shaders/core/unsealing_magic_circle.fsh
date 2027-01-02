#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

const float TWO_PI = 6.283185307;

void main() {
    float sec = mod(GameTime * 1200.0, 240.0);
    float t = sec * 1.0;

    // Cylindrical rune ring passes v in [2.0, 3.0] so U wraps seamlessly with 2*PI-periodic harmonics
    bool isCylinder = (uv.y > 1.5);
    vec2 baseUv = isCylinder ? vec2(uv.x, uv.y - 2.0) : uv;

    // 1. Heat shimmer UV warp (2*PI-periodic horizontally for seamless cylinder wrap; clamped for flat disc)
    vec2 heatDistort = vec2(
        sin(baseUv.y * 22.0 + t * 3.8 + baseUv.x * TWO_PI * 2.0),
        cos(baseUv.x * TWO_PI * 4.0 - t * 3.2 + baseUv.y * 8.0)
    ) * 0.0055;

    float distOffset = 0.0009;
    vec2 uvDistorted;
    vec2 uv_r;
    vec2 uv_b;
    float flameTongue;
    float pulse;

    if (isCylinder) {
        uvDistorted = vec2(fract(baseUv.x + heatDistort.x), clamp(baseUv.y + heatDistort.y, 0.0, 1.0));
        uv_r = vec2(fract(uvDistorted.x - distOffset), uvDistorted.y);
        uv_b = vec2(fract(uvDistorted.x + distOffset), uvDistorted.y);

        float azim = baseUv.x * TWO_PI;
        float starBase = abs(cos(azim * 4.0));
        float starFlare = starBase * starBase * starBase;
        flameTongue = starFlare * sin(baseUv.y * 12.0 - t * 4.5) * 0.28;
        pulse = 0.88 + 0.12 * sin(t * 2.8 + azim * 2.0);
    } else {
        vec2 p = baseUv * 2.0 - 1.0;
        float r = length(p);
        vec2 dir = r > 0.001 ? p / r : vec2(0.0);
        float theta = 0.0;
        if (dot(p, p) > 1.0e-8) {
            theta = atan(p.y, p.x);
        }

        uvDistorted = clamp(baseUv + heatDistort, vec2(0.0), vec2(1.0));
        uv_r = clamp(uvDistorted - dir * distOffset, vec2(0.0), vec2(1.0));
        uv_b = clamp(uvDistorted + dir * distOffset, vec2(0.0), vec2(1.0));

        // 8-point star flame wave
        float starBase = abs(cos(theta * 4.0));
        float starFlare = starBase * starBase * starBase;
        flameTongue = starFlare * sin(r * 18.0 - t * 4.5) * 0.28;

        // Shimmer pulse across runes
        pulse = 0.88 + 0.12 * sin(t * 2.8 + r * 10.0);
    }

    // 2. Crisp unshifted rune luminance with tight subtle RGB edge fringe
    vec4 centerTex = texture(Sampler0, uvDistorted);
    float rawR = texture(Sampler0, uv_r).r;
    float rawB = texture(Sampler0, uv_b).b;
    float rawA = centerTex.a;

    float rawLuma = max(centerTex.r, max(centerTex.g, centerTex.b)) * rawA;
    float luma = clamp(rawLuma * 0.82 + smoothstep(0.08, 0.45, rawLuma) * 0.34, 0.0, 1.0);
    if (luma <= 0.003) {
        discard;
    }

    // 5. Fire colors: crimson -> gold -> white core
    vec3 emberRed = vec3(1.0, 0.28, 0.06);
    vec3 goldenAmber = vec3(1.0, 0.76, 0.22);
    vec3 whiteHot = vec3(1.0, 0.98, 0.92);

    vec3 runeColor = mix(emberRed, goldenAmber, smoothstep(0.15, 0.70, luma));
    runeColor = mix(runeColor, whiteHot, smoothstep(0.70, 0.98, luma));
    float edgeFringe = clamp((rawR - rawB) * rawA, -1.0, 1.0);
    runeColor = max(vec3(0.0), runeColor + vec3(0.10, 0.02, -0.03) * edgeFringe);

    // Apply tint and pulse
    vec3 color = runeColor * (1.0 + max(0.0, flameTongue)) * pulse * vertexColor.rgb * ColorModulator.rgb;
    float alpha = luma * vertexColor.a * ColorModulator.a;

    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(color, clamp(alpha, 0.0, 1.0));
}
