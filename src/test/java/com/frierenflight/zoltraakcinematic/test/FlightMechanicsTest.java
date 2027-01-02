// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.FlightMath;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Flight mana consumption, motion/altitude scaling,
 * and airborne auto-flight conditions (locks L4 and M9 against regression).
 */
public final class FlightMechanicsTest {

    @UnitTest
    public void baseManaDrainClampsToOneNotTen() {
        assertNear(1.0f, FlightMath.computeBaseManaPerSec(5, 5.0, 3.0), 1.0e-5f,
                "High-level reduction with low base drain must clamp to 1.0 mana/sec");
        assertNear(1.0f, FlightMath.computeBaseManaPerSec(20, 30.0, 3.0), 1.0e-5f,
                "Extreme spell level must never yield <= 0 mana/sec");
    }

    @UnitTest
    public void baseManaDrainScalesLinearlyAcrossSpellLevels() {
        assertNear(30.0f, FlightMath.computeBaseManaPerSec(1, 30.0, 3.0), 1.0e-5f, "Level 1 base drain");
        assertNear(27.0f, FlightMath.computeBaseManaPerSec(2, 30.0, 3.0), 1.0e-5f, "Level 2 base drain");
        assertNear(18.0f, FlightMath.computeBaseManaPerSec(5, 30.0, 3.0), 1.0e-5f, "Level 5 base drain");
    }

    @UnitTest
    public void hoveringDrainEqualsBasePerTickWhenBelowThresholds() {
        float perTick = FlightMath.computeFlightDrainPerTick(
                1, 0.05, 0.0, false, 2.0, true,
                30.0, 3.0, 1.8, 3.0, 1.7, 4.0);
        assertNear(30.0f / 20.0f, perTick, 1.0e-5f, "Hovering low and slow should pay exact 1x base per tick");
    }

    @UnitTest
    public void speedAndAltitudeScalingAreAdditiveAndCapped() {
        float speedCap = FlightMath.computeSpeedMultiplier(10.0, true, true, 1.8, 3.0);
        float heightCap = FlightMath.computeHeightMultiplier(128.0, 2.0, true, 1.7, 4.0);
        assertNear(3.0f, speedCap, 1.0e-5f, "Speed multiplier must cap at maxSpeedScale");
        assertNear(4.0f, heightCap, 1.0e-5f, "Height multiplier must cap at maxHeightScale");

        float perTick = FlightMath.computeFlightDrainPerTick(
                1, 10.0, 2.0, true, 128.0, true,
                20.0, 3.0, 1.8, 3.0, 1.7, 4.0);
        assertNear(6.0f, perTick, 1.0e-4f, "Combined cap drain must use additive total multiplier (6x)");
    }

    @UnitTest
    public void scalingDisabledIgnoresVelocityAndAltitude() {
        float sMult = FlightMath.computeSpeedMultiplier(5.0, false, false, 1.8, 3.0);
        float hMult = FlightMath.computeHeightMultiplier(100.0, 1.0, false, 1.7, 4.0);
        assertNear(1.0f, sMult, 1.0e-5f, "Disabled scaling keeps speedMult at 1.0 when not sprinting");
        assertNear(1.0f, hMult, 1.0e-5f, "Disabled scaling keeps heightMult at 1.0");
    }

    @UnitTest
    public void airborneAutoFlightGuardsAllExclusionStates() {
        assertTrue(FlightMath.isAirborneForAutoFlight(false, false, false, false, false, false),
                "Free mid-air player should be airborne");
        assertFalse(FlightMath.isAirborneForAutoFlight(true, false, false, false, false, false),
                "Grounded player must not trigger auto-fly");
        assertFalse(FlightMath.isAirborneForAutoFlight(false, true, false, false, false, false),
                "Swimming player must not trigger auto-fly");
        assertFalse(FlightMath.isAirborneForAutoFlight(false, false, true, false, false, false),
                "Player in lava must not trigger auto-fly");
        assertFalse(FlightMath.isAirborneForAutoFlight(false, false, false, true, false, false),
                "Mounted passenger must not trigger auto-fly");
        assertFalse(FlightMath.isAirborneForAutoFlight(false, false, false, false, true, false),
                "Elytra gliding player must not trigger auto-fly");
        assertFalse(FlightMath.isAirborneForAutoFlight(false, false, false, false, false, true),
                "Player on ladder/vine must not trigger auto-fly");
    }

    @UnitTest
    public void groundHeightCacheRefreshesOnDimensionTimeRollbackTtlAndMovement() {
        assertFalse(FlightMath.shouldRefreshGroundHeight(true, 103L, 100L, 10.5, 70.4, 20.5, 10.0, 70.0, 20.0),
                "Within 4-tick TTL and small delta should reuse cached ground height");
        assertTrue(FlightMath.shouldRefreshGroundHeight(false, 101L, 100L, 10.0, 70.0, 20.0, 10.0, 70.0, 20.0),
                "Dimension change must invalidate cached ground height");
        assertTrue(FlightMath.shouldRefreshGroundHeight(true, 99L, 100L, 10.0, 70.0, 20.0, 10.0, 70.0, 20.0),
                "Tick rollback (nowTick < lastSampleTick) must invalidate cache");
        assertTrue(FlightMath.shouldRefreshGroundHeight(true, 104L, 100L, 10.0, 70.0, 20.0, 10.0, 70.0, 20.0),
                "4-tick TTL must trigger refresh");
        assertTrue(FlightMath.shouldRefreshGroundHeight(true, 101L, 100L, 10.0, 71.5, 20.0, 10.0, 70.0, 20.0),
                "Vertical shift >= 1.5 blocks must trigger refresh");
        assertTrue(FlightMath.shouldRefreshGroundHeight(true, 101L, 100L, 12.0, 70.0, 20.0, 10.0, 70.0, 20.0),
                "Horizontal shift >= 2.0 blocks must trigger refresh");
    }

    @UnitTest
    public void flightDrainEventCacheRefreshesImmediatelyOnDimChangeRollbackAnd20Ticks() {
        assertFalse(SpellMath.shouldRefreshFlightDrainEvent(true, 100L, 100L),
                "Same tick reuses cached 1Hz multiplier");
        assertFalse(SpellMath.shouldRefreshFlightDrainEvent(true, 119L, 100L),
                "19 ticks elapsed still reuses cached multiplier");
        assertTrue(SpellMath.shouldRefreshFlightDrainEvent(true, 120L, 100L),
                "20 ticks elapsed (1Hz) must refresh FlightManaDrainEvent");
        assertTrue(SpellMath.shouldRefreshFlightDrainEvent(false, 101L, 100L),
                "Dimension change must refresh immediately with zero 19-tick lag");
        assertTrue(SpellMath.shouldRefreshFlightDrainEvent(true, 99L, 100L),
                "Tick rollback must invalidate cache immediately");
    }
}
