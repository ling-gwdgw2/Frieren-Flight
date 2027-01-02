#version 330
#extension GL_ARB_separate_shader_objects : require
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float rAA = clamp(fwidth(r), 0.002, 0.06);

    // 1. Fade smoothly before quad edges
    float streakY = abs(p.y);
    float streakX = abs(p.x);
    float edgeFadeX = 1.0 - smoothstep(0.75, 1.0, streakX);
    float edgeFadeY = 1.0 - smoothstep(0.75, 1.0, streakY);
    float quadMask = edgeFadeX * edgeFadeY;

    // 2. Core glow and soft outer halo (strictly non-negative pow bases + explicit squares)
    float radialMask = 1.0 - smoothstep(0.85, 1.0, r);
    float rCore = r * 4.5;
    float core = exp(-(rCore * rCore)) * radialMask;
    float mantle = exp(-pow(max(r * 2.2, 1.0e-4), 1.8)) * 0.70 * radialMask;
    float aura = exp(-r * 3.5) * 0.40 * radialMask;

    // 3. Horizontal lens flare streak and fwidth-stabilized cross glints
    float glintScale = 1.0 / (1.0 + rAA * 12.0);
    float sx15 = streakX * 1.5;
    float streak = exp(-pow(max(streakY * 18.0, 1.0e-4), 1.6)) * exp(-(sx15 * sx15)) * 0.65 * quadMask;
    float glintSharp = mix(36.0, 16.0, clamp(rAA * 14.0, 0.0, 1.0));
    float glintH = exp(-streakY * glintSharp) * exp(-streakX * 2.8) * 0.45 * glintScale * quadMask;
    float glintV = exp(-streakX * glintSharp) * exp(-streakY * 2.8) * 0.22 * glintScale * quadMask;

    // 4. Red/blue color fringe along the streak
    float sx135 = streakX * 1.35;
    float sx165 = streakX * 1.65;
    float streakRed = exp(-pow(max(streakY * 15.0, 1.0e-4), 1.6)) * exp(-(sx135 * sx135)) * 0.25 * quadMask;
    float streakBlue = exp(-pow(max(streakY * 21.0, 1.0e-4), 1.6)) * exp(-(sx165 * sx165)) * 0.25 * quadMask;

    // 5. Glow texture sample (multiplied by alpha to avoid square edges)
    vec4 texSample = texture(Sampler0, uv);
    float texLuma = texSample.r * texSample.a * quadMask;

    float bloom = (core * 1.1 + mantle + aura + streak + glintH + glintV) * 0.60 + texLuma * 0.50;
    bloom *= quadMask;

    // 6. Color tint shifting to bright white at the center (preserves dark Void Black #050208 singularity cores!)
    vec3 baseTint = vertexColor.rgb;
    vec3 whiteHot = vec3(1.0, 0.99, 0.96);
    float tintLuma = dot(baseTint, vec3(0.299, 0.587, 0.114));
    float hotShift = smoothstep(0.35, 0.95, bloom) * smoothstep(0.06, 0.24, tintLuma);

    vec3 color = mix(baseTint, whiteHot, hotShift);
    float chromaMask = smoothstep(0.06, 0.20, tintLuma);
    color += vec3(0.20, 0.05, 0.10) * streakRed * chromaMask;
    color += vec3(0.05, 0.15, 0.30) * streakBlue * chromaMask;

    // 7. Final alpha and output
    float alpha = bloom * vertexColor.a * ColorModulator.a;
    color *= ColorModulator.rgb;

    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(color, clamp(alpha, 0.0, 1.0));
}
