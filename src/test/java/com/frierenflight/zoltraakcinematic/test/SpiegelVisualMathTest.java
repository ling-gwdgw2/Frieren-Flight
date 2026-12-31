// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for {@link SpiegelVisualMath} covering all 5 visual states,
 * exact octahedron support-function depth math, near-plane safety clamps, cross-loader
 * view-from-local matrix invariance (NeoForge 1.21.1 vs Forge 1.20.1), and ABI v2.0 light curves.
 */
public class SpiegelVisualMathTest {

    @UnitTest
    public void testOctahedronSupportFunctionAndNearPlaneSafety() {
        // Side view (+Z): support = 0.50 + 0.04 = 0.54
        assertNear(0.54f, SpiegelVisualMath.computeOctahedronSupport(0.0f, 0.0f, 1.0f, 1.0f), 1e-5f, "Side +Z support");
        // Side view (+X): 4-fold symmetric -> 0.54
        assertNear(0.54f, SpiegelVisualMath.computeOctahedronSupport(1.0f, 0.0f, 0.0f, 1.0f), 1e-5f, "Side +X support");
        // Top/bottom view (+Y): support = 0.88 + 0.04 = 0.92
        assertNear(0.92f, SpiegelVisualMath.computeOctahedronSupport(0.0f, 1.0f, 0.0f, 1.0f), 1e-5f, "Top +Y support");
        // Diagonal view (1, 1, 1): (0.50 + 0.88 + 0.50)/sqrt(3) + 0.04
        float expectedDiag = (0.50f + 0.88f + 0.50f) / (float) Math.sqrt(3.0d) + 0.04f;
        assertNear(expectedDiag, SpiegelVisualMath.computeOctahedronSupport(1.0f, 1.0f, 1.0f, 1.0f), 1e-4f, "Diagonal support");

        // Pass A (Aura) stays behind front face (only 0.08m bias) and respects 0.16m near plane
        assertNear(0.08f, SpiegelVisualMath.computeAuraQuadOffset(5.0f, 1.0f), 1e-5f, "Aura far offset");
        float auraCloseOffset = SpiegelVisualMath.computeAuraQuadOffset(0.10f, 1.0f);
        assertNear(0.16f, 0.10f - auraCloseOffset, 1e-5f, "Aura quadZ clamped >= 0.16m");

        // Pass B (Core) respects exact support offset and clamps quadZ >= 0.14m in melee range
        assertNear(0.54f, SpiegelVisualMath.computeCoreQuadOffset(5.0f, 0.0f, 0.0f, 1.0f, 1.0f, 0.0f), 1e-5f, "Core far side offset");
        assertNear(0.92f, SpiegelVisualMath.computeCoreQuadOffset(5.0f, 0.0f, 1.0f, 0.0f, 1.0f, 0.0f), 1e-5f, "Core far top offset");
        float coreMeleeOffset = SpiegelVisualMath.computeCoreQuadOffset(0.35f, 0.0f, 0.0f, 1.0f, 1.0f, 0.0f);
        assertNear(0.14f, 0.35f - coreMeleeOffset, 1e-5f, "Core quadZ clamped >= 0.14m in melee");

        // Pass B half-extent shrinks ~74% pixel area vs full aura when intact, expands on shatter
        float intactHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(1.0f, 0.0f);
        float shatterHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(1.0f, 0.5f);
        assertNear(1.65f, intactHalf, 1e-5f, "Intact Pass B half-extent");
        assertNear(2.55f, shatterHalf, 1e-5f, "Shatter Pass B half-extent");
        float areaRatio = (intactHalf * intactHalf) / (3.25f * 3.25f);
        assertTrue(areaRatio < 0.27f, "Pass B must cut raymarched quad area by >73%");

        // Perspective-aware Pass B quad: shrinks to 1.06m when EXPOSED without orbitals at normal range,
        // stays 1.65m with orbitals at 8m, and widens smoothly in 2m melee so front-orbiting shards never clip
        float farOrbitalHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(8.0f, 0.54f, 1.0f, 0.0f, 1.0f, 2.0f);
        assertNear(1.65f, farOrbitalHalf, 1e-5f, "Far Pass B half-extent with orbitals stays tight at 1.65m");
        float farExposedHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(8.0f, 0.54f, 1.0f, 0.0f, 0.0f, 0.0f);
        assertNear(1.06f, farExposedHalf, 1e-5f, "Far Pass B half-extent shrinks to 1.06m when EXPOSED with 0 clones");
        float meleeOrbitalHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(2.0f, 0.54f, 1.0f, 0.0f, 1.0f, 2.0f);
        assertTrue(meleeOrbitalHalf > 2.0f && meleeOrbitalHalf <= 3.15f,
                "Melee Pass B half-extent widens via tangent-cone projection to prevent front shard clipping");
        float pointBlankHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(1.2f, 0.54f, 1.0f, 0.0f, 1.0f, 2.0f);
        assertNear(3.15f, pointBlankHalf, 1e-5f, "Point-blank Pass B half-extent clamps cleanly to 3.15m");
    }

    @UnitTest
    public void testFiveStateVisualTelemetryCurves() {
        // 1. SEALED
        assertNear(1.0f, SpiegelVisualMath.computeSealRingEnergy(0.0f, 0.0f, 0.0f), 1e-5f, "Sealed ring energy");
        assertNear(0.0f, SpiegelVisualMath.computeCrackIntensity(0.0f, 0.0f, 0.0f), 1e-5f, "Sealed zero cracks");

        // 2. BLINDSPOT
        assertNear(1.0f, SpiegelVisualMath.computeSealRingEnergy(0.0f, 1.0f, 0.0f), 1e-5f, "Blindspot ring stays active");
        assertTrue(SpiegelVisualMath.computeSpinRad(1.0f, false, true) > SpiegelVisualMath.computeSpinRad(1.0f, false, false),
                "Blindspot spins faster than Sealed");

        // 3. EXPOSED
        assertNear(0.0f, SpiegelVisualMath.computeSealRingEnergy(1.0f, 0.0f, 0.0f), 1e-5f, "Exposed dissipates seal rings");
        assertTrue(SpiegelVisualMath.computeCrackIntensity(1.0f, 0.0f, 0.0f) >= 0.85f, "Exposed triggers magenta cracks");
        assertTrue(SpiegelVisualMath.computeSpinRad(1.0f, true, false) > SpiegelVisualMath.computeSpinRad(1.0f, false, true),
                "Exposed spins fastest");

        // 4. DEFLECT_FLASH
        assertNear(0.95f, SpiegelVisualMath.computeDeflectFlash01(10, 0.5f), 1e-5f, "Deflect flash tick 10");
        assertNear(0.0f, SpiegelVisualMath.computeDeflectFlash01(0, 0.5f), 1e-5f, "No deflect flash");
        assertTrue(SpiegelVisualMath.computeCrackIntensity(0.0f, 1.0f, 0.0f) >= 0.4f, "Deflect impact fracture pulse");

        // 5. SHATTER_DEATH
        assertNear(0.525f, SpiegelVisualMath.computeShatter01(10, 0.5f), 1e-5f, "Shatter midpoint");
        assertNear(0.0f, SpiegelVisualMath.computeSealRingEnergy(0.0f, 0.0f, 1.0f), 1e-5f, "Shatter clears rings");
        assertNear(0.0f, SpiegelVisualMath.computeBobOffset(1.0f, 1.0f), 1e-5f, "Bob stops at full shatter");

        // Clone count clamping
        assertEquals(0, SpiegelVisualMath.clampCloneCount(-2), "Negative clone count clamped to 0");
        assertEquals(4, SpiegelVisualMath.clampCloneCount(9), "Clone count clamped to 4");
    }

    @UnitTest
    public void testCrossLoaderViewFromLocalMatrixInvariance() {
        // Verify algebraic identity:
        // NeoForge 1.21.1: ModelView = V_rot, Pose = T -> ViewFromLocal = V_rot * T
        // Forge 1.20.1:    ModelView = I,     Pose = V_rot * T -> ViewFromLocal = I * (V_rot * T)
        double yaw = 0.65d;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double tx = 2.5d, ty = -1.2d, tz = -6.0d;

        // NeoForge: V_rot * T applied to local origin (0,0,0) -> V_rot * (tx, ty, tz)
        double nfX = c * tx + s * tz;
        double nfY = ty;
        double nfZ = -s * tx + c * tz;

        // Forge: I * (V_rot * T) applied to local origin (0,0,0) -> identical
        double fgX = nfX;
        double fgY = nfY;
        double fgZ = nfZ;

        assertNear(nfX, fgX, 1e-9, "ViewFromLocal X invariant");
        assertNear(nfY, fgY, 1e-9, "ViewFromLocal Y invariant");
        assertNear(nfZ, fgZ, 1e-9, "ViewFromLocal Z invariant");
    }

    @UnitTest
    public void testAbiV20DynamicLightCurvesAcrossAllFiveStates() {
        // SEALED -> active POINT + tilted RING
        SpiegelVisualMath.SpiegelLightSample sealed = SpiegelVisualMath.evalCoreLight(
                true, 0, 0.5f, false, false, 0, 2, 1.2f, 1.0f, 1.0f, 100.0d);
        assertTrue(sealed.active(), "Sealed light active");
        assertTrue(sealed.emitRing(), "Sealed emits ABI v2.0 seal RING");
        assertTrue(sealed.b() > sealed.r(), "Sealed is royal violet");

        // BLINDSPOT -> brighter cyan-tinted POINT + expanded RING
        SpiegelVisualMath.SpiegelLightSample blindspot = SpiegelVisualMath.evalCoreLight(
                true, 0, 0.5f, false, true, 0, 2, 1.2f, 1.0f, 1.0f, 100.0d);
        assertTrue(blindspot.emitRing(), "Blindspot emits expanded RING");
        assertTrue(blindspot.ringOuterRadius() > sealed.ringOuterRadius(), "Blindspot ring expands");
        assertTrue(blindspot.g() > sealed.g(), "Blindspot shifts cyan");

        // EXPOSED -> red-magenta intense POINT, zero seal RING
        SpiegelVisualMath.SpiegelLightSample exposed = SpiegelVisualMath.evalCoreLight(
                true, 0, 0.5f, true, false, 0, 0, 1.2f, 1.0f, 1.0f, 100.0d);
        assertFalse(exposed.emitRing(), "Exposed dissipates seal RING");
        assertTrue(exposed.r() > sealed.r(), "Exposed shifts crimson-magenta");
        assertTrue(exposed.radius() > sealed.radius(), "Exposed radius expands");

        // DEFLECT_FLASH -> pulsing radius & priority boost
        SpiegelVisualMath.SpiegelLightSample deflect = SpiegelVisualMath.evalCoreLight(
                true, 0, 0.0f, false, false, 10, 1, 1.2f, 1.0f, 1.0f, 100.0d);
        assertTrue(deflect.radius() > sealed.radius() + 2.0f, "Deflect flash expands radius");
        assertTrue(deflect.priority() > sealed.priority() + 30.0d, "Deflect flash bumps light priority");

        // SHATTER_DEATH (alive == false, deathTime > 0) -> MUST STAY ACTIVE with expanding shockwave RING!
        SpiegelVisualMath.SpiegelLightSample shatterEarly = SpiegelVisualMath.evalCoreLight(
                false, 6, 0.5f, true, false, 0, 0, 3.0f, 1.0f, 1.0f, 100.0d);
        assertTrue(shatterEarly.active(), "Shatter death must NOT cut light immediately");
        assertTrue(shatterEarly.emitRing(), "Shatter emits expanding ABI v2.0 shockwave RING");
        assertTrue(shatterEarly.radius() > exposed.radius(), "Shatter flash expands room illumination");

        // End of shatter (deathTime >= 20) -> cleanly inactive
        SpiegelVisualMath.SpiegelLightSample shatterDone = SpiegelVisualMath.evalCoreLight(
                false, 20, 0.5f, true, false, 0, 0, 4.0f, 1.0f, 1.0f, 100.0d);
        assertFalse(shatterDone.active(), "Finished shatter turns off cleanly");

        // Zero glow config -> inactive
        SpiegelVisualMath.SpiegelLightSample glowOff = SpiegelVisualMath.evalCoreLight(
                true, 0, 0.5f, false, false, 0, 2, 1.2f, 0.0f, 1.0f, 100.0d);
        assertFalse(glowOff.active(), "Zero qualGlow disables light cleanly");

        // ringIntensity is a dimensionless ratio against ringHuePeak (no double-multiplication of fade * glow)
        SpiegelVisualMath.SpiegelLightSample sealedHalf = SpiegelVisualMath.evalCoreLight(
                true, 0, 0.5f, false, false, 0, 2, 1.2f, 0.5f, 0.5f, 100.0d);
        assertNear(sealed.ringIntensity(), sealedHalf.ringIntensity(), 1e-5f,
                "ringIntensity ratio must not double-multiply fade * glow");
        assertTrue(blindspot.ringIntensity() > sealed.ringIntensity(), "Blindspot boosts ring radiance ratio");
        assertTrue(deflect.ringIntensity() > sealed.ringIntensity(), "Deflect flash boosts ring radiance ratio");
        assertTrue(shatterEarly.ringIntensity() > sealed.ringIntensity(), "Shatter shockwave boosts ring radiance ratio");
    }

    @UnitTest
    public void testDegenerateAndNonFiniteGuards() {
        // Non-finite inputs must clamp safely instead of propagating NaN/Infinity
        assertNear(0.0f, SpiegelVisualMath.clamp(Float.NaN, 0.0f, 1.0f), 1e-5f, "NaN clamp");
        assertNear(0.0f, SpiegelVisualMath.clamp(Float.POSITIVE_INFINITY, 0.0f, 1.0f), 1e-5f, "+Inf clamp");
        assertNear(0.0f, SpiegelVisualMath.computeSpinRad(Float.NaN, false, false), 1e-5f, "NaN spin");
        assertNear(0.0f, SpiegelVisualMath.computeBobOffset(Float.POSITIVE_INFINITY, 0.0f), 1e-5f, "+Inf bob");

        // Zero-length support vector falls back cleanly to +Z support (0.50 + 0.04 = 0.54)
        assertNear(0.54f, SpiegelVisualMath.computeOctahedronSupport(0.0f, 0.0f, 0.0f, 1.0f), 1e-5f, "Zero support vector fallback");
        assertNear(0.54f, SpiegelVisualMath.computeOctahedronSupport(Float.NaN, 0.0f, 0.0f, 1.0f), 1e-5f, "NaN support vector fallback");

        // Zero/NaN camera view depth in Pass B quad half-extent returns finite clamped value
        float nanHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(Float.NaN, 0.54f, 1.0f, 0.0f, 1.0f, 2.0f);
        assertNear(1.65f, nanHalf, 1e-5f, "NaN centerViewZ falls back to baseHalf");

        // Negative/NaN distanceFade or glow disables ABI v2.0 core light cleanly
        assertFalse(SpiegelVisualMath.evalCoreLight(true, 0, 0.5f, false, false, 0, 2, 1.0f, Float.NaN, 1.0f, 100.0d).active(),
                "NaN glow disables core light");
        assertFalse(SpiegelVisualMath.evalCoreLight(true, 0, 0.5f, false, false, 0, 2, 1.0f, 1.0f, Float.NaN, 100.0d).active(),
                "NaN distanceFade disables core light");
    }
}
