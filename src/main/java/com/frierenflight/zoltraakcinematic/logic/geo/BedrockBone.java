// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic.geo;

import java.util.List;
import java.util.Objects;

/**
 * Immutable Bedrock skeletal bone node carrying parent link, pivot point, optional bind-pose rotation,
 * and attached {@link BedrockCube} primitives. Zero third-party or Minecraft dependencies.
 */
public record BedrockBone(
        String name,
        String parentName,
        float pivotX,
        float pivotY,
        float pivotZ,
        float bindRotX,
        float bindRotY,
        float bindRotZ,
        List<BedrockCube> cubes
) {
    public BedrockBone {
        Objects.requireNonNull(name, "bone name");
        cubes = cubes == null ? List.of() : List.copyOf(cubes);
    }

    public boolean isRoot() {
        return parentName == null || parentName.isEmpty();
    }

    public int cubeCount() {
        return cubes.size();
    }
}
