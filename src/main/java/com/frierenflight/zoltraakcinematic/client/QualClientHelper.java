// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client;

import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import com.frierenflight.zoltraakcinematic.client.renderer.QualSealingStoneRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.SpiegelPedestalRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side helper for Qual Boss unsealing VFX tracking, camera earthquake tremor,
 * and Standalone Arcane Core spell state resolution (MC 26.4, ZERO Iron's Spells, ZERO GeckoLib).
 *
 * <p>Isolated in {@code client/} so dedicated servers never load client classes. Wired into
 * {@link QualSealingStoneBlockEntity#setClientUnsealTickHook} during client mod startup via
 * {@link #installHooks()}.</p>
 */
public final class QualClientHelper {

    private static final long ACTIVE_TREMOR_TTL_NANOS = 1_000_000_000L; // 1.0s TTL
    private static final double UNSEAL_SHAKE_RANGE = 48.0d;

    private static final class ActiveUnsealCameraState {
        final BlockPos pos;
        float progress;
        long lastSeenNanos;

        ActiveUnsealCameraState(BlockPos pos, float progress, long lastSeenNanos) {
            this.pos = pos;
            this.progress = progress;
            this.lastSeenNanos = lastSeenNanos;
        }
    }

    private static final Map<BlockPos, ActiveUnsealCameraState> ACTIVE_UNSEALS = new ConcurrentHashMap<>();

    private QualClientHelper() {}

    /**
     * Installs all client-only hooks for Qual Sealing Stone, Spiegel Pedestal, and Boss light collection.
     * Safe to call multiple times during client startup.
     */
    public static void installHooks() {
        QualSealingStoneBlockEntity.setClientUnsealTickHook(QualClientHelper::onSealingStoneClientTick);
        ZoltraakClientLightCollector.setSealLightProvider(QualSealingStoneRenderer::getActiveSealLights);
        ZoltraakClientLightCollector.setAwakenLightProvider(SpiegelPedestalRenderer::getActiveAwakenLights);
    }

    /**
     * Client tick callback wired to {@link QualSealingStoneBlockEntity#setClientUnsealTickHook}.
     * Refreshes dynamic seal lighting and distance-attenuated unsealing camera tremor even when
     * the monolith is outside the camera frustum.
     */
    public static void onSealingStoneClientTick(@Nullable QualSealingStoneBlockEntity blockEntity) {
        if (blockEntity == null || blockEntity.isRemoved() || !blockEntity.isUnsealing()) {
            return;
        }
        QualSealingStoneRenderer.trackActiveSeal(blockEntity);

        BlockPos immPos = blockEntity.getBlockPos().immutable();
        float progress = blockEntity.getUnsealProgress(0.0f);
        long now = System.nanoTime();
        ActiveUnsealCameraState existing = ACTIVE_UNSEALS.get(immPos);
        if (existing != null) {
            existing.progress = progress;
            existing.lastSeenNanos = now;
        } else {
            ACTIVE_UNSEALS.put(immPos, new ActiveUnsealCameraState(immPos, progress, now));
        }
    }

    /**
     * Computes distance-attenuated camera shake intensity from any actively unsealing Qual monoliths
     * near the player camera (escalating from subtle rune vibration to spacetime rupture resonance).
     */
    public static float currentUnsealShake(float partialTick) {
        if (ACTIVE_UNSEALS.isEmpty() || !ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return 0.0f;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) {
            return 0.0f;
        }

        Vec3 camPos = mc.gameRenderer.mainCamera().position();
        long now = System.nanoTime();
        float maxShake = 0.0f;

        Iterator<Map.Entry<BlockPos, ActiveUnsealCameraState>> it = ACTIVE_UNSEALS.entrySet().iterator();
        while (it.hasNext()) {
            ActiveUnsealCameraState entry = it.next().getValue();
            if (now - entry.lastSeenNanos > ACTIVE_TREMOR_TTL_NANOS) {
                it.remove();
                continue;
            }
            double dx = (entry.pos.getX() + 0.5d) - camPos.x;
            double dy = (entry.pos.getY() + 1.0d) - camPos.y;
            double dz = (entry.pos.getZ() + 0.5d) - camPos.z;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist >= UNSEAL_SHAKE_RANGE) {
                continue;
            }
            float distFade = (float) Math.clamp(1.0d - dist / UNSEAL_SHAKE_RANGE, 0.0d, 1.0d);
            float p = Math.clamp(entry.progress + partialTick * 0.01f, 0.0f, 1.0f);

            // Stage 1 (0.0..0.30): faint rune hum; Stage 2 (0.30..0.65): harmonic rumble; Stage 3 (0.65..1.0): eruption tremor
            float stagePower;
            if (p < 0.30f) {
                stagePower = 0.06f * (p / 0.30f);
            } else if (p < 0.65f) {
                float t = (p - 0.30f) / 0.35f;
                stagePower = 0.06f + 0.24f * t;
            } else {
                float t = (p - 0.65f) / 0.35f;
                stagePower = 0.30f + 0.75f * (t * t);
            }
            maxShake = Math.max(maxShake, stagePower * distFade * distFade);
        }

        return maxShake * ZoltraakCinematicClientConfig.getShakeStrength();
    }

    /**
     * Resolves Qual's current casting state using the Standalone Arcane Core synced entity data
     * (ZERO third-party magic mod dependency).
     */
    public static int getSyncedSpellState(@Nullable QualBossEntity entity) {
        if (entity == null) {
            return QualBossEntity.CAST_STATE_IDLE;
        }
        return entity.getEffectiveCastingState();
    }

    /** Clears all tracked client unseal &amp; pedestal states on world unload / disconnect. */
    public static void resetState() {
        ACTIVE_UNSEALS.clear();
        QualSealingStoneRenderer.resetState();
        SpiegelPedestalRenderer.resetState();
    }
}
