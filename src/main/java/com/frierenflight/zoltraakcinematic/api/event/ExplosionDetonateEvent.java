// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Fired on the server right before Explosion Magic applies blast damage and starts its crater job.
 */
public final class ExplosionDetonateEvent extends ZoltraakGameplayEvent.Cancellable {
    public static final float MAX_RADIUS = 128.0f;

    private final Object level;
    private final Object explosion;
    private final Object caster;
    private final Vec3d center;
    private float baseDamage;
    private float radius;
    private boolean breakBlocks;
    private boolean volcanicCrater;

    public ExplosionDetonateEvent(Object level, Object explosion, Object caster,
                                  Vec3d center, float baseDamage, float radius,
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

    public Object getLevel() { return this.level; }
    public Object getExplosion() { return this.explosion; }
    public Object getCaster() { return this.caster; }
    public Vec3d getCenter() { return this.center; }
    public float getBaseDamage() { return this.baseDamage; }
    public void setBaseDamage(float baseDamage) {
        this.baseDamage = Float.isFinite(baseDamage) ? Math.max(0.0f, baseDamage) : 0.0f;
    }
    public float getRadius() { return this.radius; }
    public void setRadius(float radius) { this.radius = sanitizeRadius(radius); }
    public boolean isBreakBlocks() { return this.breakBlocks; }
    public void setBreakBlocks(boolean breakBlocks) { this.breakBlocks = breakBlocks; }
    public boolean isVolcanicCrater() { return this.volcanicCrater; }
    public void setVolcanicCrater(boolean volcanicCrater) { this.volcanicCrater = volcanicCrater; }
}
