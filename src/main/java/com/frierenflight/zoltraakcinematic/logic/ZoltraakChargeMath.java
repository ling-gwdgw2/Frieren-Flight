// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java domain math for the upgraded Hold-RMB / Click-LMB Convergent Zoltraak spells
 * ({@code convergent_zoltraak} and {@code corrupted_convergent_zoltraak}).
 *
 * <p>Zero Minecraft, Iron's Spells, NeoForge, Forge, or LWJGL dependencies (100% MC 26.4-ready).
 * All continuous gameplay and visual scaling curves across the 0.0s..5.0s charge window are
 * centralized here and locked by Pure-Java unit tests.</p>
 */
public final class ZoltraakChargeMath {

    /** Default maximum charge hold time (100 ticks = 5.0 seconds). */
    public static final int DEFAULT_MAX_CHARGE_TICKS = 100;

    /** Default minimum ticks between LMB shots (10 ticks = 0.50s per-player rapid-fire cooldown). */
    public static final int DEFAULT_MIN_FIRE_INTERVAL_TICKS = 10;

    /** Base mana multiplier relative to standard Zoltraak / Corrupted Zoltraak (1.2x at 0% charge). */
    public static final double DEFAULT_BASE_MANA_MULTIPLIER = 1.2d;

    /** Full-charge (5.0s) mana multiplier relative to standard Zoltraak (2.4x = 2.0x of base 1.2x). */
    public static final double DEFAULT_FULL_CHARGE_MANA_MULTIPLIER = 2.4d;

    /** Full-charge (5.0s) damage multiplier relative to base spell power (8.0x = 128 Human / 160 Corrupted base). */
    public static final double DEFAULT_MAX_DAMAGE_MULTIPLIER = 8.0d;

    /** Quick-shot (0%) splash radius multiplier relative to standard beam splash radius (0.55x = 6.6m). */
    public static final double DEFAULT_MIN_SPLASH_MULTIPLIER = 0.55d;

    /** Full-charge (5.0s) splash radius multiplier relative to standard beam splash radius (1.35x = 16.2m). */
    public static final double DEFAULT_MAX_SPLASH_MULTIPLIER = 1.35d;

    /** Disperse animation duration in ticks when releasing RMB or running out of mana. */
    public static final int DISPERSE_DURATION_TICKS = 7;

    /** Client heartbeat watchdog timeout in ticks on the server if client disconnects/lags out mid-hold. */
    public static final int HEARTBEAT_TIMEOUT_TICKS = 45;

    /** Charge tier thresholds (0 = Standard, 1 = Empowered, 2 = Overcharged Manga/Anime Climax). */
    public static final float TIER_EMPOWERED_THRESHOLD = 0.30f;
    public static final float TIER_OVERCHARGED_THRESHOLD = 0.70f;

    /** Exact luminous Ice-Cyan shoulder radius per unit beam visual scale ({@code 1.88 * 0.50 = 0.94m}). */
    public static final double BEAM_SHOULDER_RADIUS_PER_SCALE = 0.94d;

    /** Standard Zoltraak base/per-level mana values (kept in pure Java for deterministic tests). */
    public static final int STANDARD_ZOLTRAAK_BASE_MANA = 45;
    public static final int STANDARD_ZOLTRAAK_MANA_PER_LEVEL = 5;
    public static final int CORRUPTED_ZOLTRAAK_BASE_MANA = 60;
    public static final int CORRUPTED_ZOLTRAAK_MANA_PER_LEVEL = 6;

    private ZoltraakChargeMath() {}

    private static float clamp01(float x) {
        if (!Float.isFinite(x) || x <= 0.0f) {
            return 0.0f;
        }
        return Math.min(1.0f, x);
    }

    private static float smooth01(float x) {
        float t = clamp01(x);
        return t * t * (3.0f - 2.0f * t);
    }

    private static float easeOutQuad(float x) {
        float t = clamp01(x);
        float inv = 1.0f - t;
        return 1.0f - inv * inv;
    }

    /**
     * Computes the underlying standard Zoltraak / Corrupted Zoltraak mana cost for a spell level.
     */
    public static int computeReferenceStandardManaCost(int spellLevel, boolean corrupted) {
        int lvl = Math.max(1, spellLevel);
        int base = corrupted ? CORRUPTED_ZOLTRAAK_BASE_MANA : STANDARD_ZOLTRAAK_BASE_MANA;
        int perLvl = corrupted ? CORRUPTED_ZOLTRAAK_MANA_PER_LEVEL : STANDARD_ZOLTRAAK_MANA_PER_LEVEL;
        return base + (lvl - 1) * perLvl;
    }

    /**
     * Computes the minimum shot mana cost (1.2x of standard Zoltraak at 0% charge).
     */
    public static int computeBaseShotManaCost(int standardManaCost, double baseManaMultiplier) {
        int safeStd = Math.max(1, standardManaCost);
        double safeMult = Double.isFinite(baseManaMultiplier) ? Math.max(1.0d, Math.min(5.0d, baseManaMultiplier)) : DEFAULT_BASE_MANA_MULTIPLIER;
        return Math.max(1, (int) Math.round(safeStd * safeMult));
    }

    /**
     * Computes the full-charge (5.0s) shot mana cost (guaranteed >= base shot cost).
     */
    public static int computeFullChargeShotManaCost(int standardManaCost, double baseManaMultiplier, double fullChargeManaMultiplier) {
        int baseCost = computeBaseShotManaCost(standardManaCost, baseManaMultiplier);
        int safeStd = Math.max(1, standardManaCost);
        double safeFull = Double.isFinite(fullChargeManaMultiplier)
                ? Math.max(1.0d, Math.min(8.0d, fullChargeManaMultiplier))
                : DEFAULT_FULL_CHARGE_MANA_MULTIPLIER;
        return Math.max(baseCost, (int) Math.round(safeStd * safeFull));
    }

    /**
     * Computes the exact mana cost to fire a beam at {@code chargeRatio in [0, 1]}:
     * linearly interpolates between {@code baseManaMultiplier (1.2x)} and {@code fullChargeManaMultiplier (2.4x)}.
     */
    public static int computeShotManaCost(
            int standardManaCost,
            double baseManaMultiplier,
            double fullChargeManaMultiplier,
            float chargeRatio
    ) {
        int baseCost = computeBaseShotManaCost(standardManaCost, baseManaMultiplier);
        int fullCost = computeFullChargeShotManaCost(standardManaCost, baseManaMultiplier, fullChargeManaMultiplier);
        float r = clamp01(chargeRatio);
        return baseCost + (int) Math.round((fullCost - baseCost) * (double) r);
    }

    /**
     * Computes the highest charge ratio {@code [0, 1]} a caster's current mana pool can pay for,
     * or {@code -1.0f} if the caster cannot even afford one minimum {@code 1.2x} shot.
     * In Creative mode, always returns {@code 1.0f}.
     */
    public static float computeMaxAffordableChargeRatio(
            float currentMana,
            boolean creative,
            int standardManaCost,
            double baseManaMultiplier,
            double fullChargeManaMultiplier
    ) {
        if (creative) {
            return 1.0f;
        }
        int baseCost = computeBaseShotManaCost(standardManaCost, baseManaMultiplier);
        if (!Float.isFinite(currentMana) || currentMana < (float) baseCost - 1.0e-4f) {
            return -1.0f;
        }
        int fullCost = computeFullChargeShotManaCost(standardManaCost, baseManaMultiplier, fullChargeManaMultiplier);
        if (fullCost <= baseCost || currentMana >= (float) fullCost) {
            return 1.0f;
        }
        return clamp01((currentMana - (float) baseCost) / (float) (fullCost - baseCost));
    }

    /**
     * Computes the effective charge ratio {@code [0, 1]} from held ticks, clamped smoothly by mana affordability.
     */
    public static float computeChargeRatio(int heldTicks, int maxChargeTicks, float maxAffordableRatio) {
        if (maxAffordableRatio < 0.0f) {
            return 0.0f;
        }
        int safeMax = Math.max(1, maxChargeTicks);
        float raw = clamp01((float) Math.max(0, heldTicks) / (float) safeMax);
        return Math.min(raw, clamp01(maxAffordableRatio));
    }

    /**
     * Classifies the visual/audio charge tier: {@code 0 = Standard}, {@code 1 = Empowered}, {@code 2 = Overcharged}.
     */
    public static int computeChargeTier(float chargeRatio) {
        float r = clamp01(chargeRatio);
        if (r >= TIER_OVERCHARGED_THRESHOLD) {
            return 2;
        }
        if (r >= TIER_EMPOWERED_THRESHOLD) {
            return 1;
        }
        return 0;
    }

    /**
     * Computes the continuous 3D beam visual scale ({@code 0.80f} sleek quick-shot — ~53% of standard
     * Zoltraak's {@code 1.50f} — surging 6.06x to {@code 4.85f} at full 5.0s charge, ~3.23x standard
     * Zoltraak, overtaking standard width right around Tier 1 Empowered at 1.5s).
     */
    public static float computeBeamVisualScale(float chargeRatio) {
        float r = clamp01(chargeRatio);
        float curve = 0.50f * r + 0.50f * (r * r);
        return 0.80f + 4.05f * curve;
    }

    /**
     * Computes the persistent anime-scale magic circle world radius in blocks: opens directly at full
     * iconic stance size ({@code 2.75m} Human, {@code 3.05m} Corrupted) and stays rock-steady until
     * Right-Click is released (never shrinking or warping back between rapid or charged LMB shots).
     */
    public static double computeCircleRadius(float chargeRatio, boolean corrupted) {
        return corrupted ? 3.05d : 2.75d;
    }

    /**
     * Computes the fixed forward distance ({@code 2.05m}) of the persistent magic circle plane in front
     * of the caster's eyes so the circle stays cleanly framed and never warps backward after firing.
     */
    public static double computeAnchorForwardOffset(float chargeRatio) {
        return 2.05d;
    }

    /**
     * Computes the damage multiplier applied to base spell power ({@code 1.0x -> maxDamageMultiplier}).
     */
    public static float computeDamageMultiplier(float chargeRatio, double maxDamageMultiplier) {
        float r = clamp01(chargeRatio);
        double safeMax = Double.isFinite(maxDamageMultiplier)
                ? Math.max(1.0d, Math.min(12.0d, maxDamageMultiplier))
                : DEFAULT_MAX_DAMAGE_MULTIPLIER;
        double curve = Math.pow((double) r, 1.15d);
        return (float) (1.0d + (safeMax - 1.0d) * curve);
    }

    /**
     * Computes visual-synced piercing beam hitbox radius in blocks ({@code 0.752m -> 4.559m}),
     * matching the exact luminous Ice-Cyan shoulder edge ({@code 0.94 * computeBeamVisualScale(r)})
     * from sleek quick-shots through full 5.0s convergence.
     */
    public static double computeHitboxRadius(float chargeRatio) {
        return BEAM_SHOULDER_RADIUS_PER_SCALE * (double) computeBeamVisualScale(chargeRatio);
    }

    /**
     * Computes splash radius multiplier relative to {@code beamSplashRadius} ({@code 0.55x -> maxSplashMultiplier}).
     */
    public static double computeSplashMultiplier(float chargeRatio, double maxSplashMultiplier) {
        float r = clamp01(chargeRatio);
        double safeMax = Double.isFinite(maxSplashMultiplier)
                ? Math.max(DEFAULT_MIN_SPLASH_MULTIPLIER, Math.min(4.0d, maxSplashMultiplier))
                : DEFAULT_MAX_SPLASH_MULTIPLIER;
        return DEFAULT_MIN_SPLASH_MULTIPLIER + (safeMax - DEFAULT_MIN_SPLASH_MULTIPLIER) * (double) r;
    }

    /**
     * Computes remaining per-player shot cooldown ticks ({@code >= 0}) before the next Left-Click beam
     * may discharge. Evaluated against server {@code gameTime} per player so releasing and immediately
     * re-opening Right-Click cannot bypass the rapid-fire interval.
     */
    public static int computeRemainingFireCooldownTicks(long nowGameTick, long lastShotGameTick, int minFireIntervalTicks) {
        if (minFireIntervalTicks <= 0 || lastShotGameTick == Long.MIN_VALUE) {
            return 0;
        }
        long elapsed = nowGameTick - lastShotGameTick;
        if (elapsed < 0L || elapsed >= (long) minFireIntervalTicks) {
            return 0;
        }
        return (int) ((long) minFireIntervalTicks - elapsed);
    }

    /**
     * Computes normalized remaining shot-cooldown progress in {@code [0, 1]} for HUD recovery overlays.
     */
    public static float computeFireCooldownProgress(float remainingTicks, int minFireIntervalTicks) {
        if (!Float.isFinite(remainingTicks) || remainingTicks <= 0.0f || minFireIntervalTicks <= 0) {
            return 0.0f;
        }
        return clamp01(remainingTicks / (float) minFireIntervalTicks);
    }

    /**
     * Computes block-drilling tunnel radius multiplier ({@code 0.90x -> 2.05x}) when {@code beamBreakBlocks} is enabled.
     */
    public static double computeDrillRadiusMultiplier(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return 0.90d + 1.15d * (double) r;
    }

    /**
     * Computes bonus solid-block penetration depth ({@code +0 / +1 / +2} blocks across charge tiers).
     */
    public static int computeDrillDepthBonus(float chargeRatio) {
        return computeChargeTier(chargeRatio);
    }

    /**
     * Computes active beam sustain pulse ticks on the server ({@code 8 -> 22} ticks).
     */
    public static int computeBeamPulseTicks(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return Math.round(8.0f + 14.0f * r);
    }

    /**
     * Computes visual beam animation time stretch ({@code 0.88x -> 1.85x}) so a 5.0s giant blast roars longer
     * and decays majestically while a rapid 0.0s shot snaps crisply.
     */
    public static float computeBeamDurationScale(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return 0.88f + 0.97f * r;
    }

    /**
     * Computes total post-fire entity lifetime in ticks for a charged shot.
     */
    public static int computeChargedBeamLifetimeTicks(float chargeRatio) {
        float durScale = computeBeamDurationScale(chargeRatio);
        return Math.max(24, (int) Math.ceil(30.0f * durScale) + 4);
    }

    /**
     * Computes impact VFX scale (pyroclast fireball, supersonic Fresnel dome, Mach collar, crater scorch):
     * {@code 0.78f -> 2.65f} (~52% of standard Zoltraak's 1.50f on quick-shot, scaling up to massive 5.0s blast).
     */
    public static float computeImpactVfxScale(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return 0.78f + 1.87f * (0.55f * r + 0.45f * r * r);
    }

    /**
     * Computes impact VFX duration in ticks ({@code 24t -> 52t}).
     */
    public static float computeImpactVfxDuration(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return 24.0f + 28.0f * r;
    }

    /**
     * Computes discharge sound pitch (deepening majestically as charge approaches 5.0s).
     */
    public static float computeFireSoundPitch(float chargeRatio, boolean corrupted) {
        float r = clamp01(chargeRatio);
        float base = corrupted ? 0.80f : 1.04f;
        return Math.max(0.50f, base - 0.24f * r);
    }

    /**
     * Computes discharge sound volume ({@code 1.75f -> 3.00f}).
     */
    public static float computeFireSoundVolume(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return 1.75f + 1.25f * r;
    }

    /**
     * Computes caster knockback recoil magnitude ({@code 0.12 -> 0.42}).
     */
    public static double computeRecoilStrength(float chargeRatio) {
        float r = clamp01(chargeRatio);
        return 0.12d + 0.30d * (double) r;
    }

    /**
     * Computes remaining minimum-cost shots affordable from the current mana pool ({@code -1} for infinite in Creative).
     */
    public static int computeRemainingMinShots(float currentMana, boolean creative, int minShotManaCost) {
        if (creative) {
            return -1;
        }
        int safeCost = Math.max(1, minShotManaCost);
        if (!Float.isFinite(currentMana) || currentMana < (float) safeCost) {
            return 0;
        }
        return (int) Math.floor((double) currentMana / (double) safeCost);
    }
}
