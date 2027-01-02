// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java math helpers for Spiegel Phase B ({@code mirror_clone})
 * and {@code first_class_privilege} cooldown refund mechanics.
 * Zero Minecraft, Iron's Spells, NeoForge, or LWJGL imports (100% MC 26.4 / Java 25 portable).
 */
public final class MirrorSpellMath {

    public static final int DEFAULT_CLONE_BASE_LIFETIME_TICKS = 440; // 22s at Lv.1
    public static final int DEFAULT_CLONE_LIFETIME_PER_LEVEL = 60; // +3s/lv -> 34s at Lv.5
    public static final double CLONE_SHATTER_RADIUS = 5.0d;
    public static final int CLONE_SWAP_STEALTH_TICKS = 80; // 4.0s Blindspot Stealth
    public static final double CLONE_SWAP_MAX_DISTANCE = 64.0d;

    public static final int PRIVILEGE_THROTTLE_TICKS = 20; // 1.0s per-player throttle
    public static final int DEFAULT_PRIVILEGE_REFUND_TICKS = 30; // 1.5s refund

    private MirrorSpellMath() {}

    /**
     * Computes player-summoned Mirror Clone lifetime in ticks (22s at Lv.1 -> 34s at Lv.5).
     */
    public static int computeCloneSummonLifetimeTicks(int spellLevel) {
        int safeLevel = Math.max(1, Math.min(10, spellLevel));
        return Math.min(800, DEFAULT_CLONE_BASE_LIFETIME_TICKS + (safeLevel - 1) * DEFAULT_CLONE_LIFETIME_PER_LEVEL);
    }

    /**
     * Computes Water-Mirror Shatter AoE damage dealt at the caster's previous position upon Recast Swap.
     */
    public static float computeCloneShatterDamage(float spellPower, int spellLevel) {
        float safePower = Float.isFinite(spellPower) ? Math.max(0.0f, spellPower) : 10.0f;
        int safeLevel = Math.max(1, Math.min(10, spellLevel));
        float dmg = safePower * 0.75f + safeLevel * 2.0f;
        return Math.max(4.0f, Math.min(48.0f, dmg));
    }

    /**
     * Computes scaled spell power for a player-summoned Mirror Clone (bounded for SMP safety).
     */
    public static double computePlayerCloneSpellPower(double casterSpellPower, double configuredDamageScale) {
        double safePower = Double.isFinite(casterSpellPower) ? Math.max(0.25d, casterSpellPower) : 1.0d;
        double safeScale = Double.isFinite(configuredDamageScale) ? Math.max(0.10d, Math.min(1.50d, configuredDamageScale)) : 0.45d;
        return Math.max(0.25d, Math.min(1.60d, safePower * safeScale));
    }

    /**
     * Computes remaining cooldown ticks after First-Class Mage Privilege passive refund.
     */
    public static int computeRefundedCooldownRemaining(int currentRemainingTicks, int refundTicks) {
        if (currentRemainingTicks <= 0 || refundTicks <= 0) {
            return Math.max(0, currentRemainingTicks);
        }
        return Math.max(0, currentRemainingTicks - refundTicks);
    }
}
