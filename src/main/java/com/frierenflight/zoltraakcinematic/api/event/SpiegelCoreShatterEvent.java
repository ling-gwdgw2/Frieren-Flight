// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server when a SpiegelCoreEntity is shattered and the encounter concludes.
 */
public final class SpiegelCoreShatterEvent extends Event {
    @Nullable
    private final ServerLevel level;
    @Nullable
    private final SpiegelCoreEntity core;
    @Nullable
    private final Entity breaker;
    private final boolean blindspotKill;
    private final int participatingPlayerCount;

    public SpiegelCoreShatterEvent(
            @Nullable ServerLevel level,
            @Nullable SpiegelCoreEntity core,
            @Nullable Entity breaker,
            boolean blindspotKill,
            int participatingPlayerCount
    ) {
        this.level = level;
        this.core = core;
        this.breaker = breaker;
        this.blindspotKill = blindspotKill;
        this.participatingPlayerCount = Math.max(1, participatingPlayerCount);
    }

    @Nullable
    public ServerLevel getLevel() {
        return this.level;
    }

    @Nullable
    public SpiegelCoreEntity getCore() {
        return this.core;
    }

    @Nullable
    public Entity getBreaker() {
        return this.breaker;
    }

    public boolean isBlindspotKill() {
        return this.blindspotKill;
    }

    public int getParticipatingPlayerCount() {
        return this.participatingPlayerCount;
    }
}
