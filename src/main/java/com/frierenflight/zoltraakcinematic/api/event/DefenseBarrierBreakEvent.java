// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Fired on the server when a Defense Barrier shatters.
 */
public final class DefenseBarrierBreakEvent extends ZoltraakGameplayEvent {
    private final Object level;
    private final Object barrier;
    private final Object owner;
    private final Vec3d breakPoint;
    private final float absorbedAmount;

    public DefenseBarrierBreakEvent(Object level, Object barrier, Object owner,
                                    Vec3d breakPoint, float absorbedAmount) {
        this.level = level;
        this.barrier = barrier;
        this.owner = owner;
        this.breakPoint = breakPoint;
        this.absorbedAmount = Float.isFinite(absorbedAmount) ? Math.max(0.0f, absorbedAmount) : 0.0f;
    }

    public Object getLevel() { return this.level; }
    public Object getBarrier() { return this.barrier; }
    public Object getOwner() { return this.owner; }
    public Vec3d getBreakPoint() { return this.breakPoint; }
    public float getAbsorbedAmount() { return this.absorbedAmount; }
}
