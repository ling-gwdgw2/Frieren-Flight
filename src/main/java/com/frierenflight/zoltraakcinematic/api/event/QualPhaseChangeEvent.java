// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Fired on the server when Qual, Elder Sage of Corruption transitions between combat phases (1..4).
 */
public final class QualPhaseChangeEvent extends ZoltraakGameplayEvent {
    private final Object level;
    private final Object qual;
    private final int oldPhase;
    private final int newPhase;

    public QualPhaseChangeEvent(Object level, Object qual, int oldPhase, int newPhase) {
        this.level = level;
        this.qual = qual;
        this.oldPhase = oldPhase;
        this.newPhase = newPhase;
    }

    public Object getLevel() { return this.level; }
    public Object getQual() { return this.qual; }
    public int getOldPhase() { return this.oldPhase; }
    public int getNewPhase() { return this.newPhase; }
}
