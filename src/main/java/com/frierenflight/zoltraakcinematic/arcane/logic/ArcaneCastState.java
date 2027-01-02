// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.logic;

/**
 * Pure-Java active spell cast state machine supporting {@code IDLE}, {@code CHARGING} (LONG),
 * and {@code CHANNELING} (CONTINUOUS) cast lifecycles with deterministic tick transitions.
 */
public final class ArcaneCastState {

    public enum Phase {
        IDLE,
        CHARGING,
        CHANNELING
    }

    public enum TickOutcome {
        NONE,
        CAST_TICK,
        COMPLETE
    }

    private Phase phase = Phase.IDLE;
    private String spellId = "";
    private int spellLevel = 0;
    private int totalDuration = 0;
    private int remainingTicks = 0;
    private boolean continuous = false;

    public void startCast(String spellId, int spellLevel, int totalDurationTicks, boolean continuous) {
        if (spellId == null || spellId.isBlank()) {
            reset();
            return;
        }
        int clampedDuration = Math.max(1, totalDurationTicks);
        this.spellId = spellId;
        this.spellLevel = Math.max(1, spellLevel);
        this.totalDuration = clampedDuration;
        this.remainingTicks = clampedDuration;
        this.continuous = continuous;
        this.phase = continuous ? Phase.CHANNELING : Phase.CHARGING;
    }

    /**
     * Advances the active cast by 1 tick.
     * <ul>
     *   <li>When {@code IDLE}, returns {@link TickOutcome#NONE}.</li>
     *   <li>When ticking down with ticks remaining, decrements {@code remainingTicks} and returns
     *       {@link TickOutcome#CAST_TICK} (or {@link TickOutcome#COMPLETE} when reaching 0).</li>
     * </ul>
     */
    public TickOutcome tick() {
        if (this.phase == Phase.IDLE) {
            return TickOutcome.NONE;
        }
        if (this.remainingTicks <= 1) {
            this.remainingTicks = 0;
            return TickOutcome.COMPLETE;
        }
        this.remainingTicks--;
        return TickOutcome.CAST_TICK;
    }

    public void cancel() {
        reset();
    }

    public void reset() {
        this.phase = Phase.IDLE;
        this.spellId = "";
        this.spellLevel = 0;
        this.totalDuration = 0;
        this.remainingTicks = 0;
        this.continuous = false;
    }

    public boolean isCasting() {
        return this.phase != Phase.IDLE && !this.spellId.isEmpty();
    }

    public Phase getPhase() {
        return this.phase;
    }

    public String getSpellId() {
        return this.spellId;
    }

    public int getSpellLevel() {
        return this.spellLevel;
    }

    public int getTotalDuration() {
        return this.totalDuration;
    }

    public int getRemainingTicks() {
        return this.remainingTicks;
    }

    public int getElapsedTicks() {
        return Math.max(0, this.totalDuration - this.remainingTicks);
    }

    public boolean isContinuous() {
        return this.continuous;
    }

    /** Returns normalized cast progress in {@code [0.0f, 1.0f]}. */
    public float getProgress() {
        if (!isCasting() || this.totalDuration <= 0) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, (float) getElapsedTicks() / (float) this.totalDuration));
    }

    public ArcaneCastState copy() {
        ArcaneCastState copy = new ArcaneCastState();
        copy.phase = this.phase;
        copy.spellId = this.spellId;
        copy.spellLevel = this.spellLevel;
        copy.totalDuration = this.totalDuration;
        copy.remainingTicks = this.remainingTicks;
        copy.continuous = this.continuous;
        return copy;
    }
}
