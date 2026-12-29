// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fired on the server before a Mirror Clone or Frieren Echo joins a Spiegel encounter.
 * Listeners may cancel the spawn or adjust {@code maxHealth} within safe bounds.
 */
public final class SpiegelCloneSpawnEvent extends Event implements ICancellableEvent {
    @Nullable
    private final ServerLevel level;
    @Nullable
    private final SpiegelCoreEntity core;
    @Nullable
    private final Player sourcePlayer;
    private final boolean frierenEcho;
    private double maxHealth;
    private final List<String> copiedSpellIds;

    public SpiegelCloneSpawnEvent(
            @Nullable ServerLevel level,
            @Nullable SpiegelCoreEntity core,
            @Nullable Player sourcePlayer,
            boolean frierenEcho,
            double maxHealth,
            @Nullable List<String> copiedSpellIds
    ) {
        this.level = level;
        this.core = core;
        this.sourcePlayer = sourcePlayer;
        this.frierenEcho = frierenEcho;
        this.maxHealth = sanitizeHealth(maxHealth);
        this.copiedSpellIds = copiedSpellIds == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(copiedSpellIds));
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
    public Player getSourcePlayer() {
        return this.sourcePlayer;
    }

    public boolean isFrierenEcho() {
        return this.frierenEcho;
    }

    public double getMaxHealth() {
        return this.maxHealth;
    }

    public void setMaxHealth(double maxHealth) {
        this.maxHealth = sanitizeHealth(maxHealth);
    }

    public List<String> getCopiedSpellIds() {
        return this.copiedSpellIds;
    }

    private static double sanitizeHealth(double hp) {
        if (!Double.isFinite(hp)) {
            return 60.0d;
        }
        return Math.max(10.0d, Math.min(2048.0d, hp));
    }
}
