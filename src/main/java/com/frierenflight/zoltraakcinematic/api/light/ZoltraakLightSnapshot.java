// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

import java.util.Collections;
import java.util.List;

/**
 * Immutable per-frame snapshot of active Zoltraak world lights.
 * {@link #EMPTY} is returned on idle frames with zero object allocations.
 */
public final class ZoltraakLightSnapshot {

    public static final ZoltraakLightSnapshot EMPTY =
            new ZoltraakLightSnapshot(Collections.emptyList(), Collections.emptyList());

    private final List<ZoltraakPointLight> pointLights;
    private final List<ZoltraakCapsuleLight> capsuleLights;

    public ZoltraakLightSnapshot(List<ZoltraakPointLight> pointLights, List<ZoltraakCapsuleLight> capsuleLights) {
        this.pointLights = (pointLights == null || pointLights.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(pointLights);
        this.capsuleLights = (capsuleLights == null || capsuleLights.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(capsuleLights);
    }

    public List<ZoltraakPointLight> pointLights() {
        return pointLights;
    }

    public List<ZoltraakCapsuleLight> capsuleLights() {
        return capsuleLights;
    }

    public boolean isEmpty() {
        return pointLights.isEmpty() && capsuleLights.isEmpty();
    }

    public int totalLightCount() {
        return pointLights.size() + capsuleLights.size();
    }
}
