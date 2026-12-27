// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.arcanelight.api.LightBufferLayout;
import com.frierenflight.arcanelight.api.LightPriority;
import com.frierenflight.arcanelight.api.LightStagingBuffer;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakAreaLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakCapsuleLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBufferPacker;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBufferPacker.PackConfig;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBufferPacker.PackResult;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightSnapshot;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakPointLight;
import com.frierenflight.zoltraakcinematic.api.light.ZoltraakSpotLight;
import com.frierenflight.zoltraakcinematic.client.compat.ZoltraakArcaneLightCompat;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java verification suite for Phase 1 Light Bridge API (ABI v1.0 16-byte vec4 layout,
 * far-world precision, priority/shadow/volumetric caps, NaN sanitization, and dual auto-handoff).
 */
public class LightBridgeApiTest {

    @UnitTest
    public void testEmptySnapshotWritesCleanHeaderAndReusesDirectBuffer() {
        ByteBuffer direct = ZoltraakLightBufferPacker.allocateReusableDirectBuffer();
        assertTrue(direct.isDirect(), "Reusable buffer must be a direct ByteBuffer");
        assertEquals(ZoltraakLightBufferPacker.TOTAL_BYTE_SIZE, direct.capacity(), "Exact 4,096-byte ABI capacity");

        // Pre-dirty the buffer to verify full zero-fill hygiene
        FloatBuffer fb = direct.asFloatBuffer();
        for (int i = 0; i < ZoltraakLightBufferPacker.TOTAL_FLOAT_COUNT; i++) {
            fb.put(i, 999.0f);
        }

        PackResult res = ZoltraakLightBufferPacker.pack(
                direct, ZoltraakLightSnapshot.EMPTY, 10.0, 64.0, -20.0, 129, PackConfig.DEFAULT);
        assertEquals(0, res.packedPointCount(), "No points packed on empty snapshot");
        assertEquals(0, res.packedCapsuleCount(), "No capsules packed on empty snapshot");
        assertEquals(0, res.shadowCasterCount(), "No shadow casters packed");
        assertEquals(0, res.volumetricLightCount(), "No volumetric lights packed");

        FloatBuffer view = direct.asFloatBuffer();
        assertNear(ZoltraakLightBufferPacker.MAGIC_VERSION, view.get(0), 1.0e-5f, "Header0.x magic version");
        assertNear(0.0f, view.get(1), 1.0e-5f, "Header0.y point count");
        assertNear(0.0f, view.get(2), 1.0e-5f, "Header0.z capsule count");
        assertNear(0.0f, view.get(3), 1.0e-5f, "Header0.w global strength disabled when idle");
        assertNear(1.0f, view.get(7), 1.0e-5f, "Header1.w frameMod64 (129 & 63 == 1)");

        // Reserved region [194..255] must be zeroed
        for (int idx = ZoltraakLightBufferPacker.RESERVED_OFFSET * 4; idx < ZoltraakLightBufferPacker.TOTAL_FLOAT_COUNT; idx++) {
            assertNear(0.0f, view.get(idx), 1.0e-6f, "Reserved float at " + idx + " must be 0");
        }
    }

    @UnitTest
    public void testFarWorldDoublePrecisionCameraSubtraction() {
        double camX = 29_000_000.0;
        double camY = 128.25;
        double camZ = -29_000_000.0;

        ZoltraakPointLight pt = new ZoltraakPointLight(
                camX + 0.5, camY + 2.25, camZ - 3.75,
                24.0f, 0.30f, 0.70f, 1.25f, 1.5f,
                0.80f, true, 0.65f, 10.0
        );
        ZoltraakCapsuleLight cap = new ZoltraakCapsuleLight(
                camX + 1.0, camY + 0.5, camZ - 2.0,
                camX + 1.0, camY + 0.5, camZ - 102.0,
                22.0f, 0.45f, 0.72f, 0.16f, 1.22f, 1.2f,
                true, true, 0.90f, 20.0
        );

        ByteBuffer direct = ZoltraakLightBufferPacker.allocateReusableDirectBuffer();
        PackResult res = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(List.of(pt), List.of(cap)),
                camX, camY, camZ, 7, PackConfig.DEFAULT
        );
        assertEquals(1, res.packedPointCount(), "1 point packed");
        assertEquals(1, res.packedCapsuleCount(), "1 capsule packed");

        FloatBuffer fb = direct.asFloatBuffer();
        int pOff = ZoltraakLightBufferPacker.POINT_OFFSET * 4;
        assertNear(0.5f, fb.get(pOff), 1.0e-5f, "Point relX exact at 29M blocks");
        assertNear(2.25f, fb.get(pOff + 1), 1.0e-5f, "Point relY exact");
        assertNear(-3.75f, fb.get(pOff + 2), 1.0e-5f, "Point relZ exact at -29M blocks");
        assertNear(24.0f, fb.get(pOff + 3), 1.0e-5f, "Point maxRadius");
        assertNear(0.30f * 1.5f, fb.get(pOff + 4), 1.0e-5f, "Point pre-multiplied linR");
        assertNear(0.80f, fb.get(pOff + 7), 1.0e-5f, "Point positive softRadius (shadow enabled)");

        int cOff = ZoltraakLightBufferPacker.CAPSULE_OFFSET * 4;
        assertNear(1.0f, fb.get(cOff), 1.0e-5f, "Capsule start relX exact at 29M");
        assertNear(-2.0f, fb.get(cOff + 2), 1.0e-5f, "Capsule start relZ exact");
        assertNear(-102.0f, fb.get(cOff + 6), 1.0e-5f, "Capsule end relZ exact 100-block beam");
        assertNear(-0.45f, fb.get(cOff + 7), 1.0e-5f, "Capsule negative coreRadius flags Void Black core");
    }

    @UnitTest
    public void testPrioritySortingAndRuntimeCaps() {
        List<ZoltraakPointLight> pts = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            pts.add(new ZoltraakPointLight(
                    i, 64.0, 0.0, 12.0f, 0.5f, 0.8f, 1.0f, 1.0f, 0.5f, false, 0.2f, i * 1.5));
        }
        List<ZoltraakCapsuleLight> caps = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            caps.add(new ZoltraakCapsuleLight(
                    i, 64.0, 0.0, i, 74.0, 0.0, 15.0f, 0.3f, 0.4f, 0.7f, 1.2f, 1.0f, false, false, 0.2f, i * 2.0));
        }

        ByteBuffer direct = ZoltraakLightBufferPacker.allocateReusableDirectBuffer();
        PackResult defRes = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(pts, caps), 0.0, 64.0, 0.0, 0, PackConfig.DEFAULT);
        assertEquals(16, defRes.packedPointCount(), "Default config caps points at 16");
        assertEquals(8, defRes.packedCapsuleCount(), "Default config caps capsules at 8");

        FloatBuffer fb = direct.asFloatBuffer();
        // Highest-priority lights (index 59 for point, index 39 for capsule) must sit at slot 0
        assertNear(59.0f, fb.get(ZoltraakLightBufferPacker.POINT_OFFSET * 4), 1.0e-5f, "Top point light ranked first");
        assertNear(39.0f, fb.get(ZoltraakLightBufferPacker.CAPSULE_OFFSET * 4), 1.0e-5f, "Top capsule light ranked first");

        // Full ABI ceiling config (48 points, 32 capsules)
        PackConfig fullAbi = new PackConfig(999, 999, 3, 4, 8, 1.0f, 1.0f, 1.0f);
        PackResult abiRes = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(pts, caps), 0.0, 64.0, 0.0, 0, fullAbi);
        assertEquals(ZoltraakLightBufferPacker.MAX_POINT_LIGHTS_ABI, abiRes.packedPointCount(), "ABI clamps points to 48");
        assertEquals(ZoltraakLightBufferPacker.MAX_CAPSULE_LIGHTS_ABI, abiRes.packedCapsuleCount(), "ABI clamps capsules to 32");
    }

    @UnitTest
    public void testGlobalShadowAndVolumetricBudgetsAcrossMixedLights() {
        List<ZoltraakPointLight> pts = List.of(
                new ZoltraakPointLight(1, 0, 0, 20f, 1f, 0.5f, 0.1f, 1f, 1.0f, true, 0.9f, 100.0), // #1 shadow + #1 vol
                new ZoltraakPointLight(2, 0, 0, 20f, 1f, 0.5f, 0.1f, 1f, 1.0f, true, 0.8f, 50.0),  // #3 shadow + #3 vol
                new ZoltraakPointLight(3, 0, 0, 20f, 1f, 0.5f, 0.1f, 1f, 1.0f, true, 0.7f, 10.0)   // denied shadow & vol
        );
        List<ZoltraakCapsuleLight> caps = List.of(
                new ZoltraakCapsuleLight(0, 0, 0, 0, 10, 0, 20f, 0.5f, 0.3f, 0.6f, 1.2f, 1f, false, true, 0.9f, 80.0), // #2 shadow + #2 vol
                new ZoltraakCapsuleLight(0, 0, 0, 0, 10, 0, 20f, 0.5f, 0.3f, 0.6f, 1.2f, 1f, false, true, 0.6f, 30.0)  // denied shadow, #4 vol
        );

        PackConfig cfg = new PackConfig(16, 8, 3, 4, 8, 1.0f, 1.0f, 1.0f);
        ByteBuffer direct = ZoltraakLightBufferPacker.allocateReusableDirectBuffer();
        PackResult res = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(pts, caps), 0.0, 0.0, 0.0, 0, cfg);
        assertEquals(3, res.shadowCasterCount(), "Shadow budget capped at 3 across mixed lights");
        assertEquals(4, res.volumetricLightCount(), "Volumetric budget capped at 4 across mixed lights");

        FloatBuffer fb = direct.asFloatBuffer();
        // Points: slot 0 (+), slot 1 (+), slot 2 (-)
        assertTrue(fb.get((ZoltraakLightBufferPacker.POINT_OFFSET + 1) * 4 + 3) > 0.0f, "Point #1 granted shadow");
        assertTrue(fb.get((ZoltraakLightBufferPacker.POINT_OFFSET + 3) * 4 + 3) > 0.0f, "Point #2 granted shadow");
        assertTrue(fb.get((ZoltraakLightBufferPacker.POINT_OFFSET + 5) * 4 + 3) < 0.0f, "Point #3 denied shadow");

        // Capsules: slot 0 (+ and vol 0.9), slot 1 (- and vol 0.6)
        float cap0W = fb.get((ZoltraakLightBufferPacker.CAPSULE_OFFSET + 2) * 4 + 3);
        float cap1W = fb.get((ZoltraakLightBufferPacker.CAPSULE_OFFSET + 5) * 4 + 3);
        assertTrue(cap0W > 0.0f, "Capsule #1 granted shadow");
        assertNear(0.9f, Math.abs(cap0W) - ZoltraakLightBufferPacker.SIGN_EPSILON, 1.0e-4f, "Capsule #1 volumetric preserved");
        assertTrue(cap1W < 0.0f, "Capsule #2 denied shadow by global budget");
        assertNear(0.6f, Math.abs(cap1W) - ZoltraakLightBufferPacker.SIGN_EPSILON, 1.0e-4f, "Capsule #2 volumetric granted");
    }

    @UnitTest
    public void testZeroSignDisambiguationAndNanSanitization() {
        ZoltraakPointLight badPos = new ZoltraakPointLight(
                Double.NaN, 0, 0, 10f, 1f, 1f, 1f, 1f, 0.5f, true, 0.5f, 100.0);
        ZoltraakPointLight zeroSoft = new ZoltraakPointLight(
                1, 2, 3, 10f, Float.NaN, 0.5f, Float.POSITIVE_INFINITY, 1f, 0.0f, false, 0.0f, 5.0);
        ZoltraakCapsuleLight zeroVolNoShadow = new ZoltraakCapsuleLight(
                0, 0, 0, 0, 5, 0, 12f, 0.0f, 0.5f, 0.5f, 1.0f, 1.0f, false, false, 0.0f, 5.0);

        ByteBuffer direct = ZoltraakLightBufferPacker.allocateReusableDirectBuffer();
        PackResult res = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(List.of(badPos, zeroSoft), List.of(zeroVolNoShadow)),
                0.0, 0.0, 0.0, 0, PackConfig.DEFAULT
        );
        assertEquals(1, res.packedPointCount(), "NaN-position light filtered out");
        assertEquals(1, res.packedCapsuleCount(), "Valid capsule retained");

        FloatBuffer fb = direct.asFloatBuffer();
        int pOff = ZoltraakLightBufferPacker.POINT_OFFSET * 4;
        assertNear(0.0f, fb.get(pOff + 4), 1.0e-6f, "NaN color channel sanitized to 0");
        assertNear(0.0f, fb.get(pOff + 6), 1.0e-6f, "Infinite color channel sanitized to 0");
        assertTrue(fb.get(pOff + 7) <= -ZoltraakLightBufferPacker.MIN_SOFT_RADIUS, "Non-shadow zero softRadius strictly negative (no -0.0)");

        int cOff = ZoltraakLightBufferPacker.CAPSULE_OFFSET * 4;
        assertTrue(fb.get(cOff + 7) >= ZoltraakLightBufferPacker.MIN_CORE_RADIUS, "Non-void zero coreRadius strictly positive");
        float c2w = fb.get(cOff + 11);
        assertTrue(c2w < 0.0f, "No-shadow zero-volumetric capsule strictly negative (no -0.0)");
        assertNear(0.0f, Math.abs(c2w) - ZoltraakLightBufferPacker.SIGN_EPSILON, 1.0e-6f, "Decoded volumetric weight is exact 0");
    }

    @UnitTest
    public void testDualAutoHandoffLifecycleAndFaultIsolation() {
        ZoltraakLightBridge.clearHandlers();
        try {
            assertFalse(ZoltraakLightBridge.hasRegisteredHandler(), "Starts with no external handler");
            assertFalse(ZoltraakLightBridge.isNativeTerrainLightingActive(), "Default terrain handoff false");
            assertFalse(ZoltraakLightBridge.isNativeVolumetricBloomActive(), "Default volumetric handoff false");

            // Terrain-only handler (e.g. user disabled volumetric fog in companion mod)
            ZoltraakLightBridge.ExternalLightHandler terrainOnly = new ZoltraakLightBridge.ExternalLightHandler() {
                @Override
                public boolean isNativeTerrainLightingActive() {
                    return true;
                }
            };
            ZoltraakLightBridge.registerHandler(terrainOnly);
            assertTrue(ZoltraakLightBridge.isNativeTerrainLightingActive(), "Terrain handoff enabled");
            assertFalse(ZoltraakLightBridge.isNativeVolumetricBloomActive(), "Volumetric remains false so Zoltraak keeps beam bloom");

            // Faulty handler must never break healthy handlers
            ZoltraakLightBridge.ExternalLightHandler buggy = new ZoltraakLightBridge.ExternalLightHandler() {
                @Override
                public boolean isNativeTerrainLightingActive() {
                    throw new RuntimeException("Simulated bridge failure");
                }

                @Override
                public boolean isNativeVolumetricBloomActive() {
                    throw new RuntimeException("Simulated volumetric failure");
                }
            };
            ZoltraakLightBridge.ExternalLightHandler fullNative = new ZoltraakLightBridge.ExternalLightHandler() {
                @Override
                public boolean isNativeTerrainLightingActive() {
                    return true;
                }

                @Override
                public boolean isNativeVolumetricBloomActive() {
                    return true;
                }
            };
            ZoltraakLightBridge.registerHandler(buggy);
            ZoltraakLightBridge.registerHandler(fullNative);
            assertTrue(ZoltraakLightBridge.isNativeTerrainLightingActive(), "Healthy terrain handler succeeds despite buggy peer");
            assertTrue(ZoltraakLightBridge.isNativeVolumetricBloomActive(), "Healthy volumetric handler succeeds despite buggy peer");

            ZoltraakLightBridge.unregisterHandler(fullNative);
            assertFalse(ZoltraakLightBridge.isNativeVolumetricBloomActive(), "Volumetric returns false after unregister");
        } finally {
            ZoltraakLightBridge.clearHandlers();
        }
        assertFalse(ZoltraakLightBridge.isNativeTerrainLightingActive(), "Clean teardown leaves handoff false");
    }

    @UnitTest
    public void testCollectorRegistrationReturnsEmptyWhenIdle() {
        ZoltraakLightBridge.registerCollector(null);
        assertTrue(ZoltraakLightBridge.collectCurrentFrame(0, 0, 0, 0).isEmpty(), "Null collector returns EMPTY");

        ZoltraakLightBridge.registerCollector((cx, cy, cz, pt) -> ZoltraakLightSnapshot.EMPTY);
        ZoltraakLightSnapshot snap = ZoltraakLightBridge.collectCurrentFrame(10, 64, -10, 0.5f);
        assertTrue(snap == ZoltraakLightSnapshot.EMPTY, "Idle collector returns singleton EMPTY");

        ZoltraakLightBridge.registerCollector(null);
    }

    @UnitTest
    public void testWorldDistanceFadeIsPhysicallyConstantInsideCullBand() {
        assertNear(1.0f, ZoltraakLightBufferPacker.worldDistanceFade(0.0, 120.0), 1.0e-6f, "0m full intensity");
        assertNear(1.0f, ZoltraakLightBufferPacker.worldDistanceFade(55.0, 120.0), 1.0e-6f, "55m no camera dimming");
        assertNear(1.0f, ZoltraakLightBufferPacker.worldDistanceFade(93.6, 120.0), 1.0e-5f, "78% boundary stays 1.0");
        float midFade = ZoltraakLightBufferPacker.worldDistanceFade(106.8, 120.0);
        assertTrue(midFade > 0.45f && midFade < 0.55f, "89% midpoint smoothstep ~0.5");
        assertNear(0.0f, ZoltraakLightBufferPacker.worldDistanceFade(120.0, 120.0), 1.0e-6f, "100% cleanly reaches 0");
        assertNear(0.0f, ZoltraakLightBufferPacker.worldDistanceFade(Double.NaN, 120.0), 1.0e-6f, "NaN distance safe");
    }

    @UnitTest
    public void testLinearizeHuePreservingAndReusableScratchHygiene() {
        float[] lin = new float[3];
        // Photon beam (0.30, 0.56, 1.28) -> peak preserved (1.28), blue normalized to 1.0, red/green gamma 2.2
        float peak = ZoltraakLightBufferPacker.linearizeHuePreserving(0.30f, 0.56f, 1.28f, lin);
        assertNear(1.28f, peak, 1.0e-5f, "Peak energy preserved");
        assertNear(1.0f, lin[2], 1.0e-5f, "Dominant channel normalized to 1.0");
        assertTrue(lin[0] > 0.03f && lin[0] < 0.06f, "Red channel linearized via gamma 2.2 (no pastel washout)");
        assertTrue(lin[1] > 0.14f && lin[1] < 0.19f, "Green channel linearized via gamma 2.2");

        // Zero & NaN safety
        assertNear(0.0f, ZoltraakLightBufferPacker.linearizeHuePreserving(Float.NaN, -1.0f, 0.0f, lin), 1.0e-6f, "Invalid RGB returns 0");
        assertNear(0.0f, lin[0] + lin[1] + lin[2], 1.0e-6f, "Invalid RGB clears output");

        // Reusable scratch hygiene + NaN priority comparator safety across back-to-back calls
        ByteBuffer direct = ZoltraakLightBufferPacker.allocateReusableDirectBuffer();
        List<ZoltraakPointLight> firstFrame = List.of(
                new ZoltraakPointLight(1, 0, 0, 16f, 1f, 1f, 1f, 1f, 0.5f, true, 0.9f, Double.NaN),
                new ZoltraakPointLight(2, 0, 0, 16f, 1f, 1f, 1f, 1f, 0.5f, true, 0.9f, 50.0)
        );
        PackResult r1 = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(firstFrame, List.of()), 0, 0, 0, 1, PackConfig.DEFAULT);
        assertEquals(2, r1.packedPointCount(), "NaN priority sorted safely without comparator exception");

        List<ZoltraakPointLight> secondFrame = List.of(
                new ZoltraakPointLight(9, 0, 0, 14f, 0.5f, 0.8f, 1.0f, 1.2f, 0.4f, false, 0.0f, 10.0)
        );
        PackResult r2 = ZoltraakLightBufferPacker.pack(
                direct, new ZoltraakLightSnapshot(secondFrame, List.of()), 0, 0, 0, 2, PackConfig.DEFAULT);
        assertEquals(1, r2.packedPointCount(), "Second pack reflects exact new count without stale scratch");
        assertEquals(0, r2.shadowCasterCount(), "Non-shadow light gets 0 shadow grants (no stale grant leak)");
        FloatBuffer fb = direct.asFloatBuffer();
        assertNear(9.0f, fb.get(ZoltraakLightBufferPacker.POINT_OFFSET * 4), 1.0e-5f, "New slot 0 written cleanly");
        assertTrue(fb.get((ZoltraakLightBufferPacker.POINT_OFFSET + 1) * 4 + 3) < 0.0f, "Slot 0 shadow cleanly denied");
        assertNear(0.0f, fb.get((ZoltraakLightBufferPacker.POINT_OFFSET + 2) * 4), 1.0e-6f, "Old slot 1 zeroed");
    }

    @UnitTest
    public void testAbiV20SpotAreaDescriptorsAndSnapshotCompatibility() {
        ZoltraakSpotLight spot = new ZoltraakSpotLight(
                0, 65, 0, 0, -1, 0, 40f, 16f, 34f,
                1.0f, 0.14f, 0.005f, 2.5f, 1.5f, 1.2f, true, 0.7f, ZoltraakLightBridge.PRIORITY_SPELL
        );
        ZoltraakAreaLight ring = ZoltraakAreaLight.ring(
                2, 66, -3, 0, 0, -1, 3.2f, 1.8f, true, 16f,
                0.06f, 0.42f, 1.0f, 1.8f, false, 0.45f, ZoltraakLightBridge.PRIORITY_SPELL
        );
        ZoltraakAreaLight disc = ZoltraakAreaLight.disc(
                -1, 65, -2, 0, 0, -1, 2.8f, true, 12.5f,
                0.04f, 0.52f, 1.0f, 1.5f, false, 0.55f, ZoltraakLightBridge.PRIORITY_SPELL
        );
        assertTrue(spot.isActive(), "Valid SpotLight active");
        assertTrue(ring.isActive(), "Valid Ring AreaLight active");
        assertTrue(disc.isActive(), "Valid Disc AreaLight active");

        ZoltraakSpotLight badSpot = new ZoltraakSpotLight(
                0, 0, 0, 0, 0, 0, 10f, 10f, 20f, 1, 1, 1, 1, 0.5f, 1f, false, 0, 100);
        assertFalse(badSpot.isActive(), "Zero-direction SpotLight inactive");

        ZoltraakLightSnapshot v2Snap = new ZoltraakLightSnapshot(List.of(), List.of(), List.of(spot), List.of(ring, disc));
        assertFalse(v2Snap.isEmpty(), "4-arg ABI v2.0 snapshot non-empty with Spot+Area only");
        assertEquals(3, v2Snap.totalLightCount(), "Total count includes Spot + Area");
        assertEquals(1, v2Snap.spotLights().size(), "1 spot light");
        assertEquals(2, v2Snap.areaLights().size(), "2 area lights");

        // Verify 2-arg legacy snapshot remains backward compatible
        ZoltraakLightSnapshot v1Snap = new ZoltraakLightSnapshot(List.of(), List.of());
        assertTrue(v1Snap.isEmpty(), "Empty 2-arg snapshot isEmpty");
        assertEquals(0, v1Snap.spotLights().size(), "2-arg snapshot has empty spots");
        assertEquals(0, v1Snap.areaLights().size(), "2-arg snapshot has empty areas");

        // Verify priority tier alignment with Arcane Light Bridge LightPriority
        assertNear((float) LightPriority.AMBIENT, (float) ZoltraakLightBridge.PRIORITY_AMBIENT, 1e-4f, "AMBIENT aligned");
        assertNear((float) LightPriority.TORCH, (float) ZoltraakLightBridge.PRIORITY_TORCH, 1e-4f, "TORCH aligned");
        assertNear((float) LightPriority.EFFECT, (float) ZoltraakLightBridge.PRIORITY_EFFECT, 1e-4f, "EFFECT aligned");
        assertNear((float) LightPriority.SPELL, (float) ZoltraakLightBridge.PRIORITY_SPELL, 1e-4f, "SPELL aligned");
        assertNear((float) LightPriority.BEAM, (float) ZoltraakLightBridge.PRIORITY_BEAM, 1e-4f, "BEAM aligned");
        assertNear((float) LightPriority.HERO, (float) ZoltraakLightBridge.PRIORITY_HERO, 1e-4f, "HERO aligned");
    }

    @UnitTest
    public void testDirectZeroGcSinkEmitterAndFairPriorityAgainstTorches() {
        LightStagingBuffer staging = new LightStagingBuffer();
        ZoltraakArcaneLightCompat.BridgeImpl.SinkEmitterAdapter adapter =
                new ZoltraakArcaneLightCompat.BridgeImpl.SinkEmitterAdapter();
        adapter.bind(staging);
        try {
            // Emit all 5 primitives directly into ALB's LightStagingBuffer (Zero-GC path)
            adapter.emitPoint(5, 65, -8, 26f, 0.37f, 0.56f, 1.0f, 2.2f, 1.4f, true, 0.85f, ZoltraakLightBridge.PRIORITY_BEAM);
            adapter.emitCapsule(0, 65, -2, 0, 65, -42, 20f, 0.45f, 0.05f, 0.21f, 1.0f, 2.0f, false, true, 0.9f, ZoltraakLightBridge.PRIORITY_HERO);
            adapter.emitSpot(0, 65, -2, 0, 0, -1, 24f, 14f, 32f, 0.06f, 0.43f, 1.0f, 1.4f, 0.6f, 1.4f, true, 0.65f, ZoltraakLightBridge.PRIORITY_SPELL);
            adapter.emitRing(0, 65, -2, 0, 0, -1, 2.4f, 1.4f, true, 14f, 0.06f, 0.43f, 1.0f, 1.8f, false, 0.45f, ZoltraakLightBridge.PRIORITY_SPELL);
            adapter.emitDisc(2, 65, -3, 0, 0, -1, 2.8f, true, 12.5f, 0.03f, 0.51f, 1.0f, 1.5f, false, 0.55f, 115.0);

            // Simulate competing third-party mod torches using LightPriority.TORCH (25) right next to the camera
            for (int i = 0; i < 6; i++) {
                staging.addPoint(i * 0.5, 65, -1, 10f, 1.0f, 0.65f, 0.25f, 1.2f, 0.3f, true, 0.2f, LightPriority.TORCH);
            }
        } finally {
            adapter.unbind();
        }

        assertEquals(7, staging.pointCount(), "1 Zoltraak impact + 6 torches staged");
        assertEquals(1, staging.capsuleCount(), "1 Zoltraak beam staged");
        assertEquals(1, staging.spotCount(), "1 Zoltraak charge spot staged");
        assertEquals(2, staging.areaCount(), "1 Ring + 1 Disc staged");

        ByteBuffer buf = LightBufferLayout.allocateReusableDirectBuffer();
        LightBufferLayout.FramePackContext ctx = new LightBufferLayout.FramePackContext();
        ctx.resetForFrame(0, 65, 0, 1, LightBufferLayout.VOXEL_MODE_OFF, 0, 0, 0, false, 0, 0, null, null);
        ctx.abiV20Enabled = true;

        LightBufferLayout.PackConfig tightShadows = new LightBufferLayout.PackConfig(16, 8, 3, 4, 10, 1.0f, 1.0f, 1.0f, 8, 8);
        LightBufferLayout.PackResult res = LightBufferLayout.packSoA(buf.asFloatBuffer(), staging, tightShadows, ctx);

        assertEquals(7, res.packedPointCount(), "All 7 points packed");
        assertEquals(1, res.packedCapsuleCount(), "1 capsule packed");
        assertEquals(1, res.packedSpotCount(), "1 spot packed");
        assertEquals(2, res.packedAreaCount(), "2 areas (Ring + Disc) packed");
        assertEquals(3, res.shadowCasterCount(), "Shadow cap 3 respected");

        // Verify Zoltraak impact point (priority BEAM=220) ranked at slot 0 ahead of all 6 torches (TORCH=25)
        FloatBuffer fb = buf.asFloatBuffer();
        assertNear(5.0f, fb.get(LightBufferLayout.POINT_OFFSET * 4), 1.0e-4f, "Zoltraak impact beats nearby torches to slot 0");
        assertTrue(fb.get((LightBufferLayout.POINT_OFFSET + 1) * 4 + 3) > 0.0f, "Zoltraak impact wins primary shadow over torches");

        // Verify directBridgeConnected lifecycle
        ZoltraakLightBridge.setDirectBridgeConnected(true);
        assertTrue(ZoltraakLightBridge.isDirectBridgeConnected(), "Direct bridge connected flag true");
        ZoltraakLightBridge.setDirectBridgeConnected(false);
        assertFalse(ZoltraakLightBridge.isDirectBridgeConnected(), "Direct bridge connected flag cleared");
    }

    private static float albWindowAttenuation(float dist, float maxR, float softR) {
        if (dist >= maxR || maxR <= 1.0e-5f) return 0.0f;
        float ratio = dist / maxR;
        float r2 = ratio * ratio;
        float w = Math.max(0.0f, 1.0f - r2 * r2);
        return (w * w) / (dist * dist + softR * softR + 0.30f);
    }

    @UnitTest
    public void testExplosionMagicCirclePhysicalCalibrationClearsAlbLumCutoff() {
        final float albLumCutoff = 0.0015f;
        float[] linRgb = new float[3];
        float sPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.28f, 0.44f, 0.08f, linRgb);
        assertTrue(sPeak > 1.2f, "Sky crimson peak preserved");

        // Test across 3 sky height multipliers (0.65x, 1.0x default, 1.5x tall) at default radius=22.0
        double baseRadius = 22.0;
        double[] skyScales = { 0.65, 1.0, 1.5 };
        for (double scale : skyScales) {
            double ringY = (22.0 + baseRadius * 0.42) * scale; // Ring 1 (~31.24m at 1.0x)
            double spotY = (22.0 + baseRadius * 0.64) * scale; // Ring 2 (~36.08m at 1.0x)

            float ringOuterR = (float) Math.min(20.0, Math.max(5.0, baseRadius * 0.65));
            float ringInnerR = ringOuterR * 0.48f;
            float ringSoftR = Math.min(1.8f, Math.max(0.12f, (ringOuterR - ringInnerR) * 0.5f + 0.18f)) + 0.25f;
            float ringMaxR = (float) Math.min(512.0, Math.max(120.0, ringY * 3.4 + ringOuterR * 1.6));
            float ringGroundDist = (float) Math.hypot(ringInnerR, ringY);

            float spotMaxR = (float) Math.min(512.0, spotY * 3.2 + Math.max(48.0, baseRadius * 2.2));
            float spotSoftR = Math.min(8.0f, Math.max(1.8f, (float) baseRadius * 0.20f));

            // Early charge (skyActivity = 0.35) and full charge (skyActivity = 1.0) must both clear ALB_LUM_CUTOFF
            for (float skyActivity : new float[]{ 0.35f, 1.0f }) {
                float ringInten = ZoltraakClientLightCollector.computeExplosionSkyRingIntensity(skyActivity, ringY, 1.0f, sPeak);
                float spotInten = ZoltraakClientLightCollector.computeExplosionSkySpotIntensity(skyActivity, spotY, 1.0f, sPeak);

                assertTrue(ringInten > 0.0f && ringInten <= 30.0f, "Sky RING intensity stays inside ALB [0..32] cap");
                assertTrue(spotInten > 0.0f && spotInten <= 31.0f, "Sky SPOT intensity stays inside ALB [0..32] cap");

                float ringTest = ringInten * albWindowAttenuation(ringGroundDist, ringMaxR, ringSoftR);
                float spotTest = spotInten * albWindowAttenuation((float) spotY, spotMaxR, spotSoftR);
                assertTrue(ringTest > albLumCutoff * 2.0f,
                        "Sky RING clears ALB_LUM_CUTOFF at scale=" + scale + " act=" + skyActivity + " (got " + ringTest + ")");
                assertTrue(spotTest > albLumCutoff * 2.0f,
                        "Sky SPOT clears ALB_LUM_CUTOFF at scale=" + scale + " act=" + skyActivity + " (got " + spotTest + ")");
            }
        }

        // Verify Stage 4 Fireball mid-blast (bp=0.4 -> fireEnv~0.77) clearly illuminates 25m crater perimeter
        float fireInten = ZoltraakClientLightCollector.computeExplosionFireballIntensity(0.77f, 22.0f, 1.0f, 1.38f);
        assertTrue(fireInten > 4.5f && fireInten <= 31.0f, "Mid-blast fireball intensity scaled safely");
        float fireTest25m = fireInten * albWindowAttenuation(25.0f, 127.6f, 9.24f);
        assertTrue(fireTest25m > albLumCutoff * 4.0f, "Stage 4 fireball clears ALB_LUM_CUTOFF at 25m (got " + fireTest25m + ")");

        // End-to-end SoA pack check: Caster Ground RING + Staff POINT + Sky RING + Sky SPOT + Stage 1 CAPSULE
        LightStagingBuffer staging = new LightStagingBuffer();
        ZoltraakArcaneLightCompat.BridgeImpl.SinkEmitterAdapter adapter =
                new ZoltraakArcaneLightCompat.BridgeImpl.SinkEmitterAdapter();
        adapter.bind(staging);
        try {
            double ringY = 31.24;
            double spotY = 36.08;
            float ringInten = ZoltraakClientLightCollector.computeExplosionSkyRingIntensity(1.0f, ringY, 1.0f, sPeak);
            float spotInten = ZoltraakClientLightCollector.computeExplosionSkySpotIntensity(1.0f, spotY, 1.0f, sPeak);
            adapter.emitRing(0, 64.35, 0, 0, 1, 0, 7.6f, 3.65f, true, 34f, linRgb[0], linRgb[1], linRgb[2], 2.2f, false, 0.45f, 175.0);
            adapter.emitPoint(0.5, 66.0, -0.5, 26f, linRgb[0], linRgb[1], linRgb[2], 1.9f, 0.75f, true, 0.65f, 185.0);
            adapter.emitRing(0, 64 + ringY, -28, 0, -1, 0, 14.3f, 6.86f, true, 130f, linRgb[0], linRgb[1], linRgb[2], ringInten, false, 0.65f, 240.0);
            adapter.emitSpot(0, 64 + spotY, -28, 0, -1, 0, 165f, 22f, 46f, linRgb[0], linRgb[1], linRgb[2], spotInten, 4.4f, 1.15f, true, 0.72f, 270.0);
            adapter.emitCapsule(0.5, 66.0, -0.5, 0, 133.3, -28, 30.8f, 0.95f, linRgb[0], linRgb[1], linRgb[2], 3.2f, false, true, 0.85f, 310.0);
        } finally {
            adapter.unbind();
        }

        ByteBuffer buf = LightBufferLayout.allocateReusableDirectBuffer();
        LightBufferLayout.FramePackContext ctx = new LightBufferLayout.FramePackContext();
        ctx.resetForFrame(0, 65.6, 0, 1, LightBufferLayout.VOXEL_MODE_OFF, 0, 0, 0, false, 0, 0, null, null);
        ctx.abiV20Enabled = true;

        LightBufferLayout.PackResult res = LightBufferLayout.packSoA(buf.asFloatBuffer(), staging, LightBufferLayout.PackConfig.DEFAULT, ctx);
        assertEquals(1, res.packedPointCount(), "Staff orb packed");
        assertEquals(1, res.packedCapsuleCount(), "Diagonal strike capsule packed");
        assertEquals(1, res.packedSpotCount(), "Downward sky beacon spot packed");
        assertEquals(2, res.packedAreaCount(), "Caster ground ring + target sky ring packed");

        FloatBuffer fb = buf.asFloatBuffer();
        // Verify packed Spot RGB peak is preserved unclipped and finite
        int spColorOff = (LightBufferLayout.SPOT_OFFSET + 2) * 4;
        float packedSpotPeak = Math.max(fb.get(spColorOff), Math.max(fb.get(spColorOff + 1), fb.get(spColorOff + 2)));
        assertTrue(Float.isFinite(packedSpotPeak) && packedSpotPeak > 15.0f && packedSpotPeak <= 32.0f,
                "Packed Sky SPOT peak RGB unclipped and bright (got " + packedSpotPeak + ")");
    }

    @UnitTest
    public void testGargantuaPhysicalCalibrationClearsAlbLumCutoff() {
        final float albLumCutoff = 0.0015f;
        float[] linRgb = new float[3];
        float gPeak = ZoltraakLightBufferPacker.linearizeHuePreserving(1.32f, 0.72f, 0.28f, linRgb);
        assertNear(1.32f, gPeak, 1.0e-4f, "Gargantua gold peak preserved");

        // 1. Hold phase (rg = 4.0, effInt = 0.75, maxR = 120, coreSoftR = 7.2)
        float holdCore = ZoltraakClientLightCollector.computeGargantuaCoreIntensity(0.75f, 4.0f, true, gPeak);
        float holdRing = ZoltraakClientLightCollector.computeGargantuaRingIntensity(0.75f, 4.0f, gPeak);
        assertTrue(holdCore > 4.5f && holdCore <= 31.0f, "Gargantua hold core intensity calibrated safely");
        assertTrue(holdRing > 2.5f && holdRing <= 24.0f, "Gargantua hold accretion ring intensity calibrated safely");

        // Core must clear ALB_LUM_CUTOFF at 8.5m (open field hover), 25m (mid-disk), and 45m (outer disk / high cast)
        assertTrue(holdCore * albWindowAttenuation(8.5f, 120.0f, 7.2f) > albLumCutoff * 20.0f, "Hold core bright at 8.5m");
        assertTrue(holdCore * albWindowAttenuation(25.0f, 120.0f, 7.2f) > albLumCutoff * 4.0f, "Hold core clears cutoff at 25m");
        assertTrue(holdCore * albWindowAttenuation(45.0f, 120.0f, 7.2f) > albLumCutoff * 1.4f, "Hold core clears cutoff at 45m");

        // Accretion ring (outerR = 20.8, innerR = 6.4 -> effSoftR = 2.05) clears cutoff at 8.5m and 35m
        assertTrue(holdRing * albWindowAttenuation(8.5f, 110.4f, 2.05f) > albLumCutoff * 20.0f, "Hold ring bright at 8.5m");
        assertTrue(holdRing * albWindowAttenuation(35.0f, 110.4f, 2.05f) > albLumCutoff * 1.5f, "Hold ring clears cutoff at 35m");

        // 2. Criticality pinch (rg pinches 4.0 -> 2.35, effectiveRg held at 4.0): must strictly brighten, never dip
        float critEffInt = 1.45f * 1.60f;
        float critCore = ZoltraakClientLightCollector.computeGargantuaCoreIntensity(critEffInt, 4.0f, true, 1.40f);
        assertTrue(critCore > holdCore * 2.5f && critCore <= 31.0f, "Criticality surges cleanly without pinching dimmer");

        // 3. Supernova blast (bp = 0.0, 0.30, 0.60) clears cutoff at BLAST_RADIUS = 32m
        float blastPeak = ZoltraakClientLightCollector.computeGargantuaCoreIntensity(1.25f * 2.1f, 4.0f, false, 1.55f);
        float blastMid = ZoltraakClientLightCollector.computeGargantuaCoreIntensity(0.83f, 4.0f, false, 1.38f);
        float blastLate = ZoltraakClientLightCollector.computeGargantuaCoreIntensity(0.26f, 4.0f, false, 1.32f);
        assertTrue(blastPeak > 20.0f && blastPeak <= 31.0f, "Blast peak intense yet unclipped");
        assertTrue(blastMid * albWindowAttenuation(32.0f, 120.0f, 4.23f) > albLumCutoff * 4.0f, "Blast bp=0.30 clears cutoff at 32m");
        assertTrue(blastLate * albWindowAttenuation(32.0f, 120.0f, 5.0f) > albLumCutoff * 1.4f, "Blast bp=0.60 stays visible at 32m");

        // 4. End-to-end SoA pack verification through SinkEmitterAdapter
        LightStagingBuffer staging = new LightStagingBuffer();
        ZoltraakArcaneLightCompat.BridgeImpl.SinkEmitterAdapter adapter =
                new ZoltraakArcaneLightCompat.BridgeImpl.SinkEmitterAdapter();
        adapter.bind(staging);
        try {
            adapter.emitPoint(0, 74, -20, 120f, linRgb[0], linRgb[1], linRgb[2], holdCore, 7.2f, true, 0.95f, 380.0);
            adapter.emitRing(0, 74, -20, 0.1f, 0.99f, 0.1f, 20.8f, 6.4f, true, 110.4f, linRgb[0], linRgb[1], linRgb[2], holdRing, false, 0.45f, 300.0);
        } finally {
            adapter.unbind();
        }
        ByteBuffer buf = LightBufferLayout.allocateReusableDirectBuffer();
        LightBufferLayout.FramePackContext ctx = new LightBufferLayout.FramePackContext();
        ctx.resetForFrame(0, 65.6, 0, 1, LightBufferLayout.VOXEL_MODE_OFF, 0, 0, 0, false, 0, 0, null, null);
        ctx.abiV20Enabled = true;
        LightBufferLayout.PackResult res = LightBufferLayout.packSoA(buf.asFloatBuffer(), staging, LightBufferLayout.PackConfig.DEFAULT, ctx);
        assertEquals(1, res.packedPointCount(), "Gargantua core point packed");
        assertEquals(1, res.packedAreaCount(), "Gargantua accretion ring packed");
        FloatBuffer fb = buf.asFloatBuffer();
        int ptCol = (LightBufferLayout.POINT_OFFSET + 1) * 4;
        float packedPtPeak = Math.max(fb.get(ptCol), Math.max(fb.get(ptCol + 1), fb.get(ptCol + 2)));
        assertTrue(Float.isFinite(packedPtPeak) && packedPtPeak > 4.5f && packedPtPeak <= 32.0f,
                "Packed Gargantua core RGB finite and unclipped (got " + packedPtPeak + ")");
    }

    @UnitTest
    public void testGreatZoltraakPhysicalCalibrationBeatsSingleZoltraakAndClearsCutoff() {
        final float albLumCutoff = 0.0015f;
        float bPeak = 1.28f;

        // Normal Single Zoltraak (beamPower = 1.45, coreR = 0.45, maxR = 20)
        float singleInten = 1.45f * 1.18f * bPeak;
        float singleIrrad10m = singleInten * albWindowAttenuation(10.0f, 20.0f, 0.45f);

        // Great Zoltraak (beamPower = 1.25, coreR = 6.525, maxR = 72)
        float greatInten = ZoltraakClientLightCollector.computeGreatZoltraakBeamIntensity(1.25f, 6.525f, 1.0f, bPeak);
        assertTrue(greatInten > 9.0f && greatInten <= 30.0f, "Great Zoltraak beam intensity safely calibrated");

        float greatIrrad10m = greatInten * albWindowAttenuation(10.0f, 72.0f, 6.525f);
        float greatIrrad35m = greatInten * albWindowAttenuation(35.0f, 72.0f, 6.525f);
        float greatIrrad50m = greatInten * albWindowAttenuation(50.0f, 72.0f, 6.525f);
        assertTrue(greatIrrad10m > singleIrrad10m * 2.5f,
                "Great Zoltraak must illuminate terrain strictly stronger than Single Zoltraak at 10m");
        assertTrue(greatIrrad35m > albLumCutoff * 4.5f, "Great Zoltraak clears cutoff at 35m (got " + greatIrrad35m + ")");
        assertTrue(greatIrrad50m > albLumCutoff * 1.5f, "Great Zoltraak clears cutoff at 50m (got " + greatIrrad50m + ")");

        // Great Zoltraak Impact Burst (softR = 4.0, maxR = 88): peak and 10-tick decay both clear cutoff at 30m
        float impPeak = ZoltraakClientLightCollector.computeGreatZoltraakImpactIntensity(1.35f, 1.0f, 1.38f);
        float imp10t = ZoltraakClientLightCollector.computeGreatZoltraakImpactIntensity(
                (float) Math.exp(-10.0 * 0.14) * 1.35f, 1.0f, 1.38f);
        assertTrue(impPeak > 7.5f && impPeak <= 31.0f, "Great Zoltraak impact peak unclipped");
        assertTrue(impPeak * albWindowAttenuation(30.0f, 88.0f, 4.0f) > albLumCutoff * 5.0f, "Impact peak bright at 30m");
        assertTrue(imp10t * albWindowAttenuation(30.0f, 88.0f, 4.0f) > albLumCutoff * 1.4f, "Impact 10t post-hit still visible at 30m");
    }
}
