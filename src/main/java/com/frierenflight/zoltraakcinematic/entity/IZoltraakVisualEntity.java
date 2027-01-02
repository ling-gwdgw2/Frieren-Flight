// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import net.minecraft.world.phys.Vec3;
import java.util.List;

public interface IZoltraakVisualEntity {
    ZoltraakMode mode();
    boolean black();
    float age(float partial);
    float rawAge(float partial);

    default int chargeTicks() {
        return mode().charge;
    }

    /** {@code < 0.0f} for legacy fixed-charge beams; {@code [0.0..1.0]} for Convergent charged shots. */
    default float chargeRatio() {
        return -1.0f;
    }

    /** {@code true} when a persistent {@code ZoltraakChargeCircleEntity} already renders the casting circle. */
    default boolean skipMagicCircle() {
        return false;
    }

    /** Visual post-fire animation time stretch ({@code 1.0f} for legacy beams, {@code 0.88..1.85} for Convergent shots). */
    default float beamDurationScale() {
        return 1.0f;
    }

    /** Impact VFX scale multiplier (pyroclast, supersonic dome, Mach collar, crater scorch). */
    default float impactScale() {
        return scale();
    }

    /** Impact VFX duration in ticks. */
    default float impactDuration() {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.computeZoltraakImpactDuration(mode() == ZoltraakMode.LARGE);
    }

    Vec3 visualOrigin(float partial);
    Vec3 visualDirection(float partial);
    Vec3 getPosition(float partial);
    int casterId();
    double length();
    float scale();
    boolean fired();
    boolean impact();
    float impactAge();
    float largeImpactTime();
    Vec3 end();
    Vec3 normal();
    double beamFront(float partial);
    float guidedFade(float partial);
    List<Vec3> guidedPath(float partial);
    int getId();
    boolean isRemoved();
}
