// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java flight mechanics formulas: mana consumption, speed/altitude scaling,
 * airborne auto-flight guards, and ground-height cache invalidation.
 */
public final class FlightMath {

    private FlightMath() {}

    public static boolean shouldRefreshGroundHeight(boolean sameDimension, long nowTick, long lastSampleTick,
                                                    double curX, double curY, double curZ,
                                                    double lastX, double lastY, double lastZ) {
        if (!sameDimension || nowTick < lastSampleTick || (nowTick - lastSampleTick) >= 4L) {
            return true;
        }
        double dx = curX - lastX;
        double dy = curY - lastY;
        double dz = curZ - lastZ;
        return Math.abs(dy) >= 1.5 || (dx * dx + dz * dz) >= 4.0;
    }

    public static boolean isAirborneForAutoFlight(boolean onGround, boolean inWater, boolean inLava,
                                                  boolean passenger, boolean fallFlying, boolean onClimbable) {
        return !onGround && !inWater && !inLava && !passenger && !fallFlying && !onClimbable;
    }

    public static float computeBaseManaPerSec(int spellLevel, double baseManaPerSec, double manaSavePerLevel) {
        return (float) Math.max(1.0, baseManaPerSec - (spellLevel - 1) * manaSavePerLevel);
    }

    public static float computeSpeedMultiplier(double speed, boolean sprinting, boolean scalingEnabled,
                                               double speedCostPower, double maxSpeedScale) {
        float speedMult = 1.0f;
        if (scalingEnabled && speed > 0.10) {
            double excess = speed - 0.10;
            speedMult += (float) Math.pow(excess / 0.18, speedCostPower);
        }
        if (sprinting) {
            speedMult += 0.5f;
        }
        return (float) Math.min(speedMult, maxSpeedScale);
    }

    public static float computeHeightMultiplier(double heightAboveGround, double verticalClimb, boolean scalingEnabled,
                                                double heightCostPower, double maxHeightScale) {
        float heightMult = 1.0f;
        if (scalingEnabled && heightAboveGround > 3.0) {
            double hExcess = heightAboveGround - 3.0;
            heightMult += (float) Math.pow(hExcess / 10.0, heightCostPower);
        }
        if (scalingEnabled && verticalClimb > 0.05) {
            heightMult += (float) (verticalClimb * 3.0);
        }
        return (float) Math.min(heightMult, maxHeightScale);
    }

    public static float computeFlightDrainPerTick(int spellLevel, double speed, double verticalClimb, boolean sprinting,
                                                  double heightAboveGround, boolean scalingEnabled,
                                                  double baseManaPerSec, double manaSavePerLevel,
                                                  double speedCostPower, double maxSpeedScale,
                                                  double heightCostPower, double maxHeightScale) {
        float basePerTick = computeBaseManaPerSec(spellLevel, baseManaPerSec, manaSavePerLevel) / 20.0f;
        float speedMult = computeSpeedMultiplier(speed, sprinting, scalingEnabled, speedCostPower, maxSpeedScale);
        float heightMult = computeHeightMultiplier(heightAboveGround, verticalClimb, scalingEnabled, heightCostPower, maxHeightScale);
        float totalMult = 1.0f + (speedMult - 1.0f) + (heightMult - 1.0f);
        return basePerTick * totalMult;
    }
}
