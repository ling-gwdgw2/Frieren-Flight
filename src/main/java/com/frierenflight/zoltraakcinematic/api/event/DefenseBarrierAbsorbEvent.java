// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Fired on the server before a Defense Barrier deducts damage from its capacity.
 */
public final class DefenseBarrierAbsorbEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object barrier;
    private final Object owner;
    private final Vec3d impactPoint;
    private final float originalAmount;
    private final float currentCapacity;
    private float absorbAmount;

    public DefenseBarrierAbsorbEvent(Object level, Object barrier, Object owner,
                                     Vec3d impactPoint, float originalAmount) {
        this(level, barrier, owner, impactPoint, originalAmount, 0.0f);
    }

    public DefenseBarrierAbsorbEvent(Object level, Object barrier, Object owner,
                                     Vec3d impactPoint, float originalAmount, float currentCapacity) {
        this.level = level;
        this.barrier = barrier;
        this.owner = owner;
        this.impactPoint = impactPoint;
        this.originalAmount = Float.isFinite(originalAmount) ? Math.max(0.0f, originalAmount) : 0.0f;
        this.currentCapacity = barrier != null && Float.isFinite(currentCapacity) ? Math.max(0.0f, currentCapacity) : 0.0f;
        this.absorbAmount = this.originalAmount;
    }

    public Object getLevel() { return this.level; }
    public Object getBarrier() { return this.barrier; }
    public Object getOwner() { return this.owner; }
    public Vec3d getImpactPoint() { return this.impactPoint; }
    public float getOriginalAmount() { return this.originalAmount; }
    public float getAbsorbAmount() { return this.absorbAmount; }
    public void setAbsorbAmount(float absorbAmount) {
        this.absorbAmount = Float.isFinite(absorbAmount) ? Math.max(0.0f, absorbAmount) : 0.0f;
    }
    public float getCurrentCapacity() { return this.currentCapacity; }
}
