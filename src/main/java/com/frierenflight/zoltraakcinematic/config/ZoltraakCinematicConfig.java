// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import com.frierenflight.zoltraakcinematic.logic.SpellMath;

import java.util.Collections;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Pure-Java common gameplay config facade, canonical defaults, and Shared-JVM-safe remote server
 * snapshot overlay. Zero NeoForge {@code ModConfigSpec} or Minecraft imports so domain math and
 * unit tests run on pure JDK 25; runtime NeoForge TOML specs plug in via
 * {@link #bindLocalSnapshotSupplier} and {@link #bindFullConfigReader}.
 */
public final class ZoltraakCinematicConfig {

    /**
     * Pure-Java SPI implemented by {@code ZoltraakCommonConfigSpec} at mod startup so all 104
     * common config keys reflect live TOML / runtime overrides while keeping this facade MC-free.
     */
    public interface FullConfigReader {
        double getPullStrength();
        double getTidalDamage();
        double getBlastRadius();
        int getGargantuaLifetimeTicks();
        double getGargantuaMaxTidalDamageCap();

        boolean isScaleCostWithMotion();
        double getSpeedCostPower();
        double getMaxSpeedScale();
        double getHeightCostPower();
        double getMaxHeightScale();
        int getEmptyManaSafeTicks();
        boolean isShowFlightHud();

        int getBeamChargeTicks();
        double getCorruptedBarrierMultiplier();
        boolean isBreakShieldOnHit();
        int getBlackWitherTicks();
        boolean isProtectAllies();
        boolean isBeamBreakBlocks();
        double getBeamBreakRadius();
        int getBeamBreakDepth();

        double getBarrageSpeed();
        double getBarrageSplashRadius();

        boolean isBarrierBlockArrows();
        boolean isBarrierBlockMagic();

        double getQualBaseHealth();
        double getQualHealthPerPlayer();
        double getQualArmor();
        double getQualArmorToughness();
        double getQualDamageScale();
        int getQualRestMinTicks();
        int getQualRestMaxTicks();
        double getQualResetDistance();
        int getQualCataclysmicCooldownTicks();

        double getChronosWatchRadius();
        int getChronosWatchDurationTicks();
        int getChronosWatchCooldownSec();

        boolean isExplosionBreakBlocks();
        double getExplosionCraterDepth();
        boolean isExplosionVolcanicCrater();
        boolean isExplosionCraterFire();
        boolean isExplosionDrainMana();
        boolean isExplosionExhaustionEnabled();
        int getExplosionExhaustionTicks();
        float getExplosionAnimationScale();

        double getPvpDamageMultiplier();
        int getMaxActiveGargantuasPerLevel();
        int getMaxActiveExplosionsPerLevel();
        Set<String> getDisabledSpellDimensions();
        Set<String> getDisabledUltimateDimensions();
        Set<String> getDisabledFlightDimensions();
        boolean isAllowInventorySpellbookHotkeys();
        boolean isQualRaidBonusDropsEnabled();
        int getGargantuaMaxEntitiesPerTick();

        boolean isSpiegelEnabled();
        double getSpiegelCoreHealth();
        int getSpiegelExposedSeconds();
        boolean isSpiegelBlindspotStrikeEnabled();
        double getSpiegelBlindspotMaxDamage();
        double getFrierenEchoBaseHealth();
        double getFrierenEchoHealthPerPlayer();
        double getFrierenEchoDamageScale();
        double getMirrorCloneMaxHealthCap();
        int getMirrorCloneMaxPerCore();
        int getMaxActiveSpiegelCoresPerLevel();
        int getSpiegelPedestalResetSeconds();
        Set<String> getMirrorCloneBlacklistSet();
        int getMaxActivePlayerMirrorClonesPerLevel();
        double getMirrorCloneSummonDamageScale();
        int getFirstClassPrivilegeCooldownRefundTicks();

        boolean isKingsTombAllowBreakVaultWalls();
        boolean isKingsTombRelockVaultOnReset();
        int getKingsTombMinSpawnDistance();
        int getKingsTombMaxSpawnDistance();
    }

    private static volatile ServerBalanceSnapshot remoteServerSnapshot;
    private static volatile Supplier<ServerBalanceSnapshot> localSnapshotSupplier;
    private static volatile FullConfigReader fullConfigReader;

    private ZoltraakCinematicConfig() {}

    public static void bindLocalSnapshotSupplier(Supplier<ServerBalanceSnapshot> supplier) {
        localSnapshotSupplier = supplier;
    }

    public static void bindFullConfigReader(FullConfigReader reader) {
        fullConfigReader = reader;
    }

    public static void applySyncedSnapshot(ServerBalanceSnapshot snapshot) {
        remoteServerSnapshot = snapshot;
    }

    public static void clearSyncedSnapshot() {
        remoteServerSnapshot = null;
    }

    public static boolean hasSyncedSnapshot() {
        return remoteServerSnapshot != null;
    }

    /** Captures local authoritative balance values, strictly ignoring any remote client overlay. */
    public static ServerBalanceSnapshot captureSnapshot() {
        Supplier<ServerBalanceSnapshot> sup = localSnapshotSupplier;
        if (sup != null) {
            ServerBalanceSnapshot s = sup.get();
            if (s != null) {
                return s;
            }
        }
        return ServerBalanceSnapshot.defaults();
    }

    private static ServerBalanceSnapshot activeBalance() {
        ServerBalanceSnapshot remote = remoteServerSnapshot;
        return remote != null ? remote : captureSnapshot();
    }

    // --- Gargantua Black Hole ---
    public static double getPullRadius() { return activeBalance().pullRadius(); }
    public static double getPullStrength() { FullConfigReader r = fullConfigReader; return r != null ? r.getPullStrength() : 0.12d; }
    public static double getTidalDamage() { FullConfigReader r = fullConfigReader; return r != null ? r.getTidalDamage() : 0.08d; }
    public static double getBlastDamage() { return activeBalance().blastDamage(); }
    public static double getBlastRadius() { FullConfigReader r = fullConfigReader; return r != null ? r.getBlastRadius() : 32.0d; }
    public static double getGargantuaCastRange() { return activeBalance().gargantuaCastRange(); }
    public static int getGargantuaLifetimeTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getGargantuaLifetimeTicks() : 1200; }
    public static double getGargantuaMaxTidalDamageCap() { FullConfigReader r = fullConfigReader; return r != null ? r.getGargantuaMaxTidalDamageCap() : 200.0d; }

    // --- Flight Magic ---
    public static double getBaseManaPerSec() { return activeBalance().baseManaPerSec(); }
    public static double getManaSavePerLevel() { return activeBalance().manaSavePerLevel(); }
    public static boolean isScaleCostWithMotion() { FullConfigReader r = fullConfigReader; return r == null || r.isScaleCostWithMotion(); }
    public static boolean isMotionCostScalingEnabled() { return isScaleCostWithMotion(); }
    public static double getSpeedCostPower() { FullConfigReader r = fullConfigReader; return r != null ? r.getSpeedCostPower() : 1.8d; }
    public static double getMaxSpeedScale() { FullConfigReader r = fullConfigReader; return r != null ? r.getMaxSpeedScale() : 3.0d; }
    public static double getHeightCostPower() { FullConfigReader r = fullConfigReader; return r != null ? r.getHeightCostPower() : 1.7d; }
    public static double getMaxHeightScale() { FullConfigReader r = fullConfigReader; return r != null ? r.getMaxHeightScale() : 4.0d; }
    public static int getEmptyManaSafeTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getEmptyManaSafeTicks() : 70; }
    public static boolean isAutoFlyInAir() { return activeBalance().autoFlyInAir(); }
    public static boolean isShowFlightHud() { FullConfigReader r = fullConfigReader; return r == null || r.isShowFlightHud(); }
    public static boolean isFlightHudEnabled() { return isShowFlightHud(); }

    // --- Beams ---
    public static double getBeamRange() { return activeBalance().beamRange(); }
    public static double getGreatBeamRange() { return activeBalance().greatBeamRange(); }
    public static int getBeamChargeTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getBeamChargeTicks() : 18; }
    public static double getBeamDamageScale() { return activeBalance().beamDamageScale(); }
    public static double getBeamSplashRadius() { return activeBalance().beamSplashRadius(); }
    public static double getGreatBeamSplashRadius() { return activeBalance().greatBeamSplashRadius(); }
    public static double getCorruptedBarrierMultiplier() { FullConfigReader r = fullConfigReader; return r != null ? r.getCorruptedBarrierMultiplier() : 1.5d; }
    public static boolean isBreakShieldOnHit() { FullConfigReader r = fullConfigReader; return r == null || r.isBreakShieldOnHit(); }
    public static int getBlackWitherTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getBlackWitherTicks() : 120; }
    public static boolean isProtectAllies() { FullConfigReader r = fullConfigReader; return r == null || r.isProtectAllies(); }
    public static boolean isBeamBreakBlocks() { FullConfigReader r = fullConfigReader; return r != null && r.isBeamBreakBlocks(); }
    public static double getBeamBreakRadius() { FullConfigReader r = fullConfigReader; return r != null ? r.getBeamBreakRadius() : 1.25d; }
    public static int getBeamBreakDepth() { FullConfigReader r = fullConfigReader; return r != null ? r.getBeamBreakDepth() : 2; }
    public static int getConvergentMaxChargeTicks() { return activeBalance().convergentMaxChargeTicks(); }
    public static int getConvergentMinFireIntervalTicks() { return activeBalance().convergentMinFireIntervalTicks(); }
    public static double getConvergentBaseManaMultiplier() { return activeBalance().convergentBaseManaMultiplier(); }
    public static double getConvergentFullChargeManaMultiplier() { return activeBalance().convergentFullChargeManaMultiplier(); }
    public static double getConvergentMaxDamageMultiplier() { return activeBalance().convergentMaxDamageMultiplier(); }
    public static double getConvergentMaxSplashMultiplier() { return activeBalance().convergentMaxSplashMultiplier(); }

    // --- Barrage ---
    public static double getBarrageHoming() { return activeBalance().barrageHoming(); }
    public static double getBarrageSpeed() { FullConfigReader r = fullConfigReader; return r != null ? r.getBarrageSpeed() : 3.12d; }
    public static int getBarrageLifeTicks() { return activeBalance().barrageLifeTicks(); }
    public static int getBarrageFireInterval() { return activeBalance().barrageFireInterval(); }
    public static double getBarrageDamageScale() { return activeBalance().barrageDamageScale(); }
    public static double getBarrageSplashRadius() { FullConfigReader r = fullConfigReader; return r != null ? r.getBarrageSplashRadius() : 1.2d; }
    public static double getBarrageMaxRange() { return activeBalance().barrageMaxRange(); }

    // --- Defense Barrier ---
    public static double getBarrierHpScale() { return activeBalance().barrierHpScale(); }
    public static int getBarrierDurationTicks() { return activeBalance().barrierDurationTicks(); }
    public static boolean isBarrierBlockArrows() { FullConfigReader r = fullConfigReader; return r == null || r.isBarrierBlockArrows(); }
    public static boolean isBarrierBlockMagic() { FullConfigReader r = fullConfigReader; return r == null || r.isBarrierBlockMagic(); }

    // --- Qual Boss ---
    public static double getQualBaseHealth() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualBaseHealth() : 750.0d; }
    public static double getQualHealthPerPlayer() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualHealthPerPlayer() : 350.0d; }
    public static double getQualArmor() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualArmor() : 18.0d; }
    public static double getQualArmorToughness() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualArmorToughness() : 6.0d; }
    public static double getQualDamageScale() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualDamageScale() : 1.0d; }
    public static int getQualRestMinTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualRestMinTicks() : 200; }
    public static int getQualRestMaxTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualRestMaxTicks() : 240; }
    public static double getQualResetDistance() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualResetDistance() : 96.0d; }
    public static int getQualCataclysmicCooldownTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getQualCataclysmicCooldownTicks() : 400; }

    // --- Items & Relics ---
    public static double getStaffCastSpeedBonus() { return activeBalance().staffCastSpeedBonus(); }
    public static double getStaffManaRegenBonus() { return activeBalance().staffManaRegenBonus(); }
    public static double getChronosWatchRadius() { FullConfigReader r = fullConfigReader; return r != null ? r.getChronosWatchRadius() : 16.0d; }
    public static int getChronosWatchDurationTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getChronosWatchDurationTicks() : 200; }
    public static int getChronosWatchCooldownSec() { FullConfigReader r = fullConfigReader; return r != null ? r.getChronosWatchCooldownSec() : 60; }

    // --- Explosion Magic ---
    public static double getExplosionDamageScale() { return activeBalance().explosionDamageScale(); }
    public static double getExplosionRadius() { return activeBalance().explosionRadius(); }
    public static boolean isExplosionBreakBlocks() { FullConfigReader r = fullConfigReader; return r != null && r.isExplosionBreakBlocks(); }
    public static double getExplosionCraterDepth() { FullConfigReader r = fullConfigReader; return r != null ? r.getExplosionCraterDepth() : 6.0d; }
    public static boolean isExplosionVolcanicCrater() { FullConfigReader r = fullConfigReader; return r == null || r.isExplosionVolcanicCrater(); }
    public static boolean isExplosionCraterFire() { FullConfigReader r = fullConfigReader; return r == null || r.isExplosionCraterFire(); }
    public static boolean isExplosionDrainMana() { FullConfigReader r = fullConfigReader; return r == null || r.isExplosionDrainMana(); }
    public static boolean isExplosionExhaustionEnabled() { FullConfigReader r = fullConfigReader; return r == null || r.isExplosionExhaustionEnabled(); }
    public static int getExplosionExhaustionTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getExplosionExhaustionTicks() : 100; }
    public static int getExplosionCastTimeTicks() { return activeBalance().explosionCastTimeTicks(); }
    public static float getExplosionAnimationScale() { FullConfigReader r = fullConfigReader; return r != null ? r.getExplosionAnimationScale() : 1.0f; }
    public static double getExplosionCastRange() { return activeBalance().explosionCastRange(); }

    // --- SMP Server Rules ---
    public static double getPvpDamageMultiplier() { FullConfigReader r = fullConfigReader; return r != null ? r.getPvpDamageMultiplier() : 1.0d; }
    public static int getMaxActiveGargantuasPerLevel() { FullConfigReader r = fullConfigReader; return r != null ? r.getMaxActiveGargantuasPerLevel() : 2; }
    public static int getMaxActiveExplosionsPerLevel() { FullConfigReader r = fullConfigReader; return r != null ? r.getMaxActiveExplosionsPerLevel() : 3; }
    public static boolean isSpellDimensionDisabled(String dimensionId) {
        FullConfigReader r = fullConfigReader;
        return SpellMath.isDimensionBlocked(dimensionId, r != null ? r.getDisabledSpellDimensions() : Collections.emptySet());
    }
    public static boolean isUltimateDimensionDisabled(String dimensionId) {
        FullConfigReader r = fullConfigReader;
        return SpellMath.isDimensionBlocked(dimensionId, r != null ? r.getDisabledUltimateDimensions() : Collections.emptySet());
    }
    public static boolean isFlightDimensionDisabled(String dimensionId) {
        FullConfigReader r = fullConfigReader;
        return SpellMath.isDimensionBlocked(dimensionId, r != null ? r.getDisabledFlightDimensions() : Collections.emptySet());
    }
    public static boolean isAllowInventorySpellbookHotkeys() { FullConfigReader r = fullConfigReader; return r == null || r.isAllowInventorySpellbookHotkeys(); }
    public static boolean isQualRaidBonusDropsEnabled() { FullConfigReader r = fullConfigReader; return r == null || r.isQualRaidBonusDropsEnabled(); }
    public static int getGargantuaMaxEntitiesPerTick() { FullConfigReader r = fullConfigReader; return r != null ? r.getGargantuaMaxEntitiesPerTick() : 128; }

    // --- Spiegel (Water-Mirror Demon) ---
    public static boolean isSpiegelEnabled() { FullConfigReader r = fullConfigReader; return r == null || r.isSpiegelEnabled(); }
    public static double getSpiegelCoreHealth() { FullConfigReader r = fullConfigReader; return r != null ? r.getSpiegelCoreHealth() : 30.0d; }
    public static int getSpiegelExposedSeconds() { FullConfigReader r = fullConfigReader; return r != null ? r.getSpiegelExposedSeconds() : 30; }
    public static boolean isSpiegelBlindspotStrikeEnabled() { FullConfigReader r = fullConfigReader; return r == null || r.isSpiegelBlindspotStrikeEnabled(); }
    public static double getSpiegelBlindspotMaxDamage() { FullConfigReader r = fullConfigReader; return r != null ? r.getSpiegelBlindspotMaxDamage() : 10.0d; }
    public static double getFrierenEchoBaseHealth() { FullConfigReader r = fullConfigReader; return r != null ? r.getFrierenEchoBaseHealth() : 260.0d; }
    public static double getFrierenEchoHealthPerPlayer() { FullConfigReader r = fullConfigReader; return r != null ? r.getFrierenEchoHealthPerPlayer() : 90.0d; }
    public static double getFrierenEchoDamageScale() { FullConfigReader r = fullConfigReader; return r != null ? r.getFrierenEchoDamageScale() : 1.0d; }
    public static double getMirrorCloneMaxHealthCap() { FullConfigReader r = fullConfigReader; return r != null ? r.getMirrorCloneMaxHealthCap() : 180.0d; }
    public static int getMirrorCloneMaxPerCore() { FullConfigReader r = fullConfigReader; return r != null ? r.getMirrorCloneMaxPerCore() : 3; }
    public static int getMaxActiveSpiegelCoresPerLevel() { FullConfigReader r = fullConfigReader; return r != null ? r.getMaxActiveSpiegelCoresPerLevel() : 2; }
    public static int getSpiegelPedestalResetSeconds() { FullConfigReader r = fullConfigReader; return r != null ? r.getSpiegelPedestalResetSeconds() : 300; }
    public static Set<String> getMirrorCloneBlacklistSet() {
        FullConfigReader r = fullConfigReader;
        return r != null ? r.getMirrorCloneBlacklistSet() : Collections.emptySet();
    }
    public static double getMirrorRefractionReflectMultiplier() { return activeBalance().mirrorRefractionReflectMultiplier(); }
    public static int getMaxActivePlayerMirrorClonesPerLevel() { FullConfigReader r = fullConfigReader; return r != null ? r.getMaxActivePlayerMirrorClonesPerLevel() : 6; }
    public static double getMirrorCloneSummonDamageScale() { FullConfigReader r = fullConfigReader; return r != null ? r.getMirrorCloneSummonDamageScale() : 0.45d; }
    public static int getFirstClassPrivilegeCooldownRefundTicks() { FullConfigReader r = fullConfigReader; return r != null ? r.getFirstClassPrivilegeCooldownRefundTicks() : 30; }

    // --- Ruins of the King's Tomb ---
    public static boolean isKingsTombAllowBreakVaultWalls() { FullConfigReader r = fullConfigReader; return r != null && r.isKingsTombAllowBreakVaultWalls(); }
    public static boolean isKingsTombRelockVaultOnReset() { FullConfigReader r = fullConfigReader; return r != null && r.isKingsTombRelockVaultOnReset(); }
    public static int getKingsTombMinSpawnDistance() { FullConfigReader r = fullConfigReader; return r != null ? r.getKingsTombMinSpawnDistance() : 1500; }
    public static int getKingsTombMaxSpawnDistance() { FullConfigReader r = fullConfigReader; return r != null ? r.getKingsTombMaxSpawnDistance() : 1700; }
}
