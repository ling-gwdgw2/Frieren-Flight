// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server before a {@link DefenseBarrierEntity} deducts damage from its capacity.
 * Canceling this event causes the barrier to absorb {@code 0} damage for this hit (letting the damage pass through).
 */
public final class DefenseBarrierAbsorbEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final DefenseBarrierEntity barrier;
    @Nullable
    private final LivingEntity owner;
    private final Vec3 impactPoint;
    private final float originalAmount;
    private float absorbAmount;

    public DefenseBarrierAbsorbEvent(ServerLevel level, DefenseBarrierEntity barrier, @Nullable LivingEntity owner,
                                     Vec3 impactPoint, float originalAmount) {
        this.level = level;
        this.barrier = barrier;
        this.owner = owner;
        this.impactPoint = impactPoint;
        this.originalAmount = Float.isFinite(originalAmount) ? Math.max(0.0f, originalAmount) : 0.0f;
        this.absorbAmount = this.originalAmount;
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public DefenseBarrierEntity getBarrier() {
        return this.barrier;
    }

    @Nullable
    public LivingEntity getOwner() {
        return this.owner;
    }

    public Vec3 getImpactPoint() {
        return this.impactPoint;
    }

    public float getOriginalAmount() {
        return this.originalAmount;
    }

    public float getAbsorbAmount() {
        return this.absorbAmount;
    }

    public void setAbsorbAmount(float absorbAmount) {
        this.absorbAmount = Float.isFinite(absorbAmount) ? Math.max(0.0f, absorbAmount) : 0.0f;
    }

    public float getCurrentCapacity() {
        return this.barrier != null ? this.barrier.capacity() : 0.0f;
    }
}
