// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Fired on the server right before a Gargantua singularity resolves its final Supernova detonation.
 */
public final class GargantuaDetonateEvent extends ZoltraakGameplayEvent.Cancellable {
    public static final double MAX_BLAST_RADIUS = 256.0d;

    private final Object level;
    private final Object gargantua;
    private final Object caster;
    private final Vec3d center;
    private final int swallowedCount;
    private float blastDamage;
    private double blastRadius;

    public GargantuaDetonateEvent(Object level, Object gargantua, Object caster,
                                  Vec3d center, int swallowedCount, float blastDamage, double blastRadius) {
        this.level = level;
        this.gargantua = gargantua;
        this.caster = caster;
        this.center = center;
        this.swallowedCount = Math.max(0, swallowedCount);
        this.blastDamage = Float.isFinite(blastDamage) ? Math.max(0.0f, blastDamage) : 0.0f;
        this.blastRadius = sanitizeBlastRadius(blastRadius);
    }

    private static double sanitizeBlastRadius(double radius) {
        if (!Double.isFinite(radius) || radius <= 0.0d) {
            return 0.0d;
        }
        return Math.min(MAX_BLAST_RADIUS, radius);
    }

    public Object getLevel() { return this.level; }
    public Object getGargantua() { return this.gargantua; }
    public Object getCaster() { return this.caster; }
    public Vec3d getCenter() { return this.center; }
    public int getSwallowedCount() { return this.swallowedCount; }
    public float getBlastDamage() { return this.blastDamage; }
    public void setBlastDamage(float blastDamage) {
        this.blastDamage = Float.isFinite(blastDamage) ? Math.max(0.0f, blastDamage) : 0.0f;
    }
    public double getBlastRadius() { return this.blastRadius; }
    public void setBlastRadius(double blastRadius) { this.blastRadius = sanitizeBlastRadius(blastRadius); }
}
