// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

/**
 * Immutable Bedrock geometry cube descriptor (format_version 1.12.0) with box-UV footprint
 * and optional per-cube pivot/rotation/inflate metadata. Zero third-party or Minecraft dependencies.
 */
public record BedrockCube(
        float originX,
        float originY,
        float originZ,
        float sizeX,
        float sizeY,
        float sizeZ,
        float uvU,
        float uvV,
        float inflate,
        boolean hasPivot,
        float pivotX,
        float pivotY,
        float pivotZ,
        float rotX,
        float rotY,
        float rotZ
) {
    /**
     * Right-most U texel coordinate of the standard Bedrock 6-face box-UV unwrap:
     * {@code uvU + 2 * depth + 2 * width}.
     */
    public float uvMaxU() {
        return uvU + 2.0f * sizeZ + 2.0f * sizeX;
    }

    /**
     * Bottom-most V texel coordinate of the standard Bedrock 6-face box-UV unwrap:
     * {@code uvV + depth + height}.
     */
    public float uvMaxV() {
        return uvV + sizeZ + sizeY;
    }

    /** Returns {@code true} if all coordinates are finite and cube dimensions are non-negative with positive volume/area. */
    public boolean hasFiniteGeometry() {
        return Float.isFinite(originX) && Float.isFinite(originY) && Float.isFinite(originZ)
                && Float.isFinite(sizeX) && Float.isFinite(sizeY) && Float.isFinite(sizeZ)
                && Float.isFinite(uvU) && Float.isFinite(uvV) && Float.isFinite(inflate)
                && Float.isFinite(pivotX) && Float.isFinite(pivotY) && Float.isFinite(pivotZ)
                && Float.isFinite(rotX) && Float.isFinite(rotY) && Float.isFinite(rotZ)
                && sizeX >= 0.0f && sizeY >= 0.0f && sizeZ >= 0.0f
                && (sizeX > 0.0f || sizeY > 0.0f || sizeZ > 0.0f);
    }

    /** Validates that the entire 6-face box-UV footprint stays within {@code [0..texWidth] x [0..texHeight]}. */
    public boolean fitsTextureBounds(int texWidth, int texHeight) {
        if (texWidth <= 0 || texHeight <= 0 || !hasFiniteGeometry()) {
            return false;
        }
        return uvU >= 0.0f && uvV >= 0.0f
                && uvMaxU() <= (float) texWidth + 1.0e-4f
                && uvMaxV() <= (float) texHeight + 1.0e-4f;
    }

    public boolean hasRotation() {
        return Math.abs(rotX) > 1.0e-5f || Math.abs(rotY) > 1.0e-5f || Math.abs(rotZ) > 1.0e-5f;
    }
}
