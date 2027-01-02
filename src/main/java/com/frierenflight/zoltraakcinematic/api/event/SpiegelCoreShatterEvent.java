// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Fired on the server when a Spiegel Core crystal is shattered.
 */
public final class SpiegelCoreShatterEvent extends ZoltraakGameplayEvent {
    private final Object level;
    private final Object core;
    private final Object breaker;
    private final boolean blindspotKill;
    private final int participatingPlayerCount;

    public SpiegelCoreShatterEvent(
            Object level,
            Object core,
            Object breaker,
            boolean blindspotKill,
            int participatingPlayerCount
    ) {
        this.level = level;
        this.core = core;
        this.breaker = breaker;
        this.blindspotKill = blindspotKill;
        this.participatingPlayerCount = Math.max(1, participatingPlayerCount);
    }

    public Object getLevel() { return this.level; }
    public Object getCore() { return this.core; }
    public Object getBreaker() { return this.breaker; }
    public boolean isBlindspotKill() { return this.blindspotKill; }
    public int getParticipatingPlayerCount() { return this.participatingPlayerCount; }
}
