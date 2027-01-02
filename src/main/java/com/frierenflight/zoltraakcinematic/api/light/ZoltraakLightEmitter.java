// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

/**
 * Zero-GC primitive callback interface for streaming ABI v2.0 world lights (Point, Capsule,
 * Spot, Ring, Disc) directly into staging buffers or companion lighting bridges without
 * per-frame intermediate record or list allocations.
 */
public interface ZoltraakLightEmitter {

    void emitPoint(
            double x, double y, double z, float radius,
            float r, float g, float b, float intensity,
            float softRadius, boolean castShadow, float volumetricWeight, double priorityScore
    );

    void emitCapsule(
            double sx, double sy, double sz, double ex, double ey, double ez,
            float radius, float coreRadius, float r, float g, float b, float intensity,
            boolean voidDarkCore, boolean castShadow, float volumetricWeight, double priorityScore
    );

    void emitSpot(
            double x, double y, double z, float dirX, float dirY, float dirZ,
            float radius, float innerConeDeg, float outerConeDeg,
            float r, float g, float b, float intensity,
            float softRadius, float penumbraExponent, boolean castShadow,
            float volumetricWeight, double priorityScore
    );

    void emitRing(
            double x, double y, double z, float nx, float ny, float nz,
            float outerRadius, float innerRadius, boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    );

    void emitDisc(
            double x, double y, double z, float nx, float ny, float nz,
            float discRadius, boolean doubleSided, float maxRadius,
            float r, float g, float b, float intensity,
            boolean castShadow, float volumetricWeight, double priorityScore
    );
}
