// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server before a {@code MirrorRefractionEntity} reflects an incoming projectile/beam
 * or parries a melee strike. Listeners may cancel the reflection/parry or adjust {@code damageMultiplier}.
 */
public final class MirrorRefractionReflectEvent extends Event implements ICancellableEvent {
    @Nullable
    private final ServerLevel level;
    @Nullable
    private final LivingEntity mirrorOwner;
    @Nullable
    private final Entity incomingEntity;
    @Nullable
    private final Entity incomingAttacker;
    private final boolean beamReflection;
    private final boolean meleeParry;
    private float damageMultiplier;

    public MirrorRefractionReflectEvent(
            @Nullable ServerLevel level,
            @Nullable LivingEntity mirrorOwner,
            @Nullable Entity incomingEntity,
            @Nullable Entity incomingAttacker,
            boolean beamReflection,
            boolean meleeParry,
            float damageMultiplier
    ) {
        this.level = level;
        this.mirrorOwner = mirrorOwner;
        this.incomingEntity = incomingEntity;
        this.incomingAttacker = incomingAttacker;
        this.beamReflection = beamReflection;
        this.meleeParry = meleeParry;
        this.damageMultiplier = sanitizeMultiplier(damageMultiplier);
    }

    @Nullable
    public ServerLevel getLevel() {
        return this.level;
    }

    @Nullable
    public LivingEntity getMirrorOwner() {
        return this.mirrorOwner;
    }

    @Nullable
    public Entity getIncomingEntity() {
        return this.incomingEntity;
    }

    @Nullable
    public Entity getIncomingAttacker() {
        return this.incomingAttacker;
    }

    public boolean isBeamReflection() {
        return this.beamReflection;
    }

    public boolean isMeleeParry() {
        return this.meleeParry;
    }

    public float getDamageMultiplier() {
        return this.damageMultiplier;
    }

    public void setDamageMultiplier(float damageMultiplier) {
        this.damageMultiplier = sanitizeMultiplier(damageMultiplier);
    }

    private static float sanitizeMultiplier(float mult) {
        if (!Float.isFinite(mult)) {
            return 1.0f;
        }
        return Math.max(0.1f, Math.min(3.0f, mult));
    }
}
