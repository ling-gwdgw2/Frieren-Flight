// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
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
        assertTrue(axisHorizontal.y > 0.95, "Horizontal aim should yield near-vertical Kerr spin axis (~5.8 deg grazing)");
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
}
