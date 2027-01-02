// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Hold-RMB / Click-LMB Convergent Zoltraak domain math
 * ({@code convergent_zoltraak} and {@code corrupted_convergent_zoltraak}).
 */
public final class ZoltraakChargeMathTest {

    @UnitTest
    public void manaCostScalesFrom120PercentTo240PercentOfStandardZoltraak() {
        // Level 1 standard references: Human = 45, Corrupted = 60
        assertEquals(45, ZoltraakChargeMath.computeReferenceStandardManaCost(1, false), "Standard Zoltraak Lv1 mana");
        assertEquals(60, ZoltraakChargeMath.computeReferenceStandardManaCost(1, true), "Corrupted Zoltraak Lv1 mana");
        assertEquals(90, ZoltraakChargeMath.computeReferenceStandardManaCost(10, false), "Standard Zoltraak Lv10 mana");
        assertEquals(114, ZoltraakChargeMath.computeReferenceStandardManaCost(10, true), "Corrupted Zoltraak Lv10 mana");

        // 1.2x at 0% charge, 2.4x at 100% (5.0s) charge
        assertEquals(54, ZoltraakChargeMath.computeShotManaCost(45, 1.2, 2.4, 0.0f), "Human Lv1 0% = 54 MP (1.2x)");
        assertEquals(81, ZoltraakChargeMath.computeShotManaCost(45, 1.2, 2.4, 0.5f), "Human Lv1 50% = 81 MP (1.8x)");
        assertEquals(108, ZoltraakChargeMath.computeShotManaCost(45, 1.2, 2.4, 1.0f), "Human Lv1 100% = 108 MP (2.4x)");

        assertEquals(72, ZoltraakChargeMath.computeShotManaCost(60, 1.2, 2.4, 0.0f), "Corrupted Lv1 0% = 72 MP (1.2x)");
        assertEquals(108, ZoltraakChargeMath.computeShotManaCost(60, 1.2, 2.4, 0.5f), "Corrupted Lv1 50% = 108 MP (1.8x)");
        assertEquals(144, ZoltraakChargeMath.computeShotManaCost(60, 1.2, 2.4, 1.0f), "Corrupted Lv1 100% = 144 MP (2.4x)");

        // Guard against fullChargeMultiplier < baseMultiplier
        assertEquals(54, ZoltraakChargeMath.computeFullChargeShotManaCost(45, 1.2, 1.0), "Full cost never drops below base cost");
    }

    @UnitTest
    public void manaAffordabilityCapHandlesInsufficientPartialFullAndCreative() {
        // Below 1.2x minimum (54 MP) -> -1.0f (cannot open/fire)
        assertNear(-1.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(53.0f, false, 45, 1.2, 2.4), 1.0e-5f,
                "53 MP cannot afford 54 MP minimum shot");
        assertNear(-1.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(Float.NaN, false, 45, 1.2, 2.4), 1.0e-5f,
                "NaN mana cannot afford shot");
        assertNear(-1.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(-10.0f, false, 45, 1.2, 2.4), 1.0e-5f,
                "Negative mana cannot afford shot");

        // Exact base cost (54 MP) -> 0.0f affordable ratio
        assertNear(0.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(54.0f, false, 45, 1.2, 2.4), 1.0e-5f,
                "54 MP affords exactly 0% charge");
        // Halfway (81 MP) -> 0.5f affordable ratio
        assertNear(0.5f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(81.0f, false, 45, 1.2, 2.4), 1.0e-5f,
                "81 MP affords exactly 50% charge");
        // Full or surplus (108+ MP) -> 1.0f affordable ratio
        assertNear(1.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(108.0f, false, 45, 1.2, 2.4), 1.0e-5f,
                "108 MP affords 100% charge");
        assertNear(1.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(500.0f, false, 45, 1.2, 2.4), 1.0e-5f,
                "Surplus mana clamps to 1.0");
        // Creative mode always affords 100% even at 0 MP
        assertNear(1.0f, ZoltraakChargeMath.computeMaxAffordableChargeRatio(0.0f, true, 45, 1.2, 2.4), 1.0e-5f,
                "Creative always affords 100%");

        // Effective charge ratio clamps smoothly against both maxTicks (100 = 5.0s) and affordability
        assertNear(0.5f, ZoltraakChargeMath.computeChargeRatio(50, 100, 1.0f), 1.0e-5f, "50/100 ticks = 0.5");
        assertNear(0.5f, ZoltraakChargeMath.computeChargeRatio(95, 100, 0.5f), 1.0e-5f, "95/100 ticks capped at 0.5 affordable");
        assertNear(1.0f, ZoltraakChargeMath.computeChargeRatio(180, 100, 1.0f), 1.0e-5f, "Holding past 5.0s clamps at 1.0");
        assertNear(0.0f, ZoltraakChargeMath.computeChargeRatio(40, 100, -1.0f), 1.0e-5f, "Unaffordable returns 0.0");

        // Remaining shots helper
        assertEquals(-1, ZoltraakChargeMath.computeRemainingMinShots(0.0f, true, 54), "Creative returns -1 (infinite)");
        assertEquals(0, ZoltraakChargeMath.computeRemainingMinShots(53.0f, false, 54), "53 MP -> 0 shots");
        assertEquals(3, ZoltraakChargeMath.computeRemainingMinShots(180.0f, false, 54), "180 MP -> 3 shots");
    }

    @UnitTest
    public void chargeTiersAndAllContinuousCurvesAreMonotonicAndBounded() {
        // Tier boundaries
        assertEquals(0, ZoltraakChargeMath.computeChargeTier(0.0f), "0% -> Tier 0");
        assertEquals(0, ZoltraakChargeMath.computeChargeTier(0.299f), "29.9% -> Tier 0");
        assertEquals(1, ZoltraakChargeMath.computeChargeTier(0.30f), "30.0% -> Tier 1 (Empowered)");
        assertEquals(1, ZoltraakChargeMath.computeChargeTier(0.699f), "69.9% -> Tier 1");
        assertEquals(2, ZoltraakChargeMath.computeChargeTier(0.70f), "70.0% -> Tier 2 (Overcharged)");
        assertEquals(2, ZoltraakChargeMath.computeChargeTier(1.0f), "100% -> Tier 2");

        // Strict monotonicity across 0..100% in 10% increments
        float prevScale = -1.0f;
        double prevCircleH = -1.0;
        double prevCircleC = -1.0;
        double prevAnchor = -1.0;
        float prevDmg = -1.0f;
        double prevHitbox = -1.0;
        double prevSplash = -1.0;
        double prevDrill = -1.0;
        float prevDur = -1.0f;
        float prevImpScale = -1.0f;
        float prevImpDur = -1.0f;
        float prevVol = -1.0f;
        float prevPitch = 99.0f;
        double prevRecoil = -1.0;

        for (int step = 0; step <= 10; step++) {
            float r = step / 10.0f;
            float scale = ZoltraakChargeMath.computeBeamVisualScale(r);
            double circleH = ZoltraakChargeMath.computeCircleRadius(r, false);
            double circleC = ZoltraakChargeMath.computeCircleRadius(r, true);
            double anchor = ZoltraakChargeMath.computeAnchorForwardOffset(r);
            float dmg = ZoltraakChargeMath.computeDamageMultiplier(r, 8.0);
            double hitbox = ZoltraakChargeMath.computeHitboxRadius(r);
            double splash = ZoltraakChargeMath.computeSplashMultiplier(r, 1.35);
            double drill = ZoltraakChargeMath.computeDrillRadiusMultiplier(r);
            float dur = ZoltraakChargeMath.computeBeamDurationScale(r);
            float impScale = ZoltraakChargeMath.computeImpactVfxScale(r);
            float impDur = ZoltraakChargeMath.computeImpactVfxDuration(r);
            float vol = ZoltraakChargeMath.computeFireSoundVolume(r);
            float pitch = ZoltraakChargeMath.computeFireSoundPitch(r, false);
            double recoil = ZoltraakChargeMath.computeRecoilStrength(r);
            int lifetime = ZoltraakChargeMath.computeChargedBeamLifetimeTicks(r);

            assertTrue(scale > prevScale, "Beam visual scale strictly rises at r=" + r);
            assertTrue(circleH >= prevCircleH, "Human circle radius non-decreasing (steady full anime size) at r=" + r);
            assertTrue(circleC >= prevCircleC && circleC > circleH, "Corrupted circle stays larger & steady at r=" + r);
            assertTrue(anchor >= prevAnchor, "Anchor forward offset non-decreasing at r=" + r);
            assertTrue(dmg > prevDmg, "Damage multiplier strictly rises at r=" + r);
            assertTrue(hitbox > prevHitbox, "Hitbox radius strictly rises at r=" + r);
            assertNear(ZoltraakChargeMath.BEAM_SHOULDER_RADIUS_PER_SCALE * (double) scale, hitbox, 1.0e-5d,
                    "Hitbox radius matches exact 0.94 * visualScale luminous shoulder at r=" + r);
            assertTrue(splash > prevSplash, "Splash multiplier strictly rises at r=" + r);
            assertTrue(drill > prevDrill, "Drill radius multiplier strictly rises at r=" + r);
            assertTrue(dur > prevDur, "Beam duration scale strictly rises at r=" + r);
            assertTrue(impScale > prevImpScale, "Impact VFX scale strictly rises at r=" + r);
            assertTrue(impDur > prevImpDur, "Impact VFX duration strictly rises at r=" + r);
            assertTrue(vol > prevVol, "Fire sound volume strictly rises at r=" + r);
            assertTrue(pitch < prevPitch, "Fire sound pitch deepens as charge rises at r=" + r);
            assertTrue(recoil > prevRecoil, "Recoil strength strictly rises at r=" + r);
            assertTrue(lifetime > impDur, "Beam lifetime (" + lifetime + ") must exceed impact VFX duration (" + impDur + ") at r=" + r);

            prevScale = scale;
            prevCircleH = circleH;
            prevCircleC = circleC;
            prevAnchor = anchor;
            prevDmg = dmg;
            prevHitbox = hitbox;
            prevSplash = splash;
            prevDrill = drill;
            prevDur = dur;
            prevImpScale = impScale;
            prevImpDur = impDur;
            prevVol = vol;
            prevPitch = pitch;
            prevRecoil = recoil;
        }

        // Endpoint sanity checks
        assertNear(2.75d, ZoltraakChargeMath.computeCircleRadius(0.0f, false), 1.0e-5d, "Human circle opens at full anime size 2.75m");
        assertNear(2.75d, ZoltraakChargeMath.computeCircleRadius(1.0f, false), 1.0e-5d, "Human circle stays full size 2.75m at 100%");
        assertNear(3.05d, ZoltraakChargeMath.computeCircleRadius(0.0f, true), 1.0e-5d, "Corrupted circle opens at full anime size 3.05m");
        assertNear(3.05d, ZoltraakChargeMath.computeCircleRadius(1.0f, true), 1.0e-5d, "Corrupted circle stays full size 3.05m at 100%");
        assertNear(2.05d, ZoltraakChargeMath.computeAnchorForwardOffset(0.0f), 1.0e-5d, "Fixed anchor forward offset = 2.05m");
        assertNear(2.05d, ZoltraakChargeMath.computeAnchorForwardOffset(1.0f), 1.0e-5d, "Anchor offset stays fixed 2.05m");
        assertNear(0.80f, ZoltraakChargeMath.computeBeamVisualScale(0.0f), 1.0e-5f, "0% visual scale = 0.80 (~53% of standard 1.50)");
        assertTrue(ZoltraakChargeMath.computeBeamVisualScale(0.30f) > 1.50f, "30% Empowered tier surpasses standard Zoltraak 1.50");
        assertNear(4.85f, ZoltraakChargeMath.computeBeamVisualScale(1.0f), 1.0e-5f, "100% visual scale = 4.85");
        assertNear(0.752d, ZoltraakChargeMath.computeHitboxRadius(0.0f), 1.0e-5d, "0% visual-synced hitbox radius = 0.752m (0.94 * 0.80)");
        assertTrue(ZoltraakChargeMath.computeHitboxRadius(0.30f) > 1.41d, "30% Empowered hitbox surpasses standard SINGLE 1.41m");
        assertNear(4.559d, ZoltraakChargeMath.computeHitboxRadius(1.0f), 1.0e-5d, "100% visual-synced hitbox radius = 4.559m (0.94 * 4.85)");
        assertNear(0.78f, ZoltraakChargeMath.computeImpactVfxScale(0.0f), 1.0e-5f, "0% impact VFX scale = 0.78");
        assertNear(2.65f, ZoltraakChargeMath.computeImpactVfxScale(1.0f), 1.0e-5f, "100% impact VFX scale = 2.65");
        assertNear(1.00f, ZoltraakChargeMath.computeDamageMultiplier(0.0f, 8.0), 1.0e-5f, "0% damage mult = 1.0");
        assertNear(8.00f, ZoltraakChargeMath.computeDamageMultiplier(1.0f, 8.0), 1.0e-5f, "100% damage mult = 8.0");
        assertNear(12.00f, ZoltraakChargeMath.computeDamageMultiplier(1.0f, 99.0), 1.0e-5f, "Max damage mult upper clamp = 12.0");
        assertNear(0.55, ZoltraakChargeMath.computeSplashMultiplier(0.0f, 1.35), 1.0e-6, "0% splash mult = 0.55");
        assertNear(1.35, ZoltraakChargeMath.computeSplashMultiplier(1.0f, 1.35), 1.0e-6, "100% splash mult = 1.35");
        assertEquals(0, ZoltraakChargeMath.computeDrillDepthBonus(0.0f), "Tier 0 drill depth bonus = 0");
        assertEquals(1, ZoltraakChargeMath.computeDrillDepthBonus(0.5f), "Tier 1 drill depth bonus = +1");
        assertEquals(2, ZoltraakChargeMath.computeDrillDepthBonus(1.0f), "Tier 2 drill depth bonus = +2");
        assertEquals(8, ZoltraakChargeMath.computeBeamPulseTicks(0.0f), "0% pulse ticks = 8");
        assertEquals(22, ZoltraakChargeMath.computeBeamPulseTicks(1.0f), "100% pulse ticks = 22");
    }

    @UnitTest
    public void perPlayerRapidFireCooldownEnforcesIntervalAndProgressSafely() {
        // Never fired -> 0 remaining
        assertEquals(0, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1000L, Long.MIN_VALUE, 10), "No prior shot -> 0 CD");
        // Immediately on shot tick -> full 10 ticks (0.50s)
        assertEquals(10, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1000L, 1000L, 10), "Same tick -> 10t remaining");
        assertEquals(6, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1004L, 1000L, 10), "4 ticks later -> 6t remaining");
        assertEquals(1, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1009L, 1000L, 10), "9 ticks later -> 1t remaining");
        assertEquals(0, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1010L, 1000L, 10), "10 ticks later -> 0t (ready)");
        assertEquals(0, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1250L, 1000L, 10), "Long after -> 0t");
        // World time jump backwards -> fails open (0t)
        assertEquals(0, ZoltraakChargeMath.computeRemainingFireCooldownTicks(500L, 1000L, 10), "Negative elapsed -> 0t safe reset");
        // Disabled/zero interval -> 0t
        assertEquals(0, ZoltraakChargeMath.computeRemainingFireCooldownTicks(1000L, 1000L, 0), "Zero interval -> 0t");

        // Normalized HUD recovery sweep progress
        assertNear(0.0f, ZoltraakChargeMath.computeFireCooldownProgress(0.0f, 10), 1.0e-5f, "0t remaining -> 0.0");
        assertNear(0.5f, ZoltraakChargeMath.computeFireCooldownProgress(5.0f, 10), 1.0e-5f, "5/10t remaining -> 0.5");
        assertNear(1.0f, ZoltraakChargeMath.computeFireCooldownProgress(10.0f, 10), 1.0e-5f, "10/10t remaining -> 1.0");
        assertNear(1.0f, ZoltraakChargeMath.computeFireCooldownProgress(15.0f, 10), 1.0e-5f, "Clamps >1.0 to 1.0");
        assertNear(0.0f, ZoltraakChargeMath.computeFireCooldownProgress(Float.NaN, 10), 1.0e-5f, "NaN safe -> 0.0");
    }

    @UnitTest
    public void commonConfigDefaultsMatchConvergentSpecification() {
        assertEquals(100, ZoltraakCinematicConfig.getConvergentMaxChargeTicks(), "Default max charge = 100 ticks (5.0s)");
        assertEquals(10, ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks(), "Default per-player shot CD = 10 ticks (0.5s)");
        assertNear(1.2, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier(), 1.0e-6, "Default base mana mult = 1.2x");
        assertNear(2.4, ZoltraakCinematicConfig.getConvergentFullChargeManaMultiplier(), 1.0e-6, "Default full mana mult = 2.4x");
        assertNear(8.0, ZoltraakCinematicConfig.getConvergentMaxDamageMultiplier(), 1.0e-6, "Default max damage mult = 8.0x");
        assertNear(1.35, ZoltraakCinematicConfig.getConvergentMaxSplashMultiplier(), 1.0e-6, "Default max splash mult = 1.35x");
    }
}
