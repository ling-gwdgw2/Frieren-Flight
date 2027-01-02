// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Fired on the server at 1Hz for non-Creative players sustaining Flight Magic.
 */
public final class FlightManaDrainEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object player;
    private final int spellLevel;
    private final double heightAboveGround;
    private final float baseDrainPerTick;
    private float drainMultiplier = 1.0f;

    public FlightManaDrainEvent(Object level, Object player, int spellLevel,
                                double heightAboveGround, float baseDrainPerTick) {
        this.level = level;
        this.player = player;
        this.spellLevel = Math.max(1, spellLevel);
        this.heightAboveGround = Double.isFinite(heightAboveGround) ? Math.max(0.0d, heightAboveGround) : 0.0d;
        this.baseDrainPerTick = Float.isFinite(baseDrainPerTick) ? Math.max(0.0f, baseDrainPerTick) : 0.0f;
    }

    public Object getLevel() { return this.level; }
    public Object getPlayer() { return this.player; }
    public int getSpellLevel() { return this.spellLevel; }
    public double getHeightAboveGround() { return this.heightAboveGround; }
    public float getBaseDrainPerTick() { return this.baseDrainPerTick; }
    public float getDrainMultiplier() { return this.drainMultiplier; }
    public void setDrainMultiplier(float drainMultiplier) {
        this.drainMultiplier = Float.isFinite(drainMultiplier) ? Math.max(0.0f, drainMultiplier) : 0.0f;
    }
}
