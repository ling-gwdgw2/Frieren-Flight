#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// 100% Procedural FRICKE-style 3-Beat Barrage Circle FX:
// Beat 1 [0.00..0.36]: Tight outer charge ring + anamorphic vertical/cross lens flare
// Beat 2 [0.34..0.72]: Blinding dual inner muzzle ring + outer rim eruption halo
// Beat 3 [0.64..1.00]: Razor-thin expanding circular aftershock ring + pinpoint flying sparks
// vertexColor channels: R = phase progress [0..1], G = isDark [0|1], B = per-circle seed, A = alpha

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;

in vec2 uv;
in vec4 vertexColor;

out vec4 fragColor;

const float TAU = 6.28318530;

float sq(float x) {
    return x * x;
}

void main() {
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float fwR = clamp(fwidth(r), 0.002, 0.08);
    float sec = mod(GameTime * 1200.0, 240.0);
    float shimmer = 0.96 + 0.04 * sin(sec * (120.0 * TAU / 240.0) + vertexColor.b * TAU);

    float prog = clamp(vertexColor.r, 0.0, 1.0);
    bool isDark = (vertexColor.g > 0.5);
    float seed = vertexColor.b * TAU;

    // Beat 1 [0.00..0.36]: Pre-Fire Telegraph (tight outer charge ring + razor anamorphic cross flare)
    float t1 = clamp(prog / 0.36, 0.0, 1.0);
    float env1 = smoothstep(0.0, 0.22, t1) * (1.0 - smoothstep(0.34, 0.44, prog));
    float chargeR = mix(0.76, 0.70, t1);
    float chargeSigma = max(0.022, fwR * 1.4);
    float chargeRing = exp(-sq((r - chargeR) / chargeSigma)) * (0.45 + 0.85 * t1) * env1;

    float flarePeak = exp(-sq((prog - 0.33) / 0.095));
    float vTaper = 1.0 - smoothstep(0.30, 0.96, abs(p.y));
    float hTaper = 1.0 - smoothstep(0.26, 0.90, abs(p.x));
    float vBlade = exp(-abs(p.x) / max(0.0055, fwR * 0.75)) * exp(-abs(p.y) * 0.80) * vTaper;
    float hBlade = exp(-abs(p.y) / max(0.0085, fwR * 0.90)) * exp(-abs(p.x) * 2.2) * hTaper * 0.52;
    float crossFlare = (vBlade + hBlade) * flarePeak * 1.30;
    float hubCharge = exp(-r * 16.0) * smoothstep(0.0, 0.28, prog) * (1.0 - smoothstep(0.36, 0.52, prog)) * 1.15;

    // Beat 2 [0.34..0.72]: Dual Muzzle & Outer Rim Eruption
    float t2 = clamp((prog - 0.34) / 0.36, 0.0, 1.0);
    float env2 = smoothstep(0.32, 0.38, prog) * (1.0 - smoothstep(0.64, 0.76, prog));
    float innerR = mix(0.14, 0.44, t2);
    float innerW = max(mix(0.028, 0.011, t2), fwR * 1.1);
    float innerMuzzleRing = exp(-sq((r - innerR) / innerW)) * env2 * 1.45;

    float outerR = mix(0.70, 0.83, t2);
    float outerW = max(mix(0.036, 0.015, t2), fwR * 1.2);
    float outerRimRing = exp(-sq((r - outerR) / outerW)) * env2 * 1.65;
    float muzzlePop = exp(-r * 9.5) * exp(-t2 * 3.8) * smoothstep(0.32, 0.38, prog) * 1.35;

    // Beat 3 [0.64..1.00]: Razor-Thin Expanding Circular Aftershock Ring
    float t3 = clamp((prog - 0.64) / 0.36, 0.0, 1.0);
    float env3 = smoothstep(0.62, 0.70, prog) * (1.0 - smoothstep(0.84, 1.00, prog));
    float afterR = mix(0.83, 0.97, t3);
    float halfW = max(0.0045, fwR * 0.75);
    float aa = max(fwR * 0.95, 0.0025);
    float razorRing = (1.0 - smoothstep(max(0.0, halfW - aa * 0.4), halfW + aa, abs(r - afterR))) * env3 * 1.35;
    float razorHalo = exp(-abs(r - afterR) * 52.0) * env3 * 0.42;

    // Pinpoint flying spark motes radiating off firing circle during Beats 2-3
    float sparkEnv = smoothstep(0.36, 0.44, prog) * (1.0 - smoothstep(0.78, 1.00, prog));
    float sparks = 0.0;
    if (sparkEnv > 0.01 && r > 0.25 && r < 0.98) {
        float tSpark = clamp((prog - 0.36) / 0.64, 0.0, 1.0);
        float dotSigma = max(0.0095, fwR * 1.05);
        for (int k = 0; k < 10; k++) {
            float fk = float(k);
            float ang = seed + fk * 2.399963 + tSpark * 0.18;
            float radial = 0.44 + 0.50 * fract(tSpark * 0.85 + fk * 0.17);
            vec2 sp = vec2(cos(ang), sin(ang)) * radial;
            sparks += exp(-sq(length(p - sp) / dotSigma)) * 0.85;
        }
        sparks *= sparkEnv;
    }

    // Keep Sampler0 referenced cleanly for pipeline validation without muddying procedural crispness
    float samplerKeep = texture(Sampler0, uv).a * 0.0;

    // Quad boundary fade (preserve cross-flare cleanly inside [-1, 1]^2)
    float edgeFade = 1.0 - smoothstep(0.95, 1.00, max(abs(p.x), abs(p.y)));
    float ringEnergy = (chargeRing + innerMuzzleRing + outerRimRing + razorRing + razorHalo + muzzlePop + hubCharge) * (1.0 - smoothstep(0.95, 1.00, r));
    float flareEnergy = (crossFlare + sparks) * edgeFade;
    float density = (ringEnergy + flareEnergy) * shimmer;

    // Palette: Sky-Ice Pure White-Blue (Frieren) vs Vivid Royal-Violet / Electric-Magenta (Qual)
    vec3 rimCol   = isDark ? vec3(0.58, 0.14, 0.98) : vec3(0.28, 0.78, 1.00);
    vec3 crestCol = isDark ? vec3(0.92, 0.42, 1.00) : vec3(1.00, 1.00, 1.00);
    float hotPeak = clamp((innerMuzzleRing + outerRimRing * 0.85 + razorRing + crossFlare + muzzlePop + sparks) * 0.72, 0.0, 1.0);
    vec3 color = mix(rimCol, crestCol, hotPeak) * ColorModulator.rgb;

    float alpha = clamp(density * vertexColor.a * ColorModulator.a + samplerKeep, 0.0, 1.0);
    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(color, alpha);
}
