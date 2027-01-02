// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCastState;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCooldowns;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRelicLoadout;
import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Suite #14 — Pure-Java unit tests for the Standalone Zoltraak Arcane Core domain layer
 * ({@code arcane/logic/**}): mana regen, cooldown/cast-time reduction, spell power & resist scaling,
 * cast state transitions, 2-stage mirror_clone recast swap/expiry, relic slot resolution, and
 * spell slot/scroll normalization helpers.
 */
public final class ArcaneCoreTest {

    @UnitTest
    public void manaRegenStepsSmoothlyAndClampsAtMaxMana() {
        double perTick = ArcaneCoreMath.computeManaRegenPerTick(1.0d);
        assertNear(0.5d, perTick, 1.0e-6d, "Default 10 mana/sec = 0.5 mana/tick");

        double boostedPerTick = ArcaneCoreMath.computeManaRegenPerTick(1.5d);
        assertNear(0.75d, boostedPerTick, 1.0e-6d, "1.5x mana regen multiplier = 0.75 mana/tick");

        double mana = 99.0d;
        mana = ArcaneCoreMath.stepManaRegen(mana, 100.0d, boostedPerTick);
        assertNear(99.75d, mana, 1.0e-6d, "Mana advances by regenPerTick");
        mana = ArcaneCoreMath.stepManaRegen(mana, 100.0d, boostedPerTick);
        assertNear(100.0d, mana, 1.0e-6d, "Mana clamps cleanly at maxMana");

        assertNear(0.0d, ArcaneCoreMath.sanitizeMana(Double.NaN, 100.0d), 1.0e-6d, "NaN mana sanitizes to 0");
        assertNear(0.0d, ArcaneCoreMath.sanitizeMana(-25.0d, 100.0d), 1.0e-6d, "Negative mana clamps to 0");
        assertNear(100.0d, ArcaneCoreMath.sanitizeMana(999.0d, 100.0d), 1.0e-6d, "Overflow mana clamps to maxMana");
    }

    @UnitTest
    public void cooldownAndCastTimeReductionRespectHasteBounds() {
        assertEquals(0, ArcaneCoreMath.computeEffectiveCooldownTicks(0, 1.0d), "Zero base cooldown remains 0");
        assertEquals(120, ArcaneCoreMath.computeEffectiveCooldownTicks(120, 1.0d), "Neutral 1.0 CDR keeps 120 ticks");
        assertEquals(80, ArcaneCoreMath.computeEffectiveCooldownTicks(120, 1.5d), "1.5x CDR shortens 120 -> 80 ticks");
        assertEquals(24, ArcaneCoreMath.computeEffectiveCooldownTicks(120, 99.0d), "CDR clamps at max 5.0x (120/5=24)");
        assertEquals(480, ArcaneCoreMath.computeEffectiveCooldownTicks(120, 0.05d), "CDR clamps at min 0.25x (120/0.25=480)");

        assertEquals(0, ArcaneCoreMath.computeEffectiveCastTimeTicks(0, 1.5d), "Instant cast remains 0");
        assertEquals(110, ArcaneCoreMath.computeEffectiveCastTimeTicks(110, 1.0d), "Neutral 1.0 CTR keeps 110 ticks");
        assertEquals(88, ArcaneCoreMath.computeEffectiveCastTimeTicks(110, 1.25d), "1.25x CTR shortens 110 -> 88 ticks");
        assertEquals(110, ArcaneCoreMath.computeEffectiveCastTimeTicks(110, Double.NaN), "NaN CTR falls back to 1.0x");
    }

    @UnitTest
    public void spellPowerAndMagicResistAttributesScalePredictably() {
        float lv1 = ArcaneCoreMath.computeEffectiveSpellPower(14.0d, 2.0d, 1, 1.0d, 1.0d);
        assertNear(14.0f, lv1, 1.0e-5f, "Lv.1 Zoltraak base power = 14");

        float lv10Boosted = ArcaneCoreMath.computeEffectiveSpellPower(14.0d, 2.0d, 10, 1.10d, 1.15d);
        assertNear(40.48f, lv10Boosted, 1.0e-3f, "Lv.10 Zoltraak (32) * 1.10 * 1.15 = 40.48");

        assertNear(1.0f, ArcaneCoreMath.computeMagicResistMultiplier(1.0d, 1.0d), 1.0e-5f, "Neutral resist = 1.0x dmg");
        assertNear(0.8f, ArcaneCoreMath.computeMagicResistMultiplier(1.25d, 1.0d), 1.0e-5f, "1.25 resist = 0.80x dmg");
        assertNear(ArcaneCoreMath.MIN_RESIST_DAMAGE_MULTIPLIER,
                ArcaneCoreMath.computeMagicResistMultiplier(50.0d, 50.0d), 1.0e-5f, "Extreme resist floors at 0.15x");
        assertNear(ArcaneCoreMath.MAX_RESIST_DAMAGE_MULTIPLIER,
                ArcaneCoreMath.computeMagicResistMultiplier(0.1d, 0.1d), 1.0e-5f, "Extreme vulnerability caps at 2.50x");

        assertEquals(45, ArcaneCoreMath.computeManaCost(45, 5, 1), "Lv.1 mana cost = 45");
        assertEquals(90, ArcaneCoreMath.computeManaCost(45, 5, 10), "Lv.10 mana cost = 90");
        assertEquals("14", ArcaneCoreMath.formatDecimal(14.0d, 1), "Integer decimal strips .0");
        assertEquals("14.5", ArcaneCoreMath.formatDecimal(14.5d, 1), "Fractional decimal preserved");
    }

    @UnitTest
    public void castStateHandlesLongChargeChannelAndCancellationTransitions() {
        ArcaneCastState state = new ArcaneCastState();
        assertFalse(state.isCasting(), "Fresh state is IDLE");
        assertEquals(ArcaneCastState.Phase.IDLE, state.getPhase(), "Fresh phase is IDLE");
        assertEquals(ArcaneCastState.TickOutcome.NONE, state.tick(), "Idle tick yields NONE");

        // LONG cast of 3 ticks
        state.startCast("zoltraak_cinematic:gargantua", 1, 3, false);
        assertTrue(state.isCasting(), "Active cast is casting");
        assertEquals(ArcaneCastState.Phase.CHARGING, state.getPhase(), "LONG cast uses CHARGING phase");
        assertFalse(state.isContinuous(), "LONG cast is not continuous");
        assertNear(0.0f, state.getProgress(), 1.0e-5f, "Progress starts at 0");

        assertEquals(ArcaneCastState.TickOutcome.CAST_TICK, state.tick(), "Tick 1 -> CAST_TICK (remaining 2)");
        assertEquals(2, state.getRemainingTicks(), "Remaining ticks = 2");
        assertEquals(1, state.getElapsedTicks(), "Elapsed ticks = 1");
        assertEquals(ArcaneCastState.TickOutcome.CAST_TICK, state.tick(), "Tick 2 -> CAST_TICK (remaining 1)");
        assertEquals(ArcaneCastState.TickOutcome.COMPLETE, state.tick(), "Tick 3 -> COMPLETE");
        assertNear(1.0f, state.getProgress(), 1.0e-5f, "Completed progress = 1.0");

        // CONTINUOUS channel + mid-channel cancel
        state.startCast("zoltraak_cinematic:zoltraak_barrage", 1, 140, true);
        assertEquals(ArcaneCastState.Phase.CHANNELING, state.getPhase(), "Continuous cast uses CHANNELING phase");
        assertTrue(state.isContinuous(), "Continuous flag set");
        assertEquals(ArcaneCastState.TickOutcome.CAST_TICK, state.tick(), "Channel tick advances");
        state.cancel();
        assertFalse(state.isCasting(), "Cancel returns to IDLE");
        assertEquals("", state.getSpellId(), "Cancel clears spellId");
        assertEquals(0, state.getRemainingTicks(), "Cancel resets remainingTicks");
    }

    @UnitTest
    public void cooldownTrackerTicksExpiresAndSupportsPartialRefund() {
        ArcaneCooldowns cds = new ArcaneCooldowns();
        assertTrue(cds.isEmpty(), "Fresh cooldowns empty");
        assertFalse(cds.tick(), "Ticking empty cooldowns reports false");

        cds.addCooldown("zoltraak_cinematic:defense", 40);
        cds.addCooldown("zoltraak_cinematic:mirror_refraction", 20);
        assertTrue(cds.isOnCooldown("zoltraak_cinematic:defense"), "Defense on cooldown");
        assertEquals(40, cds.getRemainingTicks("zoltraak_cinematic:defense"), "Defense starts at 40 ticks");

        // First-Class Mage Privilege 30-tick refund
        assertTrue(cds.refundCooldown("zoltraak_cinematic:defense", 30), "Defense refund succeeds");
        assertEquals(10, cds.getRemainingTicks("zoltraak_cinematic:defense"), "Defense drops to 10 ticks");
        assertTrue(cds.refundCooldown("zoltraak_cinematic:mirror_refraction", 30), "Over-refund removes cooldown");
        assertFalse(cds.isOnCooldown("zoltraak_cinematic:mirror_refraction"), "Mirror Refraction cleared");
        assertFalse(cds.refundCooldown("zoltraak_cinematic:mirror_refraction", 10), "Refunding absent spell returns false");

        for (int i = 0; i < 10; i++) {
            assertTrue(cds.tick(), "Tick " + i + " reports cooldown change");
        }
        assertFalse(cds.isOnCooldown("zoltraak_cinematic:defense"), "Defense expires after 10 ticks");
        assertTrue(cds.isEmpty(), "Cooldowns map empty after expiry");
    }

    @UnitTest
    public void recastTrackerSupportsTwoStageMirrorCloneSummonAndSwap() {
        ArcaneRecastTracker tracker = new ArcaneRecastTracker();
        String spellId = "zoltraak_cinematic:mirror_clone";

        // Cast 1: summon clone and open 2-stage recast window (totalRecasts = 2 -> 1 remaining swap charge)
        ArcaneRecastTracker.RecastEntry opened = tracker.addRecast(spellId, 3, 2, 240);
        assertTrue(opened != null, "Recast window created");
        assertEquals(1, opened.remainingRecasts(), "1 recast charge remaining for swap");
        assertEquals(240, opened.remainingTicks(), "Full lifetime ticks stored");
        assertTrue(tracker.hasRecast(spellId), "hasRecast true while active");

        // Advance 40 ticks
        for (int i = 0; i < 40; i++) {
            assertTrue(tracker.tick().isEmpty(), "No expiry before lifetime ends");
        }
        assertEquals(200, tracker.getRecast(spellId).remainingTicks(), "Remaining ticks decremented to 200");

        // Cast 2: consume recast swap
        Optional<ArcaneRecastTracker.RecastEntry> consumed = tracker.consumeRecast(spellId);
        assertTrue(consumed.isPresent(), "Swap consumes recast entry");
        assertEquals(0, consumed.get().remainingRecasts(), "Zero recast charges remain after swap");
        assertEquals(3, consumed.get().spellLevel(), "Spell level preserved on swap");
        assertFalse(tracker.hasRecast(spellId), "Recast entry removed after final charge consumed");
        assertTrue(tracker.isEmpty(), "Tracker empty after swap");
    }

    @UnitTest
    public void recastTrackerFiresExpiryListWhenMirrorCloneWindowTimesOut() {
        ArcaneRecastTracker tracker = new ArcaneRecastTracker();
        String spellId = "zoltraak_cinematic:mirror_clone";
        tracker.addRecast(spellId, 2, 2, 5);

        for (int i = 0; i < 4; i++) {
            assertTrue(tracker.tick().isEmpty(), "No expiry on tick " + i);
        }
        List<ArcaneRecastTracker.RecastEntry> expired = tracker.tick();
        assertEquals(1, expired.size(), "Exactly 1 recast entry expired on tick 5");
        assertEquals(spellId, expired.get(0).spellId(), "Expired entry matches mirror_clone");
        assertEquals(0, expired.get(0).remainingTicks(), "Expired entry has 0 remaining ticks");
        assertFalse(tracker.hasRecast(spellId), "Expired entry removed from active map");
    }

    @UnitTest
    public void recastTrackerSupportsExplicitCancelWithoutDoubleExpiry() {
        ArcaneRecastTracker tracker = new ArcaneRecastTracker();
        String spellId = "zoltraak_cinematic:mirror_clone";
        tracker.addRecast(spellId, 5, 2, 100);

        Optional<ArcaneRecastTracker.RecastEntry> cancelled = tracker.cancelRecast(spellId);
        assertTrue(cancelled.isPresent(), "Cancel returns removed entry");
        assertFalse(tracker.hasRecast(spellId), "Cancelled entry no longer active");
        assertTrue(tracker.tick().isEmpty(), "Subsequent tick produces no spurious expiry");
    }

    @UnitTest
    public void relicLoadoutResolvesCuriosSlotAliasesAndNormalizesSelection() {
        assertEquals(4, ArcaneRelicLoadout.SLOT_COUNT, "4 built-in relic slots");
        assertEquals(ArcaneRelicLoadout.SLOT_RING, ArcaneRelicLoadout.resolveSlotIndex("ring"), "ring -> slot 0");
        assertEquals(ArcaneRelicLoadout.SLOT_RING, ArcaneRelicLoadout.resolveSlotIndex("HANDS"), "hands alias -> slot 0");
        assertEquals(ArcaneRelicLoadout.SLOT_NECKLACE, ArcaneRelicLoadout.resolveSlotIndex("necklace"), "necklace -> slot 1");
        assertEquals(ArcaneRelicLoadout.SLOT_NECKLACE, ArcaneRelicLoadout.resolveSlotIndex("pendant"), "pendant alias -> slot 1");
        assertEquals(ArcaneRelicLoadout.SLOT_CHARM, ArcaneRelicLoadout.resolveSlotIndex("charm"), "charm -> slot 2");
        assertEquals(ArcaneRelicLoadout.SLOT_EXTRA, ArcaneRelicLoadout.resolveSlotIndex("watch"), "watch alias -> slot 3");
        assertEquals(-1, ArcaneRelicLoadout.resolveSlotIndex("   "), "Blank slotId returns -1");
        assertEquals(-1, ArcaneRelicLoadout.resolveSlotIndex(null), "Null slotId returns -1");

        assertEquals(0, ArcaneRelicLoadout.normalizeSelectedSlot(0, 0), "Empty container selects 0");
        assertEquals(2, ArcaneRelicLoadout.normalizeSelectedSlot(-1, 3), "Negative wraparound -1 mod 3 -> 2");
        assertEquals(1, ArcaneRelicLoadout.normalizeSelectedSlot(4, 3), "Overflow wraparound 4 mod 3 -> 1");
        assertEquals("charm", ArcaneRelicLoadout.slotName(ArcaneRelicLoadout.SLOT_CHARM), "Slot 2 named charm");
    }

    @UnitTest
    public void cooldownSnapshotAndCopyPreserveStateWithoutAliasing() {
        ArcaneCooldowns source = new ArcaneCooldowns();
        source.addCooldown("zoltraak_cinematic:zoltraak", 120);
        source.addCooldown("zoltraak_cinematic:gargantua", 2400);

        Map<String, Integer> snap = source.snapshotRemaining();
        assertEquals(2, snap.size(), "Snapshot contains 2 cooldowns");
        assertEquals(120, snap.get("zoltraak_cinematic:zoltraak").intValue(), "Snapshot zoltraak remaining");

        ArcaneCooldowns clone = new ArcaneCooldowns();
        clone.copyFrom(source);
        source.clearCooldown("zoltraak_cinematic:zoltraak");
        assertFalse(source.isOnCooldown("zoltraak_cinematic:zoltraak"), "Cleared on source");
        assertTrue(clone.isOnCooldown("zoltraak_cinematic:zoltraak"), "Clone unaffected by source mutation");
        assertNear(1.0f, clone.getCooldownPercent("zoltraak_cinematic:zoltraak"), 1.0e-5f, "Fresh cooldown is 100%");
    }

    @UnitTest
    public void standaloneSpellSnapshotFilterSanitizesSpellsAndHonorsConcealmentPendant() {
        List<MirrorCloneProfile.MirrorSpellEntry> raw = List.of(
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:zoltraak", 10, MirrorCloneProfile.SpellCategory.ATTACK),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:gargantua", 1, MirrorCloneProfile.SpellCategory.ATTACK),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:mirror_clone", 5, MirrorCloneProfile.SpellCategory.SUPPORT),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:defense", 4, MirrorCloneProfile.SpellCategory.DEFENSE),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:zoltraak_barrage", 1, MirrorCloneProfile.SpellCategory.ATTACK),
                new MirrorCloneProfile.MirrorSpellEntry("zoltraak_cinematic:mirror_refraction", 3, MirrorCloneProfile.SpellCategory.DEFENSE)
        );

        List<MirrorCloneProfile.MirrorSpellEntry> normal = MirrorCloneProfile.filterAndNormalizeSpells(
                raw, Set.of(), false, 6, 6);
        assertEquals(4, normal.size(), "Blacklisted ultimates/mirror_clone stripped leaving 4 valid spells");
        assertEquals(6, normal.get(0).level(), "Lv.10 Zoltraak clamped to maxSpellLevel 6");

        List<MirrorCloneProfile.MirrorSpellEntry> concealed = MirrorCloneProfile.filterAndNormalizeSpells(
                raw, Set.of(), true, 6, 6);
        assertEquals(3, concealed.size(), "Mana Concealment Pendant halves clone spell budget from 6 to 3");
    }
}
