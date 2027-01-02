// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java Mirror Clone spell snapshot normalization & SMP blacklist filter.
 * Zero Minecraft, Iron's Spells, NeoForge, or LWJGL imports (100% MC 26.4 / Java 25 portable).
 */
public final class MirrorCloneProfile {

    public enum SpellCategory {
        ATTACK,
        DEFENSE,
        MOVEMENT,
        SUPPORT
    }

    public record MirrorSpellEntry(String spellId, int level, SpellCategory category) {
        public MirrorSpellEntry {
            spellId = spellId == null ? "" : spellId.trim().toLowerCase(Locale.ROOT);
            level = Math.max(1, level);
            category = category == null ? SpellCategory.ATTACK : category;
        }
    }

    /**
     * Spells permanently unsafe for Mirror Clones (dimension/recall teleports, terrain miners,
     * exponential summon loops, world-scale ultimates, or player-only flight/clone recursion).
     */
    public static final Set<String> DEFAULT_BLACKLISTED_SPELLS = Set.of(
            "irons_spellbooks:none",
            "irons_spellbooks:recall",
            "irons_spellbooks:portal",
            "irons_spellbooks:pocket_dimension",
            "irons_spellbooks:spectral_hammer",
            "irons_spellbooks:summon_vex",
            "irons_spellbooks:summon_polar_bear",
            "irons_spellbooks:summon_horse",
            "irons_spellbooks:summon_swords",
            "irons_spellbooks:raise_dead",
            "irons_spellbooks:angel_wing",
            "irons_spellbooks:invisibility",
            "zoltraak_cinematic:gargantua",
            "zoltraak_cinematic:explosion",
            "zoltraak_cinematic:flight",
            "zoltraak_cinematic:mirror_clone",
            "zoltraak_cinematic:convergent_zoltraak",
            "zoltraak_cinematic:corrupted_convergent_zoltraak"
    );

    public static final int DEFAULT_MAX_COPIED_SPELLS = 6;
    public static final int DEFAULT_MAX_COPIED_LEVEL = 6;

    private MirrorCloneProfile() {}

    /**
     * Checks whether a spell ID is forbidden for Mirror Clones under default safety rules or server config.
     */
    public static boolean isBlacklisted(String rawSpellId, Set<String> extraBlacklist) {
        if (rawSpellId == null || rawSpellId.isBlank()) {
            return true;
        }
        String normalized = rawSpellId.trim().toLowerCase(Locale.ROOT);
        if (DEFAULT_BLACKLISTED_SPELLS.contains(normalized)) {
            return true;
        }
        if (extraBlacklist != null && extraBlacklist.contains(normalized)) {
            return true;
        }
        int colon = normalized.indexOf(':');
        String path = (colon >= 0 && colon + 1 < normalized.length()) ? normalized.substring(colon + 1) : normalized;
        return path.startsWith("summon_")
                || path.contains("pocket_dimension")
                || path.equals("recall")
                || path.equals("portal");
    }

    /**
     * Classifies a spell path into WizardAttackGoal categories using clean pure-Java heuristics.
     */
    public static SpellCategory classifySpellPath(String rawSpellId) {
        if (rawSpellId == null || rawSpellId.isBlank()) {
            return SpellCategory.ATTACK;
        }
        String normalized = rawSpellId.trim().toLowerCase(Locale.ROOT);
        int colon = normalized.indexOf(':');
        String path = (colon >= 0 && colon + 1 < normalized.length()) ? normalized.substring(colon + 1) : normalized;

        if (path.contains("defense") || path.contains("shield") || path.contains("barrier")
                || path.contains("oakskin") || path.contains("fortify") || path.contains("abyssal_shroud")
                || path.contains("evasion") || path.contains("refraction")) {
            return SpellCategory.DEFENSE;
        }
        if (path.contains("step") || path.contains("dash") || path.contains("blink")
                || path.contains("ascension") || path.contains("charge") || path.contains("frost_step")) {
            return SpellCategory.MOVEMENT;
        }
        if (path.contains("heal") || path.contains("blessing") || path.contains("cleanse")
                || path.contains("haste") || path.contains("heartstop") || path.contains("regen")) {
            return SpellCategory.SUPPORT;
        }
        return SpellCategory.ATTACK;
    }

    /**
     * Deduplicates, filters blacklisted spells, clamps levels, and halves spell capacity if the
     * copied player wears the Mana Concealment Pendant (anime lore synergy).
     */
    public static List<MirrorSpellEntry> filterAndNormalizeSpells(
            List<MirrorSpellEntry> rawEntries,
            Set<String> extraBlacklist,
            boolean targetWearingConcealmentPendant,
            int maxSpells,
            int maxSpellLevel
    ) {
        if (rawEntries == null || rawEntries.isEmpty() || maxSpells <= 0) {
            return Collections.emptyList();
        }
        int safeLevelCap = Math.max(1, maxSpellLevel);
        int budget = targetWearingConcealmentPendant ? Math.max(1, maxSpells / 2) : maxSpells;

        Map<String, MirrorSpellEntry> deduped = new LinkedHashMap<>();
        for (MirrorSpellEntry entry : rawEntries) {
            if (entry == null || isBlacklisted(entry.spellId(), extraBlacklist)) {
                continue;
            }
            int clampedLevel = Math.max(1, Math.min(safeLevelCap, entry.level()));
            MirrorSpellEntry existing = deduped.get(entry.spellId());
            if (existing == null || clampedLevel > existing.level()) {
                deduped.put(entry.spellId(), new MirrorSpellEntry(entry.spellId(), clampedLevel, entry.category()));
            }
        }

        if (deduped.isEmpty()) {
            return Collections.emptyList();
        }

        List<MirrorSpellEntry> result = new ArrayList<>(Math.min(budget, deduped.size()));
        for (MirrorSpellEntry entry : deduped.values()) {
            result.add(entry);
            if (result.size() >= budget) {
                break;
            }
        }
        return Collections.unmodifiableList(result);
    }
}
