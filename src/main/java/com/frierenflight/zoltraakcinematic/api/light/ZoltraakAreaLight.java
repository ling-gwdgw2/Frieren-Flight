// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

/**
 * Backend-agnostic, immutable world-space planar Area / Ring / Disc / Rect Light descriptor (ABI v2.0).
 * Models oriented magic circles ({@link Shape#RING}), directional honeycomb defense shields
 * ({@link Shape#DISC}), and planar portals/panels ({@link Shape#RECT}).
 */
public record ZoltraakAreaLight(
        double x,
        double y,
        double z,
        float normalX,
        float normalY,
        float normalZ,
        float tangentX,
        float tangentY,
        float tangentZ,
        Shape shape,
        float outerRadiusOrHalfW,
        float innerRadiusOrHalfH,
        boolean doubleSided,
        float maxRadius,
        float r,
        float g,
        float b,
        float intensity,
        boolean castShadow,
        float volumetricWeight,
        double priorityScore
) {
    public enum Shape {
        DISC,
        RING,
        RECT
    }

    public static ZoltraakAreaLight ring(
            double x, double y, double z,
            float normalX, float normalY, float normalZ,
            float outerRadius, float innerRadius,
            boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        return new ZoltraakAreaLight(
                x, y, z, normalX, normalY, normalZ, 1.0f, 0.0f, 0.0f,
                Shape.RING, outerRadius, innerRadius, doubleSided, maxRadius,
                r, g, b, intensity, castShadow, volumetricWeight, priorityScore
        );
    }

    public static ZoltraakAreaLight disc(
            double x, double y, double z,
            float normalX, float normalY, float normalZ,
            float radius, boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        return new ZoltraakAreaLight(
                x, y, z, normalX, normalY, normalZ, 1.0f, 0.0f, 0.0f,
                Shape.DISC, radius, 0.0f, doubleSided, maxRadius,
                r, g, b, intensity, castShadow, volumetricWeight, priorityScore
        );
    }

    public static ZoltraakAreaLight rect(
            double x, double y, double z,
            float normalX, float normalY, float normalZ,
            float tangentX, float tangentY, float tangentZ,
            float halfWidth, float halfHeight,
            boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    ) {
        return new ZoltraakAreaLight(
                x, y, z, normalX, normalY, normalZ, tangentX, tangentY, tangentZ,
                Shape.RECT, halfWidth, halfHeight, doubleSided, maxRadius,
                r, g, b, intensity, castShadow, volumetricWeight, priorityScore
        );
    }

    public boolean isActive() {
        double nLenSq = (double) normalX * normalX + (double) normalY * normalY + (double) normalZ * normalZ;
        return shape != null
                && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Float.isFinite(normalX) && Float.isFinite(normalY) && Float.isFinite(normalZ)
                && nLenSq > 1.0e-8
                && Float.isFinite(outerRadiusOrHalfW) && outerRadiusOrHalfW > 0.02f
                && (shape != Shape.RECT || (Float.isFinite(innerRadiusOrHalfH) && innerRadiusOrHalfH > 0.02f))
                && Float.isFinite(maxRadius) && maxRadius > 0.05f
                && Float.isFinite(intensity) && intensity > 1.0e-4f;
    }
}
