// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.spell.CorruptedBarrageSpell;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Studio MADHOUSE Pop-In-On-Fire 24-circle casting array renderer for Fern's Rapid Barrage &amp;
 * Corrupted Barrage (MC 26.4 Renderpearl + Standalone {@link ArcanePlayerData}, ZERO Iron's Spells).
 *
 * <p>Registered as a {@link ZoltraakRenderPass.WeatherStageCallback} via {@link #onWeatherStage}
 * and as a light provider on {@link ZoltraakClientLightCollector#setBarrageArrayProvider}.</p>
 */
public final class ZoltraakBarrageArrayRenderer {

    private static final int POPIN_LEAD_TICKS = 1;
    private static final int SIGIL_LIFE_TICKS = (int) SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS;
    private static final int MUZZLE_FLASH_TICKS = 5;

    public static final class ArrayState {
        public int castElapsedTicks = 0;
        public final int[] sigilLifeTicks = new int[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final long[] sigilSetTick = new long[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final int[] sigilShotSerial = new int[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final int[] muzzleTicks = new int[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final long[] muzzleSetTick = new long[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public long lastSeenTick = -1L;
        public long lastSyncTick = Long.MIN_VALUE;
        public int colorTheme = 0;
        public boolean wasCasting = false;

        public ArrayState() {
            Arrays.fill(sigilSetTick, Long.MIN_VALUE);
            Arrays.fill(muzzleSetTick, Long.MIN_VALUE);
        }

        public boolean hasAnyActiveVisual() {
            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                if (sigilLifeTicks[i] > 0 || muzzleTicks[i] > 0) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final class CachedCasterFrame {
        ArrayState state;
        Vec3 aimPoint;
        float yRot;
        float xRot;
        float formScale;
        boolean dark;
        final Vec3[] positions = new Vec3[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final float[] sigilAge = new float[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final float[] sigilAlpha = new float[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final float[] baseRadius = new float[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final float[] nearFade = new float[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final float[] muzzleProg = new float[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final int[] drawOrder = new int[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        final double[] distSq = new double[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        int activeCount = 0;
    }

    private static final Map<UUID, ArrayState> ACTIVE_ARRAYS = new HashMap<>();
    private static final List<LivingEntity> SCRATCH_TICK_ENTITIES = new ArrayList<>(4);
    private static final List<LivingEntity> SCRATCH_RENDER_ENTITIES = new ArrayList<>(4);
    private static final List<CachedCasterFrame> SCRATCH_FRAMES = new ArrayList<>(4);

    private ZoltraakBarrageArrayRenderer() {}

    /** Supplies dynamic world lights for active 24-circle Barrage arrays to {@link ZoltraakClientLightCollector}. */
    public static List<ZoltraakClientLightCollector.ActiveArrayLight> getActiveArrayLights(Minecraft mc, float partialTick) {
        if (ACTIVE_ARRAYS.isEmpty() || mc == null || mc.level == null) {
            return Collections.emptyList();
        }
        List<LivingEntity> candidates = new ArrayList<>();
        if (mc.player != null && ACTIVE_ARRAYS.containsKey(mc.player.getUUID())) {
            candidates.add(mc.player);
        }
        for (Player p : mc.level.players()) {
            if (p != mc.player && ACTIVE_ARRAYS.containsKey(p.getUUID())) {
                candidates.add(p);
            }
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QualBossEntity qual && !qual.isRemoved() && ACTIVE_ARRAYS.containsKey(qual.getUUID())) {
                candidates.add(qual);
            }
        }
        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }

        List<ZoltraakClientLightCollector.ActiveArrayLight> out = new ArrayList<>(candidates.size());
        for (LivingEntity living : candidates) {
            ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
            if (state == null) {
                continue;
            }
            float sigilSum = 0.0F;
            float fireSum = 0.0F;
            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                if (state.sigilLifeTicks[i] > 0) {
                    float age = (float) SIGIL_LIFE_TICKS - Math.max(0.0F, state.sigilLifeTicks[i] - partialTick);
                    sigilSum += SpellMath.barrageMiniSigilAlpha(age);
                }
                if (state.muzzleTicks[i] > 0) {
                    fireSum += Math.clamp((state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0F, 1.0F);
                }
            }
            float activity = Math.clamp(sigilSum * 0.14F, 0.0F, 1.0F);
            if (activity <= 0.01F && fireSum <= 0.01F) {
                continue;
            }
            float fireActivity = Math.clamp(fireSum * 0.32F, 0.0F, 1.0F);
            float formScale = FernBarrageSpell.getFormationScale(living);
            Vec3 eyePos = living.getEyePosition(partialTick);
            Vec3 forward = living.getViewVector(partialTick);
            if (forward.lengthSqr() < 1.0E-5) {
                forward = new Vec3(0.0, 0.0, 1.0);
            } else {
                forward = forward.normalize();
            }
            Vec3 centerWorld = eyePos.add(forward.scale(0.9 * formScale)).add(0.0, 1.9 * formScale, 0.0);
            float power = Math.clamp(activity * 0.78F + fireActivity * 0.52F, 0.0F, 1.28F);
            float radius = Math.max(11.0F, 16.5F * formScale);
            out.add(new ZoltraakClientLightCollector.ActiveArrayLight(
                    centerWorld, forward, formScale, radius, power, state.colorTheme == 1
            ));
        }
        return out;
    }

    /** Clears all active barrage array tracking state on client level unload / disconnect. */
    public static void resetState() {
        ACTIVE_ARRAYS.clear();
        SCRATCH_TICK_ENTITIES.clear();
        SCRATCH_RENDER_ENTITIES.clear();
    }

    /** Triggers instant recoil &amp; muzzle flash on slot {@code circleIndex} when a barrage bolt fires. */
    public static void onCircleFired(LivingEntity caster, int circleIndex) {
        if (caster == null || circleIndex < 0 || circleIndex >= FernBarrageSpell.BARRAGE_CIRCLE_COUNT) {
            return;
        }
        ArrayState state = ACTIVE_ARRAYS.computeIfAbsent(caster.getUUID(), k -> new ArrayState());
        long tick = caster.level() != null ? caster.level().getGameTime() : Long.MIN_VALUE;
        if (state.sigilLifeTicks[circleIndex] <= SIGIL_LIFE_TICKS - 3) {
            state.sigilLifeTicks[circleIndex] = SIGIL_LIFE_TICKS - 1;
            state.sigilSetTick[circleIndex] = tick;
            state.sigilShotSerial[circleIndex]++;
        }
        state.muzzleTicks[circleIndex] = MUZZLE_FLASH_TICKS;
        state.muzzleSetTick[circleIndex] = tick;
        if (tick != Long.MIN_VALUE) {
            state.lastSeenTick = tick;
        }
    }

    /** Advances barrage sigil lifetimes and pre-syncs active casters once per client tick. */
    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            ACTIVE_ARRAYS.clear();
            return;
        }

        long currentTick = mc.level.getGameTime();
        Iterator<Map.Entry<UUID, ArrayState>> iter = ACTIVE_ARRAYS.entrySet().iterator();
        while (iter.hasNext()) {
            ArrayState state = iter.next().getValue();
            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                if (state.sigilLifeTicks[i] > 0 && state.sigilSetTick[i] != currentTick) {
                    state.sigilLifeTicks[i]--;
                }
                if (state.muzzleTicks[i] > 0 && state.muzzleSetTick[i] != currentTick) {
                    state.muzzleTicks[i]--;
                }
            }
            if (state.lastSeenTick >= 0 && (currentTick < state.lastSeenTick || currentTick - state.lastSeenTick > 12L)) {
                iter.remove();
            }
        }

        if (mc.player != null) {
            SCRATCH_TICK_ENTITIES.clear();
            syncActiveCastersForTick(mc, currentTick, SCRATCH_TICK_ENTITIES);
            SCRATCH_TICK_ENTITIES.clear();
        }
    }

    /**
     * {@link ZoltraakRenderPass.WeatherStageCallback} entry point.
     * Enqueues all active Pop-In Mini Sigils and 2-beat muzzle discharge flashes into {@link ZoltraakRenderPass}.
     */
    public static void onWeatherStage(ZoltraakLevelRenderState state, RenderPass pass, Matrix4fc modelView) {
        if (state == null || state.isShadowPass()) {
            return;
        }
        float bloomScale = ZoltraakCinematicClientConfig.getBarrageGlow();
        if (bloomScale <= 0.004F) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.player == null) {
            return;
        }

        long gameTick = mc.level.getGameTime();
        SCRATCH_RENDER_ENTITIES.clear();
        boolean anyActive = syncActiveCastersForTick(mc, gameTick, SCRATCH_RENDER_ENTITIES);
        if (!anyActive) {
            SCRATCH_RENDER_ENTITIES.clear();
            return;
        }

        float partialTick = state.partialTick();
        Vec3 camPos = state.cameraPos();
        Matrix4fc viewRot = state.viewRotationMatrix();
        int playerTick = mc.player.tickCount;
        float gameTime = playerTick + partialTick;
        int unifiedModeB = Math.round(ProceduralMagicCircleEmitter.encodeLayerMode(
                ProceduralMagicCircleEmitter.LAYER_UNIFIED, false) * 255.0F);

        int frameCount = buildCachedCasterFrames(SCRATCH_RENDER_ENTITIES, camPos, partialTick);
        SCRATCH_RENDER_ENTITIES.clear();
        if (frameCount <= 0) {
            return;
        }

        Vector4f colorMod = ZoltraakPhotonBeamRenderer.bloomColorMod(bloomScale);
        PoseStack poseStack = new PoseStack();

        // Pass 1 & 2: Full-Detail Procedural SDF Mini Sigils grouped by color theme (1-2 draws)
        for (int passTheme = 0; passTheme <= 1; passTheme++) {
            final boolean wantDark = (passTheme == 1);
            boolean hasTheme = false;
            for (int fi = 0; fi < frameCount; fi++) {
                if (SCRATCH_FRAMES.get(fi).dark == wantDark) {
                    hasTheme = true;
                    break;
                }
            }
            if (!hasTheme) {
                continue;
            }
            RenderPipeline circlePipe = wantDark
                    ? ZoltraakRenderPipelines.BLACK_MAGIC_CIRCLE
                    : ZoltraakRenderPipelines.MAGIC_CIRCLE;
            final int totalFrames = frameCount;
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    circlePipe,
                    viewRot,
                    colorMod,
                    null,
                    null,
                    8192,
                    circleBuilder -> {
                        for (int fi = 0; fi < totalFrames; fi++) {
                            CachedCasterFrame frame = SCRATCH_FRAMES.get(fi);
                            if (frame.dark == wantDark) {
                                emitCasterMiniSigils(poseStack, circleBuilder, frame, camPos, gameTime, unifiedModeB);
                            }
                        }
                    }
            );
        }

        // Pass 3: Instant 2-Beat Muzzle Discharge + O(1) Analytic Sparks (BARRAGE_FX)
        boolean anyMuzzle = false;
        for (int fi = 0; fi < frameCount && !anyMuzzle; fi++) {
            CachedCasterFrame frame = SCRATCH_FRAMES.get(fi);
            for (int n = 0; n < frame.activeCount; n++) {
                if (frame.muzzleProg[frame.drawOrder[n]] >= 0.0F) {
                    anyMuzzle = true;
                    break;
                }
            }
        }
        if (anyMuzzle) {
            final int totalFrames = frameCount;
            ZoltraakPhotonBeamRenderer.submitGeometry(
                    ZoltraakRenderPipelines.BARRAGE_FX,
                    viewRot,
                    colorMod,
                    ZoltraakRenderTypes.TEX_GLOW,
                    null,
                    8192,
                    fxBuilder -> {
                        for (int fi = 0; fi < totalFrames; fi++) {
                            CachedCasterFrame frame = SCRATCH_FRAMES.get(fi);
                            int darkG = frame.dark ? 255 : 0;
                            for (int n = 0; n < frame.activeCount; n++) {
                                int i = frame.drawOrder[n];
                                float fireProg = frame.muzzleProg[i];
                                if (fireProg < 0.0F) {
                                    continue;
                                }
                                float fxAlphaFloat = (1.0F - Math.clamp((fireProg - 0.68F) / 0.32F, 0.0F, 1.0F)) * frame.nearFade[i];
                                if (fxAlphaFloat <= 0.01F) {
                                    continue;
                                }

                                Vec3 circlePos = frame.positions[i];
                                float zOffset = 0.09F + fireProg * 0.16F;
                                poseStack.pushPose();
                                poseStack.translate(circlePos.x - camPos.x, circlePos.y - camPos.y, circlePos.z - camPos.z);
                                orientCircleTowardAim(poseStack, circlePos, frame.aimPoint, frame.yRot, frame.xRot);
                                poseStack.translate(0.0F, 0.0F, zOffset);

                                int progR = Math.clamp(Math.round(fireProg * 255.0F), 0, 255);
                                int seedB = ((i * 37) + (frame.state.sigilShotSerial[i] * 53)) & 255;
                                int fxAlpha = Math.clamp(Math.round(238.0F * fxAlphaFloat), 0, 255);
                                renderDisc(poseStack, fxBuilder, frame.baseRadius[i] * 1.44F, fxAlpha, progR, darkG, seedB);
                                poseStack.popPose();
                            }
                        }
                    }
            );
        }
    }

    private static boolean syncActiveCastersForTick(Minecraft mc, long gameTick, List<LivingEntity> outEntities) {
        List<LivingEntity> checkEntities = (outEntities != null) ? outEntities : SCRATCH_TICK_ENTITIES;
        if (outEntities == null) {
            checkEntities.clear();
        }
        checkEntities.add(mc.player);
        for (Player p : mc.level.players()) {
            if (p != mc.player && p.distanceToSqr(mc.player) < 256.0 * 256.0) {
                checkEntities.add(p);
            }
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QualBossEntity qual && !qual.isRemoved() && qual.distanceToSqr(mc.player) < 256.0 * 256.0) {
                if (qual.getCastingState() == QualBossEntity.CAST_STATE_BARRAGE || ACTIVE_ARRAYS.containsKey(qual.getUUID())) {
                    checkEntities.add(qual);
                }
            }
        }

        boolean anyActive = false;
        for (LivingEntity living : checkEntities) {
            boolean isBarrage = false;
            int colorTheme = 0;

            if (living instanceof QualBossEntity qual) {
                if (qual.getCastingState() == QualBossEntity.CAST_STATE_BARRAGE) {
                    isBarrage = true;
                    colorTheme = 1;
                }
            } else {
                ArcanePlayerData data = resolveArcaneData(living);
                if (data != null && data.isCasting()) {
                    String spellId = data.getCastingSpellId();
                    if (isHumanBarrageId(spellId)) {
                        isBarrage = true;
                        colorTheme = 0;
                    } else if (isCorruptedBarrageId(spellId)) {
                        isBarrage = true;
                        colorTheme = 1;
                    }
                }
            }

            ArrayState state = isBarrage
                    ? ACTIVE_ARRAYS.computeIfAbsent(living.getUUID(), k -> new ArrayState())
                    : ACTIVE_ARRAYS.get(living.getUUID());
            if (state == null) {
                continue;
            }
            state.lastSeenTick = gameTick;

            boolean newTick = state.lastSyncTick != gameTick;
            if (isBarrage) {
                state.colorTheme = colorTheme;
                if (!state.wasCasting) {
                    state.wasCasting = true;
                    state.castElapsedTicks = 0;
                }
                if (newTick) {
                    state.lastSyncTick = gameTick;
                    int futureElapsed = state.castElapsedTicks + POPIN_LEAD_TICKS;
                    if (futureElapsed >= SpellMath.BARRAGE_INITIAL_DELAY) {
                        int futureStep = futureElapsed - SpellMath.BARRAGE_INITIAL_DELAY;
                        int cycleTicks = Math.max(2, ZoltraakCinematicConfig.getBarrageFireInterval());
                        int prevShots = SpellMath.barrageScheduledShotsBefore(futureStep, cycleTicks);
                        int currShots = SpellMath.barrageScheduledShotsBefore(futureStep + 1, cycleTicks);
                        for (int shot = prevShots; shot < currShots; shot++) {
                            int idx = SpellMath.barrageCircleIndexForShot(shot);
                            state.sigilLifeTicks[idx] = SIGIL_LIFE_TICKS;
                            state.sigilSetTick[idx] = gameTick;
                            state.sigilShotSerial[idx]++;
                        }
                    }
                    state.castElapsedTicks++;
                }
            } else if (state.wasCasting) {
                state.wasCasting = false;
                state.castElapsedTicks = 0;
            }

            if (state.hasAnyActiveVisual()) {
                anyActive = true;
            }
        }
        return anyActive;
    }

    private static ArcanePlayerData resolveArcaneData(LivingEntity living) {
        if (living instanceof Player player) {
            return ArcaneServices.get().getPlayerData(player);
        }
        if (living.hasData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get())) {
            return living.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
        }
        return null;
    }

    private static boolean isHumanBarrageId(String spellId) {
        return spellId != null && (spellId.equals(FernBarrageSpell.ID.toString()) || spellId.endsWith(":zoltraak_barrage"));
    }

    private static boolean isCorruptedBarrageId(String spellId) {
        return spellId != null && (spellId.equals(CorruptedBarrageSpell.ID.toString()) || spellId.endsWith(":corrupted_barrage"));
    }

    private static CachedCasterFrame acquireFrame(int index) {
        while (SCRATCH_FRAMES.size() <= index) {
            SCRATCH_FRAMES.add(new CachedCasterFrame());
        }
        return SCRATCH_FRAMES.get(index);
    }

    private static int buildCachedCasterFrames(List<LivingEntity> checkEntities, Vec3 camPos, float partialTick) {
        int frameCount = 0;
        for (int eIdx = 0; eIdx < checkEntities.size(); eIdx++) {
            LivingEntity living = checkEntities.get(eIdx);
            ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
            if (state == null || !state.hasAnyActiveVisual()) {
                continue;
            }

            CachedCasterFrame f = acquireFrame(frameCount);
            f.state = state;
            f.dark = state.colorTheme == 1;
            f.yRot = living.getViewYRot(partialTick);
            f.xRot = living.getViewXRot(partialTick);
            f.formScale = FernBarrageSpell.getFormationScale(living);
            f.activeCount = 0;

            Vec3 eyePos = living.getEyePosition(partialTick);
            Vec3d eyePosD = new Vec3d(eyePos.x, eyePos.y, eyePos.z);
            f.aimPoint = resolveCasterAimPoint(living, eyePos, partialTick);
            boolean airborne = !living.onGround();

            float arrayPitch = SpellMath.computeBarragePitchDegrees(f.xRot, airborne);
            Vec3 haloForward = Vec3.directionFromRotation(arrayPitch, f.yRot).normalize();
            Vec3 haloRight = Vec3.directionFromRotation(0.0F, f.yRot + 90.0F).normalize();
            Vec3 haloUpRaw = haloRight.cross(haloForward);
            Vec3 haloUp = haloUpRaw.lengthSqr() > 1.0E-5 ? haloUpRaw.normalize() : new Vec3(0.0, 1.0, 0.0);

            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                boolean hasSigil = state.sigilLifeTicks[i] > 0;
                boolean hasMuzzle = state.muzzleTicks[i] > 0;
                if (!hasSigil && !hasMuzzle) {
                    f.muzzleProg[i] = -1.0F;
                    f.sigilAlpha[i] = 0.0F;
                    continue;
                }

                float sAge = hasSigil
                        ? ((float) SIGIL_LIFE_TICKS - Math.max(0.0F, state.sigilLifeTicks[i] - partialTick))
                        : SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS;
                float sAlpha = hasSigil ? SpellMath.barrageMiniSigilAlpha(sAge) : 0.0F;
                float mProg = hasMuzzle
                        ? Math.clamp(1.0F - (state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0F, 1.0F)
                        : -1.0F;
                if (sAlpha <= 0.005F && mProg < 0.0F) {
                    f.muzzleProg[i] = -1.0F;
                    f.sigilAlpha[i] = 0.0F;
                    continue;
                }

                float baseR = FernBarrageSpell.BARRAGE_CIRCLE_SCALES[i] * SpellMath.BARRAGE_MINI_SIGIL_SCALE_MULT * f.formScale;
                Vec3d desiredD = SpellMath.computeBarrageCircleWorldPos(eyePosD, f.yRot, f.xRot, airborne, i, 1.0F, f.formScale);
                Vec3 desiredPos = new Vec3(desiredD.x(), desiredD.y(), desiredD.z());

                int hash = state.sigilShotSerial[i] * 73 + i * 31;
                double jitAmp = Math.min(0.14, baseR * 0.22);
                double jx = (((hash & 31) / 31.0) * 2.0 - 1.0) * jitAmp;
                double jy = ((((hash >>> 5) & 31) / 31.0) * 2.0 - 1.0) * jitAmp;
                desiredPos = desiredPos.add(haloRight.scale(jx)).add(haloUp.scale(jy));

                Vec3 circlePos = FernBarrageSpell.resolveClearCirclePos(living.level(), living, eyePos, desiredPos);
                double dSq = circlePos.distanceToSqr(camPos);
                float nFade = dSq < 1.44 ? Math.clamp((float) ((Math.sqrt(dSq) - 0.55) / 0.65), 0.0F, 1.0F) : 1.0F;

                f.positions[i] = circlePos;
                f.sigilAge[i] = sAge;
                f.sigilAlpha[i] = sAlpha;
                f.baseRadius[i] = baseR;
                f.nearFade[i] = nFade;
                f.muzzleProg[i] = mProg;
                f.drawOrder[f.activeCount] = i;
                f.distSq[f.activeCount] = dSq;
                f.activeCount++;
            }

            if (f.activeCount == 0) {
                continue;
            }

            // Sort far-to-near for clean translucent 3D depth layering
            for (int a = 1; a < f.activeCount; a++) {
                int keyIdx = f.drawOrder[a];
                double keyDist = f.distSq[a];
                int b = a - 1;
                while (b >= 0 && f.distSq[b] < keyDist) {
                    f.drawOrder[b + 1] = f.drawOrder[b];
                    f.distSq[b + 1] = f.distSq[b];
                    b--;
                }
                f.drawOrder[b + 1] = keyIdx;
                f.distSq[b + 1] = keyDist;
            }
            frameCount++;
        }
        return frameCount;
    }

    private static Vec3 resolveCasterAimPoint(LivingEntity living, Vec3 eyePos, float partialTick) {
        Vec3 look = living.getViewVector(partialTick).normalize();
        Vec3 aimPoint = eyePos.add(look.scale(34.0));
        HitResult aimClip = living.level().clip(new ClipContext(
                eyePos, aimPoint,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                living
        ));
        if (aimClip != null && aimClip.getType() != HitResult.Type.MISS) {
            aimPoint = aimClip.getLocation();
        }
        return aimPoint;
    }

    private static void orientCircleTowardAim(PoseStack poseStack, Vec3 circlePos, Vec3 aimPoint,
                                              float casterYRot, float casterXRot) {
        float finalYaw = casterYRot;
        float finalPitch = casterXRot;
        Vec3 toAim = aimPoint.subtract(circlePos);
        if (toAim.lengthSqr() > 4.0) {
            float aimYaw = (float) Math.toDegrees(Math.atan2(-toAim.x, toAim.z));
            float aimPitch = (float) Math.toDegrees(Math.atan2(-toAim.y, Math.hypot(toAim.x, toAim.z)));
            float dYaw = Math.clamp(Mth.wrapDegrees(aimYaw - casterYRot), -26.0F, 26.0F);
            float dPitch = Math.clamp(aimPitch - casterXRot, -26.0F, 26.0F);
            finalYaw = casterYRot + dYaw;
            finalPitch = Math.clamp(casterXRot + dPitch, -89.0F, 89.0F);
        }
        poseStack.rotateDegrees(Axis.YP, -finalYaw);
        poseStack.rotateDegrees(Axis.XP, finalPitch);
    }

    private static void emitCasterMiniSigils(
            PoseStack poseStack, VertexConsumer circleBuilder,
            CachedCasterFrame frame, Vec3 camPos, float gameTime, int miniSigilModeB
    ) {
        for (int n = 0; n < frame.activeCount; n++) {
            int i = frame.drawOrder[n];
            float sAlpha = frame.sigilAlpha[i] * frame.nearFade[i];
            if (sAlpha <= 0.005F) {
                continue;
            }

            float sAge = frame.sigilAge[i];
            float scaleEase = SpellMath.barrageMiniSigilScale(sAge);
            if (scaleEase <= 0.005F) {
                continue;
            }

            Vec3 circlePos = frame.positions[i];
            float baseR = frame.baseRadius[i];
            float fireProg = frame.muzzleProg[i];
            float recoilSin = fireProg >= 0.0F
                    ? Mth.sin(Math.clamp(fireProg * 2.2F, 0.0F, 1.0F) * (float) Math.PI)
                    : 0.0F;

            poseStack.pushPose();
            poseStack.translate(circlePos.x - camPos.x, circlePos.y - camPos.y, circlePos.z - camPos.z);
            orientCircleTowardAim(poseStack, circlePos, frame.aimPoint, frame.yRot, frame.xRot);
            if (recoilSin > 0.001F) {
                poseStack.translate(0.0F, 0.0F, -0.14F * recoilSin);
            }

            float snapSpin = (1.0F - (float) Math.exp(-sAge * 1.45F)) * 55.0F;
            float spin = (snapSpin + gameTime * (12.0F + (i % 6) * 2.5F)) * ((i & 1) == 0 ? 1.0F : -1.0F);
            poseStack.rotateDegrees(Axis.ZP, spin);

            float currentRadius = baseR * scaleEase * (1.0F + 0.10F * recoilSin);
            float baseAlpha = 236.0F + 19.0F * recoilSin;
            int alpha = Math.clamp(Math.round(baseAlpha * sAlpha), 0, 255);
            float stageT = ProceduralMagicCircleEmitter.barragePopInStageT(sAge, fireProg);
            int stageR = Math.clamp(Math.round(stageT * 255.0F), 0, 255);
            renderDisc(poseStack, circleBuilder, currentRadius, alpha, stageR, 255, miniSigilModeB);
            poseStack.popPose();
        }
    }

    private static void renderDisc(PoseStack poseStack, VertexConsumer builder, float radius, int alpha, int r, int g, int b) {
        Matrix4f mat = poseStack.last().pose();
        renderVertex(builder, mat, -radius, -radius, 0.0F, 0.0F, 1.0F, r, g, b, alpha);
        renderVertex(builder, mat,  radius, -radius, 0.0F, 1.0F, 1.0F, r, g, b, alpha);
        renderVertex(builder, mat,  radius,  radius, 0.0F, 1.0F, 0.0F, r, g, b, alpha);
        renderVertex(builder, mat, -radius,  radius, 0.0F, 0.0F, 0.0F, r, g, b, alpha);
    }

    private static void renderVertex(VertexConsumer builder, Matrix4f mat,
                                     float x, float y, float z, float u, float v,
                                     int r, int g, int b, int a) {
        builder.addVertex(mat, x, y, z)
                .setUv(u, v)
                .setColor(r, g, b, a);
    }
}
