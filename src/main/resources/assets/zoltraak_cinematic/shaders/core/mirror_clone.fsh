#version 150
// Copyright (c) 2026 Aling7788565. All Rights Reserved.
// Studio MADHOUSE / Frieren Water-Mirror Clone Core Fragment Shader
// Custom uniforms: MirrorState (16B) + MirrorTint (16B) = 32B (<= 128B Vulkan Push Constant budget)
// Zero raw OpenGL NDC hacks, zero #moj_import, Veil AST-safe.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec4 MirrorState; // x = mode (0=Hostile, 1=Frieren Echo, 2=Player Ally), y = blindspot (0..1), z = telegraph (0..1), w = shimmerPhase
uniform vec4 MirrorTint;  // rgb = primary rim/caustic tint, a = base opacity

in vec2 texCoord0;
in vec4 vertexColor;
in vec3 viewPosition;
in vec3 viewNormal;
flat in ivec2 overlayCoord;
flat in ivec2 lightCoord;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) {
        discard;
    }

    float sec = mod(GameTime * 1200.0, 240.0) + MirrorState.w;
    float mode = MirrorState.x;
    float blindspot = clamp(MirrorState.y, 0.0, 1.0);
    float telegraph = clamp(MirrorState.z, 0.0, 1.0);

    // Safe view-space normal and view vector (identical eye-space on MC 1.21.1 & MC 1.20.1)
    float nLen = length(viewNormal);
    vec3 n = vec3(0.0, 0.0, 1.0);
    if (nLen > 1.0e-4) {
        n = viewNormal / nLen;
    }
    float vLen = length(viewPosition);
    vec3 v = vec3(0.0, 0.0, 1.0);
    if (vLen > 1.0e-4) {
        v = -viewPosition / vLen;
    }

    float facing = abs(dot(n, v));
    float fresnel = pow(max(1.0 - facing, 1.0e-4), 2.35);

    // Subtle directional key light in view space so cel-shaded silhouettes stay sculpted
    float keyNdotL = clamp(dot(n, normalize(vec3(0.28, 0.78, 0.56))) * 0.5 + 0.5, 0.0, 1.0);
    float sculpt = mix(0.76, 1.08, keyNdotL);

    // Sample world lightmap & entity hurt overlay safely
    ivec2 safeLight = clamp(lightCoord / 16, ivec2(0), ivec2(15));
    ivec2 safeOverlay = clamp(overlayCoord, ivec2(0), ivec2(15));
    vec3 lightCol = texelFetch(Sampler2, safeLight, 0).rgb;
    vec4 overlayCol = texelFetch(Sampler1, safeOverlay, 0);

    // Keep an eerie self-luminous floor so mirror constructs glow gently in dark dungeons
    vec3 litBase = max(lightCol, vec3(0.44, 0.42, 0.56));

    // Pale water-mirror desaturation & lunar-silver tint (stronger on hostile clones, softer on Frieren Echo)
    float luma = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    vec3 paleMirror = vec3(luma * 0.90 + 0.08, luma * 0.93 + 0.10, luma * 1.04 + 0.14);
    float desatWeight = mix(0.46, 0.24, step(0.5, mode) * (1.0 - step(1.5, mode)));
    vec3 baseCol = mix(tex.rgb, paleMirror, desatWeight) * vertexColor.rgb * sculpt * litBase;

    // Flowing water-mirror caustic ripple bands across the body
    float waveA = sin(texCoord0.y * 44.0 - sec * 3.8 + sin(texCoord0.x * 22.0 + sec * 1.4) * 0.85);
    float waveB = cos(viewPosition.y * 6.5 - sec * 4.6 + viewPosition.x * 3.2);
    float rippleBand = smoothstep(0.42, 0.96, waveA * 0.5 + 0.5) * 0.65 + smoothstep(0.55, 0.98, waveB * 0.5 + 0.5) * 0.35;

    // Rim & caustic glow (Hostile = Amethyst-Silver, Echo = Ivory-Lavender, Allied = Azure-Gold)
    vec3 rimCol = MirrorTint.rgb;
    vec3 causticGlow = rimCol * (rippleBand * 0.22 + fresnel * 0.78);
    vec3 finalRgb = baseCol + causticGlow;

    // Blindspot window visual telegraph: pulsing icy-cyan & silver refraction shimmer
    if (blindspot > 0.01) {
        float pulse = 0.65 + 0.35 * sin(sec * 16.0);
        vec3 blindspotCol = vec3(0.52, 0.94, 1.00);
        float rimBoost = (0.35 + fresnel * 1.15) * blindspot * pulse;
        finalRgb = mix(finalRgb, blindspotCol, clamp(rimBoost * 0.55, 0.0, 0.65));
        finalRgb += blindspotCol * (fresnel * blindspot * pulse * 0.85);
    }

    // Height of Magic telegraph surge: royal amethyst & radiant gold aura pressure
    if (telegraph > 0.01) {
        float surge = 0.70 + 0.30 * sin(sec * 22.0);
        vec3 teleCol = mix(vec3(0.84, 0.42, 1.00), vec3(1.00, 0.86, 0.42), fresnel);
        finalRgb += teleCol * (0.24 + fresnel * 1.05) * telegraph * surge;
    }

    // Apply Minecraft hurt / damage overlay cleanly
    finalRgb = mix(overlayCol.rgb, finalRgb, overlayCol.a);
    finalRgb *= ColorModulator.rgb;

    float baseOpacity = clamp(MirrorTint.a, 0.45, 1.0);
    float alpha = clamp(tex.a * vertexColor.a * ColorModulator.a * (baseOpacity + fresnel * 0.14), 0.0, 1.0);

    fragColor = vec4(finalRgb, alpha);
}
