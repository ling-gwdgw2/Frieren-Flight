// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Pure-Java Defense Barrier damage-interception rules and reentrant-safe attack handoff stack.
 */
public final class DefenseBarrierMath {

    private DefenseBarrierMath() {}

    /**
     * Reentrant-safe per-thread handoff stack ensuring nested damage (e.g. Thorns, shield reflect)
     * never overwrites an outer hit's barrier absorption handoff.
     */
    public static final class AttackHandoffStack {
        public record Entry(int entityId, Object sourceIdentity, float absorbedDelta, long gameTime) {}

        private static final int MAX_DEPTH = 32;
        private final ArrayDeque<Entry> stack = new ArrayDeque<>();

        public void push(int entityId, Object sourceIdentity, float absorbedDelta, long gameTime) {
            pruneStale(gameTime);
            while (stack.size() >= MAX_DEPTH) {
                stack.removeLast();
            }
            stack.addFirst(new Entry(entityId, sourceIdentity, absorbedDelta, gameTime));
        }

        public Entry consumeMatch(int entityId, Object sourceIdentity, long gameTime) {
            pruneStale(gameTime);
            Iterator<Entry> it = stack.iterator();
            while (it.hasNext()) {
                Entry entry = it.next();
                if (entry.entityId() == entityId
                        && entry.sourceIdentity() == sourceIdentity
                        && entry.gameTime() == gameTime) {
                    it.remove();
                    return entry;
                }
            }
            return null;
        }

        public void pruneStale(long currentGameTime) {
            stack.removeIf(e -> e.gameTime() != currentGameTime);
        }

        public void clear() {
            stack.clear();
        }

        public int size() {
            return stack.size();
        }
    }

    /**
     * Pure rule check determining whether a barrier should intercept a classified damage source.
     * Magic classification takes precedence over physical projectile classification.
     */
    public static boolean shouldInterceptDamageSource(boolean isArrow, boolean isMagic,
                                                      boolean blockArrows, boolean blockMagic) {
        if (isMagic && !blockMagic) {
            return false;
        }
        if (!isMagic && isArrow && !blockArrows) {
            return false;
        }
        return true;
    }
}
