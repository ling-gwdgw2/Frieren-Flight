// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.logic;

import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java per-spell cooldown tracker supporting cooldown insertion, tick decrement,
 * partial refunds (e.g. First-Class Mage Privilege passive), and immutable snapshots for persistence/sync.
 */
public final class ArcaneCooldowns {

    public record CooldownEntry(int remainingTicks, int totalTicks) {
        public CooldownEntry {
            remainingTicks = Math.max(0, remainingTicks);
            totalTicks = Math.max(remainingTicks, totalTicks);
        }

        public float progress() {
            return totalTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, (float) remainingTicks / (float) totalTicks));
        }
    }

    private final Map<String, CooldownEntry> entries = new LinkedHashMap<>();

    public void addCooldown(String spellId, int ticks) {
        if (spellId == null || spellId.isBlank() || ticks <= 0) {
            return;
        }
        this.entries.put(spellId, new CooldownEntry(ticks, ticks));
    }

    public void restoreCooldown(String spellId, int remainingTicks, int totalTicks) {
        if (spellId == null || spellId.isBlank() || remainingTicks <= 0) {
            return;
        }
        this.entries.put(spellId, new CooldownEntry(remainingTicks, Math.max(remainingTicks, totalTicks)));
    }

    public boolean isOnCooldown(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return false;
        }
        CooldownEntry entry = this.entries.get(spellId);
        return entry != null && entry.remainingTicks() > 0;
    }

    public int getRemainingTicks(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return 0;
        }
        CooldownEntry entry = this.entries.get(spellId);
        return entry != null ? entry.remainingTicks() : 0;
    }

    public int getTotalTicks(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return 0;
        }
        CooldownEntry entry = this.entries.get(spellId);
        return entry != null ? entry.totalTicks() : 0;
    }

    public float getCooldownPercent(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return 0.0f;
        }
        CooldownEntry entry = this.entries.get(spellId);
        return entry != null ? entry.progress() : 0.0f;
    }

    /**
     * Reduces an active cooldown by {@code refundTicks}, removing it completely if it reaches 0.
     *
     * @return {@code true} if the cooldown existed and was reduced
     */
    public boolean refundCooldown(String spellId, int refundTicks) {
        if (spellId == null || spellId.isBlank() || refundTicks <= 0) {
            return false;
        }
        CooldownEntry entry = this.entries.get(spellId);
        if (entry == null || entry.remainingTicks() <= 0) {
            return false;
        }
        int next = entry.remainingTicks() - refundTicks;
        if (next <= 0) {
            this.entries.remove(spellId);
        } else {
            this.entries.put(spellId, new CooldownEntry(next, entry.totalTicks()));
        }
        return true;
    }

    public void clearCooldown(String spellId) {
        if (spellId != null) {
            this.entries.remove(spellId);
        }
    }

    public void clearAll() {
        this.entries.clear();
    }

    public boolean isEmpty() {
        return this.entries.isEmpty();
    }

    /**
     * Decrements all active cooldowns by 1 tick.
     *
     * @return {@code true} if any cooldown changed or expired
     */
    public boolean tick() {
        if (this.entries.isEmpty()) {
            return false;
        }
        boolean changed = false;
        Iterator<Map.Entry<String, CooldownEntry>> it = this.entries.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, CooldownEntry> pair = it.next();
            CooldownEntry cur = pair.getValue();
            int next = cur.remainingTicks() - 1;
            if (next <= 0) {
                it.remove();
            } else {
                pair.setValue(new CooldownEntry(next, cur.totalTicks()));
            }
            changed = true;
        }
        return changed;
    }

    public Map<String, Integer> snapshotRemaining() {
        if (this.entries.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Integer> copy = new LinkedHashMap<>(this.entries.size());
        for (Map.Entry<String, CooldownEntry> pair : this.entries.entrySet()) {
            if (pair.getValue().remainingTicks() > 0) {
                copy.put(pair.getKey(), pair.getValue().remainingTicks());
            }
        }
        return Collections.unmodifiableMap(copy);
    }

    public Map<String, CooldownEntry> snapshotEntries() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.entries));
    }

    public void copyFrom(ArcaneCooldowns other) {
        this.entries.clear();
        if (other != null) {
            this.entries.putAll(other.entries);
        }
    }
}
