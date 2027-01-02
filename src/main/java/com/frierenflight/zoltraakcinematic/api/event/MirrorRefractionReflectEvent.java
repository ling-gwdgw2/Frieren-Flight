// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Fired on the server before a Mirror Refraction pane reflects an incoming projectile/beam or parries melee.
 */
public final class MirrorRefractionReflectEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object mirrorOwner;
    private final Object incomingEntity;
    private final Object incomingAttacker;
    private final boolean beamReflection;
    private final boolean meleeParry;
    private float damageMultiplier;

    public MirrorRefractionReflectEvent(
            Object level,
            Object mirrorOwner,
            Object incomingEntity,
            Object incomingAttacker,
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

    public Object getLevel() { return this.level; }
    public Object getMirrorOwner() { return this.mirrorOwner; }
    public Object getIncomingEntity() { return this.incomingEntity; }
    public Object getIncomingAttacker() { return this.incomingAttacker; }
    public boolean isBeamReflection() { return this.beamReflection; }
    public boolean isMeleeParry() { return this.meleeParry; }
    public float getDamageMultiplier() { return this.damageMultiplier; }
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
