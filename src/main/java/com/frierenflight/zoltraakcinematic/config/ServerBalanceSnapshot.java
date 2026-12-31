// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.config;

import java.util.Objects;

/**
 * Immutable 31-field gameplay snapshot synced from Dedicated/Host Server to remote Clients
 * so tooltips, held staff attribute modifiers, cast range previews, and client-predicted
 * barrage/flight/convergent physics match authoritative server config values without mutating local TOML files.
 */
public record ServerBalanceSnapshot(
        // Beams (5)
        double beamRange,
        double greatBeamRange,
        double beamDamageScale,
        double beamSplashRadius,
        double greatBeamSplashRadius,
        // Barrage (5)
        double barrageDamageScale,
        int barrageFireInterval,
        int barrageLifeTicks,
        double barrageMaxRange,
        double barrageHoming,
        // Defense Barrier (2)
        double barrierHpScale,
        int barrierDurationTicks,
        // Flight (3)
        double baseManaPerSec,
        double manaSavePerLevel,
        boolean autoFlyInAir,
        // Gargantua (3)
        double pullRadius,
        double blastDamage,
        double gargantuaCastRange,
        // Explosion (4)
        double explosionDamageScale,
        double explosionRadius,
        int explosionCastTimeTicks,
        double explosionCastRange,
        // Staff (2)
        double staffCastSpeedBonus,
        double staffManaRegenBonus,
        // Spiegel / Mirror (1)
        double mirrorRefractionReflectMultiplier,
        // Convergent Zoltraak (6)
        int convergentMaxChargeTicks,
        int convergentMinFireIntervalTicks,
        double convergentBaseManaMultiplier,
        double convergentFullChargeManaMultiplier,
        double convergentMaxDamageMultiplier,
        double convergentMaxSplashMultiplier
) {
    public static ServerBalanceSnapshot defaults() {
        return new ServerBalanceSnapshot(
                128.0d, 192.0d, 1.0d, 12.0d, 21.0d,
                1.0d, 14, 60, 64.0d, 0.34d,
                1.0d, 240,
                30.0d, 3.0d, true,
                100.0d, 800.0d, 56.0d,
                1.0d, 22.0d, 110, 72.0d,
                0.10d, 0.15d,
                1.25d,
                100, 10, 1.2d, 2.4d, 2.85d, 1.35d
        );
    }

    /**
     * Clamps every numeric field to valid finite config bounds to guard against NaN, Infinity,
     * or out-of-range values arriving over the network.
     */
    public static ServerBalanceSnapshot sanitized(
            double beamRange,
            double greatBeamRange,
            double beamDamageScale,
            double beamSplashRadius,
            double greatBeamSplashRadius,
            double barrageDamageScale,
            int barrageFireInterval,
            int barrageLifeTicks,
            double barrageMaxRange,
            double barrageHoming,
            double barrierHpScale,
            int barrierDurationTicks,
            double baseManaPerSec,
            double manaSavePerLevel,
            boolean autoFlyInAir,
            double pullRadius,
            double blastDamage,
            double gargantuaCastRange,
            double explosionDamageScale,
            double explosionRadius,
            int explosionCastTimeTicks,
            double explosionCastRange,
            double staffCastSpeedBonus,
            double staffManaRegenBonus,
            double mirrorRefractionReflectMultiplier,
            int convergentMaxChargeTicks,
            int convergentMinFireIntervalTicks,
            double convergentBaseManaMultiplier,
            double convergentFullChargeManaMultiplier,
            double convergentMaxDamageMultiplier,
            double convergentMaxSplashMultiplier
    ) {
        return new ServerBalanceSnapshot(
                clampDouble(beamRange, 16.0d, 256.0d, 128.0d),
                clampDouble(greatBeamRange, 32.0d, 512.0d, 192.0d),
                clampDouble(beamDamageScale, 0.1d, 10.0d, 1.0d),
                clampDouble(beamSplashRadius, 0.0d, 32.0d, 12.0d),
                clampDouble(greatBeamSplashRadius, 0.0d, 48.0d, 21.0d),
                clampDouble(barrageDamageScale, 0.1d, 5.0d, 1.0d),
                clampInt(barrageFireInterval, 4, 30),
                clampInt(barrageLifeTicks, 20, 200),
                clampDouble(barrageMaxRange, 16.0d, 128.0d, 64.0d),
                clampDouble(barrageHoming, 0.0d, 1.0d, 0.34d),
                clampDouble(barrierHpScale, 0.1d, 10.0d, 1.0d),
                clampInt(barrierDurationTicks, 60, 1200),
                clampDouble(baseManaPerSec, 5.0d, 200.0d, 30.0d),
                clampDouble(manaSavePerLevel, 0.0d, 10.0d, 3.0d),
                autoFlyInAir,
                clampDouble(pullRadius, 10.0d, 300.0d, 100.0d),
                clampDouble(blastDamage, 10.0d, 10000.0d, 800.0d),
                clampDouble(gargantuaCastRange, 16.0d, 128.0d, 56.0d),
                clampDouble(explosionDamageScale, 0.1d, 5.0d, 1.0d),
                clampDouble(explosionRadius, 8.0d, 48.0d, 22.0d),
                clampInt(explosionCastTimeTicks, 40, 240),
                clampDouble(explosionCastRange, 16.0d, 160.0d, 72.0d),
                clampDouble(staffCastSpeedBonus, 0.0d, 1.0d, 0.10d),
                clampDouble(staffManaRegenBonus, 0.0d, 2.0d, 0.15d),
                clampDouble(mirrorRefractionReflectMultiplier, 0.5d, 2.5d, 1.25d),
                clampInt(convergentMaxChargeTicks, 20, 200),
                clampInt(convergentMinFireIntervalTicks, 2, 40),
                clampDouble(convergentBaseManaMultiplier, 1.0d, 3.0d, 1.2d),
                clampDouble(convergentFullChargeManaMultiplier, 1.0d, 6.0d, 2.4d),
                clampDouble(convergentMaxDamageMultiplier, 1.0d, 6.0d, 2.85d),
                clampDouble(convergentMaxSplashMultiplier, 0.55d, 4.0d, 1.35d)
        );
    }

    private static double clampDouble(double value, double min, double max, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Isolated FriendlyByteBuf serializer so {@link ServerBalanceSnapshot} itself stays pure-JDK
     * and safe for offline unit tests without Netty on the runtime classpath.
     */
    public static final class BufCodec {
        private BufCodec() {}

        public static void write(net.minecraft.network.FriendlyByteBuf buf, ServerBalanceSnapshot s) {
            Objects.requireNonNull(s, "snapshot");
            buf.writeDouble(s.beamRange());
            buf.writeDouble(s.greatBeamRange());
            buf.writeDouble(s.beamDamageScale());
            buf.writeDouble(s.beamSplashRadius());
            buf.writeDouble(s.greatBeamSplashRadius());
            buf.writeDouble(s.barrageDamageScale());
            buf.writeVarInt(s.barrageFireInterval());
            buf.writeVarInt(s.barrageLifeTicks());
            buf.writeDouble(s.barrageMaxRange());
            buf.writeDouble(s.barrageHoming());
            buf.writeDouble(s.barrierHpScale());
            buf.writeVarInt(s.barrierDurationTicks());
            buf.writeDouble(s.baseManaPerSec());
            buf.writeDouble(s.manaSavePerLevel());
            buf.writeBoolean(s.autoFlyInAir());
            buf.writeDouble(s.pullRadius());
            buf.writeDouble(s.blastDamage());
            buf.writeDouble(s.gargantuaCastRange());
            buf.writeDouble(s.explosionDamageScale());
            buf.writeDouble(s.explosionRadius());
            buf.writeVarInt(s.explosionCastTimeTicks());
            buf.writeDouble(s.explosionCastRange());
            buf.writeDouble(s.staffCastSpeedBonus());
            buf.writeDouble(s.staffManaRegenBonus());
            buf.writeDouble(s.mirrorRefractionReflectMultiplier());
            buf.writeVarInt(s.convergentMaxChargeTicks());
            buf.writeVarInt(s.convergentMinFireIntervalTicks());
            buf.writeDouble(s.convergentBaseManaMultiplier());
            buf.writeDouble(s.convergentFullChargeManaMultiplier());
            buf.writeDouble(s.convergentMaxDamageMultiplier());
            buf.writeDouble(s.convergentMaxSplashMultiplier());
        }

        public static ServerBalanceSnapshot read(net.minecraft.network.FriendlyByteBuf buf) {
            return sanitized(
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readBoolean(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble()
            );
        }
    }
}
