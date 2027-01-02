// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.logic.MathUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java per-caster pose blend-weight state machine for Gargantua channeling animations.
 * Zero Minecraft or Iron's Spells dependencies.
 */
public final class GargantuaCasterPose {

    private static final class PoseState {
        float prevWeight;
        float weight;
    }

    private static final Map<UUID, PoseState> POSE_STATES = new HashMap<>();

    private GargantuaCasterPose() {}

    public static void resetState() {
        POSE_STATES.clear();
    }

    public static void updatePlayerWeight(UUID playerId, boolean casting) {
        if (playerId == null) {
            return;
        }
        PoseState state = POSE_STATES.get(playerId);
        if (!casting && state == null) {
            return;
        }
        if (state == null) {
            state = new PoseState();
            POSE_STATES.put(playerId, state);
        }
        state.prevWeight = state.weight;
        state.weight = casting
                ? Math.min(1.0f, state.weight + 0.10f)
                : Math.max(0.0f, state.weight - 0.15f);
        if (state.weight <= 0.0f && state.prevWeight <= 0.0f) {
            POSE_STATES.remove(playerId);
        }
    }

    public static float getPoseWeight(UUID playerId) {
        return getPoseWeight(playerId, 1.0f);
    }

    public static float getPoseWeight(UUID playerId, float partialTick) {
        if (playerId == null) {
            return 0.0f;
        }
        PoseState state = POSE_STATES.get(playerId);
        if (state == null || (state.prevWeight <= 0.0f && state.weight <= 0.0f)) {
            return 0.0f;
        }
        return MathUtil.lerp(MathUtil.clamp(partialTick, 0.0f, 1.0f), state.prevWeight, state.weight);
    }
}
