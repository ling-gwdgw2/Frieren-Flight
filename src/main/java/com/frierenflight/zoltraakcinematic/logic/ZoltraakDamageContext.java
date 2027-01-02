// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

/**
 * Pure-Java thread-local spell damage scoping guards (barrier-bypass reentrancy, geometric
 * damage-origin overrides, and multipart priority preference) with zero Minecraft dependencies.
 */
public final class ZoltraakDamageContext {

    private static final ThreadLocal<Boolean> BYPASS_BARRIER = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Vec3d> DAMAGE_ORIGIN_OVERRIDE = new ThreadLocal<>();

    private ZoltraakDamageContext() {}

    public static void runBypassingBarriers(Runnable action) {
        boolean prev = BYPASS_BARRIER.get();
        BYPASS_BARRIER.set(true);
        try {
            action.run();
        } finally {
            BYPASS_BARRIER.set(prev);
        }
    }

    public static boolean isBypassingBarriers() {
        return BYPASS_BARRIER.get();
    }

    public static void runWithOrigin(Vec3d origin, Runnable action) {
        Vec3d prev = DAMAGE_ORIGIN_OVERRIDE.get();
        if (origin != null) {
            DAMAGE_ORIGIN_OVERRIDE.set(origin);
        } else {
            DAMAGE_ORIGIN_OVERRIDE.remove();
        }
        try {
            action.run();
        } finally {
            if (prev != null) {
                DAMAGE_ORIGIN_OVERRIDE.set(prev);
            } else {
                DAMAGE_ORIGIN_OVERRIDE.remove();
            }
        }
    }

    public static Vec3d getDamageOriginOverride() {
        return DAMAGE_ORIGIN_OVERRIDE.get();
    }

    /**
     * Pure multipart preference rule: head parts take priority over body parts, and explicit
     * multipart segments take priority over parent hulls when both are hit by the same ray.
     */
    public static boolean isPreferredPart(boolean candidateIsPart, String candidatePartName,
                                          boolean existingPresent, boolean existingIsPart, String existingPartName) {
        if (!existingPresent) {
            return true;
        }
        boolean candHead = candidateIsPart && "head".equals(candidatePartName);
        boolean existHead = existingIsPart && "head".equals(existingPartName);
        if (candHead != existHead) {
            return candHead;
        }
        return candidateIsPart && !existingIsPart;
    }
}
