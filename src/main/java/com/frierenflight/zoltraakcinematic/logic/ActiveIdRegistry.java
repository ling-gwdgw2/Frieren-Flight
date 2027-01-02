// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;

/**
 * Pure-Java thread-safe per-dimension active entity ID tracker with automatic stale-ID pruning.
 * Shared across Defense Barriers, Gargantua singularities, and Explosion Magic entities so chunk
 * unloads or canceled joins never leak active caps or O(1) skips.
 */
public final class ActiveIdRegistry<K> {
    private final Map<K, Set<Integer>> byKey = new ConcurrentHashMap<>();

    public void register(K key, int entityId) {
        if (key != null) {
            byKey.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(entityId);
        }
    }

    public void unregister(K key, int entityId) {
        if (key == null) {
            return;
        }
        Set<Integer> ids = byKey.get(key);
        if (ids != null) {
            ids.remove(entityId);
            if (ids.isEmpty()) {
                byKey.remove(key, ids);
            }
        }
    }

    public int countAlive(K key, IntPredicate isAlive) {
        if (key == null) {
            return 0;
        }
        Set<Integer> ids = byKey.get(key);
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        if (isAlive != null) {
            ids.removeIf(id -> !isAlive.test(id));
            if (ids.isEmpty()) {
                byKey.remove(key, ids);
                return 0;
            }
        }
        return ids.size();
    }

    public boolean hasAnyAlive(K key, IntPredicate isAlive) {
        return countAlive(key, isAlive) > 0;
    }

    public void clearKey(K key) {
        if (key != null) {
            byKey.remove(key);
        }
    }

    public void clearAll() {
        byKey.clear();
    }
}
