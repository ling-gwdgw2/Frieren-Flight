// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.api.event.SpiegelAwakenEvent;
import com.frierenflight.zoltraakcinematic.api.event.SpiegelCloneSpawnEvent;
import com.frierenflight.zoltraakcinematic.api.event.SpiegelCoreShatterEvent;
import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;

import java.util.List;
import java.util.Set;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Spiegel Phase A domain logic, Mirror Clone spell snapshot safety,
 * and public Spiegel server events (zero Minecraft runtime boot required).
 */
public class SpiegelPhaseATest {

    @UnitTest
    public void testFrierenEchoHealthScalingAndCap() {
        assertNear(260.0d, SpiegelEncounterMath.computeFrierenEchoMaxHealth(1, 260.0d, 90.0d, 620.0d), 1e-6, "Solo HP");
        assertNear(350.0d, SpiegelEncounterMath.computeFrierenEchoMaxHealth(2, 260.0d, 90.0d, 620.0d), 1e-6, "2-player HP");
        assertNear(620.0d, SpiegelEncounterMath.computeFrierenEchoMaxHealth(10, 260.0d, 90.0d, 620.0d), 1e-6, "Capped HP");
        assertNear(260.0d, SpiegelEncounterMath.computeFrierenEchoMaxHealth(0, Double.NaN, 90.0d, 620.0d), 1e-6, "NaN guard");
    }

    @UnitTest
    public void testFrierenEchoPhaseTransitionsAndBlindspotCrit() {
        assertEquals(1, SpiegelEncounterMath.computeFrierenEchoPhase(1.0f), "Full HP -> Phase 1");
        assertEquals(1, SpiegelEncounterMath.computeFrierenEchoPhase(0.61f), "61% -> Phase 1");
        assertEquals(2, SpiegelEncounterMath.computeFrierenEchoPhase(0.60f), "60% -> Phase 2");
        assertEquals(2, SpiegelEncounterMath.computeFrierenEchoPhase(0.26f), "26% -> Phase 2");
        assertEquals(3, SpiegelEncounterMath.computeFrierenEchoPhase(0.25f), "25% -> Phase 3");
        assertEquals(3, SpiegelEncounterMath.computeFrierenEchoPhase(0.05f), "5% -> Phase 3");
        assertEquals(1, SpiegelEncounterMath.computeFrierenEchoPhase(Float.NaN), "NaN -> Phase 1");

        assertNear(10.0f, SpiegelEncounterMath.computeEchoBlindspotCounterDamage(10.0f, false), 1e-5f, "Normal hit");
        assertNear(17.5f, SpiegelEncounterMath.computeEchoBlindspotCounterDamage(10.0f, true), 1e-5f, "Blindspot 1.75x crit");
        assertNear(0.0f, SpiegelEncounterMath.computeEchoBlindspotCounterDamage(Float.NaN, true), 1e-5f, "NaN damage rejected");
    }

    @UnitTest
    public void testSpiegelCoreDualPathAndBlindspotWindowCap() {
        // Shielded non-stealth hit -> rejected
        SpiegelEncounterMath.CoreHitResult shielded = SpiegelEncounterMath.evaluateCoreHit(
                false, false, false, false, true, false, 15.0f, 0.0f, 10.0f);
        assertFalse(shielded.allowed(), "Shielded core must deflect normal hit");

        // Blindspot without stealth -> rejected
        SpiegelEncounterMath.CoreHitResult noStealth = SpiegelEncounterMath.evaluateCoreHit(
                false, false, false, true, true, false, 15.0f, 0.0f, 10.0f);
        assertFalse(noStealth.allowed(), "Blindspot without Pendant/Swap must deflect");

        // Blindspot + Stealth -> allowed and capped to 10.0 per window
        SpiegelEncounterMath.CoreHitResult stealthHit1 = SpiegelEncounterMath.evaluateCoreHit(
                false, false, false, true, true, true, 18.0f, 0.0f, 10.0f);
        assertTrue(stealthHit1.allowed(), "Stealth Blindspot Strike must pierce");
        assertTrue(stealthHit1.blindspotStrike(), "Must flag as blindspotStrike");
        assertNear(10.0f, stealthHit1.appliedDamage(), 1e-5f, "Must clamp to per-window cap");

        // Second rapid-barrage bolt in the SAME blindspot window -> rejected (budget exhausted)
        SpiegelEncounterMath.CoreHitResult stealthHit2 = SpiegelEncounterMath.evaluateCoreHit(
                false, false, false, true, true, true, 12.0f, 10.0f, 10.0f);
        assertFalse(stealthHit2.allowed(), "Exhausted blindspot damage budget must deflect further hits");

        // Exposed core (Frieren Echo defeated) -> full uncapped damage
        SpiegelEncounterMath.CoreHitResult exposed = SpiegelEncounterMath.evaluateCoreHit(
                false, false, true, false, true, false, 25.0f, 10.0f, 10.0f);
        assertTrue(exposed.allowed(), "Exposed core allows full damage");
        assertFalse(exposed.blindspotStrike(), "Exposed hit is not a blindspot strike");
        assertNear(25.0f, exposed.appliedDamage(), 1e-5f, "Exposed hit must not be capped");

        // Allied Spiegel friendly fire -> rejected even if exposed
        SpiegelEncounterMath.CoreHitResult friendly = SpiegelEncounterMath.evaluateCoreHit(
                false, true, true, true, true, true, 50.0f, 0.0f, 10.0f);
        assertFalse(friendly.allowed(), "Spiegel allied constructs must never harm core");

        // Void / admin /kill bypass -> always allowed
        SpiegelEncounterMath.CoreHitResult voidHit = SpiegelEncounterMath.evaluateCoreHit(
                true, true, false, false, false, false, 999.0f, 10.0f, 10.0f);
        assertTrue(voidHit.allowed(), "Void bypass must always succeed");
    }

    @UnitTest
    public void testCloneStatClampingAndArenaCaps() {
        // Heavily modded player with 5000 HP, 80 Armor, 15.0 Spell Power -> clamped cleanly
        SpiegelEncounterMath.ClampedCloneStats modded = SpiegelEncounterMath.clampCloneStats(5000.0d, 80.0d, 15.0d, 180.0d);
        assertNear(180.0d, modded.maxHealth(), 1e-6, "Clone HP capped at 180");
        assertNear(18.0d, modded.armor(), 1e-6, "Clone armor capped at 18");
        assertNear(2.0d, modded.spellPower(), 1e-6, "Clone spell power capped at 2.0");

        // Vanilla 20 HP player -> floored to 50 HP
        SpiegelEncounterMath.ClampedCloneStats vanilla = SpiegelEncounterMath.clampCloneStats(20.0d, 4.0d, 0.5d, 180.0d);
        assertNear(50.0d, vanilla.maxHealth(), 1e-6, "Clone HP floored at 50");
        assertNear(3.0d, vanilla.armor(), 1e-6, "Clone armor 75%");
        assertNear(0.75d, vanilla.spellPower(), 1e-6, "Clone spell power floored at 0.75");

        assertEquals(0, SpiegelEncounterMath.computeMaxClonesForArena(0, 3), "0 players -> 0 clones");
        assertEquals(2, SpiegelEncounterMath.computeMaxClonesForArena(2, 3), "2 players -> 2 clones");
        assertEquals(3, SpiegelEncounterMath.computeMaxClonesForArena(6, 3), "6 players -> capped at 3");

        assertEquals(0, SpiegelEncounterMath.computeRaidBonusShards(1, true), "Solo gets 0 bonus shards");
        assertEquals(2, SpiegelEncounterMath.computeRaidBonusShards(3, true), "3 players get +2 bonus shards");
        assertEquals(4, SpiegelEncounterMath.computeRaidBonusShards(10, true), "Raid bonus capped at +4");
        assertEquals(0, SpiegelEncounterMath.computeRaidBonusShards(5, false), "Disabled bonus returns 0");

        assertNear(28.0d, SpiegelEncounterMath.computeCloneDetectionRange(false), 1e-6, "Normal range 28");
        assertNear(12.0d, SpiegelEncounterMath.computeCloneDetectionRange(true), 1e-6, "Concealed range 12");
    }

    @UnitTest
    public void testMirrorCloneSpellFilterBlacklistAndPendantSynergy() {
        List<MirrorCloneProfile.MirrorSpellEntry> raw = List.of(
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:zoltraak", 3, MirrorCloneProfile.SpellCategory.ATTACK),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:zoltraak", 9, MirrorCloneProfile.SpellCategory.ATTACK), // duplicate, higher level -> clamped to 6
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:gargantua", 5, MirrorCloneProfile.SpellCategory.ATTACK), // default blacklisted
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:explosion", 1, MirrorCloneProfile.SpellCategory.ATTACK), // default blacklisted
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:convergent_zoltraak", 1, MirrorCloneProfile.SpellCategory.ATTACK), // default blacklisted
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:corrupted_convergent_zoltraak", 1, MirrorCloneProfile.SpellCategory.ATTACK), // default blacklisted
                new MirrorCloneProfile.MirrorSpellEntry("irons_spellbooks:recall", 1, MirrorCloneProfile.SpellCategory.MOVEMENT), // default blacklisted
                new MirrorCloneProfile.MirrorSpellEntry("irons_spellbooks:summon_skeleton", 3, MirrorCloneProfile.SpellCategory.SUPPORT), // summon_ prefix blacklisted
                new MirrorCloneProfile.MirrorSpellEntry("irons_spellbooks:fireball", 4, MirrorCloneProfile.SpellCategory.ATTACK),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:defense", 4, MirrorCloneProfile.SpellCategory.DEFENSE),
                new MirrorCloneProfile.MirrorSpellEntry("irons_spellbooks:magic_missile", 5, MirrorCloneProfile.SpellCategory.ATTACK),
                new MirrorCloneProfile.MirrorSpellEntry("custom_mod:banned_spell", 2, MirrorCloneProfile.SpellCategory.ATTACK)
        );

        Set<String> extra = Set.of("custom_mod:banned_spell");

        // Without Mana Concealment Pendant: keeps up to 6 sanitized unique spells
        List<MirrorCloneProfile.MirrorSpellEntry> normal = MirrorCloneProfile.filterAndNormalizeSpells(raw, extra, false, 6, 6);
        assertEquals(4, normal.size(), "Should keep 4 safe unique spells");
        assertEquals("zoltraak_cinematic:zoltraak", normal.get(0).spellId(), "First entry zoltraak");
        assertEquals(6, normal.get(0).level(), "Duplicate zoltraak upgraded then clamped to level 6");
        assertTrue(normal.stream().noneMatch(e -> e.spellId().contains("gargantua") || e.spellId().contains("summon_")),
                "Blacklisted spells must be stripped");

        // With Mana Concealment Pendant: budget halved (6 -> 3)
        List<MirrorCloneProfile.MirrorSpellEntry> concealed = MirrorCloneProfile.filterAndNormalizeSpells(raw, extra, true, 6, 6);
        assertEquals(3, concealed.size(), "Mana Concealment Pendant halves max spell budget (6 -> 3)");

        assertEquals(MirrorCloneProfile.SpellCategory.DEFENSE, MirrorCloneProfile.classifySpellPath("zoltraak_cinematic:defense"), "Defense classification");
        assertEquals(MirrorCloneProfile.SpellCategory.MOVEMENT, MirrorCloneProfile.classifySpellPath("irons_spellbooks:blood_step"), "Movement classification");
        assertEquals(MirrorCloneProfile.SpellCategory.SUPPORT, MirrorCloneProfile.classifySpellPath("irons_spellbooks:greater_heal"), "Support classification");
        assertEquals(MirrorCloneProfile.SpellCategory.ATTACK, MirrorCloneProfile.classifySpellPath("irons_spellbooks:fireball"), "Attack classification");
    }

    @UnitTest
    public void testSpiegelPublicServerEventsConstructAndClamp() {
        SpiegelAwakenEvent awaken = new SpiegelAwakenEvent(null, null, null);
        assertFalse(awaken.isCanceled(), "Awaken event starts uncanceled");
        awaken.setCanceled(true);
        assertTrue(awaken.isCanceled(), "Awaken event cancellable");

        SpiegelCloneSpawnEvent spawn = new SpiegelCloneSpawnEvent(null, null, null, false, 120.0d, List.of("zoltraak_cinematic:zoltraak"));
        assertNear(120.0d, spawn.getMaxHealth(), 1e-6, "Initial clone HP");
        spawn.setMaxHealth(99999.0d);
        assertNear(2048.0d, spawn.getMaxHealth(), 1e-6, "Clone HP clamped to 2048 upper bound");
        spawn.setMaxHealth(-5.0d);
        assertNear(10.0d, spawn.getMaxHealth(), 1e-6, "Clone HP clamped to 10 lower bound");
        spawn.setCanceled(true);
        assertTrue(spawn.isCanceled(), "Clone spawn event cancellable");

        SpiegelCoreShatterEvent shatter = new SpiegelCoreShatterEvent(null, null, null, true, 0);
        assertTrue(shatter.isBlindspotKill(), "Blindspot kill flag preserved");
        assertEquals(1, shatter.getParticipatingPlayerCount(), "Participant count floored at 1");
    }
}
