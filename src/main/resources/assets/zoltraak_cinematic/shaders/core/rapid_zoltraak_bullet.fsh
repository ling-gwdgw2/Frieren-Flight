#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.

uniform vec4 ColorModulator;

in vec2 uv;
in float age;
in float energy;
in float dark;

out vec4 fragColor;

const float TAU_480 = 6.28318530 / 480.0;

void main() {
    float x = clamp(uv.x, 0.0, 1.0);
    float y = abs(uv.y * 2.0 - 1.0);

    // 1. Needle bolt shape (tapered tail, straight shaft, diamond tip)
    float tailFade = smoothstep(0.0, 0.08, x);

    float lanceWidth;
    if (x < 0.08) {
        lanceWidth = mix(0.60, 1.0, smoothstep(0.0, 0.08, x));
    } else if (x < 0.90) {
        lanceWidth = 1.0;
    } else {
        float t = (x - 0.90) / 0.10;
        lanceWidth = (1.0 + 0.12 * sin(t * 3.14159)) * (1.0 - t * 0.95);
    }

    // Beat 4 (FRICKE VFX): As energy fades (< 0.72), pinch into a razor filament & break into luminous plasma beads
    float decay = clamp((0.72 - energy) / 0.72, 0.0, 1.0);
    float pinchFactor = mix(1.0, 0.28, smoothstep(0.0, 0.78, decay));
    float beadWaveA = 0.5 + 0.5 * sin(x * 20.0 - age * (520.0 * TAU_480));
    float beadWaveB = 0.5 + 0.5 * sin(x * 8.5 - age * (310.0 * TAU_480) + 1.7);
    float beadField = beadWaveA * 0.68 + beadWaveB * 0.32;
    float beadThresh = mix(0.0, 0.72, smoothstep(0.10, 0.92, decay));
    float beadMask = mix(1.0, smoothstep(beadThresh, beadThresh + 0.18, beadField), smoothstep(0.05, 0.25, decay));
    float beadBoost = 1.0 + 0.48 * decay * beadMask;

    // Smooth outer quad-edge feathering so neither white nor dark bolts have hard rectangular borders
    float edgeFade = 1.0 - smoothstep(0.75, 1.0, y);

    float ripple = 1.0 + 0.04 * sin(x * 65.0 - age * (649.0 * TAU_480));
    float beadCapsule = mix(1.0, 0.62 + 0.65 * beadMask, smoothstep(0.08, 0.35, decay));
    float effectiveWidth = max(lanceWidth * pinchFactor * beadCapsule * ripple, 0.005);
    float dist = y / effectiveWidth;
    float distAA = clamp(fwidth(dist), 0.005, 0.12);

    // 2. Core, inner glow, and outer halo (guarded pow bases + explicit square)
    float core = exp(-pow(max(dist * 2.2, 1.0e-5), 2.5));
    float sheathD = dist * 1.25;
    float sheath = exp(-(sheathD * sheathD));
    float halo = exp(-pow(max(dist * 0.70, 1.0e-5), 1.8)) * 0.45;
    float axialPulse = 0.90 + 0.10 * sin(x * 42.0 - age * (1070.0 * TAU_480));

    // 3. Tip glint near the front of the bolt (fwidth-stabilized)
    float glintScale = 1.0 / (1.0 + distAA * 3.5);
    float glintX = abs(x - 0.96) * 22.0;
    float glintY = y * 7.5;
    float diamondGlint = exp(-glintX - glintY) * 1.5 * glintScale;
    float tipApex = smoothstep(0.88, 1.0, x) * exp(-y * 6.0) * 1.3;

    // 4. Colors (Sky-Ice Holy Cyan vs Pitch-Void Royal-Violet / Magenta)
    if (dark > 0.5) {
        vec3 voidBlack    = vec3(0.005, 0.003, 0.012);
        vec3 abyssIndigo  = vec3(0.08, 0.03, 0.16);
        vec3 royalRim     = vec3(0.56, 0.14, 0.96);
        vec3 magentaSpark = vec3(0.88, 0.26, 0.98);

        float coreMask = 1.0 - smoothstep(0.46 - distAA, 0.84 + distAA, dist);
        float rimMask = smoothstep(0.38 - distAA, 0.78 + distAA, dist) * (1.0 - smoothstep(0.95 - distAA, 1.28 + distAA, dist));
        float dustNoise = sin(x * 95.0 - age * (840.0 * TAU_480)) * sin(dist * 25.0);
        float dustSparkle = rimMask * smoothstep(0.2, 0.8, dustNoise) * glintScale;

        vec3 lanceColor = mix(voidBlack, abyssIndigo, clamp(dist * 0.75, 0.0, 1.0));
        lanceColor = mix(lanceColor, royalRim, rimMask * 0.82 * axialPulse);
        lanceColor = mix(lanceColor, magentaSpark, dustSparkle * 0.62 + tipApex * 0.34 * rimMask);

        // Keep dark core opaque so background does not show through, feathered cleanly at quad edge
        float lanceAlpha = clamp((coreMask * 1.0 + rimMask * 0.68) * tailFade * edgeFade * beadMask * energy * ColorModulator.a, 0.0, 1.0);

        if (lanceAlpha <= 0.003) {
            discard;
        }

        fragColor = vec4(lanceColor * beadBoost * ColorModulator.rgb, lanceAlpha);
        return;
    }

    vec3 deepCobalt   = vec3(0.14, 0.50, 1.00);
    vec3 cyanElectric = vec3(0.32, 0.86, 1.00);
    vec3 whiteCore    = vec3(1.00, 1.00, 1.00);

    vec3 holyTheme = mix(deepCobalt, cyanElectric, clamp(sheath * 1.45 * axialPulse - halo * 0.35, 0.0, 1.0));
    holyTheme      = mix(holyTheme, whiteCore, clamp(core * 1.35 + diamondGlint * 0.75 + tipApex * 0.65 + decay * 0.35 * beadMask, 0.0, 1.0));
    holyTheme     += deepCobalt * halo * 1.30;

    // 5. Final alpha (with Beat 4 glowing plasma bead breakup during fade)
    float density = (core * 0.98 + sheath * 0.85 + halo * 0.80 + diamondGlint * 0.55 + tipApex * 0.45) * tailFade * edgeFade * beadMask * beadBoost;
    float alpha = clamp(density * max(energy, energy * 1.25 * beadMask) * ColorModulator.a, 0.0, 0.96);

    if (alpha <= 0.003) {
        discard;
    }

    fragColor = vec4(holyTheme * ColorModulator.rgb, alpha);
}
