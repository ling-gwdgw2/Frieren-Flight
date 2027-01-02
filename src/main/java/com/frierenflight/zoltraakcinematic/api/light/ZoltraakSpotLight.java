// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

/**
 * Backend-agnostic, immutable world-space directional Spot Light descriptor (ABI v2.0).
 * Models focused spell charge cones (Zoltraak / Great Zoltraak anticipation) and downward
 * sky beacons (Explosion Magic channeling) with smooth inner/outer angular falloff.
 */
public record ZoltraakSpotLight(
        double x,
        double y,
        double z,
        float dirX,
        float dirY,
        float dirZ,
        float radius,
        float innerConeDeg,
        float outerConeDeg,
        float r,
        float g,
        float b,
        float intensity,
        float softRadius,
        float penumbraExponent,
        boolean castShadow,
        float volumetricWeight,
        double priorityScore
) {
    public boolean isActive() {
        double dirLenSq = (double) dirX * dirX + (double) dirY * dirY + (double) dirZ * dirZ;
        return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Float.isFinite(dirX) && Float.isFinite(dirY) && Float.isFinite(dirZ)
                && dirLenSq > 1.0e-8
                && Float.isFinite(radius) && radius > 0.05f
                && Float.isFinite(outerConeDeg) && outerConeDeg > 0.1f
                && Float.isFinite(intensity) && intensity > 1.0e-4f;
    }
}
