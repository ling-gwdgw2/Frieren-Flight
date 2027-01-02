// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.spell.GargantuaSpell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Calculates camera shake during Gargantua incantation, spacetime opening jolt,
 * continuous singularity rumble, and supernova shockwave snap (Standalone Arcane Core, MC 26.4).
 */
public final class GargantuaShake {

    private static final float SHAKE_TICKS = 38.0f;
    private static final float SHAKE_STRENGTH = 4.2f;
    private static final double SHAKE_RANGE = 128.0d;

    private GargantuaShake() {}

    public static float currentShake(float partialTick) {
        if (!ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return 0.0f;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.gameRenderer == null || mc.gameRenderer.mainCamera() == null) {
            return 0.0f;
        }

        Vec3 camPos = mc.gameRenderer.mainCamera().position();
        float maxShake = 0.0f;

        // 0. Incantation Micro-Tremor while casting Gargantua via Standalone Arcane Core
        if (mc.player != null) {
            ArcanePlayerData data = mc.player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
            if (data != null && data.isCasting()
                    && GargantuaSpell.ID.toString().equals(data.getCastingSpellId())) {
                int duration = Math.max(1, data.getCastDuration());
                float progress = Math.clamp((data.getCastElapsed() + partialTick) / (float) duration, 0.0f, 1.0f);
                float castTremor = (float) Math.pow(progress, 2.5d) * 0.45f;
                maxShake = Math.max(maxShake, castTremor);
            }
        }

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof GargantuaEntity gargantua) || !gargantua.isAlive() || gargantua.isRemoved()) {
                continue;
            }
            float visualAge = gargantua.getVisualAgeTicks(partialTick);
            double dist = Math.sqrt(camPos.distanceToSqr(gargantua.centre(partialTick)));

            // 1. Spacetime Rupture Opening Jolt
            float openingShake = 0.0f;
            int tearEnd = gargantua.getTearEndTick();
            if (tearEnd > 0 && visualAge >= 0.0f && visualAge <= (float) tearEnd) {
                float openProgress = visualAge / (float) tearEnd;
                float distFactor = (float) Math.clamp(1.0d - dist / 175.0d, 0.0d, 1.0d);
                float jolt = (float) (Math.sin(openProgress * Math.PI) * 3.5d);
                openingShake = jolt * distFactor;
            }

            // 2. Continuous cosmic low rumble while active, escalating into critical collapse
            float rumble = 0.0f;
            int critEnd = gargantua.getCriticalEndTick();
            if (visualAge > (float) tearEnd && visualAge < (float) critEnd) {
                float distFactor = (float) Math.clamp(1.0d - dist / 175.0d, 0.0d, 1.0d);
                float baseRumble = 0.20f;
                float crit = gargantua.criticality(partialTick);
                rumble = (baseRumble + 1.85f * (crit * crit)) * distFactor;
            }

            // 3. Relativistic Supernova Shockwave Snap at blast tick
            float blastElapsed = visualAge - (float) gargantua.getBlastTick();
            float blastShake = 0.0f;
            if (blastElapsed >= 0.0f && blastElapsed <= SHAKE_TICKS) {
                float timeFactor = 1.0f - blastElapsed / SHAKE_TICKS;
                float distFactor = (float) Math.clamp(1.0d - dist / SHAKE_RANGE, 0.0d, 1.0d);
                float snapDecay = (float) Math.exp(-blastElapsed * 0.11d);
                blastShake = SHAKE_STRENGTH * snapDecay * timeFactor * distFactor;
            }

            maxShake = Math.max(maxShake, Math.max(openingShake, Math.max(rumble, blastShake)));
        }

        float mult = ZoltraakCinematicClientConfig.getShakeStrength();
        return maxShake * mult;
    }

    /** Applies smooth multi-wave camera shake and cutscene tilt. */
    public static void applyHarmonicShake(PoseStack poseStack, float partialTick) {
        float cinematicRoll = CinematicRigController.rollDegrees();
        if (Math.abs(cinematicRoll) > 0.001f) {
            poseStack.rotateDegrees(Axis.ZP, cinematicRoll);
        }

        float shake = currentShake(partialTick);
        if (shake <= 0.001f) {
            return;
        }

        float t = (float) (System.nanoTime() % 100_000_000_000L) / 1.0E9f;
        float yaw   = (float) (Math.sin(t * 37.0d) * 0.6d + Math.sin(t * 61.0d) * 0.4d) * 2.6f * shake;
        float pitch = (float) (Math.sin(t * 43.0d + 1.3d) * 0.6d + Math.sin(t * 71.0d) * 0.4d) * 2.2f * shake;
        float roll  = (float) Math.sin(t * 29.0d + 0.7d) * 3.0f * shake;

        poseStack.rotateDegrees(Axis.ZP, roll);
        poseStack.rotateDegrees(Axis.XP, pitch);
        poseStack.rotateDegrees(Axis.YP, yaw);
    }
}
