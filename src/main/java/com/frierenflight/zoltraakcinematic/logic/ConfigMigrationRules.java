// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java non-destructive config schema migration planner for {@code zoltraak_cinematic-common.toml}.
 *
 * <p>Uses a sentinel default {@code configVersion = 0} so pre-migration TOML files (missing the key)
 * are detected accurately even after NightConfig {@code SPEC.correct()} populates missing defaults.
 * Each version step only replaces untouched legacy default values, preserving any custom overrides
 * made by players, modpack authors, or server administrators.</p>
 *
 * <p>Zero Minecraft, Iron's Spells, NeoForge, Forge, or LWJGL dependencies (100% MC 26.4-ready).</p>
 */
public final class ConfigMigrationRules {

    public static final int CURRENT_COMMON_CONFIG_VERSION = 1;
    public static final double LEGACY_CONVERGENT_MAX_DAMAGE_V0 = 2.85d;
    public static final double NEW_CONVERGENT_MAX_DAMAGE_V1 = 8.0d;
    public static final double DOUBLE_MATCH_EPSILON = 1.0e-4d;

    private ConfigMigrationRules() {}

    /**
     * Snapshot of relevant values read from the currently loaded {@code zoltraak_cinematic-common.toml}.
     */
    public record CommonMigrationInput(
            int configVersion,
            double convergentMaxDamageMultiplier
    ) {}

    /**
     * Immutable migration plan specifying which keys to update and whether {@code SPEC.save()} is required.
     */
    public record CommonMigrationPlan(
            int fromVersion,
            int targetVersion,
            boolean needsSave,
            boolean updateConvergentMaxDamage,
            double newConvergentMaxDamage,
            String summary
    ) {}

    /**
     * Checks whether {@code current} equals {@code legacyDefault} within {@code epsilon}, safely rejecting
     * non-finite values ({@code NaN}/{@code Infinity}) and negative tolerances.
     */
    public static boolean matchesLegacyDouble(double current, double legacyDefault, double epsilon) {
        if (!Double.isFinite(current) || !Double.isFinite(legacyDefault) || !Double.isFinite(epsilon) || epsilon < 0.0d) {
            return false;
        }
        return Math.abs(current - legacyDefault) <= epsilon;
    }

    /**
     * Computes an idempotent, value-checked migration plan from {@code input.configVersion()} up to
     * {@link #CURRENT_COMMON_CONFIG_VERSION}. Files already at or above the current schema produce a
     * no-op plan with {@code needsSave == false}.
     */
    public static CommonMigrationPlan planCommonMigration(CommonMigrationInput input) {
        if (input == null) {
            return new CommonMigrationPlan(0, CURRENT_COMMON_CONFIG_VERSION, false, false, NEW_CONVERGENT_MAX_DAMAGE_V1, "");
        }
        int fromVer = Math.max(0, input.configVersion());
        if (fromVer >= CURRENT_COMMON_CONFIG_VERSION) {
            return new CommonMigrationPlan(fromVer, fromVer, false, false, input.convergentMaxDamageMultiplier(), "");
        }

        boolean updateConvergentDmg = false;
        double resolvedConvergentDmg = input.convergentMaxDamageMultiplier();
        List<String> changes = new ArrayList<>();

        // v0 -> v1: Upgrade untouched legacy 2.85x Convergent full-charge multiplier to 8.0x
        if (fromVer < 1) {
            if (matchesLegacyDouble(resolvedConvergentDmg, LEGACY_CONVERGENT_MAX_DAMAGE_V0, DOUBLE_MATCH_EPSILON)) {
                updateConvergentDmg = true;
                resolvedConvergentDmg = NEW_CONVERGENT_MAX_DAMAGE_V1;
                changes.add("beams.convergentMaxDamageMultiplier: 2.85 -> 8.0");
            }
        }

        String summary = changes.isEmpty()
                ? "Initialized zoltraak_cinematic-common.toml schema v" + fromVer + " -> v" + CURRENT_COMMON_CONFIG_VERSION + " (custom/current values preserved)"
                : "Migrated zoltraak_cinematic-common.toml schema v" + fromVer + " -> v" + CURRENT_COMMON_CONFIG_VERSION + " (" + String.join(", ", changes) + ")";

        return new CommonMigrationPlan(
                fromVer,
                CURRENT_COMMON_CONFIG_VERSION,
                true,
                updateConvergentDmg,
                resolvedConvergentDmg,
                summary
        );
    }
}
