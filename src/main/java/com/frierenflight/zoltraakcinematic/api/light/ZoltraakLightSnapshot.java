// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.light;

import java.util.Collections;
import java.util.List;

/**
 * Immutable per-frame snapshot of active Zoltraak world lights.
 * {@link #EMPTY} is returned on idle frames with zero object allocations.
 */
public final class ZoltraakLightSnapshot {

    public static final ZoltraakLightSnapshot EMPTY = new ZoltraakLightSnapshot(
            Collections.emptyList(), Collections.emptyList(),
            Collections.emptyList(), Collections.emptyList()
    );

    private final List<ZoltraakPointLight> pointLights;
    private final List<ZoltraakCapsuleLight> capsuleLights;
    private final List<ZoltraakSpotLight> spotLights;
    private final List<ZoltraakAreaLight> areaLights;

    public ZoltraakLightSnapshot(List<ZoltraakPointLight> pointLights, List<ZoltraakCapsuleLight> capsuleLights) {
        this(pointLights, capsuleLights, Collections.emptyList(), Collections.emptyList());
    }

    public ZoltraakLightSnapshot(
            List<ZoltraakPointLight> pointLights,
            List<ZoltraakCapsuleLight> capsuleLights,
            List<ZoltraakSpotLight> spotLights,
            List<ZoltraakAreaLight> areaLights
    ) {
        this.pointLights = (pointLights == null || pointLights.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(pointLights);
        this.capsuleLights = (capsuleLights == null || capsuleLights.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(capsuleLights);
        this.spotLights = (spotLights == null || spotLights.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(spotLights);
        this.areaLights = (areaLights == null || areaLights.isEmpty())
                ? Collections.emptyList()
                : Collections.unmodifiableList(areaLights);
    }

    public List<ZoltraakPointLight> pointLights() {
        return pointLights;
    }

    public List<ZoltraakCapsuleLight> capsuleLights() {
        return capsuleLights;
    }

    public List<ZoltraakSpotLight> spotLights() {
        return spotLights;
    }

    public List<ZoltraakAreaLight> areaLights() {
        return areaLights;
    }

    public boolean isEmpty() {
        return pointLights.isEmpty() && capsuleLights.isEmpty()
                && spotLights.isEmpty() && areaLights.isEmpty();
    }

    public int totalLightCount() {
        return pointLights.size() + capsuleLights.size()
                + spotLights.size() + areaLights.size();
    }
}
