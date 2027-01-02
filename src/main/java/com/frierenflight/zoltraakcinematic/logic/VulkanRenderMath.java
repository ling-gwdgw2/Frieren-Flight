// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java Vulkan 1.2 / Renderpearl graphics contract math and layout helpers.
 * Carries ZERO Minecraft, NeoForge, Renderpearl, JOML, or LWJGL dependencies so Gate 6a
 * Pure-Java unit tests compile and verify every std140 UBO size, push-constant budget,
 * 6-mip bloom chain dimension, and dual-backend Vulkan/OpenGL NDC Z rule offline.
 */
public final class VulkanRenderMath {

    /** Vulkan 1.0/1.2 specification guaranteed minimum {@code maxPushConstantsSize}. */
    public static final int VULKAN_MAX_PUSH_CONSTANT_BYTES = 128;

    /** Std140 base alignment for {@code vec4}, {@code mat4}, and uniform structs. */
    public static final int STD140_VEC4_ALIGNMENT = 16;
    public static final int STD140_VEC4_BYTES = 16;
    public static final int STD140_MAT4_BYTES = 64;

    /** Gargantua HDR bloom pyramid depth (half-res mip 0 down to 1/64-res mip 5). */
    public static final int BLOOM_MIP_LEVELS = 6;
    public static final float[] BLOOM_OCTAVE_WEIGHTS = new float[]{
            1.35f, 1.25f, 1.05f, 0.80f, 0.50f, 0.25f
    };

    /** Total core shader programs bundled in Zoltraak: Cinematic Edition v4.0 (17 + 9 + 6 = 32). */
    public static final int TOTAL_CORE_SHADER_COUNT = 32;

    // -------------------------------------------------------------------------
    // Tier-2 Per-Entity Push Constant Byte Budgets (all 16-byte aligned, <= 128B)
    // -------------------------------------------------------------------------
    public static final int PC_CINEMATIC_PHOTON_BEAM_BYTES = computeStd140StructBytes(0, 3);  // 48B
    public static final int PC_CINEMATIC_ABYSSAL_BEAM_BYTES = computeStd140StructBytes(0, 3); // 48B
    public static final int PC_CINEMATIC_GREAT_PHOTON_BYTES = computeStd140StructBytes(0, 1); // 16B
    public static final int PC_CINEMATIC_GREAT_ABYSSAL_BYTES = computeStd140StructBytes(0, 1);// 16B
    public static final int PC_CINEMATIC_PLASMA_PLUME_BYTES = computeStd140StructBytes(0, 1); // 16B
    public static final int PC_DEFENSE_BARRIER_BYTES = computeStd140StructBytes(0, 5);        // 80B
    public static final int PC_MIRROR_CLONE_BYTES = computeStd140StructBytes(0, 2);           // 32B
    public static final int PC_MIRROR_REFRACTION_BYTES = computeStd140StructBytes(0, 1);      // 16B
    public static final int PC_SPIEGEL_CORE_SDF_BYTES = computeStd140StructBytes(0, 7);       // 112B

    // -------------------------------------------------------------------------
    // Tier-3 Fullscreen Post-Process Std140 UBO Sizes (all 16-byte aligned)
    // -------------------------------------------------------------------------
    public static final int UBO_GARGANTUA_BYTES = computeStd140StructBytes(1, 5);             // 144B
    public static final int UBO_GARGANTUA_BLOOM_DOWN_BYTES = computeStd140StructBytes(0, 1);  // 16B
    public static final int UBO_GARGANTUA_BLOOM_UP_BYTES = computeStd140StructBytes(0, 1);    // 16B
    public static final int UBO_GARGANTUA_COMPOSITE_BYTES = computeStd140StructBytes(1, 5);   // 144B
    public static final int UBO_EXPLOSION_POST_BYTES = computeStd140StructBytes(1, 5);        // 144B
    public static final int UBO_ZOLTRAAK_IMPACT_FRAME_BYTES = computeStd140StructBytes(1, 18);// 352B (19 uniforms)

    /** Maximum number of dynamic lights packed into {@code zoltraak_impact_frame}'s UBO (1 primary beam + 4 aux point + 1 aux seg = 6 emitters; up to 12 scene lights aggregated). */
    public static final int IMPACT_AUX_POINT_LIGHT_SLOTS = 4;
    public static final int IMPACT_MAX_SCENE_LIGHT_BUDGET = 12;

    /** All 17 Tier-1 standard-uniform world shader stems. */
    public static final List<String> TIER1_WORLD_SHADER_STEMS = List.of(
            "barrage_fx",
            "black_magic_circle",
            "cinematic_flare",
            "cinematic_singularity_corona",
            "explosion_dome",
            "explosion_dust_wave",
            "explosion_pyroclast",
            "explosion_vortex_ring",
            "gargantua_disk_preview",
            "gargantua_sphere_preview",
            "magic_circle",
            "rapid_zoltraak_bullet",
            "unsealing_fire_column",
            "unsealing_magic_circle",
            "zoltraak_blast_dome",
            "zoltraak_impact",
            "zoltraak_pyroclast"
    );

    /** All 9 Tier-2 custom push-constant world shader stems mapped to their exact byte sizes. */
    public static final Map<String, Integer> TIER2_PUSH_CONSTANT_BYTES;

    /** All 6 Tier-3 fullscreen post-process shader stems mapped to their exact std140 UBO byte sizes. */
    public static final Map<String, Integer> TIER3_POST_UBO_BYTES;

    /** All 32 core shader stems in canonical sorted order. */
    public static final List<String> ALL_CORE_SHADER_STEMS;

    static {
        Map<String, Integer> t2 = new LinkedHashMap<>();
        t2.put("cinematic_abyssal_beam", PC_CINEMATIC_ABYSSAL_BEAM_BYTES);
        t2.put("cinematic_great_abyssal", PC_CINEMATIC_GREAT_ABYSSAL_BYTES);
        t2.put("cinematic_great_photon", PC_CINEMATIC_GREAT_PHOTON_BYTES);
        t2.put("cinematic_photon_beam", PC_CINEMATIC_PHOTON_BEAM_BYTES);
        t2.put("cinematic_plasma_plume", PC_CINEMATIC_PLASMA_PLUME_BYTES);
        t2.put("defense_barrier", PC_DEFENSE_BARRIER_BYTES);
        t2.put("mirror_clone", PC_MIRROR_CLONE_BYTES);
        t2.put("mirror_refraction", PC_MIRROR_REFRACTION_BYTES);
        t2.put("spiegel_core_sdf", PC_SPIEGEL_CORE_SDF_BYTES);
        TIER2_PUSH_CONSTANT_BYTES = Collections.unmodifiableMap(t2);

        Map<String, Integer> t3 = new LinkedHashMap<>();
        t3.put("explosion_post", UBO_EXPLOSION_POST_BYTES);
        t3.put("gargantua", UBO_GARGANTUA_BYTES);
        t3.put("gargantua_bloom_down", UBO_GARGANTUA_BLOOM_DOWN_BYTES);
        t3.put("gargantua_bloom_up", UBO_GARGANTUA_BLOOM_UP_BYTES);
        t3.put("gargantua_composite", UBO_GARGANTUA_COMPOSITE_BYTES);
        t3.put("zoltraak_impact_frame", UBO_ZOLTRAAK_IMPACT_FRAME_BYTES);
        TIER3_POST_UBO_BYTES = Collections.unmodifiableMap(t3);

        List<String> all = new java.util.ArrayList<>(TOTAL_CORE_SHADER_COUNT);
        all.addAll(TIER1_WORLD_SHADER_STEMS);
        all.addAll(TIER2_PUSH_CONSTANT_BYTES.keySet());
        all.addAll(TIER3_POST_UBO_BYTES.keySet());
        Collections.sort(all);
        ALL_CORE_SHADER_STEMS = Collections.unmodifiableList(all);
    }

    private VulkanRenderMath() {}

    // =========================================================================
    // Std140 & Vulkan Push Constant / UBO Alignment Helpers
    // =========================================================================

    /** Computes the exact std140 byte size of a block containing {@code mat4Count} mat4s and {@code vec4Count} vec4s. */
    public static int computeStd140StructBytes(int mat4Count, int vec4Count) {
        if (mat4Count < 0 || vec4Count < 0) {
            throw new IllegalArgumentException("Counts must be non-negative");
        }
        return mat4Count * STD140_MAT4_BYTES + vec4Count * STD140_VEC4_BYTES;
    }

    /** Rounds {@code value} up to the next multiple of {@code alignment} (must be positive). */
    public static int alignUp(int value, int alignment) {
        if (alignment <= 0) {
            throw new IllegalArgumentException("alignment must be > 0, got " + alignment);
        }
        if (value <= 0) {
            return 0;
        }
        int rem = value % alignment;
        return rem == 0 ? value : value + (alignment - rem);
    }

    /** Rounds a byte count up to 16-byte std140 struct alignment. */
    public static int alignStd140(int bytes) {
        return alignUp(bytes, STD140_VEC4_ALIGNMENT);
    }

    /**
     * Computes a Vulkan-safe UBO slice stride honoring {@code DeviceLimits.minUniformOffsetAlignment()}
     * (at least 16 bytes for std140 alignment).
     */
    public static int alignUniformBufferOffset(int structBytes, int minUniformOffsetAlignment) {
        int align = Math.max(STD140_VEC4_ALIGNMENT, minUniformOffsetAlignment);
        return alignUp(Math.max(STD140_VEC4_ALIGNMENT, structBytes), align);
    }

    /** Returns {@code true} iff {@code sizeBytes} is a positive multiple of 16 bytes. */
    public static boolean isStd140Aligned(int sizeBytes) {
        return sizeBytes > 0 && (sizeBytes % STD140_VEC4_ALIGNMENT) == 0;
    }

    /** Returns {@code true} iff {@code sizeBytes} fits within Vulkan's 128-byte push-constant budget and is 16-byte aligned. */
    public static boolean isValidPushConstantSize(int sizeBytes) {
        return sizeBytes > 0 && sizeBytes <= VULKAN_MAX_PUSH_CONSTANT_BYTES && isStd140Aligned(sizeBytes);
    }

    // =========================================================================
    // 6-Mip Bloom Chain Dimensions & Renderpearl Mip-Count Clamping
    // =========================================================================

    /**
     * Computes the texel extent at mip level {@code level} (0 = base) using standard GPU floor-halving:
     * {@code max(1, size >> level)}.
     */
    public static int mipDimension(int size, int level) {
        int safeSize = Math.max(1, size);
        if (level <= 0) {
            return safeSize;
        }
        if (level >= 31) {
            return 1;
        }
        return Math.max(1, safeSize >> level);
    }

    /**
     * Computes the texel extent of Gargantua bloom pyramid level {@code bloomLevel} (0..5) derived from
     * an HDR target of extent {@code hdrSize} (bloom level 0 is half-res {@code hdrSize >> 1}).
     */
    public static int bloomMipDimension(int hdrSize, int bloomLevel) {
        return mipDimension(hdrSize, Math.max(0, bloomLevel) + 1);
    }

    /**
     * Returns the maximum mip-level count allowed by Renderpearl {@code FrontendGpuDevice#createTexture}
     * ({@code floor(log2(max(width, height))) + 1}).
     */
    public static int maxSupportedMipLevels(int width, int height) {
        int maxDim = Math.max(1, Math.max(width, height));
        return (31 - Integer.numberOfLeadingZeros(maxDim)) + 1;
    }

    /**
     * Clamps the desired bloom pyramid depth against the maximum mip count Renderpearl allows for the
     * half-res bloom base texture {@code (bloomBaseWidth, bloomBaseHeight)}.
     */
    public static int clampBloomMipCount(int bloomBaseWidth, int bloomBaseHeight, int desiredLevels) {
        int safeDesired = Math.max(1, desiredLevels);
        return Math.max(1, Math.min(safeDesired, maxSupportedMipLevels(bloomBaseWidth, bloomBaseHeight)));
    }

    /** Returns an array of length {@code levels} containing the bloom chain widths/heights from {@code hdrSize}. */
    public static int[] computeBloomMipDimensions(int hdrSize, int levels) {
        int count = Math.max(1, levels);
        int[] dims = new int[count];
        for (int lvl = 0; lvl < count; lvl++) {
            dims[lvl] = bloomMipDimension(hdrSize, lvl);
        }
        return dims;
    }

    // =========================================================================
    // Dual-Backend Vulkan [0, 1] vs OpenGL [-1, 1] NDC & Depth Helpers
    // =========================================================================

    /**
     * Converts a hardware depth buffer sample {@code d} in {@code [0, 1]} to clip-space Z:
     * <ul>
     *   <li>Vulkan ({@code zZeroToOne == true}): {@code clipZ = d} in {@code [0, 1]}</li>
     *   <li>OpenGL ({@code zZeroToOne == false}): {@code clipZ = d * 2.0 - 1.0} in {@code [-1, 1]}</li>
     * </ul>
     */
    public static float deviceDepthToClipZ(float deviceDepth, boolean zZeroToOne) {
        return zZeroToOne ? deviceDepth : (deviceDepth * 2.0f - 1.0f);
    }

    /** Fullscreen triangle clip-space Z matching MC 26.4 {@code screentriangle.vsh}. */
    public static float fullscreenTriangleClipZ(boolean zZeroToOne) {
        return zZeroToOne ? 0.0f : -1.0f;
    }

    /**
     * Near-plane overlay clip-space Z multiplier for {@code explosion_pyroclast.vsh} and
     * {@code zoltraak_pyroclast.vsh} under Forward-Z ({@code 0.02} on Vulkan {@code [0, 1]},
     * {@code -0.96} on OpenGL {@code [-1, 1]}).
     */
    public static float pyroclastClipZ(boolean zZeroToOne) {
        return pyroclastClipZ(zZeroToOne, false);
    }

    /**
     * Near-plane overlay clip-space Z multiplier for {@code explosion_pyroclast.vsh} and
     * {@code zoltraak_pyroclast.vsh} across both MC 26.4 Reverse-Z (near = {@code +1.0},
     * far = {@code 0.0} Vulkan / {@code -1.0} OpenGL) and Forward-Z shaderpacks.
     */
    public static float pyroclastClipZ(boolean zZeroToOne, boolean reverseZ) {
        if (reverseZ) {
            return zZeroToOne ? 0.98f : 0.96f;
        }
        return zZeroToOne ? 0.02f : -0.96f;
    }

    /**
     * Scales an OpenGL {@code [-1, 1]} clip-space depth bias into the active backend's NDC depth span
     * (halved on Vulkan {@code [0, 1]} because the clip Z range is 1.0 instead of 2.0).
     */
    public static float scaleDepthBias(float openGlBias, boolean zZeroToOne) {
        return zZeroToOne ? (openGlBias * 0.5f) : openGlBias;
    }

    /**
     * Applies depth bias and far-plane clamping to clip-space Z (matching all Tier-1 &amp; Tier-2 `.vsh`
     * Reverse-Z / Forward-Z guards). Leaves behind-camera vertices ({@code clipW <= 0}) unmodified
     * so straddling triangles never corrupt interpolated NDC Z across the near plane.
     */
    public static float applyDepthBiasAndFarClamp(
            float clipZ, float clipW, float openGlBias, boolean zZeroToOne, boolean reverseZ
    ) {
        if (clipW <= 0.0f) {
            return clipZ;
        }
        float bias = scaleDepthBias(openGlBias, zZeroToOne) * clipW;
        if (reverseZ) {
            float farFloor = zZeroToOne ? (clipW * 0.00025f) : (-0.9995f * clipW);
            float nearCeil = clipW * 0.9995f;
            return Math.max(farFloor, Math.min(clipZ + bias, nearCeil));
        }
        return Math.min(clipZ - bias, clipW * 0.9995f);
    }

    /**
     * Detects sky/cleared depth samples under either MC 26.4's default Reverse-Z ({@code 0.0} clear)
     * or Forward-Z shaderpack pipelines ({@code 1.0} clear).
     */
    public static boolean isSkyDeviceDepth(float deviceDepth, boolean reverseZ) {
        return reverseZ ? (deviceDepth <= 1.0e-6f) : (deviceDepth >= 0.99995f);
    }

    /**
     * Encodes independent Terrain Light + Volumetric Bloom toggles into {@code LightStyle.w}
     * for {@code zoltraak_impact_frame.fsh}:
     * {@code 1.0} (both ON), {@code 0.0} (volumetric only), {@code 2.0} (terrain only), {@code -1.0} (both OFF).
     */
    public static float encodeImpactPostLightFlags(boolean enableTerrainLight, boolean enableVolumetricBloom) {
        if (enableTerrainLight && enableVolumetricBloom) return 1.0f;
        if (!enableTerrainLight && enableVolumetricBloom) return 0.0f;
        if (enableTerrainLight) return 2.0f;
        return -1.0f;
    }
}
