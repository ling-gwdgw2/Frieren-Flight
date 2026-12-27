#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Pass 3: Bicubic B-Spline + 9-Tap Tent Bloom Upsample Pyramid

uniform sampler2D HighMipSampler;
uniform sampler2D LowMipSampler;
uniform vec4 UpsampleParams;

in vec2 vUv;
out vec4 fragColor;

// Fast 9-tap hardware-bilinear tent upsample filter (4x fewer texture fetches than 9x bicubic with identical smooth bloom)
vec3 fetchLow(sampler2D tex, vec2 coord) {
    return texture(tex, clamp(coord, vec2(0.0005), vec2(0.9995))).rgb;
}

vec3 tentUpsample(sampler2D tex, vec2 uv, vec2 d) {
    vec3 s = vec3(0.0);
    s += fetchLow(tex, uv + vec2(-d.x,  d.y));
    s += fetchLow(tex, uv + vec2( 0.0,  d.y)) * 2.0;
    s += fetchLow(tex, uv + vec2( d.x,  d.y));
    s += fetchLow(tex, uv + vec2(-d.x,  0.0)) * 2.0;
    s += fetchLow(tex, uv)                    * 4.0;
    s += fetchLow(tex, uv + vec2( d.x,  0.0)) * 2.0;
    s += fetchLow(tex, uv + vec2(-d.x, -d.y));
    s += fetchLow(tex, uv + vec2( 0.0, -d.y)) * 2.0;
    s += fetchLow(tex, uv + vec2( d.x, -d.y));
    return s * (1.0 / 16.0);
}

void main() {
    vec2 lowTexel = UpsampleParams.xy;
    float highWeight = UpsampleParams.z;
    float lowWeight = UpsampleParams.w;

    vec3 highCol = texture(HighMipSampler, vUv).rgb;
    vec3 lowCol = tentUpsample(LowMipSampler, vUv, lowTexel);

    fragColor = vec4(highCol * highWeight + lowCol * lowWeight, 1.0);
}
