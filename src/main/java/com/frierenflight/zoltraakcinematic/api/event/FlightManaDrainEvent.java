// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fired on the server at 1Hz (immediately on flight start / dimension change, then cached for 20 ticks)
 * for non-Creative players sustaining Flight Magic.
 * Canceling this event sets the cached {@code drainMultiplier} to {@code 0.0f} (free flight for the 20-tick window).
 */
public final class FlightManaDrainEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final ServerPlayer player;
    private final int spellLevel;
    private final double heightAboveGround;
    private final float baseDrainPerTick;
    private float drainMultiplier = 1.0f;

    public FlightManaDrainEvent(ServerLevel level, ServerPlayer player, int spellLevel,
                                double heightAboveGround, float baseDrainPerTick) {
        this.level = level;
        this.player = player;
        this.spellLevel = Math.max(1, spellLevel);
        this.heightAboveGround = Double.isFinite(heightAboveGround) ? Math.max(0.0d, heightAboveGround) : 0.0d;
        this.baseDrainPerTick = Float.isFinite(baseDrainPerTick) ? Math.max(0.0f, baseDrainPerTick) : 0.0f;
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public ServerPlayer getPlayer() {
        return this.player;
    }

    public int getSpellLevel() {
        return this.spellLevel;
    }

    public double getHeightAboveGround() {
        return this.heightAboveGround;
    }

    public float getBaseDrainPerTick() {
        return this.baseDrainPerTick;
    }

    public float getDrainMultiplier() {
        return this.drainMultiplier;
    }

    public void setDrainMultiplier(float drainMultiplier) {
        if (!Float.isFinite(drainMultiplier) || drainMultiplier <= 0.0f) {
            this.drainMultiplier = 0.0f;
        } else {
            this.drainMultiplier = Math.min(100.0f, drainMultiplier);
        }
    }
}
