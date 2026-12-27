// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server when a {@link DefenseBarrierEntity} shatters (capacity drops to {@code <= 0.001}).
 */
public final class DefenseBarrierBreakEvent extends Event {
    private final ServerLevel level;
    private final DefenseBarrierEntity barrier;
    @Nullable
    private final LivingEntity owner;
    private final Vec3 breakPoint;
    private final float absorbedAmount;

    public DefenseBarrierBreakEvent(ServerLevel level, DefenseBarrierEntity barrier, @Nullable LivingEntity owner,
                                    Vec3 breakPoint, float absorbedAmount) {
        this.level = level;
        this.barrier = barrier;
        this.owner = owner;
        this.breakPoint = breakPoint;
        this.absorbedAmount = Float.isFinite(absorbedAmount) ? Math.max(0.0f, absorbedAmount) : 0.0f;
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

    public Vec3 getBreakPoint() {
        return this.breakPoint;
    }

    public float getAbsorbedAmount() {
        return this.absorbedAmount;
    }
}
