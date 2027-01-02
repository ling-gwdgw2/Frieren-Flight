// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure-Java multi-stage Recast tracker powering 2-stage spells such as {@code mirror_clone}
 * (Cast 1: summon clone and open recast window -> Cast 2: swap & shatter before timer expires).
 */
public final class ArcaneRecastTracker {

    public enum ExpiryReason {
        USED_ALL_RECASTS,
        EXPIRED,
        CANCELLED
    }

    public record RecastEntry(
            String spellId,
            int spellLevel,
            int remainingRecasts,
            int totalRecasts,
            int remainingTicks,
            int totalTicks
    ) {
        public RecastEntry {
            spellId = spellId == null ? "" : spellId;
            spellLevel = Math.max(1, spellLevel);
            totalRecasts = Math.max(1, totalRecasts);
            remainingRecasts = Math.max(0, Math.min(totalRecasts, remainingRecasts));
            totalTicks = Math.max(1, totalTicks);
            remainingTicks = Math.max(0, Math.min(totalTicks, remainingTicks));
        }

        public float remainingFraction() {
            return totalTicks <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, (float) remainingTicks / (float) totalTicks));
        }
    }

    private final Map<String, RecastEntry> activeRecasts = new LinkedHashMap<>();

    /**
     * Opens (or replaces) a recast window for {@code spellId}.
     * For a 2-stage spell like {@code mirror_clone}, pass {@code totalRecasts = 2} on Cast 1,
     * leaving {@code remainingRecasts = 1} recast charge available for Cast 2 (Swap).
     */
    public RecastEntry addRecast(String spellId, int spellLevel, int totalRecasts, int lifetimeTicks) {
        if (spellId == null || spellId.isBlank() || totalRecasts < 2 || lifetimeTicks <= 0) {
            return null;
        }
        int remainingCharges = totalRecasts - 1;
        RecastEntry entry = new RecastEntry(spellId, spellLevel, remainingCharges, totalRecasts, lifetimeTicks, lifetimeTicks);
        this.activeRecasts.put(spellId, entry);
        return entry;
    }

    public void restoreRecast(RecastEntry entry) {
        if (entry == null || entry.spellId().isBlank() || entry.remainingRecasts() <= 0 || entry.remainingTicks() <= 0) {
            return;
        }
        this.activeRecasts.put(entry.spellId(), entry);
    }

    public boolean hasRecast(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return false;
        }
        RecastEntry entry = this.activeRecasts.get(spellId);
        return entry != null && entry.remainingRecasts() > 0 && entry.remainingTicks() > 0;
    }

    public RecastEntry getRecast(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return null;
        }
        return this.activeRecasts.get(spellId);
    }

    /**
     * Consumes one recast charge for {@code spellId}.
     * Removes the entry when its remaining charges reach 0 and returns the post-consumption entry.
     */
    public Optional<RecastEntry> consumeRecast(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return Optional.empty();
        }
        RecastEntry cur = this.activeRecasts.get(spellId);
        if (cur == null || cur.remainingRecasts() <= 0) {
            this.activeRecasts.remove(spellId);
            return Optional.empty();
        }
        int nextRemaining = cur.remainingRecasts() - 1;
        RecastEntry updated = new RecastEntry(
                cur.spellId(),
                cur.spellLevel(),
                nextRemaining,
                cur.totalRecasts(),
                cur.remainingTicks(),
                cur.totalTicks()
        );
        if (nextRemaining <= 0) {
            this.activeRecasts.remove(spellId);
        } else {
            this.activeRecasts.put(spellId, updated);
        }
        return Optional.of(updated);
    }

    public Optional<RecastEntry> cancelRecast(String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return Optional.empty();
        }
        RecastEntry removed = this.activeRecasts.remove(spellId);
        return Optional.ofNullable(removed);
    }

    /**
     * Advances all active recast timers by 1 tick, returning any entries that expired this tick.
     */
    public List<RecastEntry> tick() {
        if (this.activeRecasts.isEmpty()) {
            return Collections.emptyList();
        }
        List<RecastEntry> expired = null;
        Iterator<Map.Entry<String, RecastEntry>> it = this.activeRecasts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, RecastEntry> pair = it.next();
            RecastEntry cur = pair.getValue();
            int nextTicks = cur.remainingTicks() - 1;
            if (nextTicks <= 0) {
                it.remove();
                if (expired == null) {
                    expired = new ArrayList<>();
                }
                expired.add(new RecastEntry(
                        cur.spellId(),
                        cur.spellLevel(),
                        cur.remainingRecasts(),
                        cur.totalRecasts(),
                        0,
                        cur.totalTicks()
                ));
            } else {
                pair.setValue(new RecastEntry(
                        cur.spellId(),
                        cur.spellLevel(),
                        cur.remainingRecasts(),
                        cur.totalRecasts(),
                        nextTicks,
                        cur.totalTicks()
                ));
            }
        }
        return expired == null ? Collections.emptyList() : Collections.unmodifiableList(expired);
    }

    public boolean isEmpty() {
        return this.activeRecasts.isEmpty();
    }

    public void clear() {
        this.activeRecasts.clear();
    }

    public Map<String, RecastEntry> snapshot() {
        if (this.activeRecasts.isEmpty()) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.activeRecasts));
    }

    public void copyFrom(ArcaneRecastTracker other) {
        this.activeRecasts.clear();
        if (other != null) {
            this.activeRecasts.putAll(other.activeRecasts);
        }
    }
}
