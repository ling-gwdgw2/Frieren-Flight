#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

uniform vec4 ColorModulator;

in vec2 uv;
in vec3 viewPosition;
in float age;
in float energy;
in float span;
in float halfWidth;

out vec4 fragColor;

// Clean analytic noise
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
    // Compute screen-space derivatives unconditionally BEFORE discard and non-uniform branching (GLSL 1.50 §8.8)
    vec3 crossP = cross(dFdx(viewPosition), dFdy(viewPosition));

    bool isVolume = uv.y >= 2.0;
    float x = uv.x;
    if (x < 0.0) discard;

    float beamSpan = max(span, 1.0);
    float distBase = x * beamSpan;

    // Ignition shockwave pulse racing down the beam immediately upon firing
    // GreatZoltraakRenderer releases at age=20 ticks (span > 1.5); also handles 0-based small age
    float isPostRelease = step(20.0, age);
    float postFireAge = mix(age, age - 20.0, isPostRelease);
    float fireActive = mix(smoothstep(1.5, 4.0, beamSpan), 1.0, isPostRelease);
    float shockHead = postFireAge * 0.085;
    float shockDist = x - shockHead;
    float shockScaled = shockDist / 0.085;
    float shockWave = exp(-shockScaled * shockScaled)
                    * exp(-postFireAge * 0.11)
                    * smoothstep(0.0, 0.08, postFireAge)
                    * fireActive;
    float trailScaled = (shockDist + 0.11) / 0.055;
    float shockTrail = exp(-trailScaled * trailScaled)
                     * exp(-postFireAge * 0.14)
                     * smoothstep(1.2, 3.0, postFireAge)
                     * fireActive * 0.55;
    float ignitionPulse = clamp(shockWave + shockTrail, 0.0, 1.35);

    // Subtle decay filament pinch as energy fades toward 0
    float decayPinch = 1.0 - smoothstep(0.0, 0.55, energy);

    vec3 deepIndigo   = vec3(0.14, 0.20, 0.62);
    vec3 royalCobalt  = vec3(0.26, 0.44, 0.98);
    vec3 iceRim       = vec3(0.62, 0.80, 1.00);
    vec3 iceRimBright = vec3(0.62, 0.86, 1.00);
    vec3 whiteCore    = vec3(1.00, 1.00, 1.00);

    if (isVolume) {
        // 1. 3D cylindrical beam column: live longitudinal plasma ripples & seamless helical striations
        float crossLen = length(crossP);
        vec3 normal = crossLen > 0.0001 ? crossP / crossLen : vec3(0.0, 0.0, 1.0);
        float viewLen = length(viewPosition);
        vec3 viewDir = viewLen > 0.0001 ? -viewPosition / viewLen : vec3(0.0, 0.0, 1.0);
        float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);

        float theta = (uv.y - 2.0) * 6.2831853;
        vec2 cylRing = vec2(cos(theta), sin(theta));
        float scrollFast = distBase * 0.55 - age * 0.85;
        float scrollMed  = distBase * 0.24 - age * 0.48;

        float helixPhaseA = theta * 3.0 - distBase * 0.30 + age * 0.65;
        float helixPhaseB = theta * 5.0 + distBase * 0.22 - age * 0.92;
        float hA = max(0.0, 0.5 + 0.5 * sin(helixPhaseA));
        float hB = max(0.0, 0.5 + 0.5 * sin(helixPhaseB));
        float hB2 = hB * hB;
        float helixStrands = (hA * hA * hA) * 0.62 + (hB2 * hB2) * 0.38;
        float longRippleA = noise2D(vec2(scrollFast, cylRing.x * 2.4 + cylRing.y * 1.7 + 4.1));
        float longRippleB = noise2D(vec2(scrollMed * 2.1 + 9.7, cylRing.y * 3.1 - cylRing.x * 1.9 + 8.3));
        float plasmaFlow = longRippleA * 0.58 + longRippleB * 0.42;
        float striations = clamp(helixStrands * (0.55 + 0.70 * plasmaFlow), 0.0, 1.0);

        // Narrow blazing white core toward axis & accentuate crackling striations on decay
        float pinchedFacing = smoothstep(decayPinch * 0.44, 1.0, facing);
        float limbFactor = clamp((1.0 - facing) * (0.55 + 0.75 * striations), 0.0, 1.0);
        vec3 cobaltLimb = vec3(0.32, 0.56, 1.00);
        vec3 volColor = mix(cobaltLimb, iceRim, smoothstep(0.0, 0.55, facing + striations * 0.35));
        float pinchedPow = step(1.0e-5, pinchedFacing) * pow(max(pinchedFacing, 1.0e-5), 0.42);
        float coreFill = clamp(pinchedPow + (plasmaFlow - 0.5) * 0.14 + striations * 0.20 + ignitionPulse * 0.48, 0.0, 1.0);
        volColor = mix(volColor, whiteCore, coreFill);
        volColor += mix(iceRimBright, whiteCore, 0.62) * (ignitionPulse * 0.42 + striations * limbFactor * (0.24 + 0.36 * decayPinch));

        float decayFilamentMask = mix(1.0, clamp(pinchedFacing * 1.15 + striations * 0.82 + plasmaFlow * 0.25, 0.0, 1.0), decayPinch);
        float volAlpha = clamp(energy * decayFilamentMask * ColorModulator.a, 0.0, 0.99);
        if (volAlpha < 0.003) discard;

        fragColor = vec4(volColor * ColorModulator.rgb, volAlpha);
        return;
    }

    // 2. Camera-facing outer aura quad: Frieren anime radial profile with fibrous bristles
    float y = abs(uv.y * 2.0 - 1.0);
    float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
    float r = clamp(sqrt(dxCap * dxCap + y * y), 0.0, 1.0);
    float rPinched = r * mix(1.0, 1.52, decayPinch);
    float rCoronaBase = mix(r, rPinched, 0.50);

    // Sheared high-frequency anime energy bristles along the beam column
    float shear = distBase * 3.2 - y * 5.0 - age * 2.4;
    float fiberA = noise2D(vec2(shear, y * 18.0));
    float fiberB = noise2D(vec2(shear * 2.4 + 7.3, y * 38.0));
    float streakLong = noise2D(vec2(distBase * 0.75 - age * 1.4, y * 14.0));
    float wisp = fiberA * 0.50 + fiberB * 0.35 + streakLong * 0.15;
    float rCoreWisp = max(0.0, rPinched - (wisp - 0.5) * (0.042 + 0.025 * decayPinch) * smoothstep(0.24, 0.38, rPinched));
    float rCoronaWisp = max(0.0, rCoronaBase - (wisp - 0.48) * (0.115 + 0.045 * decayPinch) * smoothstep(0.30, 0.52, rCoronaBase));

    float core = 1.0 - smoothstep(0.33, 0.385, rCoreWisp);
    float dRim = (rCoreWisp - 0.38) / 0.065;
    float rim = exp(-dRim * dRim);
    float coronaEnv = exp(-pow(max((rCoronaWisp - 0.36) / 0.21, 1.0e-5), 1.75));
    float bristlePower = mix(1.85, 1.48, decayPinch);
    float bristles = pow(clamp(wisp * 1.18, 1.0e-5, 1.0), bristlePower)
                   * smoothstep(0.30, 0.39, rCoronaBase)
                   * exp(-max(0.0, rCoronaBase - 0.38) * 4.6)
                   * (1.0 + decayPinch * 0.95 + ignitionPulse * 0.55);
    float shockR = (r - 0.44) / 0.19;
    float shockAura = ignitionPulse * exp(-shockR * shockR);
    float corona = clamp(coronaEnv * (0.72 + 0.45 * wisp) + bristles * 0.55 + shockAura * 0.45, 0.0, 1.0);

    vec3 color = mix(deepIndigo, royalCobalt, clamp(corona * 1.15 + bristles * 0.60, 0.0, 1.0));
    color = mix(color, iceRimBright, clamp(rim * 0.95 + bristles * 0.45 + shockAura * 0.55, 0.0, 1.0));
    color = mix(color, whiteCore, clamp(core + shockAura * 0.35, 0.0, 1.0));

    float edgeCut = 1.0 - smoothstep(0.68, 0.86, r);
    float decayBreakup = mix(1.0, clamp(core * 1.15 + bristles * 1.30 + wisp * 0.40, 0.0, 1.0), decayPinch * 0.70);
    float rawAlpha = max(core * 0.98, max(rim * 0.88, corona * 0.82)) * decayBreakup;
    float alpha = clamp(rawAlpha * energy * edgeCut * ColorModulator.a, 0.0, 1.0);
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, alpha);
}
