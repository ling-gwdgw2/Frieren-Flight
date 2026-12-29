// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java domain math & state machine for the Spiegel (Water-Mirror Demon) encounter.
 * Zero Minecraft, Iron's Spells, NeoForge, or LWJGL imports (100% MC 26.4 / Java 25 portable).
 */
public final class SpiegelEncounterMath {

    public static final double DEFAULT_CORE_HEALTH = 30.0d;
    public static final int DEFAULT_EXPOSED_SECONDS = 30;
    public static final float DEFAULT_BLINDSPOT_MAX_DAMAGE = 10.0f;
    public static final float BLINDSPOT_COUNTER_CRIT_MULTIPLIER = 1.75f;
    public static final int BLINDSPOT_WINDOW_TICKS = 30; // 1.5s
    public static final int BLINDSPOT_STAGGER_TICKS = 30; // 1.5s
    public static final int HEIGHT_OF_MAGIC_TELEGRAPH_TICKS = 20; // 1.0s

    public static final double DEFAULT_ECHO_BASE_HEALTH = 260.0d;
    public static final double DEFAULT_ECHO_HEALTH_PER_PLAYER = 90.0d;
    public static final double DEFAULT_ECHO_MAX_HEALTH_CAP = 620.0d;

    public static final double CLONE_MIN_HEALTH = 50.0d;
    public static final double DEFAULT_CLONE_MAX_HEALTH_CAP = 180.0d;
    public static final double CLONE_HEALTH_SCALE = 2.5d;
    public static final double CLONE_ARMOR_SCALE = 0.75d;
    public static final double CLONE_MAX_ARMOR_CAP = 18.0d;
    public static final double CLONE_SPELL_POWER_SCALE = 0.75d;
    public static final double CLONE_MIN_SPELL_POWER = 0.75d;
    public static final double CLONE_MAX_SPELL_POWER = 2.0d;

    public static final double NORMAL_CLONE_FOLLOW_RANGE = 28.0d;
    public static final double CONCEALED_CLONE_FOLLOW_RANGE = 12.0d;

    private SpiegelEncounterMath() {}

    public record ClampedCloneStats(double maxHealth, double armor, double spellPower) {}

    public record CoreHitResult(boolean allowed, float appliedDamage, boolean blindspotStrike) {
        public static final CoreHitResult REJECTED = new CoreHitResult(false, 0.0f, false);
    }

    /**
     * Scales Frieren Echo max HP smoothly by nearby challengers with a strict SMP upper bound.
     */
    public static double computeFrierenEchoMaxHealth(int playerCount, double baseHp, double hpPerPlayer, double maxCap) {
        int clampedPlayers = Math.max(1, playerCount);
        double safeBase = sanitizeFinite(baseHp, DEFAULT_ECHO_BASE_HEALTH);
        double safePer = Math.max(0.0d, sanitizeFinite(hpPerPlayer, DEFAULT_ECHO_HEALTH_PER_PLAYER));
        double safeCap = Math.max(safeBase, sanitizeFinite(maxCap, DEFAULT_ECHO_MAX_HEALTH_CAP));
        double scaled = safeBase + safePer * (clampedPlayers - 1);
        return Math.max(20.0d, Math.min(safeCap, scaled));
    }

    /**
     * Phase 1: > 60% HP (Ordinary Magic Mastery)
     * Phase 2: 25% < HP <= 60% (Arcane Barrage + Mana Detection Blindspot)
     * Phase 3: <= 25% HP ("Height of Magic" Telekinetic Pressure Crush)
     */
    public static int computeFrierenEchoPhase(float hpRatio) {
        if (!Float.isFinite(hpRatio)) {
            return 1;
        }
        if (hpRatio <= 0.25f) {
            return 3;
        }
        if (hpRatio <= 0.60f) {
            return 2;
        }
        return 1;
    }

    /**
     * Counter-crit bonus when striking Frieren Echo during its Mana Detection Blindspot window.
     */
    public static float computeEchoBlindspotCounterDamage(float incomingDamage, boolean inBlindspot) {
        if (!Float.isFinite(incomingDamage) || incomingDamage <= 0.0f) {
            return 0.0f;
        }
        return inBlindspot ? incomingDamage * BLINDSPOT_COUNTER_CRIT_MULTIPLIER : incomingDamage;
    }

    /**
     * Evaluates Dual-Path vulnerability rules on SpiegelCoreEntity:
     * 1) Void / admin bypass always allowed.
     * 2) Friendly fire from allied Spiegel entities always rejected.
     * 3) Exposed window (Echo defeated) allows 100% damage.
     * 4) Blindspot Strike (Echo in Blindspot + Stealth Pendant/Swap) allows damage up to per-window cap.
     * 5) Otherwise deflected by the mirror barrier.
     */
    public static CoreHitResult evaluateCoreHit(
            boolean isVoidBypass,
            boolean isFriendlyFire,
            boolean isExposed,
            boolean echoInBlindspot,
            boolean blindspotStrikeEnabled,
            boolean attackerHasStealth,
            float incomingDamage,
            float damageAlreadyTakenThisWindow,
            float maxDamagePerBlindspotWindow
    ) {
        if (!Float.isFinite(incomingDamage) || incomingDamage <= 0.0f) {
            return CoreHitResult.REJECTED;
        }
        if (isVoidBypass) {
            return new CoreHitResult(true, incomingDamage, false);
        }
        if (isFriendlyFire) {
            return CoreHitResult.REJECTED;
        }
        if (isExposed) {
            return new CoreHitResult(true, incomingDamage, false);
        }
        if (blindspotStrikeEnabled && echoInBlindspot && attackerHasStealth) {
            float safeCap = Float.isFinite(maxDamagePerBlindspotWindow)
                    ? Math.max(0.0f, maxDamagePerBlindspotWindow)
                    : DEFAULT_BLINDSPOT_MAX_DAMAGE;
            float safeTaken = Float.isFinite(damageAlreadyTakenThisWindow)
                    ? Math.max(0.0f, damageAlreadyTakenThisWindow)
                    : 0.0f;
            float remainingBudget = Math.max(0.0f, safeCap - safeTaken);
            if (remainingBudget <= 0.001f) {
                return CoreHitResult.REJECTED;
            }
            float applied = Math.min(incomingDamage, remainingBudget);
            return new CoreHitResult(true, applied, true);
        }
        return CoreHitResult.REJECTED;
    }

    /**
     * Clamps copied player stats to safe SMP bounds so heavily modded players cannot spawn immortal clones.
     */
    public static ClampedCloneStats clampCloneStats(
            double playerMaxHp,
            double playerArmor,
            double playerSpellPower,
            double maxHealthCap
    ) {
        double safePlayerHp = Math.max(1.0d, sanitizeFinite(playerMaxHp, 20.0d));
        double safeCap = Math.max(CLONE_MIN_HEALTH, sanitizeFinite(maxHealthCap, DEFAULT_CLONE_MAX_HEALTH_CAP));
        double hp = clamp(safePlayerHp * CLONE_HEALTH_SCALE, CLONE_MIN_HEALTH, safeCap);

        double safeArmor = Math.max(0.0d, sanitizeFinite(playerArmor, 0.0d));
        double armor = clamp(safeArmor * CLONE_ARMOR_SCALE, 0.0d, CLONE_MAX_ARMOR_CAP);

        double safePower = Math.max(0.0d, sanitizeFinite(playerSpellPower, 1.0d));
        double power = clamp(safePower * CLONE_SPELL_POWER_SCALE, CLONE_MIN_SPELL_POWER, CLONE_MAX_SPELL_POWER);
        return new ClampedCloneStats(hp, armor, power);
    }

    /**
     * Computes the maximum number of simultaneous MirrorCloneEntity instances a single Spiegel core may maintain.
     */
    public static int computeMaxClonesForArena(int nearbyPlayers, int configuredMaxPerCore) {
        int safePlayers = Math.max(0, nearbyPlayers);
        int safeCap = Math.max(0, Math.min(8, configuredMaxPerCore));
        return Math.min(safePlayers, safeCap);
    }

    /**
     * Computes additional Spiegel Crystal Shards dropped for multi-player raids (base solo drops come from loot table).
     */
    public static int computeRaidBonusShards(int participatingPlayers, boolean raidBonusEnabled) {
        if (!raidBonusEnabled || participatingPlayers <= 1) {
            return 0;
        }
        return Math.min(4, participatingPlayers - 1);
    }

    /**
     * Computes clone target acquisition distance against a player based on Mana Concealment Pendant synergy.
     */
    public static double computeCloneDetectionRange(boolean wearingConcealmentPendant) {
        return wearingConcealmentPendant ? CONCEALED_CLONE_FOLLOW_RANGE : NORMAL_CLONE_FOLLOW_RANGE;
    }

    private static double sanitizeFinite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
