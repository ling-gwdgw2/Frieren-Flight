// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Canonical 16-byte {@code vec4}-aligned GPU light buffer packer (ABI v1.0).
 *
 * <p>Produces a bit-identical 4,096-byte ({@code 256 x vec4}) layout consumable by:
 * <ul>
 *   <li>OpenGL 3.3+ {@code GL_RGBA32F} {@code 64 x 4} Data Texture (Iris 1.21.1 / Oculus 1.20.1 / macOS)</li>
 *   <li>OpenGL 4.3+ {@code std140} UBO / {@code std430} SSBO</li>
 *   <li>Future Vulkan 1.3 {@code VkBuffer} / Blaze3D {@code GpuBuffer} / Iris Aperture</li>
 * </ul>
 *
 * <p>Layout (texel index {@code 0..255}, each texel = 4 IEEE-754 floats = 16 bytes):
 * <ul>
 *   <li>{@code [0]} Header 0: {@code (magicVersion=1001.0, pointCount, capsuleCount, globalStrength)}</li>
 *   <li>{@code [1]} Header 1: {@code (shadowSteps, volumetricScale, specularScale, frameMod64)}</li>
 *   <li>{@code [2..97]} Point Lights (max 48, stride 2):
 *       {@code P0 = (relPos.xyz, maxRadius)}, {@code P1 = (linRGB, signedSoftRadius)}</li>
 *   <li>{@code [98..193]} Capsule Lights (max 32, stride 3):
 *       {@code C0 = (relStart.xyz, maxRadius)}, {@code C1 = (relEnd.xyz, signedCoreRadius)},
 *       {@code C2 = (linRGB, signedVolumetricAndShadow)}</li>
 *   <li>{@code [194..255]} Reserved (62 texels, zero-filled in v1.0)</li>
 * </ul>
 */
public final class ZoltraakLightBufferPacker {

    public static final float MAGIC_VERSION = 1001.0f;

    public static final int TEX_WIDTH = 64;
    public static final int TEX_HEIGHT = 4;
    public static final int TOTAL_VEC4_COUNT = TEX_WIDTH * TEX_HEIGHT; // 256
    public static final int TOTAL_FLOAT_COUNT = TOTAL_VEC4_COUNT * 4;  // 1024
    public static final int TOTAL_BYTE_SIZE = TOTAL_FLOAT_COUNT * 4;   // 4096

    public static final int HEADER_OFFSET = 0;
    public static final int HEADER_COUNT = 2;

    public static final int POINT_OFFSET = 2;
    public static final int POINT_STRIDE = 2;
    public static final int MAX_POINT_LIGHTS_ABI = 48;

    public static final int CAPSULE_OFFSET = 98;
    public static final int CAPSULE_STRIDE = 3;
    public static final int MAX_CAPSULE_LIGHTS_ABI = 32;

    public static final int RESERVED_OFFSET = 194;

    /** Minimum non-zero magnitude ensuring strict IEEE-754 sign tests (> 0 vs < 0) without -0.0 ambiguity. */
    public static final float SIGN_EPSILON = 0.001f;
    public static final float MIN_SOFT_RADIUS = 0.05f;
    public static final float MIN_CORE_RADIUS = 0.05f;

    /**
     * Runtime performance budget & quality configuration enforced during packing.
     */
    public record PackConfig(
            int maxActivePoints,
            int maxActiveCapsules,
            int maxShadowLights,
            int maxVolumetricLights,
            int shadowSteps,
            float volumetricScale,
            float specularScale,
            float globalStrength
    ) {
        public static final PackConfig DEFAULT = new PackConfig(
                16, 8, 3, 4, 8, 1.0f, 1.0f, 1.0f
        );

        public PackConfig {
            maxActivePoints = clampInt(maxActivePoints, 0, MAX_POINT_LIGHTS_ABI);
            maxActiveCapsules = clampInt(maxActiveCapsules, 0, MAX_CAPSULE_LIGHTS_ABI);
            maxShadowLights = clampInt(maxShadowLights, 0, 8);
            maxVolumetricLights = clampInt(maxVolumetricLights, 0, 16);
            shadowSteps = clampInt(shadowSteps, 0, 16);
            volumetricScale = clampFloat(sanitizeFinite(volumetricScale, 1.0f), 0.0f, 2.0f);
            specularScale = clampFloat(sanitizeFinite(specularScale, 1.0f), 0.0f, 2.0f);
            globalStrength = clampFloat(sanitizeFinite(globalStrength, 1.0f), 0.0f, 2.0f);
        }
    }

    /** Pack summary returned to backends for diagnostics or fast-skip logic. */
    public record PackResult(
            int packedPointCount,
            int packedCapsuleCount,
            int shadowCasterCount,
            int volumetricLightCount
    ) {
        public static final PackResult EMPTY = new PackResult(0, 0, 0, 0);
    }

    private static final int MAX_COMBINED_SLOTS = MAX_POINT_LIGHTS_ABI + MAX_CAPSULE_LIGHTS_ABI;

    private static final Comparator<ZoltraakPointLight> POINT_PRIORITY_DESC =
            (a, b) -> Double.compare(sanitizeScore(b.priorityScore()), sanitizeScore(a.priorityScore()));

    private static final Comparator<ZoltraakCapsuleLight> CAPSULE_PRIORITY_DESC =
            (a, b) -> Double.compare(sanitizeScore(b.priorityScore()), sanitizeScore(a.priorityScore()));

    /** Per-thread reusable scratch arrays eliminating per-frame heap allocations during packing. */
    private static final class PackScratch {
        final ArrayList<ZoltraakPointLight> activePoints = new ArrayList<>(MAX_POINT_LIGHTS_ABI);
        final ArrayList<ZoltraakCapsuleLight> activeCapsules = new ArrayList<>(MAX_CAPSULE_LIGHTS_ABI);
        final boolean[] pointShadowGrant = new boolean[MAX_POINT_LIGHTS_ABI];
        final boolean[] capsuleShadowGrant = new boolean[MAX_CAPSULE_LIGHTS_ABI];
        final boolean[] capsuleVolGrant = new boolean[MAX_CAPSULE_LIGHTS_ABI];
        final boolean[] slotIsCapsule = new boolean[MAX_COMBINED_SLOTS];
        final int[] slotIndex = new int[MAX_COMBINED_SLOTS];
        final double[] slotScore = new double[MAX_COMBINED_SLOTS];
        final boolean[] slotWantsShadow = new boolean[MAX_COMBINED_SLOTS];
        final boolean[] slotWantsVol = new boolean[MAX_COMBINED_SLOTS];
        final int[] order = new int[MAX_COMBINED_SLOTS];
    }

    private static final ThreadLocal<PackScratch> SCRATCH = ThreadLocal.withInitial(PackScratch::new);

    private ZoltraakLightBufferPacker() {}

    /**
     * Physical world-space far-cull fade: maintains 100% constant radiance inside {@code 0..78%}
     * of {@code maxDist} (preventing camera-distance dimming on world terrain & water reflections),
     * then smoothly fades to {@code 0.0} across {@code 78..100%} to eliminate culling pops.
     */
    public static float worldDistanceFade(double dist, double maxDist) {
        if (!Double.isFinite(dist) || !Double.isFinite(maxDist) || maxDist <= 1.0e-4) {
            return 0.0f;
        }
        if (dist >= maxDist) {
            return 0.0f;
        }
        double fadeStart = maxDist * 0.78;
        if (dist <= fadeStart) {
            return 1.0f;
        }
        double t = (dist - fadeStart) / (maxDist - fadeStart);
        double clamped = t < 0.0 ? 0.0 : (t > 1.0 ? 1.0 : t);
        return (float) (1.0 - clamped * clamped * (3.0 - 2.0 * clamped));
    }

    /**
     * Converts an SDR-authored HDR tint {@code (r, g, b)} into true Linear HDR chromaticity
     * (gamma 2.2) while preserving exact peak energy, avoiding washed-out pastel colors inside
     * Linear HDR shader pipelines (Complementary / Bliss / future Vulkan packs).
     *
     * <p>Writes normalized linear chromaticity {@code [0..1]} into {@code outLinearRgb[0..2]} and
     * returns the preserved scalar peak intensity so callers can populate {@code (r, g, b, intensity)}
     * cleanly with zero heap allocation.
     */
    public static float linearizeHuePreserving(float r, float g, float b, float[] outLinearRgb) {
        float cr = sanitizeNonNeg(r);
        float cg = sanitizeNonNeg(g);
        float cb = sanitizeNonNeg(b);
        float peak = Math.max(cr, Math.max(cg, cb));
        if (peak <= 1.0e-5f) {
            outLinearRgb[0] = 0.0f;
            outLinearRgb[1] = 0.0f;
            outLinearRgb[2] = 0.0f;
            return 0.0f;
        }
        float invPeak = 1.0f / peak;
        outLinearRgb[0] = (float) Math.pow(cr * invPeak, 2.2);
        outLinearRgb[1] = (float) Math.pow(cg * invPeak, 2.2);
        outLinearRgb[2] = (float) Math.pow(cb * invPeak, 2.2);
        return peak;
    }

    /** Allocates a reusable 4,096-byte direct native-order ByteBuffer (call once per backend, never per frame). */
    public static ByteBuffer allocateReusableDirectBuffer() {
        return ByteBuffer.allocateDirect(TOTAL_BYTE_SIZE).order(ByteOrder.nativeOrder());
    }

    /** Packs {@code snapshot} into the caller-owned reusable {@code ByteBuffer} without mutating its capacity. */
    public static PackResult pack(
            ByteBuffer directByteBuffer,
            ZoltraakLightSnapshot snapshot,
            double camX, double camY, double camZ,
            int frameIndex,
            PackConfig config
    ) {
        if (directByteBuffer == null || directByteBuffer.capacity() < TOTAL_BYTE_SIZE) {
            throw new IllegalArgumentException("directByteBuffer must have capacity >= " + TOTAL_BYTE_SIZE + " bytes");
        }
        directByteBuffer.clear();
        FloatBuffer fb = directByteBuffer.asFloatBuffer();
        return pack(fb, snapshot, camX, camY, camZ, frameIndex, config);
    }

    /** Packs {@code snapshot} into a reusable 1,024-float {@link FloatBuffer} with zero per-frame allocations. */
    public static PackResult pack(
            FloatBuffer out,
            ZoltraakLightSnapshot snapshot,
            double camX, double camY, double camZ,
            int frameIndex,
            PackConfig config
    ) {
        if (out == null || out.capacity() < TOTAL_FLOAT_COUNT) {
            throw new IllegalArgumentException("FloatBuffer must have capacity >= " + TOTAL_FLOAT_COUNT + " floats");
        }
        PackConfig cfg = (config != null) ? config : PackConfig.DEFAULT;
        float frameMod64 = (float) (frameIndex & 63);

        // Zero entire 4 KB buffer cleanly so stale slots & reserved region never leak garbage floats
        for (int i = 0; i < TOTAL_FLOAT_COUNT; i++) {
            out.put(i, 0.0f);
        }

        if (snapshot == null || snapshot.isEmpty() || cfg.globalStrength() <= 1.0e-4f
                || !Double.isFinite(camX) || !Double.isFinite(camY) || !Double.isFinite(camZ)) {
            writeVec4(out, 0, MAGIC_VERSION, 0.0f, 0.0f, 0.0f);
            writeVec4(out, 1, (float) cfg.shadowSteps(), cfg.volumetricScale(), cfg.specularScale(), frameMod64);
            return PackResult.EMPTY;
        }

        PackScratch scratch = SCRATCH.get();
        scratch.activePoints.clear();
        scratch.activeCapsules.clear();

        try {
            // 1. Filter & priority-sort Point Lights
            List<ZoltraakPointLight> srcPoints = snapshot.pointLights();
            if (cfg.maxActivePoints() > 0 && !srcPoints.isEmpty()) {
                for (int i = 0; i < srcPoints.size(); i++) {
                    ZoltraakPointLight p = srcPoints.get(i);
                    if (p != null && p.isActive()) {
                        scratch.activePoints.add(p);
                    }
                }
                if (scratch.activePoints.size() > 1) {
                    scratch.activePoints.sort(POINT_PRIORITY_DESC);
                }
            }

            // 2. Filter & priority-sort Capsule Lights
            List<ZoltraakCapsuleLight> srcCapsules = snapshot.capsuleLights();
            if (cfg.maxActiveCapsules() > 0 && !srcCapsules.isEmpty()) {
                for (int i = 0; i < srcCapsules.size(); i++) {
                    ZoltraakCapsuleLight c = srcCapsules.get(i);
                    if (c != null && c.isActive()) {
                        scratch.activeCapsules.add(c);
                    }
                }
                if (scratch.activeCapsules.size() > 1) {
                    scratch.activeCapsules.sort(CAPSULE_PRIORITY_DESC);
                }
            }

            int pointCount = Math.min(scratch.activePoints.size(), cfg.maxActivePoints());
            int capsuleCount = Math.min(scratch.activeCapsules.size(), cfg.maxActiveCapsules());
            if (pointCount == 0 && capsuleCount == 0) {
                writeVec4(out, 0, MAGIC_VERSION, 0.0f, 0.0f, 0.0f);
                writeVec4(out, 1, (float) cfg.shadowSteps(), cfg.volumetricScale(), cfg.specularScale(), frameMod64);
                return PackResult.EMPTY;
            }

            // 3. Allocate global Shadow & Volumetric budgets across combined Point + Capsule priority ranking
            Arrays.fill(scratch.pointShadowGrant, 0, pointCount, false);
            Arrays.fill(scratch.capsuleShadowGrant, 0, capsuleCount, false);
            Arrays.fill(scratch.capsuleVolGrant, 0, capsuleCount, false);

            int total = 0;
            for (int i = 0; i < pointCount; i++) {
                ZoltraakPointLight p = scratch.activePoints.get(i);
                scratch.slotIsCapsule[total] = false;
                scratch.slotIndex[total] = i;
                scratch.slotScore[total] = sanitizeScore(p.priorityScore());
                scratch.slotWantsShadow[total] = p.castShadow();
                scratch.slotWantsVol[total] = sanitizeNonNeg(p.volumetricWeight()) > 1.0e-4f;
                scratch.order[total] = total;
                total++;
            }
            for (int i = 0; i < capsuleCount; i++) {
                ZoltraakCapsuleLight c = scratch.activeCapsules.get(i);
                scratch.slotIsCapsule[total] = true;
                scratch.slotIndex[total] = i;
                scratch.slotScore[total] = sanitizeScore(c.priorityScore());
                scratch.slotWantsShadow[total] = c.castShadow();
                scratch.slotWantsVol[total] = sanitizeNonNeg(c.volumetricWeight()) > 1.0e-4f;
                scratch.order[total] = total;
                total++;
            }

            // Stable insertion sort descending by priorityScore (N <= 80, zero allocations)
            for (int i = 1; i < total; i++) {
                int key = scratch.order[i];
                double keyScore = scratch.slotScore[key];
                int j = i - 1;
                while (j >= 0 && scratch.slotScore[scratch.order[j]] < keyScore) {
                    scratch.order[j + 1] = scratch.order[j];
                    j--;
                }
                scratch.order[j + 1] = key;
            }

            int shadowUsed = 0;
            int volUsed = 0;
            for (int i = 0; i < total; i++) {
                int slot = scratch.order[i];
                boolean isCap = scratch.slotIsCapsule[slot];
                int idx = scratch.slotIndex[slot];
                if (scratch.slotWantsShadow[slot] && shadowUsed < cfg.maxShadowLights() && cfg.shadowSteps() > 0) {
                    if (isCap) {
                        scratch.capsuleShadowGrant[idx] = true;
                    } else {
                        scratch.pointShadowGrant[idx] = true;
                    }
                    shadowUsed++;
                }
                if (scratch.slotWantsVol[slot] && volUsed < cfg.maxVolumetricLights() && cfg.volumetricScale() > 1.0e-4f) {
                    if (isCap) {
                        scratch.capsuleVolGrant[idx] = true;
                    }
                    volUsed++;
                }
            }

            // 4. Write Headers [0..1]
            writeVec4(out, 0, MAGIC_VERSION, (float) pointCount, (float) capsuleCount, cfg.globalStrength());
            writeVec4(out, 1, (float) cfg.shadowSteps(), cfg.volumetricScale(), cfg.specularScale(), frameMod64);

            // 5. Write Point Lights [2..97] (stride 2)
            for (int i = 0; i < pointCount; i++) {
                ZoltraakPointLight p = scratch.activePoints.get(i);
                int base = POINT_OFFSET + i * POINT_STRIDE;

                float relX = (float) (p.x() - camX);
                float relY = (float) (p.y() - camY);
                float relZ = (float) (p.z() - camZ);
                float maxR = clampFloat(sanitizeNonNeg(p.radius()), 0.1f, 512.0f);

                float inten = clampFloat(sanitizeNonNeg(p.intensity()), 0.0f, 32.0f);
                float linR = clampFloat(sanitizeNonNeg(p.r()) * inten, 0.0f, 64.0f);
                float linG = clampFloat(sanitizeNonNeg(p.g()) * inten, 0.0f, 64.0f);
                float linB = clampFloat(sanitizeNonNeg(p.b()) * inten, 0.0f, 64.0f);

                float softR = clampFloat(sanitizeNonNeg(p.softRadius()), MIN_SOFT_RADIUS, 32.0f);
                float signedSoftR = scratch.pointShadowGrant[i] ? softR : -softR;

                writeVec4(out, base, relX, relY, relZ, maxR);
                writeVec4(out, base + 1, linR, linG, linB, signedSoftR);
            }

            // 6. Write Capsule Lights [98..193] (stride 3)
            for (int i = 0; i < capsuleCount; i++) {
                ZoltraakCapsuleLight c = scratch.activeCapsules.get(i);
                int base = CAPSULE_OFFSET + i * CAPSULE_STRIDE;

                float sX = (float) (c.startX() - camX);
                float sY = (float) (c.startY() - camY);
                float sZ = (float) (c.startZ() - camZ);
                float maxR = clampFloat(sanitizeNonNeg(c.radius()), 0.1f, 512.0f);

                float eX = (float) (c.endX() - camX);
                float eY = (float) (c.endY() - camY);
                float eZ = (float) (c.endZ() - camZ);
                float coreR = clampFloat(sanitizeNonNeg(c.coreRadius()), MIN_CORE_RADIUS, 32.0f);
                float signedCoreR = c.voidDarkCore() ? -coreR : coreR;

                float inten = clampFloat(sanitizeNonNeg(c.intensity()), 0.0f, 32.0f);
                float linR = clampFloat(sanitizeNonNeg(c.r()) * inten, 0.0f, 64.0f);
                float linG = clampFloat(sanitizeNonNeg(c.g()) * inten, 0.0f, 64.0f);
                float linB = clampFloat(sanitizeNonNeg(c.b()) * inten, 0.0f, 64.0f);

                // Encode volumetric weight + shadow flag cleanly without bit-casting or -0.0 ambiguity:
                // GLSL reads: bool castShadow = (C2.w > 0.0); float volW = max(0.0, abs(C2.w) - 0.001);
                float volW = scratch.capsuleVolGrant[i] ? clampFloat(sanitizeNonNeg(c.volumetricWeight()), 0.0f, 8.0f) : 0.0f;
                float encodedVol = volW + SIGN_EPSILON;
                float signedVolAndShadow = scratch.capsuleShadowGrant[i] ? encodedVol : -encodedVol;

                writeVec4(out, base, sX, sY, sZ, maxR);
                writeVec4(out, base + 1, eX, eY, eZ, signedCoreR);
                writeVec4(out, base + 2, linR, linG, linB, signedVolAndShadow);
            }

            return new PackResult(pointCount, capsuleCount, shadowUsed, volUsed);
        } finally {
            scratch.activePoints.clear();
            scratch.activeCapsules.clear();
        }
    }

    private static void writeVec4(FloatBuffer buf, int vec4Index, float x, float y, float z, float w) {
        int off = vec4Index * 4;
        buf.put(off, x);
        buf.put(off + 1, y);
        buf.put(off + 2, z);
        buf.put(off + 3, w);
    }

    private static double sanitizeScore(double v) {
        return Double.isFinite(v) ? v : 0.0;
    }

    private static float sanitizeFinite(float v, float fallback) {
        return Float.isFinite(v) ? v : fallback;
    }

    private static float sanitizeNonNeg(float v) {
        return (Float.isFinite(v) && v > 0.0f) ? v : 0.0f;
    }

    private static float clampFloat(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int clampInt(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
