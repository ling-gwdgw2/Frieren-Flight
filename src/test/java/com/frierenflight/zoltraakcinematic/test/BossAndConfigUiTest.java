// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierAbsorbEvent;
import com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierBreakEvent;
import com.frierenflight.zoltraakcinematic.api.event.ExplosionDetonateEvent;
import com.frierenflight.zoltraakcinematic.api.event.FlightManaDrainEvent;
import com.frierenflight.zoltraakcinematic.api.event.GargantuaDetonateEvent;
import com.frierenflight.zoltraakcinematic.api.event.QualPhaseChangeEvent;
import com.frierenflight.zoltraakcinematic.api.event.QualUnsealEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakBeamImpactEvent;
import com.frierenflight.zoltraakcinematic.config.ServerBalanceSnapshot;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.qa.QaMetrics;
import net.minecraft.world.phys.Vec3;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Qual Boss phase & raid health scaling,
 * ZoltraakConfigScreen compact resolution layout clamping (L10 lock),
 * and default client/common config invariants (M14 lock).
 */
public final class BossAndConfigUiTest {

    @UnitTest
    public void qualBossPhaseTransitionsMatchExactThresholds() {
        assertEquals(1, SpellMath.computeQualPhase(1.00f), "100% HP -> Phase 1");
        assertEquals(1, SpellMath.computeQualPhase(0.751f), "75.1% HP -> Phase 1");
        assertEquals(2, SpellMath.computeQualPhase(0.750f), "75.0% HP -> Phase 2");
        assertEquals(2, SpellMath.computeQualPhase(0.401f), "40.1% HP -> Phase 2");
        assertEquals(3, SpellMath.computeQualPhase(0.400f), "40.0% HP -> Phase 3");
        assertEquals(3, SpellMath.computeQualPhase(0.201f), "20.1% HP -> Phase 3");
        assertEquals(4, SpellMath.computeQualPhase(0.200f), "20.0% HP -> Phase 4");
        assertEquals(4, SpellMath.computeQualPhase(0.000f), "0.0% HP -> Phase 4");
    }

    @UnitTest
    public void qualBossRaidHealthScalingIsNonNegativeAndLinear() {
        assertNear(2000.0, SpellMath.computeQualScaledMaxHealth(0, 2000.0, 200.0), 1.0e-6, "0 players uses base health");
        assertNear(2000.0, SpellMath.computeQualScaledMaxHealth(1, 2000.0, 200.0), 1.0e-6, "Solo fight uses base health");
        assertNear(2200.0, SpellMath.computeQualScaledMaxHealth(2, 2000.0, 200.0), 1.0e-6, "2 players adds +200 HP");
        assertNear(2800.0, SpellMath.computeQualScaledMaxHealth(5, 2000.0, 200.0), 1.0e-6, "5 players adds +800 HP");
    }

    @UnitTest
    public void configScreenFooterStaysInsideViewportOnCompactHeights() {
        // L10 regression lock: Reset/Done buttons (height 20) must never overflow below screenHeight
        int[] heights = {160, 180, 200, 210, 216, 222, 228, 270, 360, 540};
        for (int h : heights) {
            int footerY = SpellMath.computeConfigFooterY(h);
            assertTrue(footerY >= 80, "footerY must remain below header for height=" + h + " (got " + footerY + ")");
            assertTrue(footerY + 20 <= h, "Footer buttons (y+20) must fit inside screen height=" + h + " (got " + (footerY + 20) + ")");
        }
        // Normal resolutions preserve exact original layout
        assertEquals(334, SpellMath.computeConfigFooterY(360), "Standard height 360 uses height - 26");
        assertEquals(202, SpellMath.computeConfigFooterY(224), "Height 224 uses 202 (bottom 222 <= 224)");
    }

    @UnitTest
    public void configScreenExplosionTabCompressesGracefully() {
        // Normal height (360) keeps full 22px step and 19px button height
        int[] normal = SpellMath.computeExplosionTabMetrics(66, SpellMath.computeConfigFooterY(360), 20);
        assertEquals(64, normal[0], "Standard rowY");
        assertEquals(22, normal[1], "Standard rowStep");
        assertEquals(19, normal[2], "Standard rowH");

        // Compact height (200) compresses rowStep/rowH without collapsing below minimum readable height
        int compactFooter = SpellMath.computeConfigFooterY(200);
        int[] compact = SpellMath.computeExplosionTabMetrics(66, compactFooter, 20);
        assertTrue(compact[1] < 22 && compact[1] >= 16, "Compact rowStep compresses into [16, 21], got " + compact[1]);
        assertTrue(compact[2] >= 14 && compact[2] <= compact[1] - 2, "Compact rowH stays readable with gap, got " + compact[2]);
    }

    @UnitTest
    public void clientAndCommonConfigDefaultsRespectInvariants() {
        // M14 regression lock: default WORLD_GLOW is SHADERS_ONLY -> inactive without shaders, active with shaders
        assertEquals("SHADERS_ONLY", ZoltraakCinematicClientConfig.getWorldGlow(), "Default world glow mode");
        assertFalse(ZoltraakCinematicClientConfig.isWorldGlowActive(false), "SHADERS_ONLY must be false without shaderpack");
        assertTrue(ZoltraakCinematicClientConfig.isWorldGlowActive(true), "SHADERS_ONLY must be true with shaderpack");
        assertEquals(72, ZoltraakCinematicClientConfig.getHoleSteps(), "Default MEDIUM hole quality uses 72 steps");

        assertNear(30.0, ZoltraakCinematicConfig.getBaseManaPerSec(), 1.0e-6, "Default flight base mana/sec");
        assertNear(32.0, ZoltraakCinematicConfig.getBlastRadius(), 1.0e-6, "Default Gargantua blast radius");
        assertNear(22.0, ZoltraakCinematicConfig.getExplosionRadius(), 1.0e-6, "Default Explosion blast radius");
        assertTrue(ZoltraakCinematicConfig.isAutoFlyInAir(), "Default autoFlyInAir is true");
    }

    @UnitTest
    public void clientConfigNormalizersCoverAllWorldGlowHoleQualityAndViewAliases() {
        // M14 regression lock: SHADERS_ONLY vs ALWAYS vs OFF
        assertTrue(ZoltraakCinematicClientConfig.isWorldGlowActive("ALWAYS", false), "ALWAYS active without shaders");
        assertTrue(ZoltraakCinematicClientConfig.isWorldGlowActive("ALWAYS", true), "ALWAYS active with shaders");
        assertFalse(ZoltraakCinematicClientConfig.isWorldGlowActive("OFF", false), "OFF inactive without shaders");
        assertFalse(ZoltraakCinematicClientConfig.isWorldGlowActive("OFF", true), "OFF inactive with shaders");
        assertFalse(ZoltraakCinematicClientConfig.isWorldGlowActive("SHADERS_ONLY", false), "SHADERS_ONLY inactive without shaders");
        assertTrue(ZoltraakCinematicClientConfig.isWorldGlowActive("SHADERS_ONLY", true), "SHADERS_ONLY active with shaders");
        assertFalse(ZoltraakCinematicClientConfig.isWorldGlowActive(null, false), "Null world glow falls back to SHADERS_ONLY");

        assertEquals(32, ZoltraakCinematicClientConfig.holeStepsForQuality("LOW"), "LOW quality -> 32 steps");
        assertEquals(72, ZoltraakCinematicClientConfig.holeStepsForQuality("MEDIUM"), "MEDIUM quality -> 72 steps");
        assertEquals(96, ZoltraakCinematicClientConfig.holeStepsForQuality("HIGH"), "HIGH quality -> 96 steps");
        assertEquals(128, ZoltraakCinematicClientConfig.holeStepsForQuality("ULTRA"), "ULTRA quality -> 128 steps");
        assertEquals(72, ZoltraakCinematicClientConfig.holeStepsForQuality("invalid"), "Unknown quality falls back to MEDIUM (72)");
        assertEquals(72, ZoltraakCinematicClientConfig.holeStepsForQuality(null), "Null quality falls back to MEDIUM (72)");

        assertEquals("MINIMAL", ZoltraakCinematicClientConfig.normalizeViewMode("light"), "Legacy alias 'light' -> MINIMAL");
        assertEquals("EDGE_ONLY", ZoltraakCinematicClientConfig.normalizeViewMode("perimeter"), "Legacy alias 'perimeter' -> EDGE_ONLY");
        assertEquals("FULL", ZoltraakCinematicClientConfig.normalizeViewMode(" full "), "FULL trimmed & normalized");
        assertEquals("CENTER_FADE", ZoltraakCinematicClientConfig.normalizeViewMode("garbage"), "Unknown view falls back to CENTER_FADE");
        assertEquals("CENTER_FADE", ZoltraakCinematicClientConfig.normalizeViewMode(null), "Null view falls back to CENTER_FADE");

        assertEquals("STAFF_BEAM", ZoltraakCinematicClientConfig.getFirstPersonBeamStyle(), "Default 1st-person beam style is STAFF_BEAM");
        assertEquals("WORLD_POV", ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle("world_pov"), "WORLD_POV normalized");
        assertEquals("WORLD_POV", ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle("world"), "Alias 'world' -> WORLD_POV");
        assertEquals("OVER_SHOULDER", ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle("over_shoulder"), "OVER_SHOULDER normalized");
        assertEquals("OVER_SHOULDER", ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle("shoulder"), "Alias 'shoulder' -> OVER_SHOULDER");
        assertEquals("STAFF_BEAM", ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle("garbage"), "Unknown beam style falls back to STAFF_BEAM");
        assertEquals("STAFF_BEAM", ZoltraakCinematicClientConfig.normalizeFirstPersonBeamStyle(null), "Null beam style falls back to STAFF_BEAM");
    }

    @UnitTest
    public void serverBalanceSnapshotSanitizesBoundsAndAppliesOverlaySafely() {
        ServerBalanceSnapshot def = ServerBalanceSnapshot.defaults();
        assertNear(128.0, def.beamRange(), 1.0e-6, "Default beamRange");
        assertNear(0.34, def.barrageHoming(), 1.0e-6, "Default barrageHoming included in 31-field snapshot");
        assertNear(72.0, def.explosionCastRange(), 1.0e-6, "Default explosionCastRange");
        assertNear(56.0, def.gargantuaCastRange(), 1.0e-6, "Default gargantuaCastRange");
        assertNear(0.10, def.staffCastSpeedBonus(), 1.0e-6, "Default staffCastSpeedBonus is 0.10");
        assertNear(0.15, def.staffManaRegenBonus(), 1.0e-6, "Default staffManaRegenBonus is 0.15");
        assertNear(1.25, def.mirrorRefractionReflectMultiplier(), 1.0e-6, "Default mirrorRefractionReflectMultiplier is 1.25");
        assertEquals(100, def.convergentMaxChargeTicks(), "Default convergentMaxChargeTicks is 100");
        assertEquals(10, def.convergentMinFireIntervalTicks(), "Default convergentMinFireIntervalTicks is 10");
        assertNear(1.2, def.convergentBaseManaMultiplier(), 1.0e-6, "Default convergentBaseManaMultiplier is 1.2");
        assertNear(2.4, def.convergentFullChargeManaMultiplier(), 1.0e-6, "Default convergentFullChargeManaMultiplier is 2.4");
        assertNear(2.85, def.convergentMaxDamageMultiplier(), 1.0e-6, "Default convergentMaxDamageMultiplier is 2.85");
        assertNear(1.35, def.convergentMaxSplashMultiplier(), 1.0e-6, "Default convergentMaxSplashMultiplier is 1.35");
        assertNear(0.10, ZoltraakCinematicConfig.getStaffCastSpeedBonus(), 1.0e-6, "Config fallback staffCastSpeedBonus is 0.10");
        assertNear(0.15, ZoltraakCinematicConfig.getStaffManaRegenBonus(), 1.0e-6, "Config fallback staffManaRegenBonus is 0.15");
        assertNear(1.25, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier(), 1.0e-6, "Config fallback mirrorRefractionReflectMultiplier is 1.25");

        // Sanitizer must clamp out-of-range, negative, and NaN/Infinity inputs
        ServerBalanceSnapshot clamped = ServerBalanceSnapshot.sanitized(
                Double.NaN, 9999.0, -5.0, Double.POSITIVE_INFINITY, -1.0,
                99.0, 1, 9999, 2.0, Double.NaN,
                0.0, 10,
                Double.NEGATIVE_INFINITY, 99.0, false,
                5.0, 99999.0, 5.0,
                0.0, 100.0, 999, 500.0,
                5.0, -1.0,
                9.0,
                999, 1, Double.NaN, 99.0, -2.0, 0.1
        );
        assertNear(128.0, clamped.beamRange(), 1.0e-6, "NaN beamRange falls back to 128.0");
        assertNear(512.0, clamped.greatBeamRange(), 1.0e-6, "greatBeamRange clamps to max 512.0");
        assertNear(0.1, clamped.beamDamageScale(), 1.0e-6, "beamDamageScale clamps to min 0.1");
        assertNear(12.0, clamped.beamSplashRadius(), 1.0e-6, "Infinity beamSplashRadius falls back to 12.0");
        assertNear(0.0, clamped.greatBeamSplashRadius(), 1.0e-6, "Negative greatBeamSplashRadius clamps to 0.0");
        assertNear(0.34, clamped.barrageHoming(), 1.0e-6, "NaN barrageHoming falls back to 0.34");
        assertEquals(4, clamped.barrageFireInterval(), "barrageFireInterval clamps to min 4");
        assertEquals(200, clamped.barrageLifeTicks(), "barrageLifeTicks clamps to max 200");
        assertFalse(clamped.autoFlyInAir(), "autoFlyInAir boolean preserved");
        assertNear(160.0, clamped.explosionCastRange(), 1.0e-6, "explosionCastRange clamps to max 160.0");
        assertNear(1.0, clamped.staffCastSpeedBonus(), 1.0e-6, "staffCastSpeedBonus clamps to max 1.0");
        assertNear(0.0, clamped.staffManaRegenBonus(), 1.0e-6, "staffManaRegenBonus clamps to min 0.0");
        assertNear(2.5, clamped.mirrorRefractionReflectMultiplier(), 1.0e-6, "mirrorRefractionReflectMultiplier clamps to max 2.5");
        assertEquals(200, clamped.convergentMaxChargeTicks(), "convergentMaxChargeTicks clamps to max 200");
        assertEquals(2, clamped.convergentMinFireIntervalTicks(), "convergentMinFireIntervalTicks clamps to min 2");
        assertNear(1.2, clamped.convergentBaseManaMultiplier(), 1.0e-6, "NaN convergentBaseManaMultiplier falls back to 1.2");
        assertNear(6.0, clamped.convergentFullChargeManaMultiplier(), 1.0e-6, "convergentFullChargeManaMultiplier clamps to max 6.0");
        assertNear(1.0, clamped.convergentMaxDamageMultiplier(), 1.0e-6, "convergentMaxDamageMultiplier clamps to min 1.0");
        assertNear(0.55, clamped.convergentMaxSplashMultiplier(), 1.0e-6, "convergentMaxSplashMultiplier clamps to min 0.55");

        // Overlay lifecycle: apply -> getters reflect remote server -> captureSnapshot ignores overlay -> clear restores defaults
        try {
            ServerBalanceSnapshot remote = ServerBalanceSnapshot.sanitized(
                    64.0, 120.0, 2.5, 0.0, 10.0,
                    1.75, 10, 80, 96.0, 0.55,
                    1.5, 300,
                    20.0, 2.0, false,
                    80.0, 500.0, 40.0,
                    1.4, 30.0, 90, 48.0,
                    0.35, 0.50,
                    1.85,
                    80, 14, 1.5, 3.0, 2.4, 1.2
            );
            ZoltraakCinematicConfig.applySyncedSnapshot(remote);
            assertTrue(ZoltraakCinematicConfig.hasSyncedSnapshot(), "Overlay active after apply");
            assertNear(2.5, ZoltraakCinematicConfig.getBeamDamageScale(), 1.0e-6, "Beam damage scale reflects overlay");
            assertNear(0.0, ZoltraakCinematicConfig.getBeamSplashRadius(), 1.0e-6, "Zero splash radius reflects overlay");
            assertNear(0.55, ZoltraakCinematicConfig.getBarrageHoming(), 1.0e-6, "Barrage homing reflects overlay");
            assertNear(48.0, ZoltraakCinematicConfig.getExplosionCastRange(), 1.0e-6, "Explosion cast range reflects overlay");
            assertNear(0.35, ZoltraakCinematicConfig.getStaffCastSpeedBonus(), 1.0e-6, "Staff cast speed reflects overlay");
            assertNear(1.85, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier(), 1.0e-6, "Mirror refraction multiplier reflects overlay");
            assertEquals(80, ZoltraakCinematicConfig.getConvergentMaxChargeTicks(), "convergentMaxChargeTicks reflects overlay");
            assertEquals(14, ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks(), "convergentMinFireIntervalTicks reflects overlay");
            assertNear(1.5, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier(), 1.0e-6, "convergentBaseManaMultiplier reflects overlay");
            assertNear(3.0, ZoltraakCinematicConfig.getConvergentFullChargeManaMultiplier(), 1.0e-6, "convergentFullChargeManaMultiplier reflects overlay");
            assertNear(2.4, ZoltraakCinematicConfig.getConvergentMaxDamageMultiplier(), 1.0e-6, "convergentMaxDamageMultiplier reflects overlay");
            assertNear(1.2, ZoltraakCinematicConfig.getConvergentMaxSplashMultiplier(), 1.0e-6, "convergentMaxSplashMultiplier reflects overlay");
            assertFalse(ZoltraakCinematicConfig.isAutoFlyInAir(), "autoFlyInAir reflects overlay");

            // captureSnapshot must ALWAYS read local defaults/SPEC, never the remote overlay
            ServerBalanceSnapshot localCaptured = ZoltraakCinematicConfig.captureSnapshot();
            assertNear(1.0, localCaptured.beamDamageScale(), 1.0e-6, "captureSnapshot ignores remote overlay");
            assertNear(72.0, localCaptured.explosionCastRange(), 1.0e-6, "captureSnapshot keeps local explosionCastRange");
            assertNear(1.25, localCaptured.mirrorRefractionReflectMultiplier(), 1.0e-6, "captureSnapshot keeps local mirrorRefractionReflectMultiplier");
            assertEquals(10, localCaptured.convergentMinFireIntervalTicks(), "captureSnapshot keeps local convergentMinFireIntervalTicks");
            assertNear(1.35, localCaptured.convergentMaxSplashMultiplier(), 1.0e-6, "captureSnapshot keeps local convergentMaxSplashMultiplier");
        } finally {
            ZoltraakCinematicConfig.clearSyncedSnapshot();
        }
        assertFalse(ZoltraakCinematicConfig.hasSyncedSnapshot(), "Overlay cleared cleanly");
        assertNear(1.0, ZoltraakCinematicConfig.getBeamDamageScale(), 1.0e-6, "Cleared overlay restores local default");
        assertNear(1.25, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier(), 1.0e-6, "Cleared overlay restores default mirrorRefractionReflectMultiplier");
        assertEquals(10, ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks(), "Cleared overlay restores default convergentMinFireIntervalTicks");
        assertNear(1.35, ZoltraakCinematicConfig.getConvergentMaxSplashMultiplier(), 1.0e-6, "Cleared overlay restores default convergentMaxSplashMultiplier");
        assertNear(1.0, ZoltraakCinematicConfig.getPvpDamageMultiplier(), 1.0e-6, "Default pvpDamageMultiplier is 1.0");
        assertEquals(2, ZoltraakCinematicConfig.getMaxActiveGargantuasPerLevel(), "Default maxActiveGargantuasPerLevel is 2");
        assertEquals(3, ZoltraakCinematicConfig.getMaxActiveExplosionsPerLevel(), "Default maxActiveExplosionsPerLevel is 3");
        assertEquals(128, ZoltraakCinematicConfig.getGargantuaMaxEntitiesPerTick(), "Default gargantuaMaxEntitiesPerTick is 128");
        assertTrue(ZoltraakCinematicConfig.isAllowInventorySpellbookHotkeys(), "Default allowInventorySpellbookHotkeys is true");
        assertTrue(ZoltraakCinematicConfig.isQualRaidBonusDropsEnabled(), "Default qualRaidBonusDrops is true");

        // Dead config removal regression lock
        assertFalse(hasDeclaredMember(ZoltraakCinematicConfig.class, "KINGS_TOMB_ENABLE_B1_MIMIC_TRAPS"),
                "Dead config KINGS_TOMB_ENABLE_B1_MIMIC_TRAPS must remain removed");
        assertFalse(hasDeclaredMember(ZoltraakCinematicConfig.class, "isKingsTombEnableB1MimicTraps"),
                "Dead getter isKingsTombEnableB1MimicTraps must remain removed");

        // Spiegel / Echo cap & King's Tomb default invariants
        assertTrue(ZoltraakCinematicConfig.getKingsTombMinSpawnDistance() <= ZoltraakCinematicConfig.getKingsTombMaxSpawnDistance(),
                "Default King's Tomb min spawn distance must be <= max spawn distance");
        assertNear(620.0, com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath.computeFrierenEchoMaxHealth(
                6, 260.0, 200.0, com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath.DEFAULT_ECHO_MAX_HEALTH_CAP),
                1.0e-6, "Echo raid HP clamps at DEFAULT_ECHO_MAX_HEALTH_CAP (620.0)");
    }

    private static boolean hasDeclaredMember(Class<?> type, String name) {
        for (java.lang.reflect.Field f : type.getDeclaredFields()) {
            if (f.getName().equals(name)) {
                return true;
            }
        }
        for (java.lang.reflect.Method m : type.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    @UnitTest
    public void publicGameplayEventsSupportJavaBeanAccessorsSanitizationAndCancellation() {
        Vec3 pos = new Vec3(10.0, 64.0, -5.0);

        ZoltraakBeamImpactEvent beamEv = new ZoltraakBeamImpactEvent(
                null, null, null, pos, false, false, true, false, 40.0f, 12.0d, true);
        assertFalse(beamEv.isDidImpact(), "Mid-air beam fires with didImpact=false");
        assertTrue(beamEv.isCorrupted(), "Corrupted flag preserved");
        assertFalse(beamEv.isGreatBeam(), "Great beam flag preserved");
        beamEv.setDamage(Float.NaN);
        assertNear(0.0f, beamEv.getDamage(), 1.0e-6f, "NaN damage sanitizes to 0");
        beamEv.setDamage(55.0f);
        beamEv.setSplashRadius(-3.0d);
        beamEv.setAllowBlockBreaking(false);
        assertNear(55.0f, beamEv.getDamage(), 1.0e-6f, "Updated beam damage");
        assertNear(0.0d, beamEv.getSplashRadius(), 1.0e-6d, "Negative splash radius clamps to 0");
        assertFalse(beamEv.isAllowBlockBreaking(), "allowBlockBreaking updated");
        beamEv.setCanceled(true);
        assertTrue(beamEv.isCanceled(), "Beam impact event is cancellable");

        DefenseBarrierAbsorbEvent absorbEv = new DefenseBarrierAbsorbEvent(null, null, null, pos, 25.0f);
        assertNear(25.0f, absorbEv.getOriginalAmount(), 1.0e-6f, "Original amount preserved");
        assertNear(0.0f, absorbEv.getCurrentCapacity(), 1.0e-6f, "Null barrier returns 0 capacity safely");
        absorbEv.setAbsorbAmount(10.0f);
        assertNear(10.0f, absorbEv.getAbsorbAmount(), 1.0e-6f, "Absorb amount updated");
        absorbEv.setCanceled(true);
        assertTrue(absorbEv.isCanceled(), "Barrier absorb event is cancellable");

        DefenseBarrierBreakEvent breakEv = new DefenseBarrierBreakEvent(null, null, null, pos, 30.0f);
        assertNear(30.0f, breakEv.getAbsorbedAmount(), 1.0e-6f, "Barrier break absorbedAmount preserved");

        GargantuaDetonateEvent gargEv = new GargantuaDetonateEvent(null, null, null, pos, 12, 800.0f, 32.0d);
        assertEquals(12, gargEv.getSwallowedCount(), "Swallowed count preserved");
        gargEv.setBlastDamage(400.0f);
        gargEv.setBlastRadius(16.0d);
        assertNear(400.0f, gargEv.getBlastDamage(), 1.0e-6f, "Gargantua blastDamage updated");
        assertNear(16.0d, gargEv.getBlastRadius(), 1.0e-6d, "Gargantua blastRadius updated");
        gargEv.setCanceled(true);
        assertTrue(gargEv.isCanceled(), "Gargantua detonate event is cancellable");

        ExplosionDetonateEvent expEv = new ExplosionDetonateEvent(null, null, null, pos, 1200.0f, 22.0f, true, true);
        expEv.setBaseDamage(600.0f);
        expEv.setRadius(14.0f);
        expEv.setBreakBlocks(false);
        expEv.setVolcanicCrater(false);
        assertNear(600.0f, expEv.getBaseDamage(), 1.0e-6f, "Explosion baseDamage updated");
        assertNear(14.0f, expEv.getRadius(), 1.0e-6f, "Explosion radius updated");
        assertFalse(expEv.isBreakBlocks(), "Explosion breakBlocks updated");
        assertFalse(expEv.isVolcanicCrater(), "Explosion volcanicCrater updated");
        expEv.setCanceled(true);
        assertTrue(expEv.isCanceled(), "Explosion detonate event is cancellable");

        FlightManaDrainEvent flightEv = new FlightManaDrainEvent(null, null, 3, 24.0d, 1.5f);
        assertEquals(3, flightEv.getSpellLevel(), "Flight spellLevel preserved");
        assertNear(1.0f, flightEv.getDrainMultiplier(), 1.0e-6f, "Default drainMultiplier is 1.0");
        flightEv.setDrainMultiplier(0.5f);
        assertNear(0.5f, flightEv.getDrainMultiplier(), 1.0e-6f, "Flight drainMultiplier updated");
        flightEv.setDrainMultiplier(Float.POSITIVE_INFINITY);
        assertNear(0.0f, flightEv.getDrainMultiplier(), 1.0e-6f, "Non-finite drainMultiplier sanitizes to 0");
        flightEv.setCanceled(true);
        assertTrue(flightEv.isCanceled(), "Flight mana drain event is cancellable");

        QualUnsealEvent unsealEv = new QualUnsealEvent(null, null, null);
        assertNull(unsealEv.getPos(), "QualUnsealEvent accepts nullable BlockPos in offline tests");
        assertNull(unsealEv.getDenyMessage(), "QualUnsealEvent denyMessage defaults to null");
        unsealEv.setDenyMessage(null);
        assertNull(unsealEv.getDenyMessage(), "QualUnsealEvent accepts null denyMessage");
        unsealEv.setCanceled(true);
        assertTrue(unsealEv.isCanceled(), "QualUnsealEvent is cancellable");

        QualPhaseChangeEvent phaseEv = new QualPhaseChangeEvent(null, null, 1, 2);
        assertEquals(1, phaseEv.getOldPhase(), "QualPhaseChangeEvent oldPhase");
        assertEquals(2, phaseEv.getNewPhase(), "QualPhaseChangeEvent newPhase");
    }

    @UnitTest
    public void qaMetricsSummarizesNanosecondsPercentilesAndEvaluatesPassThreshold() {
        assertEquals(0, QaMetrics.summarizeNanos(new long[]{0L, -5L}, 2).count(), "Non-positive samples excluded");
        assertFalse(QaMetrics.evaluateStressPass(QaMetrics.TickStats.EMPTY, 45.0d, 0), "Empty stats must not pass");

        long[] samples = new long[20];
        for (int i = 0; i < 20; i++) {
            samples[i] = (i + 1) * 1_000_000L; // 1.0ms .. 20.0ms
        }
        QaMetrics.TickStats stats = QaMetrics.summarizeNanos(samples, samples.length);
        assertEquals(20, stats.count(), "All 20 valid samples counted");
        assertNear(10.5d, stats.avgMspt(), 1.0e-5d, "Average MSPT = 10.5ms");
        assertNear(10.0d, stats.p50Mspt(), 1.0e-5d, "p50 MSPT = 10.0ms");
        assertNear(19.0d, stats.p95Mspt(), 1.0e-5d, "p95 MSPT = 19.0ms");
        assertNear(20.0d, stats.maxMspt(), 1.0e-5d, "max MSPT = 20.0ms");

        assertTrue(QaMetrics.evaluateStressPass(stats, 45.0d, 0), "Passes when p95 <= 45ms and 0 leftovers");
        assertFalse(QaMetrics.evaluateStressPass(stats, 18.0d, 0), "Fails when p95 > threshold");
        assertFalse(QaMetrics.evaluateStressPass(stats, 45.0d, 1), "Fails when cleanup leaves surviving entities");
        assertNear(16.0d, QaMetrics.bytesToMegabytes(16L * 1024L * 1024L), 1.0e-6d, "bytesToMegabytes conversion");
    }

    @UnitTest
    public void activeIdRegistryPrunesStaleIdsAndSupportsLeaveCleanup() {
        com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks.ActiveIdRegistry<String> reg =
                new com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks.ActiveIdRegistry<>();
        reg.register("minecraft:overworld", 101);
        reg.register("minecraft:overworld", 102);
        reg.register("minecraft:the_nether", 201);

        assertEquals(2, reg.countAlive("minecraft:overworld", id -> true), "Overworld tracks 2 active IDs");
        assertEquals(1, reg.countAlive("minecraft:the_nether", id -> true), "Nether tracks 1 active ID");

        // Simulate EntityLeaveLevelEvent (e.g. UNLOADED_TO_CHUNK) removing ID 101
        reg.unregister("minecraft:overworld", 101);
        assertEquals(1, reg.countAlive("minecraft:overworld", id -> true), "Unregister decrements dimension count");

        // Simulate stale ID 102 missing/removed from EntityLookup -> auto-pruned on query
        assertFalse(reg.hasAnyAlive("minecraft:overworld", id -> id != 102), "Stale ID pruned cleanly to 0");
        assertEquals(0, reg.countAlive("minecraft:overworld", id -> true), "Pruned ID stays removed permanently");

        // Other dimension unaffected until clearAll()
        assertTrue(reg.hasAnyAlive("minecraft:the_nether", id -> true), "Nether ID remains intact");
        reg.clearAll();
        assertEquals(0, reg.countAlive("minecraft:the_nether", id -> true), "clearAll empties all dimensions");
    }

    @UnitTest
    public void forgeAttackHandoffStackPreservesOuterEntriesDuringNestedDamage() {
        com.frierenflight.zoltraakcinematic.event.DefenseBarrierInterceptor.AttackHandoffStack stack =
                new com.frierenflight.zoltraakcinematic.event.DefenseBarrierInterceptor.AttackHandoffStack();
        Object srcOuter = new Object();
        Object srcNested = new Object();

        stack.push(10, srcOuter, 4.0f, 1000L);
        stack.push(20, srcNested, 2.5f, 1000L);
        assertEquals(2, stack.size(), "Both outer and nested handoffs coexist on stack");

        var nestedMatch = stack.consumeMatch(20, srcNested, 1000L);
        assertTrue(nestedMatch != null, "Nested hit consumes its own handoff");
        assertNear(2.5f, nestedMatch.absorbedDelta(), 1.0e-6f, "Nested absorbedDelta preserved");
        assertEquals(1, stack.size(), "Outer handoff survives nested damage");

        var outerMatch = stack.consumeMatch(10, srcOuter, 1000L);
        assertTrue(outerMatch != null, "Outer hit still consumes its handoff after nested damage");
        assertNear(4.0f, outerMatch.absorbedDelta(), 1.0e-6f, "Outer absorbedDelta preserved");
        assertEquals(0, stack.size(), "Stack empty after consuming both entries");

        // Stale handoff from previous tick is pruned automatically on next tick
        stack.push(10, srcOuter, 3.0f, 1000L);
        assertNull(stack.consumeMatch(10, srcOuter, 1001L), "Stale handoff from prior tick must not match");
        assertEquals(0, stack.size(), "Stale entry pruned cleanly");
    }

    @UnitTest
    public void beamBarrierPassthroughAndDetonateRadiusClampsHonorApiContracts() {
        // HIGH #4: Canceled DefenseBarrierAbsorbEvent (absorbed == 0) lets damaging beams pass through
        assertFalse(SpellMath.shouldBarrierStopBeam(false, true, 30.0f, 0.0f),
                "Normal beam must pass through when DefenseBarrierAbsorbEvent canceled (absorbed=0)");
        assertFalse(SpellMath.shouldBarrierStopBeam(true, true, 30.0f, 0.0f),
                "Corrupted beam must pass through when DefenseBarrierAbsorbEvent canceled (absorbed=0)");
        assertTrue(SpellMath.shouldBarrierStopBeam(false, true, 30.0f, 10.0f),
                "Normal beam stops when barrier absorbed > 0 damage");
        assertFalse(SpellMath.shouldBarrierStopBeam(true, false, 30.0f, 10.0f),
                "Corrupted beam pierces through when it shatters barrier with leftover damage");
        assertTrue(SpellMath.shouldBarrierStopBeam(false, true, 0.0f, 0.0f),
                "Zero-damage visual beam stops at barrier surface");

        // MEDIUM #3: Crater radius scaling without 4-block floor & upper-bound clamps on detonate events
        assertNear(1.44d, SpellMath.computeExplosionCraterRadius(2.0d), 1.0e-6d, "Small radius 2.0 does not floor to 4.0");
        assertNear(0.8d, SpellMath.computeExplosionCraterRadius(0.8d), 1.0e-6d, "Tiny radius stays bounded by resolvedRadius");
        assertNear(15.84d, SpellMath.computeExplosionCraterRadius(22.0d), 1.0e-6d, "Default radius 22.0 scales by 0.72x");
        assertNear(0.0d, SpellMath.computeExplosionCraterRadius(0.0d), 1.0e-6d, "Zero radius produces 0 crater");

        Vec3 pos = new Vec3(0.0, 64.0, 0.0);
        ExplosionDetonateEvent expEv = new ExplosionDetonateEvent(null, null, null, pos, 100.0f, 999.0f, true, false);
        assertNear(ExplosionDetonateEvent.MAX_RADIUS, expEv.getRadius(), 1.0e-6f, "ExplosionDetonateEvent constructor clamps radius <= 128");
        expEv.setRadius(500.0f);
        assertNear(ExplosionDetonateEvent.MAX_RADIUS, expEv.getRadius(), 1.0e-6f, "ExplosionDetonateEvent setRadius clamps radius <= 128");

        GargantuaDetonateEvent gargEv = new GargantuaDetonateEvent(null, null, null, pos, 5, 500.0f, 9999.0d);
        assertNear(GargantuaDetonateEvent.MAX_BLAST_RADIUS, gargEv.getBlastRadius(), 1.0e-6d, "GargantuaDetonateEvent constructor clamps blastRadius <= 256");
        gargEv.setBlastRadius(1000.0d);
        assertNear(GargantuaDetonateEvent.MAX_BLAST_RADIUS, gargEv.getBlastRadius(), 1.0e-6d, "GargantuaDetonateEvent setBlastRadius clamps blastRadius <= 256");
    }

    @UnitTest
    public void hudHelpersComputeQualTrailPhasesAndFlightAnchorSafely() {
        // Delayed damage trail: instant catch-up on heal, hold freeze, clamped linear decay, NaN/negative guards
        assertNear(0.80f, SpellMath.advanceBossDamageTrail(0.50f, 0.80f, 0.1f, false), 1.0e-5f,
                "Trail catches up immediately when boss heals");
        assertNear(0.80f, SpellMath.advanceBossDamageTrail(0.80f, 0.40f, 0.25f, true), 1.0e-5f,
                "Trail holds steady while holdActive is true");
        assertNear(0.62f, SpellMath.advanceBossDamageTrail(0.80f, 0.40f, 0.50f, false), 1.0e-5f,
                "Trail decays by 0.36/s at dt=0.5s");
        assertNear(0.62f, SpellMath.advanceBossDamageTrail(0.80f, 0.40f, 5.0f, false), 1.0e-5f,
                "Trail clamps dtSeconds at 0.5s");
        assertNear(0.40f, SpellMath.advanceBossDamageTrail(0.45f, 0.40f, 0.50f, false), 1.0e-5f,
                "Trail clamps down to currentProgress");
        assertNear(0.0f, SpellMath.advanceBossDamageTrail(Float.NaN, Float.NaN, 0.1f, false), 1.0e-5f,
                "NaN trail/progress sanitize to 0");
        assertNear(0.75f, SpellMath.advanceBossDamageTrail(0.75f, 0.25f, -1.0f, false), 1.0e-5f,
                "Negative dtSeconds keeps trail unchanged");

        // Qual Boss Bar phase labels
        assertEquals("PHASE I", SpellMath.resolveQualPhaseLabel(1, false), "Phase 1 label");
        assertEquals("PHASE II", SpellMath.resolveQualPhaseLabel(2, false), "Phase 2 label");
        assertEquals("PHASE III", SpellMath.resolveQualPhaseLabel(3, false), "Phase 3 label");
        assertEquals("OVERDRIVE", SpellMath.resolveQualPhaseLabel(4, false), "Phase 4 label");
        assertEquals("CATACLYSM", SpellMath.resolveQualPhaseLabel(2, true), "Cataclysmic overrides phase label");

        // Spiegel Boss Bar labels (Frieren Echo & Spiegel Core)
        assertEquals("PHASE I", SpellMath.resolveFrierenEchoPhaseLabel(1, false, false), "Echo Phase 1");
        assertEquals("PHASE II", SpellMath.resolveFrierenEchoPhaseLabel(2, false, false), "Echo Phase 2");
        assertEquals("PHASE III", SpellMath.resolveFrierenEchoPhaseLabel(3, false, false), "Echo Phase 3");
        assertEquals("HEIGHT OF MAGIC", SpellMath.resolveFrierenEchoPhaseLabel(3, false, true), "Echo Height of Magic telegraph");
        assertEquals("BLINDSPOT", SpellMath.resolveFrierenEchoPhaseLabel(3, true, true), "Blindspot overrides Echo label");
        assertEquals("SHIELDED", SpellMath.resolveSpiegelCoreStatusLabel(false, 0, false), "Core Shielded");
        assertEquals("BLINDSPOT!", SpellMath.resolveSpiegelCoreStatusLabel(false, 0, true), "Core Blindspot window");
        assertEquals("EXPOSED 28s", SpellMath.resolveSpiegelCoreStatusLabel(true, 28, false), "Core Exposed countdown");
        assertEquals("EXPOSED 1s", SpellMath.resolveSpiegelCoreStatusLabel(true, 0, true), "Core Exposed clamps >=1s");

        // Compact 0.80x Boss Bar & Unified Single Spiegel Encounter Bar invariants
        assertNear(0.80f, SpellMath.BOSS_HUD_SCALE, 1.0e-6f, "Compact boss bar 0.80x scale aligns 228px frame with Vanilla 182px column");
        assertNear(182.4f, 228.0f * SpellMath.BOSS_HUD_SCALE, 1.0e-4f, "Scaled 228px boss bar matches Vanilla 182px width");
        assertEquals(2, SpellMath.computeCompactBossTopY(12), "First boss bar anchors flush at topY=2");
        assertEquals(40, SpellMath.computeCompactBossTopY(12 + SpellMath.COMPACT_BOSS_STACK_INCREMENT),
                "Second stacked boss bar anchors cleanly below 36px first bar");
        assertTrue(12 + SpellMath.COMPACT_BOSS_STACK_INCREMENT < 90,
                "Second boss bar stays well inside Vanilla guiHeight/3 (90px at 1080p GUI Scale 4)");

        assertFalse(SpellMath.shouldFocusSpiegelCoreInUnifiedBar(false, true, false),
                "Sealed Core with live Echo spotlights Frieren Echo");
        assertTrue(SpellMath.shouldFocusSpiegelCoreInUnifiedBar(false, true, true),
                "Stealth Blindspot Strike hit briefly spotlights Spiegel Core");
        assertTrue(SpellMath.shouldFocusSpiegelCoreInUnifiedBar(true, true, false),
                "Exposed Core always spotlights Spiegel Core countdown");
        assertTrue(SpellMath.shouldFocusSpiegelCoreInUnifiedBar(false, false, false),
                "Standalone Core without Echo spotlights Spiegel Core");

        assertEquals("30/30", SpellMath.formatUnifiedSpiegelSecondaryHp(30, 30, 100, false), "Full secondary HP readout");
        assertEquals("18", SpellMath.formatUnifiedSpiegelSecondaryHp(18, 30, 60, true), "Tight-space compact secondary HP readout");
        assertEquals("75%", SpellMath.formatUnifiedSpiegelSecondaryHp(-1, -1, 75, false), "Untracked entity falls back to clamped %");
        assertEquals("100%", SpellMath.formatUnifiedSpiegelSecondaryHp(-1, 0, 140, true), "Fallback % clamps to [0, 100]");

        // Flight HUD mana tiers
        assertEquals(0, SpellMath.resolveFlightManaTier(0.05f, true), "Creative stays cyan tier 0");
        assertEquals(2, SpellMath.resolveFlightManaTier(0.159f, false), "Below 16% -> critical crimson tier 2");
        assertEquals(2, SpellMath.resolveFlightManaTier(Float.NaN, false), "NaN mana ratio -> safe critical tier 2");
        assertEquals(1, SpellMath.resolveFlightManaTier(0.16f, false), "16% -> warning amber tier 1");
        assertEquals(1, SpellMath.resolveFlightManaTier(0.359f, false), "Below 36% -> warning amber tier 1");
        assertEquals(0, SpellMath.resolveFlightManaTier(0.36f, false), "36% and above -> healthy cyan tier 0");

        // Flight HUD Y anchor placement
        assertEquals(188, SpellMath.computeFlightHudY(240, true, false), "Creative uses height - 52");
        assertEquals(148, SpellMath.computeFlightHudY(240, false, false), "Survival standard uses height - 92");
        assertEquals(138, SpellMath.computeFlightHudY(240, false, true), "Survival extra rows uses height - 102");
        assertEquals(8, SpellMath.computeFlightHudY(40, false, true), "Tiny screen clamps safely to y=8");
    }

    @UnitTest
    public void tooltipThemeResolverMapsAll16ModItemsAnd8ScrollsWithoutTouchingOtherMods() {
        String modId = "zoltraak_cinematic";

        // Band 0: FRIEREN
        for (String item : new String[]{
                "frieren_staff", "ordinary_grimoire", "mirror_lotus_ring",
                "mana_concealment_pendant", "arcane_mana_crystal", "affinity_ring_ordinary_magic"
        }) {
            assertEquals(0, SpellMath.resolveTooltipThemeBand(modId, modId, item, false, null),
                    "FRIEREN item " + item + " -> band 0");
        }

        // Band 1: QUAL
        for (String item : new String[]{
                "elder_sage_grimoire", "horn_of_corruption", "corruption_core",
                "qual_sealing_stone", "qual_spawn_egg", "corrupted_zoltraak_scroll", "corrupted_barrage_scroll"
        }) {
            assertEquals(1, SpellMath.resolveTooltipThemeBand(modId, modId, item, false, null),
                    "QUAL item " + item + " -> band 1");
        }

        // Band 2: GARGANTUA
        for (String item : new String[]{
                "chronos_dilatation_watch", "singularity_shard", "gargantua_scroll", "affinity_ring_black_hole"
        }) {
            assertEquals(2, SpellMath.resolveTooltipThemeBand(modId, modId, item, false, null),
                    "GARGANTUA item " + item + " -> band 2");
        }

        // Band 3: EXPLOSION
        assertEquals(3, SpellMath.resolveTooltipThemeBand(modId, modId, "explosion_scroll", true, null),
                "explosion_scroll -> band 3");

        // Band 4: SPIEGEL (4 items + 2 Mirror scrolls)
        for (String item : new String[]{
                "spiegel_pedestal", "spiegel_shard", "spiegel_spawn_egg", "first_class_privilege"
        }) {
            assertEquals(4, SpellMath.resolveTooltipThemeBand(modId, modId, item, false, null),
                    "SPIEGEL item " + item + " -> band 4");
        }

        // Iron's Spells scrolls bound to all 12 mod spells
        assertEquals(0, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:zoltraak"), "scroll zoltraak -> 0");
        assertEquals(0, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:convergent_zoltraak"), "scroll convergent_zoltraak -> 0");
        assertEquals(0, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:zoltraak_barrage"), "scroll zoltraak_barrage -> 0");
        assertEquals(0, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:defense"), "scroll defense -> 0");
        assertEquals(0, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:flight"), "scroll flight -> 0");
        assertEquals(1, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:corrupted_zoltraak"), "scroll corrupted_zoltraak -> 1");
        assertEquals(1, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:corrupted_convergent_zoltraak"), "scroll corrupted_convergent_zoltraak -> 1");
        assertEquals(1, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:corrupted_barrage"), "scroll corrupted_barrage -> 1");
        assertEquals(2, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:gargantua"), "scroll gargantua -> 2");
        assertEquals(3, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:explosion"), "scroll explosion -> 3");
        assertEquals(4, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:mirror_refraction"), "scroll mirror_refraction -> 4");
        assertEquals(4, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "zoltraak_cinematic:mirror_clone"), "scroll mirror_clone -> 4");

        // Non-mod exclusions stay untouched (-1)
        assertEquals(-1, SpellMath.resolveTooltipThemeBand(modId, "minecraft", "diamond_sword", false, null), "Vanilla item untouched");
        assertEquals(-1, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "diamond_spell_book", false, "zoltraak_cinematic:zoltraak"), "Non-scroll ISS item untouched");
        assertEquals(-1, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, "irons_spellbooks:fireball"), "Foreign ISS scroll untouched");
        assertEquals(-1, SpellMath.resolveTooltipThemeBand(modId, "irons_spellbooks", "scroll", true, null), "Empty ISS scroll untouched");
    }
}
