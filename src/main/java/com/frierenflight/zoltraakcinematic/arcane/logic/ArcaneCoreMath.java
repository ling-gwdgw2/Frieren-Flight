// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.logic;

import java.util.Locale;

/**
 * Pure-Java mathematical formulas for the Standalone Zoltraak Arcane Core:
 * mana regeneration, cooldown/cast-time reduction, spell power scaling, magic resistance,
 * and deterministic tooltip decimal formatting.
 *
 * <p>Zero Minecraft or NeoForge imports so Gate 6a pure-Java tests execute with zero external JARs.</p>
 */
public final class ArcaneCoreMath {

    public static final double DEFAULT_MAX_MANA = 100.0d;
    public static final double DEFAULT_MANA_REGEN_PER_SEC = 10.0d;
    public static final double MIN_HASTE_MULTIPLIER = 0.25d;
    public static final double MAX_HASTE_MULTIPLIER = 5.0d;
    public static final double MIN_RESIST_DAMAGE_MULTIPLIER = 0.15d;
    public static final double MAX_RESIST_DAMAGE_MULTIPLIER = 2.50d;

    private ArcaneCoreMath() {}

    /**
     * Sanitizes a mana value to a finite number in {@code [0, max(1.0, maxMana)]}.
     */
    public static double sanitizeMana(double mana, double maxMana) {
        double safeMax = (Double.isFinite(maxMana) && maxMana > 0.0d) ? maxMana : DEFAULT_MAX_MANA;
        if (!Double.isFinite(mana) || mana <= 0.0d) {
            return 0.0d;
        }
        return Math.min(safeMax, mana);
    }

    /**
     * Computes mana regenerated per server tick (20 ticks = 1 second) from a mana-regen attribute multiplier.
     */
    public static double computeManaRegenPerTick(double manaRegenMultiplier) {
        return computeManaRegenPerTick(DEFAULT_MANA_REGEN_PER_SEC, manaRegenMultiplier);
    }

    /**
     * Computes mana regenerated per server tick given a base mana/second rate and attribute multiplier.
     */
    public static double computeManaRegenPerTick(double baseManaPerSecond, double manaRegenMultiplier) {
        if (!Double.isFinite(baseManaPerSecond) || baseManaPerSecond <= 0.0d) {
            return 0.0d;
        }
        if (!Double.isFinite(manaRegenMultiplier) || manaRegenMultiplier <= 0.0d) {
            return 0.0d;
        }
        return (baseManaPerSecond / 20.0d) * manaRegenMultiplier;
    }

    /**
     * Advances mana by one tick of regeneration, clamped cleanly to {@code [0, maxMana]}.
     */
    public static double stepManaRegen(double currentMana, double maxMana, double regenPerTick) {
        double safeMax = (Double.isFinite(maxMana) && maxMana > 0.0d) ? maxMana : DEFAULT_MAX_MANA;
        double safeCurrent = sanitizeMana(currentMana, safeMax);
        if (!Double.isFinite(regenPerTick) || regenPerTick <= 0.0d) {
            return safeCurrent;
        }
        return Math.min(safeMax, safeCurrent + regenPerTick);
    }

    /**
     * Computes effective spell cooldown ticks after applying {@code cooldown_reduction} attribute
     * (default {@code 1.0}; higher values shorten cooldowns via {@code base / clamp(cdr, 0.25, 5.0)}).
     */
    public static int computeEffectiveCooldownTicks(int baseCooldownTicks, double cooldownReductionAttr) {
        if (baseCooldownTicks <= 0) {
            return 0;
        }
        double factor = sanitizeHaste(cooldownReductionAttr);
        return Math.max(1, (int) Math.round(baseCooldownTicks / factor));
    }

    /**
     * Computes effective spell cast time ticks after applying {@code cast_time_reduction} attribute
     * (default {@code 1.0}; higher values shorten cast times via {@code base / clamp(ctr, 0.25, 5.0)}).
     */
    public static int computeEffectiveCastTimeTicks(int baseCastTimeTicks, double castTimeReductionAttr) {
        if (baseCastTimeTicks <= 0) {
            return 0;
        }
        double factor = sanitizeHaste(castTimeReductionAttr);
        return Math.max(1, (int) Math.round(baseCastTimeTicks / factor));
    }

    /**
     * Computes effective spell power from base/per-level spell power and entity global + school spell power attributes.
     */
    public static float computeEffectiveSpellPower(
            double baseSpellPower,
            double spellPowerPerLevel,
            int spellLevel,
            double globalSpellPowerAttr,
            double schoolSpellPowerAttr
    ) {
        int safeLevel = Math.max(1, spellLevel);
        double raw = Math.max(0.0d, sanitizeNonNegative(baseSpellPower)
                + sanitizeNonNegative(spellPowerPerLevel) * (safeLevel - 1));
        double globalMult = sanitizePositiveDefault(globalSpellPowerAttr, 1.0d);
        double schoolMult = sanitizePositiveDefault(schoolSpellPowerAttr, 1.0d);
        double result = raw * globalMult * schoolMult;
        return Double.isFinite(result) ? (float) Math.max(0.0d, result) : 0.0f;
    }

    /**
     * Computes incoming spell damage multiplier from target global {@code spell_resist} and school resist attributes.
     * Attribute value {@code 1.0} = neutral (1.0x damage taken), {@code 1.25} = +25% resist (~0.80x damage taken),
     * {@code 0.75} = -25% resist (~1.33x damage taken). Clamped to {@code [0.15, 2.50]}.
     */
    public static float computeMagicResistMultiplier(double globalResistAttr, double schoolResistAttr) {
        double g = sanitizePositiveDefault(globalResistAttr, 1.0d);
        double s = sanitizePositiveDefault(schoolResistAttr, 1.0d);
        double combinedResist = Math.max(0.20d, g * s);
        double damageMult = 1.0d / combinedResist;
        return (float) Math.max(MIN_RESIST_DAMAGE_MULTIPLIER, Math.min(MAX_RESIST_DAMAGE_MULTIPLIER, damageMult));
    }

    /**
     * Computes mana cost for a given spell level, guaranteed non-negative.
     */
    public static int computeManaCost(int baseManaCost, int manaCostPerLevel, int spellLevel) {
        int safeLevel = Math.max(1, spellLevel);
        return Math.max(0, baseManaCost + manaCostPerLevel * (safeLevel - 1));
    }

    /**
     * Formats a floating-point number cleanly for spell tooltips without trailing zero noise.
     */
    public static String formatDecimal(double value, int maxDecimals) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        int decimals = Math.max(0, Math.min(4, maxDecimals));
        String formatted = String.format(Locale.ROOT, "%." + decimals + "f", value);
        if (decimals > 0 && formatted.indexOf('.') >= 0) {
            int end = formatted.length();
            while (end > 0 && formatted.charAt(end - 1) == '0') {
                end--;
            }
            if (end > 0 && formatted.charAt(end - 1) == '.') {
                end--;
            }
            formatted = formatted.substring(0, end);
        }
        return formatted.equals("-0") ? "0" : formatted;
    }

    private static double sanitizeHaste(double attr) {
        if (!Double.isFinite(attr) || attr <= 0.0d) {
            return 1.0d;
        }
        return Math.max(MIN_HASTE_MULTIPLIER, Math.min(MAX_HASTE_MULTIPLIER, attr));
    }

    private static double sanitizeNonNegative(double val) {
        return Double.isFinite(val) ? Math.max(0.0d, val) : 0.0d;
    }

    private static double sanitizePositiveDefault(double val, double fallback) {
        return (Double.isFinite(val) && val >= 0.0d) ? val : fallback;
    }
}
