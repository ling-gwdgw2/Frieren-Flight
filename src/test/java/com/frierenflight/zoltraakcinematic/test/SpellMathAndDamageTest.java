// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.event.DefenseBarrierInterceptor;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import net.minecraft.world.phys.Vec3;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Gargantua spin/falloff/age math, Explosion radial falloff,
 * Zoltraak beam fade-out curve, and ZoltraakDamage thread-local invariants (L1, L2, L3, M3, M4).
 */
public final class SpellMathAndDamageTest {

    @UnitTest
    public void gargantuaSpinAxisNeverProducesNaNOnDegenerateCeilingAim() {
        Vec3 eye = new Vec3(10.0, 64.0, -5.0);

        // L3 regression lock: aiming straight up at a 2.5m ceiling produces target == eye
        Vec3 axisZeroDelta = SpellMath.computeGargantuaSpinAxis(eye, new Vec3(0.0, 1.0, 0.0), eye);
        assertFinite(axisZeroDelta, "Zero-delta ceiling aim spin axis must be finite");
        assertNear(1.0, axisZeroDelta.length(), 1.0e-5, "Zero-delta spin axis must be normalized");

        Vec3 axisStraightUp = SpellMath.computeGargantuaSpinAxis(eye, new Vec3(0.0, 1.0, 0.0), eye.add(0.0, 20.0, 0.0));
        assertFinite(axisStraightUp, "Straight-up spin axis must be finite");
        assertNear(1.0, axisStraightUp.length(), 1.0e-5, "Straight-up spin axis must be normalized");

        Vec3 axisStraightDown = SpellMath.computeGargantuaSpinAxis(eye, new Vec3(0.0, -1.0, 0.0), eye.add(0.0, -20.0, 0.0));
        assertFinite(axisStraightDown, "Straight-down spin axis must be finite");
        assertNear(1.0, axisStraightDown.length(), 1.0e-5, "Straight-down spin axis must be normalized");

        Vec3 axisZeroLook = SpellMath.computeGargantuaSpinAxis(eye, Vec3.ZERO, eye);
        assertFinite(axisZeroLook, "Zero-look fallback spin axis must be finite");
        assertNear(1.0, axisZeroLook.length(), 1.0e-5, "Zero-look fallback spin axis must be normalized");

        Vec3 axisHorizontal = SpellMath.computeGargantuaSpinAxis(eye, new Vec3(0.0, 0.0, 1.0), eye.add(0.0, 0.0, 44.0));
        assertFinite(axisHorizontal, "Horizontal spin axis must be finite");
        assertNear(1.0, axisHorizontal.length(), 1.0e-5, "Horizontal spin axis must be normalized");
        assertNear(8.0, Math.toDegrees(Math.acos(axisHorizontal.y)), 0.05,
                "Horizontal aim must yield fixed 8.0 deg tilt from vertical");

        // Pitch invariance lock: steep downward dive or upward sky aim still keeps exact 8.0 deg horizon-level tilt
        Vec3 axisSteepDown = SpellMath.computeGargantuaSpinAxis(eye, new Vec3(0.0, -0.866, 0.5), eye.add(0.0, -35.0, 20.0));
        Vec3 axisSteepUp = SpellMath.computeGargantuaSpinAxis(eye, new Vec3(0.0, 0.866, 0.5), eye.add(0.0, 35.0, 20.0));
        assertNear(8.0, Math.toDegrees(Math.acos(axisSteepDown.y)), 0.05,
                "Steep downward dive must keep exact 8.0 deg horizon-level tilt");
        assertNear(8.0, Math.toDegrees(Math.acos(axisSteepUp.y)), 0.05,
                "Steep upward aim must keep exact 8.0 deg horizon-level tilt");
        assertNear(axisHorizontal.x, axisSteepDown.x, 1.0e-5, "Same horizontal azimuth must produce identical X axis tilt");
        assertNear(axisHorizontal.z, axisSteepUp.z, 1.0e-5, "Same horizontal azimuth must produce identical Z axis tilt");
    }

    @UnitTest
    public void gargantuaPullProximityClampsWithinUnitInterval() {
        // M3 regression lock: proximity must never go negative if distance exceeds pullRadius
        assertNear(1.0, SpellMath.computeGargantuaPullProximity(0.0, 100.0), 1.0e-6, "Center proximity is 1.0");
        assertNear(0.5, SpellMath.computeGargantuaPullProximity(50.0, 100.0), 1.0e-6, "Mid-radius proximity is 0.5");
        assertNear(0.0, SpellMath.computeGargantuaPullProximity(100.0, 100.0), 1.0e-6, "Edge proximity is 0.0");
        assertNear(0.0, SpellMath.computeGargantuaPullProximity(150.0, 10.0), 1.0e-6, "Beyond pullRadius clamps to 0.0");
    }

    @UnitTest
    public void gargantuaBlastFalloffEnforcesSphericalCutoff() {
        // M3 regression lock: AABB corner at 1.732 * radius must take 0 damage
        assertNear(1.0f, SpellMath.computeGargantuaBlastFalloff(0.0, 32.0), 1.0e-5f, "Epicenter falloff is 1.0");
        assertNear(0.5f, SpellMath.computeGargantuaBlastFalloff(16.0, 32.0), 1.0e-5f, "Half-radius falloff is 0.5");
        assertNear(0.25f, SpellMath.computeGargantuaBlastFalloff(32.0, 32.0), 1.0e-5f, "Boundary falloff floors at 0.25");
        assertNear(0.0f, SpellMath.computeGargantuaBlastFalloff(32.01, 32.0), 1.0e-5f, "Outside blastRadius must return 0.0");
        assertNear(0.0f, SpellMath.computeGargantuaBlastFalloff(55.4, 32.0), 1.0e-5f, "AABB corner must return 0.0");
    }

    @UnitTest
    public void gargantuaVisualAgePreservesLateTrackerSync() {
        // M4 regression lock: client joining 200 ticks late (tickCount=3) should see synced age ~200, not reset to 3
        float lateAge = SpellMath.resolveGargantuaVisualAge(1200L, 1000L, 3, 280, 0.5f);
        assertNear(200.5f, lateAge, 1.0e-4f, "Late-tracking client must keep synced startGameTick age");

        // Negative age or impossibly stale age (> maxLifetime + 100) falls back to tickCount
        float negativeAge = SpellMath.resolveGargantuaVisualAge(990L, 1000L, 5, 280, 0.25f);
        assertNear(5.25f, negativeAge, 1.0e-4f, "Negative synced age must fall back to local tickCount");

        float staleAge = SpellMath.resolveGargantuaVisualAge(2000L, 1000L, 12, 280, 0.0f);
        assertNear(12.0f, staleAge, 1.0e-4f, "Stale age (> maxLifetime + 100) must fall back to local tickCount");
    }

    @UnitTest
    public void explosionBlastAndRadialDamageMonotonicallyDecayAndCutOffAtReach() {
        assertNear(1200.0f, SpellMath.computeExplosionBlastDamage(600.0f, 1.0), 1.0e-3f, "Base blast damage at power 600");
        assertNear(2400.0f, SpellMath.computeExplosionBlastDamage(600.0f, 2.0), 1.0e-3f, "Scaled blast damage at 2x");

        float atCenter = SpellMath.computeExplosionRadialDamage(1200.0f, 0.0, 25.3);
        float atMid = SpellMath.computeExplosionRadialDamage(1200.0f, 12.65, 25.3);
        float atEdge = SpellMath.computeExplosionRadialDamage(1200.0f, 25.3, 25.3);
        float outside = SpellMath.computeExplosionRadialDamage(1200.0f, 25.31, 25.3);

        assertNear(1200.0f, atCenter, 1.0e-3f, "Center damage equals baseDamage");
        assertTrue(atMid > atEdge && atMid < atCenter, "Mid-range damage must fall strictly between center and edge");
        assertNear(1200.0f * 0.32f, atEdge, 1.0e-2f, "Edge damage equals 32% of baseDamage");
        assertNear(0.0f, outside, 1.0e-5f, "Damage outside reach must be 0.0");
    }

    @UnitTest
    public void beamLargeLifetimeCoversFullFadeOutCurve() {
        // L2 regression lock: LARGE beam fades out over ticks 100..126; maxLifetime must be 126 (not 110)
        assertEquals(126, SpellMath.beamMaxLifetimeForMode(ZoltraakMode.LARGE),
                "LARGE mode lifetime must reach 126 ticks");
        assertEquals(46, SpellMath.beamMaxLifetimeForMode(ZoltraakMode.SINGLE),
                "SINGLE mode lifetime remains 46 ticks");

        assertNear(0.0f, SpellMath.computeBeamVisualAge(ZoltraakMode.LARGE, 0.0f), 1.0e-4f, "Start age");
        assertNear(14.0f, SpellMath.computeBeamVisualAge(ZoltraakMode.LARGE, 20.0f), 1.0e-4f, "Charge end");
        assertNear(23.0f, SpellMath.computeBeamVisualAge(ZoltraakMode.LARGE, 100.0f), 1.0e-4f, "Pulse end");
        float atOldDiscard = SpellMath.computeBeamVisualAge(ZoltraakMode.LARGE, 110.0f);
        assertTrue(atOldDiscard > 23.0f && atOldDiscard < 40.0f, "Fade-out is mid-way at old tick 110");
        assertNear(46.0f, SpellMath.computeBeamVisualAge(ZoltraakMode.LARGE, 126.0f), 1.0e-4f, "Fade-out completes at 126");
    }

    @UnitTest
    public void zoltraakModeMetadataAndSafeBoundsFallback() {
        assertEquals(ZoltraakMode.SINGLE, ZoltraakMode.from(0), "Ordinal 0 -> SINGLE");
        assertEquals(ZoltraakMode.RAPID, ZoltraakMode.from(1), "Ordinal 1 -> RAPID");
        assertEquals(ZoltraakMode.LARGE, ZoltraakMode.from(2), "Ordinal 2 -> LARGE");
        assertEquals(ZoltraakMode.SINGLE, ZoltraakMode.from(-1), "Negative ordinal falls back to SINGLE");
        assertEquals(ZoltraakMode.SINGLE, ZoltraakMode.from(99), "Out-of-range ordinal falls back to SINGLE");
        assertEquals("large", ZoltraakMode.LARGE.id(), "Mode ID is lowercase");
    }

    @UnitTest
    public void zoltraakDamageBypassBarrierNestedAndExceptionSafe() {
        assertFalse(ZoltraakDamage.isBypassingBarriers(), "Default bypass flag is false");

        ZoltraakDamage.runBypassingBarriers(() -> {
            assertTrue(ZoltraakDamage.isBypassingBarriers(), "Outer scope sets bypass=true");
            try {
                ZoltraakDamage.runBypassingBarriers(() -> {
                    assertTrue(ZoltraakDamage.isBypassingBarriers(), "Inner scope keeps bypass=true");
                    throw new IllegalStateException("simulated failure");
                });
                fail("Inner exception should propagate");
            } catch (IllegalStateException expected) {
                assertTrue(ZoltraakDamage.isBypassingBarriers(), "Outer scope must stay true after inner exception");
            }
        });

        assertFalse(ZoltraakDamage.isBypassingBarriers(), "Bypass flag must restore to false after exit");
        assertNull(ZoltraakDamage.resolveLivingTarget(null), "Null entity resolves to null");
        assertTrue(ZoltraakDamage.isPreferredPart(null, null), "Null existing accepts candidate");
    }

    @UnitTest
    public void barrageFormationIsWideNonOverlappingAndAboveGround() {
        assertEquals(24, SpellMath.BARRAGE_CIRCLE_OFFSETS.length, "Barrage offset array must have 24 circles");
        assertEquals(24, SpellMath.BARRAGE_CIRCLE_SCALES.length, "Barrage scale array must have 24 entries");
        assertEquals(24, SpellMath.BARRAGE_BLOOM_START_TICKS.length, "Barrage bloom array must have 24 entries");

        double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minRimGap2D = Double.POSITIVE_INFINITY;

        for (int i = 0; i < SpellMath.BARRAGE_CIRCLE_COUNT; i++) {
            Vec3 a = SpellMath.BARRAGE_CIRCLE_OFFSETS[i];
            minX = Math.min(minX, a.x);
            maxX = Math.max(maxX, a.x);
            minY = Math.min(minY, a.y);
            for (int j = i + 1; j < SpellMath.BARRAGE_CIRCLE_COUNT; j++) {
                Vec3 b = SpellMath.BARRAGE_CIRCLE_OFFSETS[j];
                double dist2D = Math.hypot(a.x - b.x, a.y - b.y);
                double rimGap = dist2D - (SpellMath.BARRAGE_CIRCLE_SCALES[i] + SpellMath.BARRAGE_CIRCLE_SCALES[j]);
                minRimGap2D = Math.min(minRimGap2D, rimGap);
            }
        }

        assertTrue((maxX - minX) >= 13.5, "Barrage array must span wide (>= 13.5m), got " + (maxX - minX));
        assertTrue(minY >= -0.25, "Lowest barrage circle must stay cleanly above ground (Y >= -0.25), got " + minY);
        assertTrue(minRimGap2D >= 0.55, "Every pair of circles must have >= 0.55m rim gap, got " + minRimGap2D);
    }

    @UnitTest
    public void barrageSequentialScheduleStaggersFiringAndSyncsWithBloom() {
        int cycleTicks = 14;
        int totalInCycle = 0;
        boolean[] seenWave0 = new boolean[SpellMath.BARRAGE_CIRCLE_COUNT];
        boolean[] seenWave1 = new boolean[SpellMath.BARRAGE_CIRCLE_COUNT];

        for (int step = 0; step < cycleTicks; step++) {
            int prev = SpellMath.barrageScheduledShotsBefore(step, cycleTicks);
            int curr = SpellMath.barrageScheduledShotsBefore(step + 1, cycleTicks);
            int shots = curr - prev;
            assertEquals(shots, SpellMath.barrageShotCountForStep(step, cycleTicks), "Shot count helper must match delta");
            assertTrue(shots >= 1 && shots <= 3, "Sequential rapid-fire must fire 1-3 bolts per tick, not all 24 at once");
            totalInCycle += shots;

            int elapsedTick = SpellMath.BARRAGE_INITIAL_DELAY + step;
            for (int shotNum = prev; shotNum < curr; shotNum++) {
                int circleIdx = SpellMath.barrageCircleIndexForShot(shotNum);
                assertTrue(circleIdx >= 0 && circleIdx < SpellMath.BARRAGE_CIRCLE_COUNT, "Circle index in bounds");
                assertFalse(seenWave0[circleIdx], "Wave 0 must visit every circle exactly once: dup " + circleIdx);
                seenWave0[circleIdx] = true;

                // Each circle on Wave 0 must be fully open before its turn to fire
                float bloomAtFire = SpellMath.barrageCircleBloomProgress((float) elapsedTick, circleIdx);
                assertNear(1.0f, bloomAtFire, 1.0e-5f,
                        "Circle " + circleIdx + " must finish blooming before firing at tick " + elapsedTick);
            }
        }
        assertEquals(SpellMath.BARRAGE_CIRCLE_COUNT, totalInCycle, "One 14-tick cycle must fire exactly 24 sequential bolts");

        // Wave 1 (sustained rapid-fire) must also visit all 24 distinct circles in alternating cross-wing order
        for (int s = SpellMath.BARRAGE_CIRCLE_COUNT; s < SpellMath.BARRAGE_CIRCLE_COUNT * 2; s++) {
            int idx = SpellMath.barrageCircleIndexForShot(s);
            assertFalse(seenWave1[idx], "Wave 1 must visit every circle exactly once: dup " + idx);
            seenWave1[idx] = true;
        }
        assertNear(0.72f, SpellMath.barrageCircleFanScale(0.0f), 1.0e-5f, "Fan scale starts at 0.72");
        assertNear(1.00f, SpellMath.barrageCircleFanScale(1.0f), 1.0e-5f, "Fan scale finishes at 1.00");

        // Pitch-aware 3D halo basis: airborne dives tilt strongly, grounded downward aim protects floor clearance
        assertNear(48.0f, SpellMath.computeBarragePitchDegrees(80.0f, true), 1.0e-4f, "Airborne dive pitch follows 60%");
        assertNear(-48.0f, SpellMath.computeBarragePitchDegrees(-90.0f, true), 1.0e-4f, "Airborne upward pitch clamps at -48");
        assertNear(16.0f, SpellMath.computeBarragePitchDegrees(85.0f, false), 1.0e-4f, "Grounded downward pitch caps at +16 deg");
        assertNear(-45.0f, SpellMath.computeBarragePitchDegrees(-90.0f, false), 1.0e-4f, "Grounded upward pitch caps at -45 deg");

        // Qual Boss 1.15x colossal formation scale preserves exact direction and scales offsets proportionally
        Vec3 eye = new Vec3(0.0, 64.0, 0.0);
        Vec3 pPlayer = SpellMath.computeBarrageCircleWorldPos(eye, 0.0f, 0.0f, false, 14, 1.0f, 1.0f);
        Vec3 pQual = SpellMath.computeBarrageCircleWorldPos(eye, 0.0f, 0.0f, false, 14, 1.0f, 1.15f);
        assertNear(pPlayer.subtract(eye).length() * 1.15, pQual.subtract(eye).length(), 1.0e-4, "Qual 1.15x scale");

        // Airborne downward pitch tilts crown forward (+Z) over the caster toward ground target
        Vec3 crownFlat = SpellMath.computeBarrageCircleWorldPos(eye, 0.0f, 0.0f, true, 13, 1.0f, 1.0f);
        Vec3 crownDive = SpellMath.computeBarrageCircleWorldPos(eye, 0.0f, 60.0f, true, 13, 1.0f, 1.0f);
        assertTrue(crownDive.z > crownFlat.z + 2.0, "Airborne dive must tilt upper crown forward (+Z)");
    }

    @UnitTest
    public void animeMotionCurvesMatchMadhouseFourPhaseTimings() {
        // Fair PvP / Boss-reaction 0.90s (18 ticks) default charge with auto-extending lifetime up to 30 ticks
        assertEquals(18, ZoltraakMode.SINGLE.charge, "SINGLE default charge must be 18 ticks (0.90s)");
        assertNear(14.0f, SpellMath.computeBeamVisualAge(ZoltraakMode.SINGLE, 18.0f, 18), 1.0e-4f, "Charge finishes at visual age 14");
        assertNear(14.0f, SpellMath.computeBeamVisualAge(ZoltraakMode.SINGLE, 9.0f, 9), 1.0e-4f, "Custom 9-tick config charge also maps cleanly to 14");
        assertEquals(46, SpellMath.beamMaxLifetimeForMode(ZoltraakMode.SINGLE, 18), "Default 18t charge fits 46t lifetime");
        assertEquals(58, SpellMath.beamMaxLifetimeForMode(ZoltraakMode.SINGLE, 30), "Extended 30t config charge extends lifetime to 58t");

        // Phase 1 Snap-In: ALWAYS fixed 0.20s (4.0 real ticks) regardless of chargeTicks!
        assertNear(0.0f, SpellMath.animeCircleSnapScale(0.0f, 18.0f), 1.0e-5f, "Scale starts at 0%");
        assertNear(1.10f, SpellMath.animeCircleSnapScale(2.3f, 18.0f), 1.0e-4f, "Scale overshoots to 110% at ~frame 3 (2.3t)");
        assertNear(1.00f, SpellMath.animeCircleSnapScale(4.0f, 18.0f), 1.0e-4f, "Scale settles back to 100% by 0.20s (4.0t)");
        assertNear(1.00f, SpellMath.animeCircleSnapScale(8.0f, 18.0f), 1.0e-4f, "Circle holds 100% visibility during early Anticipation");
        float rotFirst4Frames = SpellMath.animeCircleSnapRotation(3.3f) - SpellMath.animeCircleSnapRotation(0.0f);
        float rotHold5Ticks = SpellMath.animeCircleSnapRotation(12.0f) - SpellMath.animeCircleSnapRotation(7.0f);
        assertTrue(rotFirst4Frames > rotHold5Ticks * 5.0f, "Snap-In counter-spin must brake sharply after first 4 frames");

        // Phase 2 Anticipation & Hold: final 7 ticks (0.35s) compress 100% -> 95% + rising micro-shake dropping to 0 on fire
        assertNear(0.95f, SpellMath.animeCircleSnapScale(17.999f, 18.0f), 1.0e-3f, "Circle compresses to 95% right before fire");
        assertNear(0.0f, SpellMath.animeAnticipationTremor(6.0f, 18.0f), 1.0e-5f, "No tremor during early hold");
        assertTrue(SpellMath.animeAnticipationTremor(17.5f, 18.0f) > 0.80f, "Tremor peaks right before discharge");
        assertNear(0.0f, SpellMath.animeAnticipationTremor(18.0f, 18.0f), 1.0e-5f, "Tremor stops immediately upon fire");

        // Phase 3 Smear Launch + Majestic Full-Power Hold (0..10.0t = 0.50s full beam!)
        assertNear(1.50f, SpellMath.animeBeamWidthScale(0.0f), 1.0e-4f, "Beam erupts at 150% Smear thickness on Frame 1");
        assertNear(1.00f, SpellMath.animeBeamWidthScale(2.5f), 1.0e-4f, "Beam locks to 100% for full-power sustain hold");
        assertNear(1.00f, SpellMath.animeBeamWidthScale(9.9f), 1.0e-4f, "Beam holds full 100% presence through 0.50s");
        assertNear(1.00f, SpellMath.animeBeamEnergy(9.9f), 1.0e-4f, "Beam keeps 100% brightness through full-power hold");

        // Phase 4 Exponential Ease-Out Pinch (10.0..20.3t) & +6.5t (~8 frames) Residual Circle Glow after beam vanishes
        float dropEarly = SpellMath.animeBeamWidthScale(10.0f) - SpellMath.animeBeamWidthScale(12.0f);
        float dropLate = SpellMath.animeBeamWidthScale(14.0f) - SpellMath.animeBeamWidthScale(16.0f);
        assertTrue(dropEarly > dropLate * 2.5f, "Exponential Ease-Out pinch must drop much faster initially than at the tail");
        assertNear(0.0f, SpellMath.animeBeamWidthScale(20.3f), 1.0e-5f, "Beam width vanishes at shot=20.3");
        assertNear(0.0f, SpellMath.animeBeamEnergy(20.3f), 1.0e-5f, "Beam energy vanishes at shot=20.3");
        assertTrue(SpellMath.animeResidualCircleAlpha(38.3f, 20.3f) > 0.85f, "Residual circle must remain clearly visible when beam vanishes");
        assertNear(0.0f, SpellMath.animeResidualCircleAlpha(45.0f, 27.0f), 1.0e-5f, "Residual circle finishes fading ~6.5 ticks after beam vanishes");

        // Fern Barrage 2-3 frame compressed overshoot pop-in
        assertNear(1.12f, SpellMath.barrageCircleSnapScale(0.55f, false), 1.0e-4f, "Barrage circle overshoots to 112% on open");
        assertNear(1.00f, SpellMath.barrageCircleSnapScale(1.00f, false), 1.0e-4f, "Barrage circle settles at 100%");
    }

    @UnitTest
    public void explosionCraterSlicesPartitionAllColumnsExactlyOnce() {
        int[][] ranges = new int[][]{
                {10, 10},       // single column
                {10, 12},       // narrower than 4 slices
                {-16, 16},      // default radius ~22 crater (33 cols)
                {-35, 35}       // max radius 48 crater (71 cols)
        };
        for (int[] r : ranges) {
            int minX = r[0];
            int maxX = r[1];
            int totalCols = maxX - minX + 1;
            boolean[] covered = new boolean[totalCols];
            int prevEnd = minX - 1;
            int coveredCount = 0;

            for (int s = 0; s < 4; s++) {
                int[] b = SpellMath.computeCraterSliceBounds(minX, maxX, s, 4);
                if (b[0] <= b[1]) {
                    assertEquals(prevEnd + 1, b[0], "Slices must be contiguous without gaps/overlap");
                    for (int x = b[0]; x <= b[1]; x++) {
                        int idx = x - minX;
                        assertFalse(covered[idx], "Duplicate column covered: " + x);
                        covered[idx] = true;
                        coveredCount++;
                    }
                    prevEnd = b[1];
                }
            }
            assertEquals(totalCols, coveredCount, "All columns must be carved across 4 slices for [" + minX + ".." + maxX + "]");
        }
        int[] invalid = SpellMath.computeCraterSliceBounds(5, 3, 0, 4);
        assertTrue(invalid[0] > invalid[1], "Inverted range must yield empty slice");
    }

    @UnitTest
    public void gargantuaAdaptiveHdrScaleMatchesQualityPresets() {
        assertNear(1.00f, SpellMath.computeGargantuaHdrScale(32), 1.0e-5f, "LOW (32 -> 72 steps) stays 1.00x native full-res (no Moire)");
        assertNear(1.00f, SpellMath.computeGargantuaHdrScale(72), 1.0e-5f, "MEDIUM (72 -> 112 steps) stays 1.00x native full-res");
        assertNear(1.00f, SpellMath.computeGargantuaHdrScale(96), 1.0e-5f, "HIGH (96 -> 136 steps) stays 1.00x native full-res");
        assertNear(1.00f, SpellMath.computeGargantuaHdrScale(128), 1.0e-5f, "ULTRA (128 -> 168 steps) stays 1.00x native full-res");

        assertEquals(1536, SpellMath.computeScaledDimension(1920, 0.80f), "computeScaledDimension 0.80x helper check");
        assertEquals(864, SpellMath.computeScaledDimension(1080, 0.80f), "computeScaledDimension 0.80x height check");
        assertEquals(1920, SpellMath.computeScaledDimension(1920, 1.00f), "1080p native width");
        assertEquals(3840, SpellMath.computeScaledDimension(3840, 1.00f), "4K native width");
        assertEquals(64, SpellMath.computeScaledDimension(80, 0.50f), "Clamps small desktop window to min 64px");
        assertEquals(48, SpellMath.computeScaledDimension(48, 0.50f), "Tiny window below 64px returns native dim");
    }

    @UnitTest
    public void zoltraakBeamPenetrationCapsAtTwoToFourBlocks() {
        assertEquals(2, SpellMath.computeBeamMaxPenetrationBlocks(ZoltraakMode.SINGLE, 2),
                "Standard/Corrupted Zoltraak defaults to 2 solid blocks penetration");
        assertEquals(4, SpellMath.computeBeamMaxPenetrationBlocks(ZoltraakMode.LARGE, 2),
                "Great Zoltraak defaults to 4 solid blocks penetration (2x)");
        assertEquals(1, SpellMath.computeBeamMaxPenetrationBlocks(ZoltraakMode.SINGLE, 0),
                "Depth clamps to min 1 block");
        assertEquals(16, SpellMath.computeBeamMaxPenetrationBlocks(ZoltraakMode.LARGE, 99),
                "Depth clamps base to max 8 blocks (16 for LARGE)");
    }

    @UnitTest
    public void gargantuaOpeningRadiusHasExplosiveOvershootAndSettles() {
        assertNear(0.15f, SpellMath.computeGargantuaOpeningRadius(0.0f, 4.0f), 1.0e-5f, "Opening starts at 0.15 pinpoint");
        assertNear(0.56f, SpellMath.computeGargantuaOpeningRadius(0.18f, 4.0f), 1.0e-4f, "Compression phase reaches 14% smoothly");
        float peak = SpellMath.computeGargantuaOpeningRadius(0.68f, 4.0f);
        assertNear(4.32f, peak, 1.0e-4f, "Explosive overshoot peaks at 108% (4.32 r_g)");
        assertTrue(peak > 4.0f, "Peak radius must exceed resting target radius");
        assertNear(4.0f, SpellMath.computeGargantuaOpeningRadius(1.0f, 4.0f), 1.0e-5f, "Settles back to exact 100% target radius");
    }

    @UnitTest
    public void defenseBarrierInterceptorEnforcesMagicPrecedenceAndToggles() {
        // Both enabled -> intercepts melee, arrows, magic, and magic-projectiles
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, false, true, true), "Melee intercepted");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, false, true, true), "Arrow intercepted");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, true, true, true), "Magic intercepted");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, true, true, true), "Magic projectile intercepted");

        // blockArrows=false, blockMagic=true -> arrows pass, but magic (even if flagged projectile) stays blocked
        assertFalse(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, false, false, true), "Arrows bypass when blockArrows=false");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, true, false, true), "Magic takes precedence over arrow when blockMagic=true");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, true, false, true), "Direct magic still blocked");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, false, false, true), "Melee still blocked");

        // blockArrows=true, blockMagic=false -> all magic bypasses, arrows & melee stay blocked
        assertFalse(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, true, true, false), "Magic bypasses when blockMagic=false");
        assertFalse(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, true, true, false), "Magic projectile bypasses when blockMagic=false");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, false, true, false), "Physical arrows still blocked");
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, false, true, false), "Melee still blocked");

        // Both disabled -> only melee/non-projectile physical remains blocked
        assertTrue(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, false, false, false), "Melee still blocked when both toggles off");
        assertFalse(DefenseBarrierInterceptor.shouldInterceptDamageSource(true, false, false, false), "Arrow bypasses");
        assertFalse(DefenseBarrierInterceptor.shouldInterceptDamageSource(false, true, false, false), "Magic bypasses");
    }

    @UnitTest
    public void barrageAutoTargetCacheValidatesDimensionTtlRangeAndForwardCone() {
        double maxSq = 56.0 * 56.0;
        assertTrue(SpellMath.isBarrageAutoTargetCacheValid(true, 103L, 100L, true, 400.0, maxSq, 0.85),
                "Valid live forward target within 4-tick TTL must hit cache");
        assertTrue(SpellMath.isBarrageAutoTargetCacheValid(true, 100L, 100L, true, 0.25, maxSq, 0.20),
                "Boundary cone dot (0.20) and min distSq (0.25) must remain valid");
        assertFalse(SpellMath.isBarrageAutoTargetCacheValid(false, 101L, 100L, true, 400.0, maxSq, 0.90),
                "Different dimension must invalidate cache");
        assertFalse(SpellMath.isBarrageAutoTargetCacheValid(true, 101L, 100L, false, 400.0, maxSq, 0.90),
                "Dead target must invalidate cache");
        assertFalse(SpellMath.isBarrageAutoTargetCacheValid(true, 99L, 100L, true, 400.0, maxSq, 0.90),
                "Time rollback must invalidate cache");
        assertFalse(SpellMath.isBarrageAutoTargetCacheValid(true, 104L, 100L, true, 400.0, maxSq, 0.90),
                "Expired 4-tick TTL must invalidate cache");
        assertFalse(SpellMath.isBarrageAutoTargetCacheValid(true, 101L, 100L, true, maxSq + 1.0, maxSq, 0.90),
                "Out-of-range target must invalidate cache");
        assertFalse(SpellMath.isBarrageAutoTargetCacheValid(true, 101L, 100L, true, 400.0, maxSq, 0.19),
                "Target outside forward aim cone (< 0.20 dot) must invalidate cache on rapid mouse flick");
    }

    @UnitTest
    public void pvpDamageScalingHandlesNonPvpZeroNegativeNaNAndClamp() {
        assertNear(40.0f, SpellMath.applyPvpDamageScale(40.0f, false, 0.25d), 1.0e-5f,
                "Non-PvP damage must remain unscaled regardless of pvpMultiplier");
        assertNear(10.0f, SpellMath.applyPvpDamageScale(40.0f, true, 0.25d), 1.0e-5f,
                "PvP damage scales linearly by 0.25x");
        assertNear(40.0f, SpellMath.applyPvpDamageScale(40.0f, true, 1.0d), 1.0e-5f,
                "Default 1.0x pvpMultiplier leaves PvP damage unchanged");
        assertNear(0.0f, SpellMath.applyPvpDamageScale(40.0f, true, 0.0d), 1.0e-5f,
                "0.0x pvpMultiplier disables PvP spell damage");
        assertNear(0.0f, SpellMath.applyPvpDamageScale(40.0f, true, -2.0d), 1.0e-5f,
                "Negative pvpMultiplier clamps safely to 0");
        assertNear(0.0f, SpellMath.applyPvpDamageScale(40.0f, true, Double.NaN), 1.0e-5f,
                "NaN pvpMultiplier returns 0 safely");
        assertNear(0.0f, SpellMath.applyPvpDamageScale(Float.NaN, true, 1.0d), 1.0e-5f,
                "NaN input damage returns 0 safely");
        assertNear(200.0f, SpellMath.applyPvpDamageScale(40.0f, true, 99.0d), 1.0e-5f,
                "Extreme pvpMultiplier clamps at 5.0x");
    }

    @UnitTest
    public void dimensionBlacklistMatchesCaseInsensitivelyAndRejectsEmptyOrUnknown() {
        java.util.Set<String> blocked = java.util.Set.of("minecraft:the_nether", "twilightforest:twilight_forest");
        assertTrue(SpellMath.isDimensionBlocked("minecraft:the_nether", blocked), "Exact match blocked");
        assertTrue(SpellMath.isDimensionBlocked("  MINECRAFT:THE_NETHER ", blocked), "Case-insensitive trimmed match blocked");
        assertFalse(SpellMath.isDimensionBlocked("minecraft:overworld", blocked), "Unlisted dimension allowed");
        assertFalse(SpellMath.isDimensionBlocked("", blocked), "Blank dimension ignored");
        assertFalse(SpellMath.isDimensionBlocked(null, blocked), "Null dimension ignored");
        assertFalse(SpellMath.isDimensionBlocked("minecraft:the_nether", java.util.Set.of()), "Empty blacklist blocks nothing");
    }

    @UnitTest
    public void zoltraakImpactDurationAndGreatChargePinchFollowContract() {
        assertNear(26.0f, SpellMath.computeZoltraakImpactDuration(false), 1.0e-5f, "Standard/Black impact duration");
        assertNear(96.0f, SpellMath.computeZoltraakImpactDuration(true), 1.0e-5f, "Great Zoltraak impact duration");

        assertNear(0.0f, SpellMath.computeGreatZoltraakChargePinch(-1.0f), 1.0e-5f, "Negative age returns 0");
        assertNear(0.0f, SpellMath.computeGreatZoltraakChargePinch(0.0f), 1.0e-5f, "Age 0 returns 0");
        assertNear(0.0f, SpellMath.computeGreatZoltraakChargePinch(20.0f), 1.0e-5f, "Post-release returns 0");
        assertNear(0.0f, SpellMath.computeGreatZoltraakChargePinch(Float.NaN), 1.0e-5f, "NaN age returns 0");

        float midBuild = SpellMath.computeGreatZoltraakChargePinch(6.5f);
        float peakBuild = SpellMath.computeGreatZoltraakChargePinch(13.0f);
        float latePinch = SpellMath.computeGreatZoltraakChargePinch(19.5f);
        assertTrue(midBuild > 0.5f && midBuild < 1.0f, "Mid build swells smoothly");
        assertNear(1.0f, peakBuild, 1.0e-4f, "Peak charge swell reaches 1.0 at tick 13");
        assertTrue(latePinch > 0.25f && latePinch < 0.45f, "Pre-release squeeze compresses sharply near 0.28");
    }

    @UnitTest
    public void zoltraakMachCollarExpandsMonotonicallyAndHandlesEdgeInputs() {
        double[] out = new double[3];
        SpellMath.computeZoltraakMachCollar(0.0f, 1.0d, out);
        assertNear(0.0, out[0], 1.0e-6, "Inactive at progress 0");
        assertNear(0.0, out[2], 1.0e-6, "Alpha 0 at progress 0");

        SpellMath.computeZoltraakMachCollar(0.95f, 1.0d, out);
        assertNear(0.0, out[2], 1.0e-6, "Alpha 0 after 0.88 cutoff");

        SpellMath.computeZoltraakMachCollar(Float.NaN, 1.0d, out);
        assertNear(0.0, out[0], 1.0e-6, "NaN progress zeroed");

        SpellMath.computeZoltraakMachCollar(0.15f, 2.0d, out);
        double earlyR = out[0], earlyH = out[1], earlyA = out[2];
        SpellMath.computeZoltraakMachCollar(0.45f, 2.0d, out);
        double midR = out[0], midA = out[2];
        SpellMath.computeZoltraakMachCollar(0.80f, 2.0d, out);
        double lateR = out[0], lateA = out[2];

        assertTrue(earlyR > 0.0 && earlyH > 0.0 && earlyA > 0.5, "Early Mach collar active and visible");
        assertTrue(midR > earlyR && lateR > midR, "Mach collar expands monotonically outward");
        assertTrue(lateA > 0.0 && lateA < midA, "Mach collar fades smoothly toward end");

        assertNear(0.0, SpellMath.computeFirstPersonStaffOffsetScale(0.5), 1.0e-6, "Point-blank staff offset zero");
        assertNear(0.0, SpellMath.computeFirstPersonStaffOffsetScale(Double.NaN), 1.0e-6, "NaN reach staff offset zero");
        assertNear(0.5, SpellMath.computeFirstPersonStaffOffsetScale(2.7), 1.0e-5, "Mid-range smoothstep staff offset");
        assertNear(1.0, SpellMath.computeFirstPersonStaffOffsetScale(12.0), 1.0e-6, "Far-range full staff offset");
    }

    @UnitTest
    public void greatZoltraakBeamSpeedAndImpactDurationStaySyncedWithCutsceneAndLifetime() {
        assertNear(5.5, SpellMath.computeGreatZoltraakBeamSpeed(0.0), 1.0e-6, "Zero length uses 5.5 b/t floor");
        assertNear(5.5, SpellMath.computeGreatZoltraakBeamSpeed(-10.0), 1.0e-6, "Negative length uses 5.5 b/t floor");
        assertNear(5.5, SpellMath.computeGreatZoltraakBeamSpeed(Double.NaN), 1.0e-6, "NaN length uses 5.5 b/t floor");
        assertNear(5.5, SpellMath.computeGreatZoltraakBeamSpeed(60.0), 1.0e-6, "Mid-range 60m uses 5.5 b/t");

        double farSpeed200 = SpellMath.computeGreatZoltraakBeamSpeed(200.0);
        double farSpeed256 = SpellMath.computeGreatZoltraakBeamSpeed(256.0);
        assertNear(42.0, 20.0 + 200.0 / farSpeed200, 1.0e-4, "200m Great beam lands at t=42 (before Phase 3 cut at t=48)");
        assertNear(42.0, 20.0 + 256.0 / farSpeed256, 1.0e-4, "256m max-range Great beam lands at t=42 (before Phase 3 cut at t=48)");

        // Impact duration clamps to remaining entity lifetime (126t) so ZoltraakImpactFx never pops out mid-explosion
        assertNear(96.0f, SpellMath.computeGreatZoltraakImpactDuration(24.0f), 1.0e-5f, "Close impact keeps full 96t duration");
        assertNear(96.0f, SpellMath.computeGreatZoltraakImpactDuration(Float.NaN), 1.0e-5f, "NaN impactTime falls back to 96t");
        assertNear(84.0f, SpellMath.computeGreatZoltraakImpactDuration(42.0f), 1.0e-5f, "Far t=42 impact clamps cleanly to 84t (ends at t=126)");
        assertNear(56.0f, SpellMath.computeGreatZoltraakImpactDuration(70.0f), 1.0e-5f, "Late t=70 impact clamps cleanly to 56t");
        assertNear(12.0f, SpellMath.computeGreatZoltraakImpactDuration(122.0f), 1.0e-5f, "Extreme late impact preserves 12t minimum floor");
    }

    @UnitTest
    public void greatZoltraakBeamWidthAndEnergyFollow24fpsSmearHoldAndPinchContract() {
        // Pre-fire and invalid release values must strictly return 0 (prevents t=10..20 pancake slab leak)
        assertNear(0.0f, SpellMath.animeGreatBeamWidthScale(-10.0f), 1.0e-6f, "Pre-fire width strictly 0");
        assertNear(0.0f, SpellMath.animeGreatBeamWidthScale(-0.01f), 1.0e-6f, "Just-before-fire width strictly 0");
        assertNear(0.0f, SpellMath.animeGreatBeamWidthScale(Float.NaN), 1.0e-6f, "NaN width strictly 0");
        assertNear(0.0f, SpellMath.animeGreatBeamEnergy(-1.0f), 1.0e-6f, "Pre-fire energy strictly 0");

        // Smear Launch (0..4t): 135% peak snapping down to 100%
        assertNear(1.35f, SpellMath.animeGreatBeamWidthScale(0.0f), 1.0e-5f, "Release tick 0 erupts at 135% Smear");
        assertTrue(SpellMath.animeGreatBeamWidthScale(2.0f) > 1.10f && SpellMath.animeGreatBeamWidthScale(2.0f) < 1.25f, "Mid-smear tapers smoothly");
        assertNear(1.00f, SpellMath.animeGreatBeamWidthScale(4.0f), 1.0e-5f, "Settles at 100% pillar width at release=4t");
        assertNear(1.00f, SpellMath.animeGreatBeamWidthScale(50.0f), 1.0e-5f, "Holds rock-steady 100% across sustain");
        assertNear(1.00f, SpellMath.animeGreatBeamEnergy(0.0f), 1.0e-5f, "Full energy on release");
        assertNear(1.00f, SpellMath.animeGreatBeamEnergy(79.5f), 1.0e-5f, "Full energy across sustain");

        // Exponential Pinch-Off (80..94t) finishing 12 ticks before t=126 discard for residual circle glow
        float w80 = SpellMath.animeGreatBeamWidthScale(80.0f);
        float w84 = SpellMath.animeGreatBeamWidthScale(84.0f);
        float w88 = SpellMath.animeGreatBeamWidthScale(88.0f);
        float e88 = SpellMath.animeGreatBeamEnergy(88.0f);
        assertTrue(w84 < w80 && w88 < w84 && w88 > 0.05f, "Pinch-off collapses monotonically into razor thread");
        assertTrue(e88 < 0.5f && e88 > 0.1f, "Energy decays smoothly during pinch-off");
        assertNear(0.0f, SpellMath.animeGreatBeamWidthScale(94.0f), 1.0e-6f, "Beam width vanishes cleanly at release=94t");
        assertNear(0.0f, SpellMath.animeGreatBeamEnergy(94.0f), 1.0e-6f, "Beam energy vanishes cleanly at release=94t");

        // Great magic circle 24fps Snap-In / Squeeze / Recoil Kick contract (chargeTicks = 20)
        assertNear(0.0f, SpellMath.animeCircleSnapScale(0.0f, 20.0f), 1.0e-5f, "Great circle starts from 0% (no 65% pop-in)");
        assertNear(1.10f, SpellMath.animeCircleSnapScale(2.3f, 20.0f), 1.0e-4f, "Great circle hits 110% Snap-In overshoot");
        assertNear(0.95f, SpellMath.animeCircleSnapScale(19.999f, 20.0f), 1.0e-3f, "Great circle squeezes to 95% right before fire");
        assertTrue(SpellMath.animeCircleSnapScale(21.1f, 20.0f) > 1.04f, "Great circle rebounds with recoil kick on discharge");
    }

    @UnitTest
    public void barrageMiniSigilAndFastVisualFadeFollowRapidFireContract() {
        assertNear(8.5f, SpellMath.BARRAGE_LANCE_LENGTH, 1.0e-5f, "Rapid barrage lance length is compact 8.5m");
        assertNear(8.0f, SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS, 1.0e-5f, "Pop-In Mini Sigil lifetime is 8.0 ticks");
        assertNear(4.0f, SpellMath.BARRAGE_IMPACT_VISUAL_TICKS, 1.0e-5f, "Rapid barrage visual fade completes in 4.0 ticks (0.20s)");
        assertNear(4.5f, SpellMath.BARRAGE_MICRO_IMPACT_DURATION, 1.0e-5f, "Micro-impact sparks/scorch last 4.5 ticks");

        // Pop-In-On-Fire Mini Sigil scale: 0% -> 112% snap at 1.0t -> 100% hold -> 84% dissolve -> 0% at 8.0t
        assertNear(0.0f, SpellMath.barrageMiniSigilScale(0.0f), 1.0e-5f, "Mini Sigil starts at 0%");
        assertNear(1.12f, SpellMath.barrageMiniSigilScale(1.0f), 1.0e-4f, "Mini Sigil hits 112% pop-in overshoot at 1.0t");
        assertNear(1.00f, SpellMath.barrageMiniSigilScale(1.6f), 1.0e-4f, "Mini Sigil settles cleanly at 100% by 1.6t");
        assertNear(1.00f, SpellMath.barrageMiniSigilScale(4.0f), 1.0e-4f, "Mini Sigil holds crisp 100% through discharge");
        float lateScale = SpellMath.barrageMiniSigilScale(7.9f);
        assertTrue(lateScale >= 0.83f && lateScale <= 0.86f, "Mini Sigil gently tightens toward 84% as it dissolves");
        assertNear(0.0f, SpellMath.barrageMiniSigilScale(8.0f), 1.0e-5f, "Mini Sigil vanishes at 8.0t");

        // Mini Sigil alpha envelope
        assertNear(0.0f, SpellMath.barrageMiniSigilAlpha(0.0f), 1.0e-5f, "Mini Sigil alpha starts at 0");
        assertNear(1.0f, SpellMath.barrageMiniSigilAlpha(0.75f), 1.0e-4f, "Mini Sigil reaches full opacity in 0.75t");
        assertNear(1.0f, SpellMath.barrageMiniSigilAlpha(4.2f), 1.0e-4f, "Mini Sigil stays full opacity through 4.2t");
        float midDissolve = SpellMath.barrageMiniSigilAlpha(6.1f);
        assertTrue(midDissolve > 0.35f && midDissolve < 0.65f, "Mini Sigil dissolves smoothly across 4.2..8.0t");
        assertNear(0.0f, SpellMath.barrageMiniSigilAlpha(8.0f), 1.0e-5f, "Mini Sigil alpha reaches 0 at 8.0t");

        // Fast 4.0-tick post-impact visual fade (leaves non-impacted entityGuidedFade untouched)
        assertNear(0.85f, SpellMath.computeBarrageVisualFade(false, 5.0f, 0.85f), 1.0e-5f, "In-flight bolt keeps guided fade");
        assertNear(1.00f, SpellMath.computeBarrageVisualFade(true, 0.0f, 1.00f), 1.0e-5f, "Impact dt=0 starts at full visibility");
        assertNear(0.50f, SpellMath.computeBarrageVisualFade(true, 2.0f, 0.90f), 1.0e-4f, "Impact dt=2.0t fades halfway via smoothstep");
        assertNear(0.00f, SpellMath.computeBarrageVisualFade(true, 4.0f, 0.70f), 1.0e-5f, "Impact dt=4.0t clears visually despite 12t server life");
        assertNear(0.00f, SpellMath.computeBarrageVisualFade(true, 6.0f, 0.50f), 1.0e-5f, "Impact dt>4.0t stays 0");
    }

    @UnitTest
    public void beamHitboxRadiiCapsuleThroatAndDamageOriginOverrideFollowContract() {
        // 1. Visual-synced standard & Great beam radii
        assertNear(1.41d, SpellMath.computeStandardBeamHitboxRadius(ZoltraakMode.SINGLE), 1.0e-5d,
                "Standard SINGLE hitbox matches 0.94 * 1.50 = 1.41m luminous shoulder");
        assertNear(0.94d, SpellMath.computeStandardBeamHitboxRadius(ZoltraakMode.RAPID), 1.0e-5d,
                "RAPID hitbox matches 0.94 * 1.00 = 0.94m luminous shoulder");
        assertNear(6.65d, SpellMath.computeStandardBeamHitboxRadius(ZoltraakMode.LARGE), 1.0e-5d,
                "Great LARGE hitbox matches 6.65m solid 3D pillar");

        // 2. Point-blank throat reach clamping
        assertNear(1.70d, SpellMath.computeBeamNearBackReach(2.05d), 1.0e-5d, "Convergent 2.05m anchor yields 1.70m throat");
        assertNear(0.90d, SpellMath.computeBeamNearBackReach(1.25d), 1.0e-5d, "Standard 1.25m anchor yields 0.90m throat");
        assertNear(0.00d, SpellMath.computeBeamNearBackReach(0.35d), 1.0e-5d, "0.35m eye safety margin yields 0 throat");
        assertNear(0.00d, SpellMath.computeBeamNearBackReach(0.10d), 1.0e-5d, "Wall-clipped anchor yields 0 throat");
        assertNear(2.25d, SpellMath.computeBeamNearBackReach(5.00d), 1.0e-5d, "Extreme offset clamps cleanly to 2.25m");
        assertNear(0.00d, SpellMath.computeBeamNearBackReach(Double.NaN), 1.0e-5d, "NaN offset yields 0 throat");

        // 3. EvaluateBeamAabbHit: point-blank melee hit, zero behind-circle protrusion, behind-caster miss, wall-flush boss hit
        double startZ = 2.05d;
        double backReach = 1.70d;
        double fullConvergentRadius = 4.559d;

        // Melee target directly in front of caster at z=1.0 (inside old 2.05m blind spot) -> HIT via narrow throat
        SpellMath.BeamAabbHit meleeHit = SpellMath.evaluateBeamAabbHit(
                0.0, 64.0, startZ, 0.0, 0.0, 1.0, 32.0, backReach, fullConvergentRadius,
                -0.3, 63.1, 0.7, 0.3, 64.9, 1.3);
        assertTrue(meleeHit.hit(), "Point-blank melee target inside [0.35..2.05m] must hit cleanly");
        assertNear(-1.05d, meleeHit.clampedProj(), 1.0e-5d, "Melee hit clamps onto point-blank throat axis");

        // Side target 2.5m off-axis behind the magic circle plane (z=1.0) -> MUST MISS even at 4.56m main radius!
        SpellMath.BeamAabbHit sideBehindCircle = SpellMath.evaluateBeamAabbHit(
                0.0, 64.0, startZ, 0.0, 0.0, 1.0, 32.0, backReach, fullConvergentRadius,
                2.2, 63.1, 0.7, 2.8, 64.9, 1.3);
        assertFalse(sideBehindCircle.hit(), "Wide 4.56m main capsule must NOT protrude backward behind the magic circle plane");

        // Target behind caster's head (z=-0.5) -> MUST MISS
        SpellMath.BeamAabbHit behindCaster = SpellMath.evaluateBeamAabbHit(
                0.0, 64.0, startZ, 0.0, 0.0, 1.0, 32.0, backReach, fullConvergentRadius,
                -0.3, 63.1, -0.8, 0.3, 64.9, -0.2);
        assertFalse(behindCaster.hit(), "Target behind caster head must miss");

        // Wall-flush boss whose AABB center sits past beamLength (10.4 > 10.0) while front overlaps 9.7..10.0 -> HIT
        SpellMath.BeamAabbHit wallFlushBoss = SpellMath.evaluateBeamAabbHit(
                0.0, 64.0, 0.0, 0.0, 0.0, 1.0, 10.0, 0.90, 1.41d,
                -0.7, 63.0, 9.7, 0.7, 65.7, 11.1);
        assertTrue(wallFlushBoss.hit(), "Wall-flush boss overlapping beam tip must register direct hit");
        assertNear(10.0d, wallFlushBoss.clampedProj(), 1.0e-5d, "Wall-flush hit clamps probe cleanly to beamLength");

        // Off-axis precision: 2.0m center (1.7m AABB edge) misses 1.41m SINGLE, hits 4.56m Convergent & 6.65m Great
        SpellMath.BeamAabbHit singleOffAxis = SpellMath.evaluateBeamAabbHit(
                0.0, 64.0, 0.0, 0.0, 0.0, 1.0, 20.0, 0.90, 1.41d,
                1.7, 63.1, 7.7, 2.3, 64.9, 8.3);
        assertFalse(singleOffAxis.hit(), "Target 1.7m off-axis outside 1.41m SINGLE shoulder must miss");
        SpellMath.BeamAabbHit greatOffAxis = SpellMath.evaluateBeamAabbHit(
                0.0, 64.0, 0.0, 0.0, 0.0, 1.0, 20.0, 0.90, 6.65d,
                5.5, 63.1, 7.7, 6.1, 64.9, 8.3);
        assertTrue(greatOffAxis.hit(), "Target 5.5m off-axis inside 6.65m Great solid pillar must hit");

        // 4. ZoltraakDamage.runWithOrigin nested + exception-safe ThreadLocal restore invariant
        assertNull(ZoltraakDamage.getDamageOriginOverride(), "Default damage origin override must be null");
        Vec3 outerOrigin = new Vec3(1.0, 2.0, 3.0);
        Vec3 innerOrigin = new Vec3(9.0, 8.0, 7.0);
        ZoltraakDamage.runWithOrigin(outerOrigin, () -> {
            assertEquals(outerOrigin, ZoltraakDamage.getDamageOriginOverride(), "Outer origin active");
            try {
                ZoltraakDamage.runWithOrigin(innerOrigin, () -> {
                    assertEquals(innerOrigin, ZoltraakDamage.getDamageOriginOverride(), "Inner origin overrides outer");
                    throw new IllegalStateException("simulated splash error");
                });
                fail("Inner exception must propagate");
            } catch (IllegalStateException expected) {
                assertEquals(outerOrigin, ZoltraakDamage.getDamageOriginOverride(), "Outer origin restored after inner throw");
            }
        });
        assertNull(ZoltraakDamage.getDamageOriginOverride(), "Origin override must restore to null on exit");
    }
}
