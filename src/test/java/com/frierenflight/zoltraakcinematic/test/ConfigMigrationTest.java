// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.ConfigMigrationRules;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for {@link ConfigMigrationRules} value-checked non-destructive config migrations.
 */
public class ConfigMigrationTest {

    @UnitTest
    public void migratesUntouchedLegacyV0ConvergentDamageToV1() {
        var plan = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(0, 2.85d));
        assertTrue(plan.needsSave(), "Legacy v0 must trigger save");
        assertEquals(0, plan.fromVersion(), "fromVersion = 0");
        assertEquals(ConfigMigrationRules.CURRENT_COMMON_CONFIG_VERSION, plan.targetVersion(), "targetVersion = 1");
        assertTrue(plan.updateConvergentMaxDamage(), "Untouched 2.85 must migrate");
        assertNear(8.0d, plan.newConvergentMaxDamage(), 1.0e-6d, "Migrated value must be 8.0");
        assertTrue(plan.summary().contains("2.85 -> 8.0"), "Summary must log migrated key change");
    }

    @UnitTest
    public void preservesAdminCustomValuesOnV0ToV1Migration() {
        var higher = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(0, 4.5d));
        assertTrue(higher.needsSave(), "Must still stamp configVersion=1");
        assertFalse(higher.updateConvergentMaxDamage(), "Custom 4.5 must be preserved");
        assertNear(4.5d, higher.newConvergentMaxDamage(), 1.0e-6d, "Value stays 4.5");
        assertTrue(higher.summary().contains("preserved"), "Summary notes preservation");

        var lower = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(0, 1.5d));
        assertTrue(lower.needsSave(), "Must still stamp configVersion=1");
        assertFalse(lower.updateConvergentMaxDamage(), "Custom 1.5 must be preserved");
        assertNear(1.5d, lower.newConvergentMaxDamage(), 1.0e-6d, "Value stays 1.5");
    }

    @UnitTest
    public void stampsBrandNewConfigWithoutRewritingDefault() {
        var fresh = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(0, 8.0d));
        assertTrue(fresh.needsSave(), "Brand-new file with sentinel 0 stamps configVersion=1");
        assertFalse(fresh.updateConvergentMaxDamage(), "Fresh 8.0 default needs no rewrite");
        assertNear(8.0d, fresh.newConvergentMaxDamage(), 1.0e-6d, "Value stays 8.0");
    }

    @UnitTest
    public void alreadyMigratedV1AndFutureVersionsAreNoOps() {
        var deliberateV1 = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(1, 2.85d));
        assertFalse(deliberateV1.needsSave(), "Already-migrated v1 must not re-save");
        assertFalse(deliberateV1.updateConvergentMaxDamage(), "Deliberate post-migration 2.85 must NOT be overwritten");
        assertNear(2.85d, deliberateV1.newConvergentMaxDamage(), 1.0e-6d, "Value stays 2.85");
        assertEquals("", deliberateV1.summary(), "No-op produces empty summary");

        var future = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(99, 2.85d));
        assertFalse(future.needsSave(), "Future schema version must be untouched");
        assertFalse(future.updateConvergentMaxDamage(), "Future schema version must not downgrade/migrate");
        assertEquals(99, future.fromVersion(), "fromVersion preserved");
        assertEquals(99, future.targetVersion(), "targetVersion preserved");
    }

    @UnitTest
    public void handlesNullNegativeVersionEpsilonAndNonFiniteSafely() {
        var nullPlan = ConfigMigrationRules.planCommonMigration(null);
        assertFalse(nullPlan.needsSave(), "Null input produces safe no-op");
        assertFalse(nullPlan.updateConvergentMaxDamage(), "Null input makes no updates");

        var negVer = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(-1, 2.85d));
        assertEquals(0, negVer.fromVersion(), "Negative version clamped to 0");
        assertTrue(negVer.needsSave() && negVer.updateConvergentMaxDamage(), "Negative version treated as v0 legacy");

        assertTrue(ConfigMigrationRules.matchesLegacyDouble(2.8500001d, 2.85d, 1.0e-4d), "Within epsilon matches");
        assertFalse(ConfigMigrationRules.matchesLegacyDouble(2.86d, 2.85d, 1.0e-4d), "Outside epsilon does not match");
        assertFalse(ConfigMigrationRules.matchesLegacyDouble(Double.NaN, 2.85d, 1.0e-4d), "NaN rejected");
        assertFalse(ConfigMigrationRules.matchesLegacyDouble(Double.POSITIVE_INFINITY, 2.85d, 1.0e-4d), "Infinity rejected");
        assertFalse(ConfigMigrationRules.matchesLegacyDouble(2.85d, Double.NaN, 1.0e-4d), "NaN legacy rejected");
        assertFalse(ConfigMigrationRules.matchesLegacyDouble(2.85d, 2.85d, -1.0d), "Negative epsilon rejected");

        var nanVal = ConfigMigrationRules.planCommonMigration(
                new ConfigMigrationRules.CommonMigrationInput(0, Double.NaN));
        assertFalse(nanVal.updateConvergentMaxDamage(), "NaN current value never triggers false legacy match");
        assertTrue(nanVal.needsSave(), "Still stamps configVersion=1");
    }
}
