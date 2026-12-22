// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;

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
    }
}
