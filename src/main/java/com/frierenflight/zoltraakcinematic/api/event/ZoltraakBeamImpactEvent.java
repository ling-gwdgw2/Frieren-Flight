// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Fired on the server right after a beam's pre-raycast and before barrier absorption,
 * terrain drilling, direct piercing damage, or splash damage are applied.
 */
public final class ZoltraakBeamImpactEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object beam;
    private final Object caster;
    private final Vec3d impactPos;
    private final boolean didImpact;
    private final boolean barrierHit;
    private final boolean corrupted;
    private final boolean greatBeam;
    private float damage;
    private double splashRadius;
    private boolean allowBlockBreaking;

    public ZoltraakBeamImpactEvent(Object level, Object beam, Object caster,
                                   Vec3d impactPos, boolean didImpact, boolean barrierHit,
                                   boolean corrupted, boolean greatBeam,
                                   float damage, double splashRadius, boolean allowBlockBreaking) {
        this.level = level;
        this.beam = beam;
        this.caster = caster;
        this.impactPos = impactPos;
        this.didImpact = didImpact;
        this.barrierHit = barrierHit;
        this.corrupted = corrupted;
        this.greatBeam = greatBeam;
        this.damage = sanitizeFloat(damage);
        this.splashRadius = sanitizeDouble(splashRadius);
        this.allowBlockBreaking = allowBlockBreaking;
    }

    public Object getLevel() { return this.level; }
    public Object getBeam() { return this.beam; }
    public Object getCaster() { return this.caster; }
    public Vec3d getImpactPos() { return this.impactPos; }
    public boolean isDidImpact() { return this.didImpact; }
    public boolean isBarrierHit() { return this.barrierHit; }
    public boolean isCorrupted() { return this.corrupted; }
    public boolean isGreatBeam() { return this.greatBeam; }
    public float getDamage() { return this.damage; }
    public void setDamage(float damage) { this.damage = sanitizeFloat(damage); }
    public double getSplashRadius() { return this.splashRadius; }
    public void setSplashRadius(double splashRadius) { this.splashRadius = sanitizeDouble(splashRadius); }
    public boolean isAllowBlockBreaking() { return this.allowBlockBreaking; }
    public void setAllowBlockBreaking(boolean allowBlockBreaking) { this.allowBlockBreaking = allowBlockBreaking; }

    private static float sanitizeFloat(float v) {
        return Float.isFinite(v) ? Math.max(0.0f, v) : 0.0f;
    }

    private static double sanitizeDouble(double v) {
        return Double.isFinite(v) ? Math.max(0.0d, v) : 0.0d;
    }
}
