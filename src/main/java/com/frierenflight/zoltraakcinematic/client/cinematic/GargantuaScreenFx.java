// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.logic.MathUtil;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure-Java client screen-flash & blast observation state for Gargantua full-screen FX.
 * Zero Minecraft or OpenGL dependencies so level-unload cleanup is unit-tested offline.
 */
public final class GargantuaScreenFx {

    private static int supernovaFlashTicks = 0;
    private static int maxFlashTicks = 0;
    private static float flashIntensity = 0.0f;

    private static final Set<Integer> BLAST_OBSERVED_ENTITIES = new HashSet<>();
    private static final Set<Integer> TEAR_OBSERVED_ENTITIES = new HashSet<>();

    private GargantuaScreenFx() {}

    public static void resetState() {
        supernovaFlashTicks = 0;
        maxFlashTicks = 0;
        flashIntensity = 0.0f;
        BLAST_OBSERVED_ENTITIES.clear();
        TEAR_OBSERVED_ENTITIES.clear();
    }

    public static void triggerFlash(int duration, float intensity) {
        if (!ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return;
        }
        int safeDur = Math.max(0, duration);
        float safeInt = Float.isFinite(intensity) ? MathUtil.clamp(intensity, 0.0f, 1.0f) : 0.0f;
        supernovaFlashTicks = safeDur;
        maxFlashTicks = safeDur;
        flashIntensity = safeInt;
    }

    public static void tickFlash() {
        if (supernovaFlashTicks > 0) {
            supernovaFlashTicks--;
            if (supernovaFlashTicks == 0) {
                flashIntensity = 0.0f;
                maxFlashTicks = 0;
            }
        }
    }

    public static float computeFlashAlpha(float partialTick) {
        if (supernovaFlashTicks <= 0 || maxFlashTicks <= 0 || flashIntensity <= 0.001f) {
            return 0.0f;
        }
        float rem = Math.max(0.0f, (float) supernovaFlashTicks - MathUtil.clamp(partialTick, 0.0f, 1.0f));
        float ratio = MathUtil.clamp(rem / (float) maxFlashTicks, 0.0f, 1.0f);
        return ratio * ratio * flashIntensity * ZoltraakCinematicClientConfig.getFlashStrength();
    }

    public static boolean markTearObserved(int entityId) {
        return TEAR_OBSERVED_ENTITIES.add(entityId);
    }

    public static boolean markBlastObserved(int entityId) {
        return BLAST_OBSERVED_ENTITIES.add(entityId);
    }
}
