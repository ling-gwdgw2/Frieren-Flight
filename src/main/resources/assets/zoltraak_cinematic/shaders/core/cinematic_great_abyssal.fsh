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

    // Qual abyssal color identity: void-black core -> dark purple -> abyssal violet -> magenta -> lavender sparks
    vec3 voidBlack    = vec3(0.005, 0.003, 0.009);
    vec3 darkPurple   = vec3(0.09, 0.035, 0.16);
    vec3 violet       = vec3(0.55, 0.18, 0.86);
    vec3 abyssMagenta = vec3(0.84, 0.24, 0.96);
    vec3 lightViolet  = vec3(0.92, 0.82, 1.00);

    if (isVolume) {
        // 1. 3D cylindrical abyssal column: live longitudinal plasma ripples & seamless helical striations
        float crossLen = length(crossP);
        vec3 normal = crossLen > 0.0001 ? crossP / crossLen : vec3(0.0, 0.0, 1.0);
        float viewLen = length(viewPosition);
        vec3 viewDir = viewLen > 0.0001 ? -viewPosition / viewLen : vec3(0.0, 0.0, 1.0);
        float facing = clamp(abs(dot(normal, viewDir)), 0.0, 1.0);

        float theta = (uv.y - 2.0) * 6.2831853;
        vec2 cylRing = vec2(cos(theta), sin(theta));
        float scrollFast = distBase * 0.58 - age * 0.90;
        float scrollMed  = distBase * 0.26 - age * 0.50;

        float helixPhaseA = theta * 3.0 + distBase * 0.30 - age * 0.72;
        float helixPhaseB = theta * 5.0 - distBase * 0.24 + age * 0.95;
        float hA = max(0.0, 0.5 + 0.5 * sin(helixPhaseA));
        float hB = max(0.0, 0.5 + 0.5 * sin(helixPhaseB));
        float hB2 = hB * hB;
        float helixStrands = (hA * hA * hA) * 0.62 + (hB2 * hB2) * 0.38;
        float longRippleA = noise2D(vec2(scrollFast, cylRing.x * 2.5 + cylRing.y * 1.8 + 5.3));
        float longRippleB = noise2D(vec2(scrollMed * 2.0 + 11.4, cylRing.y * 3.2 - cylRing.x * 1.6 + 2.7));
        float plasmaFlow = longRippleA * 0.56 + longRippleB * 0.44;
        float striations = clamp(helixStrands * (0.50 + 0.78 * plasmaFlow), 0.0, 1.0);

        // Pinched void core & rippling abyssal silhouette rim
        float rimShift = (plasmaFlow - 0.5) * 0.14 - striations * 0.07 + decayPinch * 0.28;
        float dist = 1.05 - 0.72 * pow(max(facing, 1.0e-5), 0.65) + rimShift;
        float voidCore = 1.0 - smoothstep(0.76, 0.98, dist);
        float dRimVol = (dist - 1.0) * 14.0;
        float rim = exp(-dRimVol * dRimVol) * (1.0 + decayPinch * 0.55 + ignitionPulse * 0.45);
        float sparkField = max(noise2D(vec2(distBase * 1.8 - age * 2.6, cylRing.x * 5.0 + cylRing.y * 4.2)), 1.0e-5);
        float sparks = pow(sparkField, 5.2) * (rim + striations * (1.0 - facing) * 0.65) * (1.6 + decayPinch * 0.95);

        // Helical magenta/violet veins writhing across the dark cylinder surface
        float surfaceVeins = striations * (0.20 + 0.80 * pow(max(1.0 - facing, 1.0e-5), 0.95)) * (0.55 + 0.70 * decayPinch);

        vec3 color = mix(darkPurple, violet, clamp(rim * 1.35 + surfaceVeins * 0.90, 0.0, 1.0));
        color = mix(color, abyssMagenta, clamp(surfaceVeins * 0.68 + ignitionPulse * 0.72, 0.0, 1.0));
        color = mix(color, lightViolet, clamp(sparks * 1.35 + ignitionPulse * rim * 0.65, 0.0, 1.0));
        color = mix(color, voidBlack, voidCore * (1.0 - clamp(surfaceVeins * 0.48 + ignitionPulse * 0.42, 0.0, 0.78)));
        color += darkPurple * (facing * facing) * (0.65 + 0.55 * plasmaFlow);
        color += mix(abyssMagenta, lightViolet, 0.45) * ignitionPulse * (0.28 + 0.55 * (1.0 - facing));

        float decayFilamentMask = mix(1.0, clamp(voidCore * 1.08 + rim * 0.95 + striations * 0.80 + sparks, 0.0, 1.0), decayPinch);
        float volAlpha = clamp(max(voidCore * 0.98, rim * 0.90 + surfaceVeins * 0.52 + sparks) * energy * decayFilamentMask * ColorModulator.a, 0.0, 1.0);
        if (volAlpha < 0.003) discard;

        fragColor = vec4(color * ColorModulator.rgb, volAlpha);
        return;
    }

    // 2. Camera-facing outer aura quad: void sheath + rounded tip cap + sheared crackling abyssal bristles
    float ySigned = uv.y * 2.0 - 1.0;
    float yAbs = abs(ySigned);
    float dxCap = max(0.0, (x - 1.0) * span / max(halfWidth, 0.01));
    float rCap = clamp(sqrt(dxCap * dxCap + yAbs * yAbs), 0.0, 1.0);
    float flow = noise2D(vec2(distBase * 0.65 - age * 0.9, ySigned * 7.5));
    float pulse = sin(distBase * 0.85 - age * 2.1);

    float shear = distBase * 3.4 - rCap * 5.2 - age * 2.6;
    float bristleA = noise2D(vec2(shear, rCap * 20.0));
    float bristleB = noise2D(vec2(shear * 2.3 + 6.1, rCap * 42.0));
    float wisp = bristleA * 0.58 + bristleB * 0.42;

    // Narrow beam core cleanly as energy fades toward 0, rounded seamlessly around hemispherical tip cap
    float pinchMult = mix(1.0, 0.54, decayPinch);
    float beamRadius = (0.26 + 0.06 * flow + 0.015 * pulse) * pinchMult;
    float dist = rCap / max(beamRadius, 0.01);

    float voidCore = 1.0 - smoothstep(0.78, 0.98, dist);
    float dRimQuad = (dist - 1.0) * 14.5;
    float rim = exp(-dRimQuad * dRimQuad) * (1.0 + decayPinch * 0.55 + ignitionPulse * 0.45);
    float bristles = pow(clamp(wisp * 1.18, 1.0e-5, 1.0), mix(2.0, 1.55, decayPinch))
                   * smoothstep(0.82, 1.04, dist)
                   * exp(-max(0.0, dist - 1.0) * 2.8)
                   * (1.0 + decayPinch * 1.05 + ignitionPulse * 0.60);
    float quadSparkField = max(noise2D(vec2(distBase * 2.8 - age * 4.5, ySigned * 32.0)), 1.0e-5);
    float sparks = pow(quadSparkField, 5.5) * (rim + bristles * 0.75) * (1.6 + decayPinch * 0.85);
    float dShockQuad = (dist - 1.12) / 0.48;
    float shockAura = ignitionPulse * exp(-dShockQuad * dShockQuad);

    vec3 color = mix(darkPurple, violet, clamp(rim * 1.4 + bristles * 0.85, 0.0, 1.0));
    color = mix(color, abyssMagenta, clamp(bristles * 0.65 + shockAura * 0.78, 0.0, 1.0));
    color = mix(color, lightViolet, clamp(sparks * 1.4 + shockAura * 0.35, 0.0, 1.0));
    color = mix(color, voidBlack, voidCore);

    float edgeCut = 1.0 - smoothstep(0.68, 0.86, rCap);
    float decayBreakup = mix(1.0, clamp(voidCore * 1.05 + (rim + bristles + sparks) * 1.25, 0.0, 1.0), decayPinch * 0.68);
    float rawAlpha = max(voidCore * 0.98, rim * 0.88 + bristles * 0.72 + sparks + shockAura * 0.55) * decayBreakup;
    float alpha = rawAlpha * energy * edgeCut * (1.0 - voidCore * 0.2) * ColorModulator.a;
    if (alpha < 0.003) discard;

    fragColor = vec4(color * ColorModulator.rgb, clamp(alpha, 0.0, 1.0));
}
