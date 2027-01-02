// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.api.event.MirrorRefractionReflectEvent;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Spiegel Phase B spell math, ray-pane intersection,
 * bounce caps, melee parry reduction, cooldown refund, and {@link MirrorRefractionReflectEvent}.
 */
public class SpiegelPhaseBTest {

    @UnitTest
    public void testRefractionDurationMultiplierAndBounceGuard() {
        assertEquals(36, MirrorSpellMath.computeRefractionDurationTicks(1, 36), "Lv.1 duration = 36t");
        assertEquals(52, MirrorSpellMath.computeRefractionDurationTicks(5, 36), "Lv.5 duration = 52t");
        assertEquals(80, MirrorSpellMath.computeRefractionDurationTicks(20, 70), "Duration capped at 80t");

        assertNear(1.25f, MirrorSpellMath.computeRefractionMultiplier(1, 1.25d), 1e-5f, "Lv.1 multiplier");
        assertNear(1.57f, MirrorSpellMath.computeRefractionMultiplier(5, 1.25d), 1e-5f, "Lv.5 multiplier");
        assertNear(2.50f, MirrorSpellMath.computeRefractionMultiplier(10, 2.40d), 1e-5f, "Multiplier capped at 2.5");
        assertNear(1.25f, MirrorSpellMath.computeRefractionMultiplier(1, Double.NaN), 1e-5f, "NaN fallback");

        assertTrue(MirrorSpellMath.canReflectBeam(0, 2), "Depth 0 reflectable");
        assertTrue(MirrorSpellMath.canReflectBeam(1, 2), "Depth 1 reflectable");
        assertFalse(MirrorSpellMath.canReflectBeam(2, 2), "Depth 2 stops infinite bounce loop");
        assertFalse(MirrorSpellMath.canReflectBeam(-1, 2), "Negative depth rejected");
    }

    @UnitTest
    public void testMirrorPaneRayIntersectionFrontBackAndMiss() {
        // Mirror centered at (0, 0, 5) facing -Z (normal = 0, 0, -1), radius 1.75
        double hit = MirrorSpellMath.intersectMirrorPane(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                32.0,
                0.0, 0.0, 5.0,
                0.0, 0.0, -1.0,
                1.75
        );
        assertNear(5.0d, hit, 1e-6, "Direct frontal hit at z=5");

        // Off-center inside radius (offset 1.2 <= 1.75)
        double offsetHit = MirrorSpellMath.intersectMirrorPane(
                1.2, 0.0, 0.0,
                0.0, 0.0, 1.0,
                32.0,
                0.0, 0.0, 5.0,
                0.0, 0.0, -1.0,
                1.75
        );
        assertNear(5.0d, offsetHit, 1e-6, "Off-center inside disk radius hits");

        // Outside disk radius (offset 2.2 > 1.75) -> miss
        double missRadius = MirrorSpellMath.intersectMirrorPane(
                2.2, 0.0, 0.0,
                0.0, 0.0, 1.0,
                32.0,
                0.0, 0.0, 5.0,
                0.0, 0.0, -1.0,
                1.75
        );
        assertTrue(missRadius < 0.0d, "Ray outside pane radius must miss");

        // Back-face shot (same direction as normal) -> miss
        double backFace = MirrorSpellMath.intersectMirrorPane(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                32.0,
                0.0, 0.0, 5.0,
                0.0, 0.0, 1.0,
                1.75
        );
        assertTrue(backFace < 0.0d, "Ray striking back of mirror pane must not reflect");

        // Beyond maxDist (maxDist=3 < 5) -> miss
        double tooFar = MirrorSpellMath.intersectMirrorPane(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                3.0,
                0.0, 0.0, 5.0,
                0.0, 0.0, -1.0,
                1.75
        );
        assertTrue(tooFar < 0.0d, "Mirror beyond maxDist must miss");
    }

    @UnitTest
    public void testMeleeParryCloneLifetimeShatterAndCooldownRefund() {
        assertNear(11.0f, MirrorSpellMath.computeMeleeParryRemainingDamage(20.0f, 0.45d), 1e-5f, "45% melee parry reduction");
        assertNear(0.0f, MirrorSpellMath.computeMeleeParryRemainingDamage(Float.NaN, 0.45d), 1e-5f, "NaN melee guarded");

        assertEquals(440, MirrorSpellMath.computeCloneSummonLifetimeTicks(1), "Lv.1 clone lifetime 22s");
        assertEquals(680, MirrorSpellMath.computeCloneSummonLifetimeTicks(5), "Lv.5 clone lifetime 34s");

        assertNear(17.0f, MirrorSpellMath.computeCloneShatterDamage(20.0f, 1), 1e-5f, "Lv.1 shatter damage");
        assertNear(48.0f, MirrorSpellMath.computeCloneShatterDamage(200.0f, 5), 1e-5f, "Shatter capped at 48");

        assertNear(0.45d, MirrorSpellMath.computePlayerCloneSpellPower(1.0d, 0.45d), 1e-6, "Default 45% summon power");
        assertNear(1.60d, MirrorSpellMath.computePlayerCloneSpellPower(10.0d, 1.0d), 1e-6, "Summon power capped at 1.6");

        assertEquals(70, MirrorSpellMath.computeRefundedCooldownRemaining(100, 30), "100 - 30 = 70 ticks");
        assertEquals(0, MirrorSpellMath.computeRefundedCooldownRemaining(15, 30), "Floor at 0 ticks");
    }

    @UnitTest
    public void testMirrorRefractionReflectEventContract() {
        MirrorRefractionReflectEvent ev = new MirrorRefractionReflectEvent(null, null, null, null, true, false, 1.35f);
        assertTrue(ev.isBeamReflection(), "Beam flag preserved");
        assertFalse(ev.isMeleeParry(), "Melee flag false");
        assertNear(1.35f, ev.getDamageMultiplier(), 1e-5f, "Initial multiplier");

        ev.setDamageMultiplier(9.9f);
        assertNear(3.0f, ev.getDamageMultiplier(), 1e-5f, "Upper clamp 3.0x");
        ev.setDamageMultiplier(-2.0f);
        assertNear(0.1f, ev.getDamageMultiplier(), 1e-5f, "Lower clamp 0.1x");
        ev.setDamageMultiplier(Float.NaN);
        assertNear(1.0f, ev.getDamageMultiplier(), 1e-5f, "NaN sanitized to 1.0x");

        assertFalse(ev.isCanceled(), "Starts uncanceled");
        ev.setCanceled(true);
        assertTrue(ev.isCanceled(), "Cancellable event");
    }
}
