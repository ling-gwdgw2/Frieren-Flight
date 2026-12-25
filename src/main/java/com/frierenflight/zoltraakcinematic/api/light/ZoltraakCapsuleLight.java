// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

/**
 * Backend-agnostic, immutable world-space 3D capsule / beam segment light descriptor.
 * Represents continuous energy beams (Zoltraak, Corrupted Zoltraak, Great Zoltraak),
 * rapid barrage lances, Explosion vertical sky pillars, and Qual unsealing fire pillars.
 */
public record ZoltraakCapsuleLight(
        double startX,
        double startY,
        double startZ,
        double endX,
        double endY,
        double endZ,
        float radius,
        float coreRadius,
        float r,
        float g,
        float b,
        float intensity,
        boolean voidDarkCore,
        boolean castShadow,
        float volumetricWeight,
        double priorityScore
) {
    public boolean isActive() {
        return Float.isFinite(radius) && radius > 0.05f
                && Float.isFinite(intensity) && intensity > 1.0e-4f
                && Double.isFinite(startX) && Double.isFinite(startY) && Double.isFinite(startZ)
                && Double.isFinite(endX) && Double.isFinite(endY) && Double.isFinite(endZ);
    }
}
