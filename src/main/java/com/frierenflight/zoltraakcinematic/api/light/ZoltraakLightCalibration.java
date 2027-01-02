// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

import com.frierenflight.zoltraakcinematic.logic.MathUtil;

/**
 * Pure-Java physical radiance calibration formulas ensuring high-altitude Explosion Magic sky circles,
 * colossal Gargantua singularities, and Great Zoltraak mega-beams clear the shader HDR luminance
 * cutoff ({@code ALB_LUM_CUTOFF = 0.0015}) while staying unclipped below the 32.0 ABI intensity cap.
 */
public final class ZoltraakLightCalibration {

    private ZoltraakLightCalibration() {}

    public static float computeGargantuaCoreIntensity(
            float effInt, float effectiveRg, boolean splitWithRing, float colorPeak
    ) {
        if (effInt <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float scaleComp = MathUtil.clamp((effectiveRg * effectiveRg) / 2.2f, 1.4f, 9.5f);
        float splitScale = splitWithRing ? 0.72f : 1.0f;
        return MathUtil.clamp(effInt * scaleComp * splitScale * colorPeak, 0.0f, 31.0f);
    }

    public static float computeGargantuaRingIntensity(
            float effInt, float effectiveRg, float colorPeak
    ) {
        if (effInt <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float scaleComp = MathUtil.clamp((effectiveRg * effectiveRg) / 2.6f, 1.2f, 8.0f);
        return MathUtil.clamp(effInt * scaleComp * 0.55f * colorPeak, 0.0f, 24.0f);
    }

    public static float computeGreatZoltraakBeamIntensity(
            float beamPower, float coreRadius, float mult, float colorPeak
    ) {
        if (beamPower <= 0.0f || mult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float coreComp = MathUtil.clamp(1.0f + (coreRadius * coreRadius) / 10.0f, 1.0f, 6.2f);
        return MathUtil.clamp(beamPower * 1.35f * coreComp * mult * colorPeak, 0.0f, 30.0f);
    }

    public static float computeGreatZoltraakImpactIntensity(
            float impactPower, float mult, float colorPeak
    ) {
        if (impactPower <= 0.0f || mult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        return MathUtil.clamp(impactPower * 4.80f * mult * colorPeak, 0.0f, 31.0f);
    }

    public static float computeExplosionSkyRingIntensity(
            float skyActivity, double ringHeight, float glowMult, float colorPeak
    ) {
        if (skyActivity <= 0.0f || glowMult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float h = (float) Math.max(8.0, ringHeight);
        float heightComp = MathUtil.clamp((h * h) / 110.0f, 1.5f, 20.0f);
        return MathUtil.clamp(skyActivity * 1.15f * heightComp * glowMult * colorPeak, 0.0f, 30.0f);
    }

    public static float computeExplosionSkySpotIntensity(
            float skyActivity, double spotHeight, float glowMult, float colorPeak
    ) {
        if (skyActivity <= 0.0f || glowMult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float h = (float) Math.max(10.0, spotHeight);
        float heightComp = MathUtil.clamp((h * h) / 72.0f, 1.5f, 24.0f);
        return MathUtil.clamp(skyActivity * 1.30f * heightComp * glowMult * colorPeak, 0.0f, 31.0f);
    }

    public static float computeExplosionFireballIntensity(
            float fireEnv, float visualRadius, float glowMult, float colorPeak
    ) {
        if (fireEnv <= 0.0f || glowMult <= 0.0f || colorPeak <= 0.0f) return 0.0f;
        float radiusScale = MathUtil.clamp(visualRadius / 10.0f, 1.0f, 3.6f);
        return MathUtil.clamp(fireEnv * 2.40f * radiusScale * glowMult * colorPeak, 0.0f, 31.0f);
    }
}
