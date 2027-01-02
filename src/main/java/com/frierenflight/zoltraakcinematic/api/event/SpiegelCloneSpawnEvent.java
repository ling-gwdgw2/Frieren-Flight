// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fired on the server before a Mirror Clone or Frieren Echo joins a Spiegel encounter.
 */
public final class SpiegelCloneSpawnEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object core;
    private final Object sourcePlayer;
    private final boolean frierenEcho;
    private double maxHealth;
    private final List<String> copiedSpellIds;

    public SpiegelCloneSpawnEvent(
            Object level,
            Object core,
            Object sourcePlayer,
            boolean frierenEcho,
            double maxHealth,
            List<String> copiedSpellIds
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

    public Object getLevel() { return this.level; }
    public Object getCore() { return this.core; }
    public Object getSourcePlayer() { return this.sourcePlayer; }
    public boolean isFrierenEcho() { return this.frierenEcho; }
    public double getMaxHealth() { return this.maxHealth; }
    public void setMaxHealth(double maxHealth) { this.maxHealth = sanitizeHealth(maxHealth); }
    public List<String> getCopiedSpellIds() { return this.copiedSpellIds; }

    private static double sanitizeHealth(double hp) {
        if (!Double.isFinite(hp)) {
            return 60.0d;
        }
        return Math.max(10.0d, Math.min(2048.0d, hp));
    }
}
