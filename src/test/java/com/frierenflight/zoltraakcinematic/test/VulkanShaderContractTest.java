// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.VulkanRenderMath;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Suite #15 — Pure-Java Vulkan 1.2 / Renderpearl shader and post-processor contract verification:
 * std140 UBO & push-constant byte sizes and alignments, 6-mip bloom pyramid dimensions across
 * standard and edge resolutions, Vulkan [0,1] vs OpenGL [-1,1] NDC Z conversions, depth-bias
 * scaling, and real on-disk verification of all 32 MC 26.4 core shader pairs (64 GLSL files, 0 JSONs).
 */
public final class VulkanShaderContractTest {

    private static final List<String> VULKAN_NDC_HAZARD_SHADERS = List.of(
            "explosion_pyroclast.vsh",
            "zoltraak_pyroclast.vsh",
            "gargantua.fsh",
            "gargantua_composite.fsh",
            "explosion_post.fsh",
            "zoltraak_impact_frame.fsh",
            "cinematic_flare.vsh",
            "zoltraak_impact.vsh",
            "explosion_vortex_ring.vsh",
            "explosion_dome.vsh",
            "zoltraak_blast_dome.vsh"
    );

    private static final Pattern VERTEX_INPUT_DECL = Pattern.compile("(?m)^\\s*(?:layout\\s*\\([^)]*\\)\\s*)?in\\s+\\w+\\s+\\w+\\s*;");

    @UnitTest
    public void tier2PushConstantBudgetsAreStd140AlignedAndWithinVulkan128ByteLimit() {
        assertEquals(9, VulkanRenderMath.TIER2_PUSH_CONSTANT_BYTES.size(), "Expected exactly 9 Tier-2 shaders");
        assertEquals(48, VulkanRenderMath.PC_CINEMATIC_PHOTON_BEAM_BYTES, "cinematic_photon_beam push constants = 48B");
        assertEquals(48, VulkanRenderMath.PC_CINEMATIC_ABYSSAL_BEAM_BYTES, "cinematic_abyssal_beam push constants = 48B");
        assertEquals(16, VulkanRenderMath.PC_CINEMATIC_GREAT_PHOTON_BYTES, "cinematic_great_photon push constants = 16B");
        assertEquals(16, VulkanRenderMath.PC_CINEMATIC_GREAT_ABYSSAL_BYTES, "cinematic_great_abyssal push constants = 16B");
        assertEquals(16, VulkanRenderMath.PC_CINEMATIC_PLASMA_PLUME_BYTES, "cinematic_plasma_plume push constants = 16B");
        assertEquals(80, VulkanRenderMath.PC_DEFENSE_BARRIER_BYTES, "defense_barrier push constants = 80B");
        assertEquals(32, VulkanRenderMath.PC_MIRROR_CLONE_BYTES, "mirror_clone push constants = 32B");
        assertEquals(16, VulkanRenderMath.PC_MIRROR_REFRACTION_BYTES, "mirror_refraction push constants = 16B");
        assertEquals(112, VulkanRenderMath.PC_SPIEGEL_CORE_SDF_BYTES, "spiegel_core_sdf push constants = 112B");

        for (Map.Entry<String, Integer> entry : VulkanRenderMath.TIER2_PUSH_CONSTANT_BYTES.entrySet()) {
            int bytes = entry.getValue();
            assertTrue(VulkanRenderMath.isValidPushConstantSize(bytes),
                    entry.getKey() + " push constant size " + bytes + "B must be 16B-aligned and <= 128B");
            assertTrue(bytes <= VulkanRenderMath.VULKAN_MAX_PUSH_CONSTANT_BYTES,
                    entry.getKey() + " must fit within Vulkan 128B minimum guarantee");
        }

        assertFalse(VulkanRenderMath.isValidPushConstantSize(0), "0B push constant invalid");
        assertFalse(VulkanRenderMath.isValidPushConstantSize(-16), "Negative push constant invalid");
        assertFalse(VulkanRenderMath.isValidPushConstantSize(12), "Unaligned 12B push constant invalid");
        assertFalse(VulkanRenderMath.isValidPushConstantSize(144), "144B exceeds Vulkan 128B push constant minimum");
    }

    @UnitTest
    public void tier3PostProcessorUboSizesMatchExactStd140LayoutsAndOffsetAlignment() {
        assertEquals(6, VulkanRenderMath.TIER3_POST_UBO_BYTES.size(), "Expected exactly 6 Tier-3 post shaders");
        assertEquals(144, VulkanRenderMath.UBO_GARGANTUA_BYTES, "gargantua UBO = 144B (1 mat4 + 5 vec4)");
        assertEquals(16, VulkanRenderMath.UBO_GARGANTUA_BLOOM_DOWN_BYTES, "gargantua_bloom_down UBO = 16B (1 vec4)");
        assertEquals(16, VulkanRenderMath.UBO_GARGANTUA_BLOOM_UP_BYTES, "gargantua_bloom_up UBO = 16B (1 vec4)");
        assertEquals(144, VulkanRenderMath.UBO_GARGANTUA_COMPOSITE_BYTES, "gargantua_composite UBO = 144B (1 mat4 + 5 vec4)");
        assertEquals(144, VulkanRenderMath.UBO_EXPLOSION_POST_BYTES, "explosion_post UBO = 144B (1 mat4 + 5 vec4)");
        assertEquals(352, VulkanRenderMath.UBO_ZOLTRAAK_IMPACT_FRAME_BYTES, "zoltraak_impact_frame UBO = 352B (1 mat4 + 18 vec4)");

        for (Map.Entry<String, Integer> entry : VulkanRenderMath.TIER3_POST_UBO_BYTES.entrySet()) {
            assertTrue(VulkanRenderMath.isStd140Aligned(entry.getValue()),
                    entry.getKey() + " UBO size must be 16-byte std140 aligned");
        }

        // Verify Vulkan DeviceLimits.minUniformOffsetAlignment() slice stride alignment
        assertEquals(16, VulkanRenderMath.alignUniformBufferOffset(16, 16), "16B struct @ 16B align -> 16B");
        assertEquals(64, VulkanRenderMath.alignUniformBufferOffset(16, 64), "16B struct @ 64B align -> 64B");
        assertEquals(256, VulkanRenderMath.alignUniformBufferOffset(16, 256), "16B struct @ 256B align -> 256B");
        assertEquals(256, VulkanRenderMath.alignUniformBufferOffset(144, 256), "144B struct @ 256B align -> 256B");
        assertEquals(512, VulkanRenderMath.alignUniformBufferOffset(352, 256), "352B struct @ 256B align -> 512B");
        assertEquals(160, VulkanRenderMath.alignUniformBufferOffset(144, 32), "144B struct @ 32B align -> 160B");
    }

    @UnitTest
    public void sixMipBloomChainDimensionsAcrossStandardAndEdgeResolutions() {
        // 1x1 degenerate edge case
        int[] dims1 = VulkanRenderMath.computeBloomMipDimensions(1, VulkanRenderMath.BLOOM_MIP_LEVELS);
        assertEquals(6, dims1.length, "6 bloom levels computed");
        for (int i = 0; i < 6; i++) {
            assertEquals(1, dims1[i], "1x1 mip level " + i + " clamps to 1");
        }
        assertEquals(1, VulkanRenderMath.clampBloomMipCount(1, 1, 6), "1x1 texture allows only 1 mip level");

        // 1080p (1920x1080)
        int[] w1080 = VulkanRenderMath.computeBloomMipDimensions(1920, 6);
        int[] h1080 = VulkanRenderMath.computeBloomMipDimensions(1080, 6);
        int[] expW1080 = {960, 480, 240, 120, 60, 30};
        int[] expH1080 = {540, 270, 135, 67, 33, 16};
        for (int i = 0; i < 6; i++) {
            assertEquals(expW1080[i], w1080[i], "1080p bloom width mip " + i);
            assertEquals(expH1080[i], h1080[i], "1080p bloom height mip " + i);
        }
        assertEquals(6, VulkanRenderMath.clampBloomMipCount(w1080[0], h1080[0], 6), "1080p supports full 6 mips");

        // 1440p (2560x1440)
        int[] w1440 = VulkanRenderMath.computeBloomMipDimensions(2560, 6);
        int[] h1440 = VulkanRenderMath.computeBloomMipDimensions(1440, 6);
        assertEquals(1280, w1440[0], "1440p mip 0 width");
        assertEquals(720, h1440[0], "1440p mip 0 height");
        assertEquals(40, w1440[5], "1440p mip 5 width");
        assertEquals(22, h1440[5], "1440p mip 5 height");

        // 4K (3840x2160)
        int[] w4k = VulkanRenderMath.computeBloomMipDimensions(3840, 6);
        int[] h4k = VulkanRenderMath.computeBloomMipDimensions(2160, 6);
        assertEquals(1920, w4k[0], "4K mip 0 width");
        assertEquals(1080, h4k[0], "4K mip 0 height");
        assertEquals(60, w4k[5], "4K mip 5 width");
        assertEquals(33, h4k[5], "4K mip 5 height");

        // Odd resolution (1365x767) — floor-halving matches GPU mip chain exactly
        int[] wOdd = VulkanRenderMath.computeBloomMipDimensions(1365, 6);
        int[] hOdd = VulkanRenderMath.computeBloomMipDimensions(767, 6);
        int[] expWOdd = {682, 341, 170, 85, 42, 21};
        int[] expHOdd = {383, 191, 95, 47, 23, 11};
        for (int i = 0; i < 6; i++) {
            assertEquals(expWOdd[i], wOdd[i], "Odd 1365 width mip " + i);
            assertEquals(expHOdd[i], hOdd[i], "Odd 767 height mip " + i);
            assertEquals(VulkanRenderMath.mipDimension(wOdd[0], i), wOdd[i],
                    "Bloom texture mip " + i + " width equals floor-halving of base mip 0");
            assertEquals(VulkanRenderMath.mipDimension(hOdd[0], i), hOdd[i],
                    "Bloom texture mip " + i + " height equals floor-halving of base mip 0");
        }

        // Tiny window mip-count clamp (prevents FrontendGpuDevice.createTexture IllegalArgumentException)
        assertEquals(4, VulkanRenderMath.clampBloomMipCount(8, 8, 6), "8x8 half-res caps at 4 mips");
        assertEquals(6, VulkanRenderMath.clampBloomMipCount(32, 32, 6), "32x32 half-res reaches full 6 mips");
    }

    @UnitTest
    public void vulkanZeroToOneAndOpenGlMinusOneToOneNdcDepthReconstruction() {
        // Vulkan [0, 1] NDC depth pass-through
        assertNear(0.0f, VulkanRenderMath.deviceDepthToClipZ(0.0f, true), 1.0e-6f, "Vulkan d=0.0 -> clipZ=0.0");
        assertNear(0.25f, VulkanRenderMath.deviceDepthToClipZ(0.25f, true), 1.0e-6f, "Vulkan d=0.25 -> clipZ=0.25");
        assertNear(0.5f, VulkanRenderMath.deviceDepthToClipZ(0.5f, true), 1.0e-6f, "Vulkan d=0.5 -> clipZ=0.5");
        assertNear(1.0f, VulkanRenderMath.deviceDepthToClipZ(1.0f, true), 1.0e-6f, "Vulkan d=1.0 -> clipZ=1.0");

        // OpenGL [-1, 1] NDC depth remap
        assertNear(-1.0f, VulkanRenderMath.deviceDepthToClipZ(0.0f, false), 1.0e-6f, "OpenGL d=0.0 -> clipZ=-1.0");
        assertNear(0.0f, VulkanRenderMath.deviceDepthToClipZ(0.5f, false), 1.0e-6f, "OpenGL d=0.5 -> clipZ=0.0");
        assertNear(1.0f, VulkanRenderMath.deviceDepthToClipZ(1.0f, false), 1.0e-6f, "OpenGL d=1.0 -> clipZ=1.0");

        // Fullscreen triangle Z matches MC 26.4 screentriangle.vsh
        assertNear(0.0f, VulkanRenderMath.fullscreenTriangleClipZ(true), 1.0e-6f, "Vulkan fullscreen Z = 0.0");
        assertNear(-1.0f, VulkanRenderMath.fullscreenTriangleClipZ(false), 1.0e-6f, "OpenGL fullscreen Z = -1.0");

        // Reverse-Z vs Forward-Z sky detection
        assertTrue(VulkanRenderMath.isSkyDeviceDepth(0.0f, true), "Reverse-Z clear depth 0.0 is sky");
        assertFalse(VulkanRenderMath.isSkyDeviceDepth(0.05f, true), "Reverse-Z depth 0.05 is solid geometry");
        assertTrue(VulkanRenderMath.isSkyDeviceDepth(1.0f, false), "Forward-Z clear depth 1.0 is sky");
        assertFalse(VulkanRenderMath.isSkyDeviceDepth(0.5f, false), "Forward-Z depth 0.5 is solid geometry");
    }

    @UnitTest
    public void pyroclastNearPlaneClipZIsSafeAcrossForwardAndReverseZBackends() {
        // Forward-Z (shaderpacks): near = 0.0 (Vulkan) / -1.0 (OpenGL)
        float vulkanForwardZ = VulkanRenderMath.pyroclastClipZ(true, false);
        float glForwardZ = VulkanRenderMath.pyroclastClipZ(false, false);
        assertNear(0.02f, vulkanForwardZ, 1.0e-6f, "Vulkan Forward-Z pyroclast clip Z = +0.02");
        assertNear(0.02f, VulkanRenderMath.pyroclastClipZ(true), 1.0e-6f, "Default Forward-Z helper parity (Vulkan)");
        assertTrue(vulkanForwardZ > 0.0f && vulkanForwardZ < 1.0f, "Vulkan Forward-Z pyroclast strictly inside [0, 1]");
        assertNear(-0.96f, glForwardZ, 1.0e-6f, "OpenGL Forward-Z pyroclast clip Z = -0.96");
        assertNear(-0.96f, VulkanRenderMath.pyroclastClipZ(false), 1.0e-6f, "Default Forward-Z helper parity (OpenGL)");

        // MC 26.4 Reverse-Z (default): near = +1.0, far = 0.0 (Vulkan) / -1.0 (OpenGL)
        float vulkanReverseZ = VulkanRenderMath.pyroclastClipZ(true, true);
        float glReverseZ = VulkanRenderMath.pyroclastClipZ(false, true);
        assertNear(0.98f, vulkanReverseZ, 1.0e-6f, "Vulkan Reverse-Z pyroclast near-plane Z = +0.98");
        assertNear(0.96f, glReverseZ, 1.0e-6f, "OpenGL Reverse-Z pyroclast near-plane Z = +0.96");
        assertTrue(vulkanReverseZ > 0.9f && vulkanReverseZ < 1.0f, "Vulkan Reverse-Z sits just behind near plane (+1.0)");
        assertTrue(glReverseZ > 0.9f && glReverseZ < 1.0f, "OpenGL Reverse-Z sits just behind near plane (+1.0)");
    }

    @UnitTest
    public void depthBiasAndFarClampRespectReverseZDirectionAndBehindCameraVertices() {
        float[] openGlBiases = {0.0008f, 0.0004f, 0.00025f, 0.0002f};
        for (float glBias : openGlBiases) {
            assertNear(glBias * 0.5f, VulkanRenderMath.scaleDepthBias(glBias, true), 1.0e-7f,
                    "Vulkan halves OpenGL depth bias " + glBias);
            assertNear(glBias, VulkanRenderMath.scaleDepthBias(glBias, false), 1.0e-7f,
                    "OpenGL preserves depth bias " + glBias);
        }

        // Reverse-Z (GREATER_THAN_OR_EQUAL): bias ADDS toward near=+1.0 and clamps distant flares above far floor
        float revVkBias = VulkanRenderMath.applyDepthBiasAndFarClamp(0.50f, 1.0f, 0.0008f, true, true);
        assertNear(0.5004f, revVkBias, 1.0e-6f, "Reverse-Z Vulkan pulls toward camera (+0.0004)");
        float revVkFar = VulkanRenderMath.applyDepthBiasAndFarClamp(0.00001f, 100.0f, 0.0f, true, true);
        assertNear(0.025f, revVkFar, 1.0e-6f, "Reverse-Z Vulkan far-plane floor = 0.00025 * w");

        // Forward-Z (LESS_THAN_OR_EQUAL): bias SUBTRACTS toward near and clamps below 0.9995 * w
        float fwdVkBias = VulkanRenderMath.applyDepthBiasAndFarClamp(0.50f, 1.0f, 0.0008f, true, false);
        assertNear(0.4996f, fwdVkBias, 1.0e-6f, "Forward-Z Vulkan pulls toward camera (-0.0004)");
        float fwdFar = VulkanRenderMath.applyDepthBiasAndFarClamp(150.0f, 100.0f, 0.0f, true, false);
        assertNear(99.95f, fwdFar, 1.0e-4f, "Forward-Z far-plane cap = 0.9995 * w");

        // Behind-camera vertex (w < 0) MUST NOT be clamped/corrupted on Reverse-Z straddling triangles
        float behindZ = 0.0502f;
        assertNear(behindZ, VulkanRenderMath.applyDepthBiasAndFarClamp(behindZ, -2.0f, 0.0008f, true, true), 1.0e-6f,
                "Behind-camera w < 0 vertex left unmodified on Vulkan Reverse-Z");
        assertNear(behindZ, VulkanRenderMath.applyDepthBiasAndFarClamp(behindZ, -2.0f, 0.0008f, false, true), 1.0e-6f,
                "Behind-camera w < 0 vertex left unmodified on OpenGL Reverse-Z");
    }

    @UnitTest
    public void impactPostLightFlagsEncodeIndependentTerrainAndVolumetricToggles() {
        assertNear(1.0f, VulkanRenderMath.encodeImpactPostLightFlags(true, true), 1.0e-6f, "Terrain ON + Volumetric ON = 1.0");
        assertNear(0.0f, VulkanRenderMath.encodeImpactPostLightFlags(false, true), 1.0e-6f, "Terrain OFF + Volumetric ON = 0.0");
        assertNear(2.0f, VulkanRenderMath.encodeImpactPostLightFlags(true, false), 1.0e-6f, "Terrain ON + Volumetric OFF = 2.0");
        assertNear(-1.0f, VulkanRenderMath.encodeImpactPostLightFlags(false, false), 1.0e-6f, "Terrain OFF + Volumetric OFF = -1.0");
    }

    @UnitTest
    public void bloomOctaveWeightsAndShaderTierTotalsAreConsistent() {
        assertEquals(6, VulkanRenderMath.BLOOM_MIP_LEVELS, "Bloom pyramid has 6 levels");
        assertEquals(6, VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS.length, "6 octave weights defined");
        for (int i = 0; i < VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS.length; i++) {
            assertTrue(VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS[i] > 0.0f, "Weight " + i + " is positive");
            if (i > 0) {
                assertTrue(VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS[i] < VulkanRenderMath.BLOOM_OCTAVE_WEIGHTS[i - 1],
                        "Octave weights decrease monotonically at level " + i);
            }
        }
        assertEquals(17, VulkanRenderMath.TIER1_WORLD_SHADER_STEMS.size(), "17 Tier-1 shaders");
        assertEquals(9, VulkanRenderMath.TIER2_PUSH_CONSTANT_BYTES.size(), "9 Tier-2 shaders");
        assertEquals(6, VulkanRenderMath.TIER3_POST_UBO_BYTES.size(), "6 Tier-3 shaders");
        assertEquals(32, VulkanRenderMath.ALL_CORE_SHADER_STEMS.size(), "32 total unique core shader stems");
        assertEquals(32, Set.copyOf(VulkanRenderMath.ALL_CORE_SHADER_STEMS).size(), "Zero duplicate shader stems");
    }

    @UnitTest
    public void coreShaderDirectoryContainsExact32ShaderPairsAndZeroLegacyJsons() throws IOException {
        Path shaderDir = locateCoreShaderDirectory();
        assertTrue(Files.isDirectory(shaderDir), "Core shader directory exists: " + shaderDir);

        Set<String> vshStems = new TreeSet<>();
        Set<String> fshStems = new TreeSet<>();
        List<String> legacyJsons = new ArrayList<>();

        try (Stream<Path> stream = Files.list(shaderDir)) {
            for (Path p : stream.toList()) {
                if (!Files.isRegularFile(p)) continue;
                String name = p.getFileName().toString();
                if (name.endsWith(".vsh")) {
                    vshStems.add(name.substring(0, name.length() - 4));
                } else if (name.endsWith(".fsh")) {
                    fshStems.add(name.substring(0, name.length() - 4));
                } else if (name.endsWith(".json")) {
                    legacyJsons.add(name);
                }
            }
        }

        assertEquals(0, legacyJsons.size(), "Zero legacy MC 1.21 shaders/core/*.json files allowed: " + legacyJsons);
        assertEquals(32, vshStems.size(), "Expected exactly 32 .vsh core shaders");
        assertEquals(32, fshStems.size(), "Expected exactly 32 .fsh core shaders");
        assertEquals(vshStems, fshStems, ".vsh and .fsh stem sets must match 1:1");
        assertEquals(new TreeSet<>(VulkanRenderMath.ALL_CORE_SHADER_STEMS), vshStems,
                "On-disk shader stems must match canonical 32-shader registry");
    }

    @UnitTest
    public void all64CoreShaderFilesUseGlsl330SeparateShaderObjectsAndZeroMojImport() throws IOException {
        Path shaderDir = locateCoreShaderDirectory();
        int checkedFiles = 0;

        for (String stem : VulkanRenderMath.ALL_CORE_SHADER_STEMS) {
            for (String ext : new String[]{".vsh", ".fsh"}) {
                Path file = shaderDir.resolve(stem + ext);
                assertTrue(Files.isRegularFile(file), "Missing shader file: " + file.getFileName());
                String src = Files.readString(file, StandardCharsets.UTF_8);
                assertTrue(src.contains("#version 330"), stem + ext + " must declare #version 330");
                assertTrue(src.contains("GL_ARB_separate_shader_objects"),
                        stem + ext + " must require GL_ARB_separate_shader_objects");
                assertTrue(src.contains("Copyright (c) 2026 Aling7788565. All Rights Reserved."),
                        stem + ext + " must carry copyright header");
                assertFalse(src.contains("#moj_import"), stem + ext + " must NOT use legacy #moj_import");
                if (".fsh".equals(ext)) {
                    assertTrue(src.contains("layout(location = 0) out vec4"),
                            stem + ext + " must declare explicit layout(location = 0) out vec4");
                }
                checkedFiles++;
            }
        }
        assertEquals(64, checkedFiles, "Verified all 64 core GLSL shader files");
    }

    @UnitTest
    public void all11VulkanNdcHazardShadersGuardRenderpearlDepthMacro() throws IOException {
        Path shaderDir = locateCoreShaderDirectory();
        for (String fileName : VULKAN_NDC_HAZARD_SHADERS) {
            Path file = shaderDir.resolve(fileName);
            assertTrue(Files.isRegularFile(file), "Missing NDC hazard shader: " + fileName);
            String src = Files.readString(file, StandardCharsets.UTF_8);
            assertTrue(src.contains("RENDERPEARL_DEPTH_IS_ZERO_TO_ONE"),
                    fileName + " must guard Vulkan [0,1] vs OpenGL [-1,1] NDC under RENDERPEARL_DEPTH_IS_ZERO_TO_ONE");
        }
    }

    @UnitTest
    public void all6Tier3PostProcessVertexShadersUseFullscreenTriangleWithZeroVertexInputs() throws IOException {
        Path shaderDir = locateCoreShaderDirectory();
        for (String stem : VulkanRenderMath.TIER3_POST_UBO_BYTES.keySet()) {
            Path vsh = shaderDir.resolve(stem + ".vsh");
            assertTrue(Files.isRegularFile(vsh), "Missing Tier-3 vertex shader: " + vsh.getFileName());
            String src = Files.readString(vsh, StandardCharsets.UTF_8);
            assertTrue(src.contains("fullscreen_triangle.glsl"),
                    stem + ".vsh must include <minecraft:fullscreen_triangle.glsl>");
            assertTrue(src.contains("RENDERPEARL_DEPTH_IS_ZERO_TO_ONE"),
                    stem + ".vsh must guard fullscreen clip Z with RENDERPEARL_DEPTH_IS_ZERO_TO_ONE");
            assertFalse(VERTEX_INPUT_DECL.matcher(src).find(),
                    stem + ".vsh must declare ZERO vertex inputs (fullscreen triangle draw(3,1,0,0))");
        }
    }

    private static Path locateCoreShaderDirectory() {
        Path direct = Path.of("src", "main", "resources", "assets", "zoltraak_cinematic", "shaders", "core");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        URL url = VulkanShaderContractTest.class.getClassLoader()
                .getResource("assets/zoltraak_cinematic/shaders/core");
        if (url != null) {
            try {
                return Path.of(url.toURI());
            } catch (URISyntaxException ignored) {
                // fall through
            }
        }
        return direct;
    }
}
