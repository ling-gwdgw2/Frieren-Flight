// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java visual curves, exact octahedron support-function depth math, 5-state telemetry,
 * and Arcane Light Bridge ABI v2.0 emission curves for Spiegel ({@code SpiegelCoreEntity}).
 * Zero Minecraft runtime dependencies — safe for headless cross-loader unit testing and MC 26.4.
 */
public final class SpiegelVisualMath {

    public static final float TWO_PI = (float) (Math.PI * 2.0d);

    // 4-fold symmetric elongated octahedron half-axes matching spiegel_core_sdf.fsh CORE_AXES
    public static final float CORE_HALF_X = 0.50f;
    public static final float CORE_HALF_Y = 0.88f;
    public static final float CORE_HALF_Z = 0.50f;

    // Two-Layer Depth-True Split Quad bounds (Pass A: Back Aura, Pass B: Front Core + 3D Orbitals)
    public static final float BOX_HALF_EXTENT = 3.05f;
    public static final float AURA_QUAD_HALF_EXTENT = 3.15f;
    public static final float CORE_QUAD_HALF_EXPOSED = 1.06f;
    public static final float CORE_QUAD_HALF_INTACT = 1.65f;
    public static final float CORE_QUAD_HALF_SHATTER = 2.55f;
    public static final float CRYSTAL_CENTER_Y = 1.05f;
    public static final float BASE_SCALE = 1.0f;

    public static final float AURA_DEPTH_BIAS = 0.08f;
    public static final float SUPPORT_CLEARANCE = 0.04f;
    public static final float NEAR_PLANE_SAFE_AURA = 0.16f;
    public static final float NEAR_PLANE_SAFE_CORE = 0.14f;

    public static final float DEFAULT_SPIKE_COUNT = 76.0f;
    public static final int MAX_TELEMETRY_CLONES = 4;
    public static final float BLOOM_MIN_ALPHA_FLOOR = 0.35f;

    /**
     * Immutable dynamic light descriptor consumed by {@code ZoltraakClientLightCollector}
     * (supports both ABI v2.0 POINT+RING and graceful ABI v1.x POINT degradation).
     */
    public record SpiegelLightSample(
            boolean active,
            float r,
            float g,
            float b,
            float radius,
            float softRadius,
            float bloomWeight,
            double priority,
            boolean emitRing,
            float ringNx,
            float ringNy,
            float ringNz,
            float ringOuterRadius,
            float ringInnerRadius,
            float ringMaxRadius,
            float ringR,
            float ringG,
            float ringB,
            float ringIntensity,
            double ringPriority
    ) {
        public static final SpiegelLightSample INACTIVE = new SpiegelLightSample(
                false, 0, 0, 0, 0, 0, 0, 0,
                false, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0
        );
    }

    private SpiegelVisualMath() {}

    public static float clamp(float value, float min, float max) {
        if (!Float.isFinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * clamp(t, 0.0f, 1.0f);
    }

    public static int clampCloneCount(int activeCloneCount) {
        return Math.max(0, Math.min(MAX_TELEMETRY_CLONES, activeCloneCount));
    }

    public static float computeSpinRad(float timeSec, boolean exposed, boolean blindspot) {
        if (!Float.isFinite(timeSec)) {
            return 0.0f;
        }
        float spinRate = exposed ? 1.45f : (blindspot ? 0.92f : 0.42f);
        float wrap = TWO_PI * 16.0f;
        float raw = (timeSec * spinRate) % wrap;
        return raw < 0.0f ? raw + wrap : raw;
    }

    public static float computeBobOffset(float timeSec, float shatter01) {
        if (!Float.isFinite(timeSec)) {
            return 0.0f;
        }
        float s = clamp(shatter01, 0.0f, 1.0f);
        return (float) Math.sin(timeSec * 2.0f) * 0.10f * (1.0f - s);
    }

    public static float computeDeflectFlash01(int deflectFlashTicks, float partialTick) {
        if (deflectFlashTicks <= 0) {
            return 0.0f;
        }
        float pt = clamp(partialTick, 0.0f, 1.0f);
        return clamp((deflectFlashTicks - pt) / 10.0f, 0.0f, 1.0f);
    }

    public static float computeShatter01(int deathTime, float partialTick) {
        if (deathTime <= 0) {
            return 0.0f;
        }
        float pt = clamp(partialTick, 0.0f, 1.0f);
        return clamp((deathTime + pt) / 20.0f, 0.0f, 1.0f);
    }

    public static float computeSealRingEnergy(float exposed01, float blindspot01, float shatter01) {
        float exp = clamp(exposed01, 0.0f, 1.0f);
        float bs = clamp(blindspot01, 0.0f, 1.0f);
        float sh = clamp(shatter01, 0.0f, 1.0f);
        float intact = (1.0f - exp) * (1.0f - sh);
        return clamp(intact * (1.0f + 0.25f * bs), 0.0f, 1.0f);
    }

    public static float computeCrackIntensity(float exposed01, float deflectFlash01, float shatter01) {
        float exp = clamp(exposed01, 0.0f, 1.0f);
        float fl = clamp(deflectFlash01, 0.0f, 1.0f);
        float sh = clamp(shatter01, 0.0f, 1.0f);
        return clamp(Math.max(Math.max(exp * 0.88f, fl * 0.45f), sh), 0.0f, 1.0f);
    }

    public static float computeRefractionStrength(float exposed01, float blindspot01, float shatter01) {
        float exp = clamp(exposed01, 0.0f, 1.0f);
        float bs = clamp(blindspot01, 0.0f, 1.0f);
        float sh = clamp(shatter01, 0.0f, 1.0f);
        float base = 0.88f + 0.12f * Math.max(exp, bs);
        return clamp(base * (1.0f - sh * 0.45f), 0.0f, 1.0f);
    }

    public static float computeAuraIntensity(float exposed01, float blindspot01, float deflectFlash01) {
        float exp = clamp(exposed01, 0.0f, 1.0f);
        float bs = clamp(blindspot01, 0.0f, 1.0f);
        float fl = clamp(deflectFlash01, 0.0f, 1.0f);
        float base = 1.0f + 0.16f * exp + 0.08f * bs + 0.14f * fl;
        return clamp(base, 0.0f, 1.30f);
    }

    /**
     * Exact convex support function of the elongated octahedron along unit direction {@code (bx, by, bz)}
     * plus {@link #SUPPORT_CLEARANCE}, ensuring Pass B's front proxy quad stays flush with the nearest
     * crystal vertex from side views (~0.54m) and top/bottom views (~0.92m).
     */
    public static float computeOctahedronSupport(float bx, float by, float bz, float scale) {
        float s = Math.max(0.1f, Float.isFinite(scale) ? scale : 1.0f);
        float len = (float) Math.sqrt((double) bx * bx + (double) by * by + (double) bz * bz);
        if (len < 1.0e-5f || !Float.isFinite(len)) {
            return (CORE_HALF_Z + SUPPORT_CLEARANCE) * s;
        }
        float inv = 1.0f / len;
        float support = Math.abs(bx * inv) * CORE_HALF_X
                + Math.abs(by * inv) * CORE_HALF_Y
                + Math.abs(bz * inv) * CORE_HALF_Z
                + SUPPORT_CLEARANCE;
        return support * s;
    }

    /**
     * Computes Pass A (Back Aura) offset along {@code screenBack} so the aura sits near crystal center
     * (allowing foreground pillars/players to occlude the outer aura wings) while staying strictly past
     * {@link #NEAR_PLANE_SAFE_AURA}.
     */
    public static float computeAuraQuadOffset(float centerViewZ, float scale) {
        float s = Math.max(0.1f, Float.isFinite(scale) ? scale : 1.0f);
        float desiredZ = centerViewZ - AURA_DEPTH_BIAS * s;
        float quadZ = Math.max(desiredZ, NEAR_PLANE_SAFE_AURA);
        return centerViewZ - quadZ;
    }

    /**
     * Computes Pass B (Front Core + 3D Orbitals) offset along {@code screenBack} using the exact
     * octahedron support function, clamped safely past {@link #NEAR_PLANE_SAFE_CORE}.
     */
    public static float computeCoreQuadOffset(
            float centerViewZ,
            float bx,
            float by,
            float bz,
            float scale,
            float shatter01
    ) {
        float s = Math.max(0.1f, Float.isFinite(scale) ? scale : 1.0f);
        float sh = clamp(shatter01, 0.0f, 1.0f);
        float frontSupport = computeOctahedronSupport(bx, by, bz, s) * (1.0f + 0.35f * sh);
        float desiredZ = centerViewZ - frontSupport;
        float quadZ = Math.max(desiredZ, NEAR_PLANE_SAFE_CORE);
        return centerViewZ - quadZ;
    }

    /**
     * Tight Pass B half-extent: {@code 1.65m} intact (~74% fewer raymarched pixels than 3.25m),
     * expanding to {@code 2.55m} during shard shatter.
     */
    public static float computeCoreQuadHalfExtent(float scale, float shatter01) {
        float s = Math.max(0.1f, Float.isFinite(scale) ? scale : 1.0f);
        float sh = clamp(shatter01, 0.0f, 1.0f);
        return (sh > 0.005f ? CORE_QUAD_HALF_SHATTER : CORE_QUAD_HALF_INTACT) * s;
    }

    /**
     * Exact 3D bounding sphere radius of active Pass B raymarched geometry:
     * {@code 1.06m} when EXPOSED without rings/clones (~89% pixel savings), {@code 1.65m} when
     * 3D seal rings or orbiting clone shards are active (~74% savings), and {@code 2.55m} during shatter.
     */
    public static float computeCoreSceneRadius(
            float scale,
            float shatter01,
            float sealRingEnergy,
            float cloneCount
    ) {
        float s = Math.max(0.1f, Float.isFinite(scale) ? scale : 1.0f);
        float sh = clamp(shatter01, 0.0f, 1.0f);
        if (sh > 0.005f) {
            return CORE_QUAD_HALF_SHATTER * s;
        }
        boolean hasOrbitals = clamp(sealRingEnergy, 0.0f, 1.0f) > 0.02f || cloneCount > 0.5f;
        return (hasOrbitals ? CORE_QUAD_HALF_INTACT : CORE_QUAD_HALF_EXPOSED) * s;
    }

    /**
     * Perspective-safe Pass B half-extent on the front support-offset quad: stays tight at normal
     * combat range ({@code 1.06m..1.65m}) while widening smoothly via exact tangent-cone projection
     * in close melee range ({@code < 4.5m}) so front-orbiting 3D clone shards and Blindspot seal rings
     * never clip against a square quad border.
     */
    public static float computeCoreQuadHalfExtent(
            float centerViewZ,
            float coreOffset,
            float scale,
            float shatter01,
            float sealRingEnergy,
            float cloneCount
    ) {
        float s = Math.max(0.1f, Float.isFinite(scale) ? scale : 1.0f);
        float baseHalf = computeCoreSceneRadius(s, shatter01, sealRingEnergy, cloneCount);
        float maxHalf = Math.max(baseHalf, AURA_QUAD_HALF_EXTENT * s);
        if (!Float.isFinite(centerViewZ) || !Float.isFinite(coreOffset)) {
            return baseHalf;
        }
        if (centerViewZ <= baseHalf + 0.20f * s) {
            return maxHalf;
        }
        float quadZ = Math.max(NEAR_PLANE_SAFE_CORE, centerViewZ - coreOffset);
        float denom = (float) Math.sqrt(Math.max(0.04d * s * s,
                (double) centerViewZ * centerViewZ - (double) baseHalf * baseHalf));
        float projectedHalf = (quadZ * baseHalf) / denom + 0.04f * s;
        return clamp(Math.max(baseHalf, projectedHalf), baseHalf, maxHalf);
    }

    /**
     * Pure-Java 5-state dynamic light evaluator for {@code ZoltraakClientLightCollector}.
     * Keeps emission alive through {@code SHATTER_DEATH} (20 ticks), boosts on {@code DEFLECT_FLASH},
     * and produces an oriented ABI v2.0 {@code RING} light for seal rings, blindspot resonance, and shatter shockwave.
     */
    public static SpiegelLightSample evalCoreLight(
            boolean alive,
            int deathTime,
            float partialTick,
            boolean exposed,
            boolean blindspot,
            int deflectFlashTicks,
            int activeCloneCount,
            float timeSec,
            float qualGlow,
            float distanceFade,
            double basePriority
    ) {
        if (!alive && deathTime <= 0) {
            return SpiegelLightSample.INACTIVE;
        }
        float glow = clamp(qualGlow, 0.0f, 2.0f);
        float fade = clamp(distanceFade, 0.0f, 1.0f);
        if (glow <= 0.004f || fade <= 0.004f) {
            return SpiegelLightSample.INACTIVE;
        }

        float shatter01 = computeShatter01(deathTime, partialTick);
        float flash01 = computeDeflectFlash01(deflectFlashTicks, partialTick);
        float clones01 = clampCloneCount(activeCloneCount) / (float) MAX_TELEMETRY_CLONES;

        // Smooth shatter burst envelope: flashes bright early, then gracefully decays to 0 by tick 20
        float shatterBurst = shatter01 > 0.0f
                ? (float) Math.sin(Math.min(1.0f, shatter01 * 1.15f) * Math.PI) * (1.0f - shatter01 * 0.65f)
                : 0.0f;
        float aliveFade = shatter01 > 0.0f ? clamp(1.0f - shatter01 * 0.92f, 0.0f, 1.0f) : 1.0f;
        if (shatter01 >= 0.995f) {
            return SpiegelLightSample.INACTIVE;
        }

        // Base 5-state RGB palette
        float r = 0.72f;
        float g = 0.30f;
        float b = 1.24f;
        float radius = 11.5f + clones01 * 1.2f;
        float bloom = 0.44f;

        if (blindspot && !exposed) {
            r = 0.46f;
            g = 0.92f;
            b = 1.32f;
            radius = 13.5f;
            bloom = 0.56f;
        } else if (exposed) {
            r = 1.26f;
            g = 0.28f;
            b = 0.88f;
            radius = 15.0f;
            bloom = 0.64f;
        }

        // Deflect Flash: blazing white-lavender impact pulse
        if (flash01 > 0.01f) {
            float pulse = flash01 * flash01;
            r = lerp(r, 1.55f, pulse * 0.75f);
            g = lerp(g, 1.35f, pulse * 0.75f);
            b = lerp(b, 1.75f, pulse * 0.75f);
            radius += 4.5f * pulse;
            bloom += 0.32f * pulse;
        }

        // Shatter Death: dramatic peach-gold & violet core burst reflecting on tomb floor/walls
        if (shatter01 > 0.0f) {
            float burst = clamp(shatterBurst * 1.45f, 0.0f, 1.65f);
            r = lerp(r, 1.68f, 0.65f) * (0.45f + burst);
            g = lerp(g, 1.18f, 0.65f) * (0.45f + burst);
            b = lerp(b, 1.36f, 0.50f) * (0.45f + burst);
            radius = 14.0f + 9.5f * shatterBurst;
            bloom = (0.42f + 0.52f * shatterBurst) * aliveFade;
        }

        float mult = fade * glow * (shatter01 > 0.0f ? aliveFade : 1.0f);
        float outR = r * mult;
        float outG = g * mult;
        float outB = b * mult;
        float softRadius = shatter01 > 0.0f ? (0.85f + 1.15f * shatter01) : (0.65f + 0.25f * flash01);
        double priority = basePriority
                + (exposed ? 25.0d : 0.0d)
                + (blindspot ? 18.0d : 0.0d)
                + flash01 * 45.0d
                + shatterBurst * 75.0d;

        // Oriented ABI v2.0 RING light:
        //   - SEALED / BLINDSPOT: tilted 3D seal ring reflection
        //   - SHATTER_DEATH: expanding horizontal shockwave ring
        //   - EXPOSED: rings vanished (emitRing = false)
        boolean emitRing = (!exposed && shatter01 <= 0.0f) || (shatter01 > 0.0f && shatterBurst > 0.05f);
        float ringNx = 0.0f;
        float ringNy = 1.0f;
        float ringNz = 0.0f;
        float ringOuter = 1.48f;
        float ringInner = 1.18f;
        float ringMaxR = 13.0f;
        float ringR = outR;
        float ringG = outG;
        float ringB = outB;
        float ringInten = 0.0f;
        double ringPriority = priority - 6.0d;

        if (emitRing) {
            if (shatter01 > 0.0f) {
                ringOuter = 1.15f + 2.55f * shatter01;
                ringInner = Math.max(0.35f, ringOuter - 0.48f);
                ringMaxR = 18.0f + 6.0f * shatter01;
                // Dimensionless multiplier applied against ringHuePeak (which already carries fade * glow * shatterBurst)
                ringInten = clamp(0.90f + 0.30f * shatterBurst, 0.0f, 1.40f);
            } else {
                float tiltAngle = timeSec * (blindspot ? 1.15f : 0.55f);
                float tx = (float) Math.sin(tiltAngle) * 0.34f;
                float tz = (float) Math.cos(tiltAngle) * 0.34f;
                float ty = 0.94f;
                float nLen = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
                ringNx = tx / nLen;
                ringNy = ty / nLen;
                ringNz = tz / nLen;
                ringOuter = blindspot ? 1.88f : 1.46f;
                ringInner = blindspot ? 1.54f : 1.18f;
                ringMaxR = blindspot ? 15.0f : 12.0f;
                // Dimensionless multiplier applied against ringHuePeak (avoids double-multiplying fade * glow)
                ringInten = clamp(blindspot ? 0.85f : (0.55f + 0.25f * flash01), 0.0f, 1.25f);
            }
        }

        return new SpiegelLightSample(
                true,
                outR, outG, outB,
                radius, softRadius, bloom * fade, priority,
                emitRing && ringInten > 0.01f,
                ringNx, ringNy, ringNz,
                ringOuter, ringInner, ringMaxR,
                ringR, ringG, ringB,
                ringInten, ringPriority
        );
    }
}
