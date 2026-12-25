// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

/**
 * Backend-agnostic, immutable world-space point light descriptor.
 * Coordinates are double-precision world space so GPU backends can subtract camera
 * coordinates in double precision before narrowing to float32 (preventing far-world jitter).
 * Colors (r, g, b) are pre-linearized HDR tint components multiplied by {@code intensity}.
 */
public record ZoltraakPointLight(
        double x,
        double y,
        double z,
        float radius,
        float r,
        float g,
        float b,
        float intensity,
        float softRadius,
        boolean castShadow,
        float volumetricWeight,
        double priorityScore
) {
    public boolean isActive() {
        return Float.isFinite(radius) && radius > 0.05f
                && Float.isFinite(intensity) && intensity > 1.0e-4f
                && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
    }
}
