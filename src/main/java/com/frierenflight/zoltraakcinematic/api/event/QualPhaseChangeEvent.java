// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Fired on the server when Qual, Elder Sage of Corruption transitions between combat phases (1..4).
 */
public final class QualPhaseChangeEvent extends Event {
    private final ServerLevel level;
    private final QualBossEntity qual;
    private final int oldPhase;
    private final int newPhase;

    public QualPhaseChangeEvent(ServerLevel level, QualBossEntity qual, int oldPhase, int newPhase) {
        this.level = level;
        this.qual = qual;
        this.oldPhase = oldPhase;
        this.newPhase = newPhase;
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public QualBossEntity getQual() {
        return this.qual;
    }

    public int getOldPhase() {
        return this.oldPhase;
    }

    public int getNewPhase() {
        return this.newPhase;
    }
}
