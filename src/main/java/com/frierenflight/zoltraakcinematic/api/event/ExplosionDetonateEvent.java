// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server right before an {@link ExplosionMagicEntity} applies blast damage and starts its progressive crater job.
 * Resolved {@code radius} and {@code volcanicCrater} are captured by the multi-tick crater job so all slices honor listener edits.
 */
public final class ExplosionDetonateEvent extends Event implements ICancellableEvent {
    public static final float MAX_RADIUS = 128.0f;

    private final ServerLevel level;
    private final ExplosionMagicEntity explosion;
    @Nullable
    private final LivingEntity caster;
    private final Vec3 center;
    private float baseDamage;
    private float radius;
    private boolean breakBlocks;
    private boolean volcanicCrater;

    public ExplosionDetonateEvent(ServerLevel level, ExplosionMagicEntity explosion, @Nullable LivingEntity caster,
                                  Vec3 center, float baseDamage, float radius,
                                  boolean breakBlocks, boolean volcanicCrater) {
        this.level = level;
        this.explosion = explosion;
        this.caster = caster;
        this.center = center;
        this.baseDamage = Float.isFinite(baseDamage) ? Math.max(0.0f, baseDamage) : 0.0f;
        this.radius = sanitizeRadius(radius);
        this.breakBlocks = breakBlocks;
        this.volcanicCrater = volcanicCrater;
    }

    private static float sanitizeRadius(float radius) {
        if (!Float.isFinite(radius) || radius <= 0.0f) {
            return 0.0f;
        }
        return Math.min(MAX_RADIUS, radius);
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public ExplosionMagicEntity getExplosion() {
        return this.explosion;
    }

    @Nullable
    public LivingEntity getCaster() {
        return this.caster;
    }

    public Vec3 getCenter() {
        return this.center;
    }

    public float getBaseDamage() {
        return this.baseDamage;
    }

    public void setBaseDamage(float baseDamage) {
        this.baseDamage = Float.isFinite(baseDamage) ? Math.max(0.0f, baseDamage) : 0.0f;
    }

    public float getRadius() {
        return this.radius;
    }

    public void setRadius(float radius) {
        this.radius = sanitizeRadius(radius);
    }

    public boolean isBreakBlocks() {
        return this.breakBlocks;
    }

    public void setBreakBlocks(boolean breakBlocks) {
        this.breakBlocks = breakBlocks;
    }

    public boolean isVolcanicCrater() {
        return this.volcanicCrater;
    }

    public void setVolcanicCrater(boolean volcanicCrater) {
        this.volcanicCrater = volcanicCrater;
    }
}
