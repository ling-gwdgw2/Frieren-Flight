#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

uniform vec4 ColorModulator;

in vec2 uv;
in float age;
in float energy;
in float span;
in float halfWidth;

out vec4 fragColor;

// Hash and smooth noise for beam edges
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float smoothNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

void main() {
    float x = uv.x;
    float y = abs(uv.y * 2.0 - 1.0);

    // Muzzle fade-in and tapered spearhead tip (point-blank safe muzzleMask & ascending smoothstep)
    float distBlocks = x * span;
    float baseFade = smoothstep(0.0, 0.035, x);
    float muzzleEnd = min(2.6, max(0.45, span * 0.45));
    float muzzleStart = min(0.35, muzzleEnd * 0.25);
    float muzzleMask = smoothstep(muzzleStart, muzzleEnd, distBlocks);
    float tipFade = 1.0 - smoothstep(0.85, 1.0, x);

    // Swirling void flow & sheared anime energy bristles
    float decayPinch = 1.0 - smoothstep(0.0, 0.45, energy);
    float flow = smoothNoise(vec2(x * 36.0 - age * 1.8, y * 8.0 + age * 0.35));
    float sootSwirl = smoothNoise(vec2(x * 95.0 - age * 3.5, y * 22.0));
    float shear = distBlocks * 8.5 - y * max(halfWidth, 0.2) * 3.8 - age * 18.0;
    float bristleA = smoothNoise(vec2(shear, y * 24.0));
    float bristleB = smoothNoise(vec2(shear * 2.2 + 5.7, y * 48.0));
    float bristleField = bristleA * 0.58 + bristleB * 0.42;

    // Beam thickness profile with subtle decay filament pinch
    float pinchMult = mix(1.0, 0.56, decayPinch);
    float beamRadius = (0.32 + 0.04 * (flow - 0.5)) * max(0.2, tipFade) * pinchMult;
    float coreDist = y / max(beamRadius, 0.008);

    // Solid black inner core (preserving muzzle clearance near magic circle)
    float voidCore = (1.0 - smoothstep(0.72, 0.98, coreDist)) * muzzleMask;

    // Glowing violet rim, sheared bristles, sparks & chromatic edge scintillation
    float crackleAmp = 1.0 + decayPinch * 0.85;
    float filS = max(0.0, sin(x * 65.0 - age * 9.0 + y * 28.0 + flow * 4.0));
    float filS2 = filS * filS;
    float filS4 = filS2 * filS2;
    float filament = (filS4 * filS4 * filS2) * exp(-y * 4.0) * crackleAmp;
    float dEdge = (coreDist - 0.96) * 6.5;
    float edgeGlow = exp(-dEdge * dEdge) * (0.85 + 0.20 * decayPinch);
    float bristles = pow(clamp(bristleField * 1.15, 1.0e-5, 1.0), mix(2.1, 1.65, decayPinch))
                   * smoothstep(0.70, 0.96, coreDist)
                   * exp(-max(0.0, coreDist - 0.95) * 3.8)
                   * crackleAmp;
    float sparks = smoothstep(0.60, 0.92, sootSwirl) * (edgeGlow + bristles * 0.55) * crackleAmp;
    float scintNoise = smoothNoise(vec2(shear * 2.9 - age * 12.0, y * 54.0 + 4.3));
    float scintBase = clamp(scintNoise, 0.0, 1.0);
    float scint = (scintBase * scintBase * scintBase) * (bristles * 1.25 + edgeGlow * 0.48) * muzzleMask;

    // Color gradient: black core to violet/magenta edge
    vec3 voidBlack    = vec3(0.006, 0.004, 0.012);
    vec3 darkPurple   = vec3(0.11, 0.04, 0.19);
    vec3 violet       = vec3(0.62, 0.22, 0.92);
    vec3 abyssMagenta = vec3(0.92, 0.30, 1.00);
    vec3 coldIndigo   = vec3(0.46, 0.36, 1.00);
    vec3 lightViolet  = vec3(0.90, 0.80, 1.00);

    vec3 color = mix(darkPurple, violet, smoothstep(0.08, 0.72, edgeGlow + bristles * 0.65));
    color = mix(color, lightViolet, clamp(sparks * 1.2 + filament * 0.85 + bristles * 0.38, 0.0, 1.0));
    color += mix(abyssMagenta, coldIndigo, smoothstep(0.35, 0.75, bristleB)) * scint * (0.45 + 0.38 * decayPinch);
    color = mix(color, voidBlack, voidCore * 0.92);

    // Final alpha with subtle decay filament breakup
    float edgeCut = 1.0 - smoothstep(0.88, 1.0, y);
    float decayBreakup = mix(1.0, clamp(voidCore * 1.08 + (edgeGlow + bristles + sparks) * 1.20, 0.0, 1.0), decayPinch * 0.62);
    float rawAlpha = max(voidCore * 0.90, (edgeGlow + filament + sparks + bristles * 0.68) * 0.92) * decayBreakup;
    float alpha = rawAlpha * energy * baseFade * tipFade * edgeCut * ColorModulator.a;
    if (alpha < 0.004) discard;

    fragColor = vec4(color * ColorModulator.rgb, clamp(alpha, 0.0, 1.0));
}
