// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java math and geometry helpers for Spiegel Phase B spells ({@code mirror_refraction},
 * {@code mirror_clone}) and {@code first_class_privilege} cooldown refund mechanics.
 * Zero Minecraft, Iron's Spells, NeoForge, or LWJGL imports (100% MC 26.4 / Java 25 portable).
 */
public final class MirrorSpellMath {

    public static final int DEFAULT_REFRACTION_BASE_TICKS = 36; // 1.8s at Lv.1
    public static final int DEFAULT_REFRACTION_TICKS_PER_LEVEL = 4; // 2.6s at Lv.5
    public static final double DEFAULT_REFRACTION_MULTIPLIER = 1.25d;
    public static final int MAX_BEAM_REFLECTION_BOUNCES = 2;
    public static final int MULTI_REFLECT_GRACE_TICKS = 4;
    public static final int MAX_RAPID_PROJECTILE_REFLECTS = 3;
    public static final double MELEE_PARRY_REDUCTION = 0.45d;
    public static final double MIRROR_PANE_RADIUS = 1.75d;

    public static final int DEFAULT_CLONE_BASE_LIFETIME_TICKS = 440; // 22s at Lv.1
    public static final int DEFAULT_CLONE_LIFETIME_PER_LEVEL = 60; // +3s/lv -> 34s at Lv.5
    public static final double CLONE_SHATTER_RADIUS = 5.0d;
    public static final int CLONE_SWAP_STEALTH_TICKS = 80; // 4.0s Blindspot Stealth
    public static final double CLONE_SWAP_MAX_DISTANCE = 64.0d;

    public static final int PRIVILEGE_THROTTLE_TICKS = 20; // 1.0s per-player throttle
    public static final int DEFAULT_PRIVILEGE_REFUND_TICKS = 30; // 1.5s refund

    private MirrorSpellMath() {}

    /**
     * Computes the active duration (ticks) of a Mirror Refraction pane for the given spell level.
     */
    public static int computeRefractionDurationTicks(int spellLevel, int baseTicks) {
        int safeLevel = Math.max(1, Math.min(10, spellLevel));
        int safeBase = Math.max(20, Math.min(80, baseTicks));
        return Math.min(80, safeBase + (safeLevel - 1) * DEFAULT_REFRACTION_TICKS_PER_LEVEL);
    }

    /**
     * Computes reflected projectile/beam damage multiplier scaling smoothly with spell level.
     */
    public static float computeRefractionMultiplier(int spellLevel, double configuredBase) {
        int safeLevel = Math.max(1, Math.min(10, spellLevel));
        double base = Double.isFinite(configuredBase) ? configuredBase : DEFAULT_REFRACTION_MULTIPLIER;
        double scaled = base + (safeLevel - 1) * 0.08d;
        return (float) Math.max(0.5d, Math.min(2.5d, scaled));
    }

    /**
     * Guards against infinite mirror-to-mirror Zoltraak beam reflection loops.
     */
    public static boolean canReflectBeam(int currentReflectionDepth, int maxBounces) {
        int safeMax = Math.max(1, Math.min(4, maxBounces));
        return currentReflectionDepth >= 0 && currentReflectionDepth < safeMax;
    }

    /**
     * Computes remaining melee damage after a Mirror Refraction melee parry (-45% default).
     */
    public static float computeMeleeParryRemainingDamage(float incomingDamage, double reductionFraction) {
        if (!Float.isFinite(incomingDamage) || incomingDamage <= 0.0f) {
            return 0.0f;
        }
        double safeRed = Double.isFinite(reductionFraction)
                ? Math.max(0.0d, Math.min(0.95d, reductionFraction))
                : MELEE_PARRY_REDUCTION;
        return (float) Math.max(0.0d, incomingDamage * (1.0d - safeRed));
    }

    /**
     * Ray-disk intersection test against a front-facing water-mirror pane centered at {@code (cx,cy,cz)}
     * with unit normal {@code (nx,ny,nz)}. Only intercepts rays traveling toward the mirror's front face
     * ({@code dot(dir, normal) < -0.05}) within {@code [0, maxDist]} and {@code paneRadius}.
     *
     * @return distance along ray {@code >= 0.0} on hit, or {@code -1.0} on miss.
     */
    public static double intersectMirrorPane(
            double ox, double oy, double oz,
            double dx, double dy, double dz,
            double maxDist,
            double cx, double cy, double cz,
            double nx, double ny, double nz,
            double paneRadius
    ) {
        if (!Double.isFinite(maxDist) || maxDist <= 0.0d || !Double.isFinite(paneRadius) || paneRadius <= 0.0d) {
            return -1.0d;
        }
        double dLenSq = dx * dx + dy * dy + dz * dz;
        double nLenSq = nx * nx + ny * ny + nz * nz;
        if (dLenSq < 1.0e-9d || nLenSq < 1.0e-9d) {
            return -1.0d;
        }
        double invD = 1.0d / Math.sqrt(dLenSq);
        double ux = dx * invD;
        double uy = dy * invD;
        double uz = dz * invD;

        double invN = 1.0d / Math.sqrt(nLenSq);
        double unx = nx * invN;
        double uny = ny * invN;
        double unz = nz * invN;

        double denom = ux * unx + uy * uny + uz * unz;
        // Must strike the front side of the mirror pane (facing incoming ray)
        if (denom >= -0.05d) {
            return -1.0d;
        }

        double rx = cx - ox;
        double ry = cy - oy;
        double rz = cz - oz;
        double t = (rx * unx + ry * uny + rz * unz) / denom;
        if (t < 0.0d || t > maxDist) {
            return -1.0d;
        }

        double hx = ox + ux * t - cx;
        double hy = oy + uy * t - cy;
        double hz = oz + uz * t - cz;
        double distSq = hx * hx + hy * hy + hz * hz;
        return distSq <= paneRadius * paneRadius ? t : -1.0d;
    }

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
