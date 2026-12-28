// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.*;

/**
 * Studio MADHOUSE Pop-In-On-Fire Mini Sigil casting array renderer for Fern's Rapid Barrage & Corrupted Barrage.
 * Lightweight minimalist Mini Sigils pop in dynamically along the 24-slot Halo Arc right as each slot fires
 * (1.5t snap-in -> instant fire with zero compression phase -> brisk 8t dissolve), caching aim and wall-clear
 * positions once per caster per frame.
 */
public class ZoltraakBarrageArrayRenderer {

    private static final int POPIN_LEAD_TICKS = 1;
    private static final int SIGIL_LIFE_TICKS = (int) SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS; // 8 ticks
    private static final int MUZZLE_FLASH_TICKS = 5; // Instant 2-beat discharge (flash/cross glint + aftershock ring/sparks)

    public static class ArrayState {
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

    /** Per-frame cached caster Halo geometry shared between the Mini Sigil pass and the BARRAGE_ATLAS discharge pass. */
    private static final class CachedCasterFrame {
        LivingEntity living;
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
    private static final List<CachedCasterFrame> SCRATCH_FRAMES = new ArrayList<>(4);

    public record ActiveArrayLight(Vec3 centerWorld, Vec3 normal, float formScale, boolean dark, float power, float radius) {}

    public static List<ActiveArrayLight> getActiveArrayLights(Minecraft mc, float partialTick) {
        if (ACTIVE_ARRAYS.isEmpty() || mc == null || mc.level == null) {
            return Collections.emptyList();
        }
        List<LivingEntity> candidates = new ArrayList<>();
        if (mc.player != null && ACTIVE_ARRAYS.containsKey(mc.player.getUUID())) {
            candidates.add(mc.player);
        }
        for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
            if (p != mc.player && ACTIVE_ARRAYS.containsKey(p.getUUID())) {
                candidates.add(p);
            }
        }
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof QualBossEntity qual && !qual.isRemoved() && ACTIVE_ARRAYS.containsKey(qual.getUUID())) {
                candidates.add(qual);
            }
        }
        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }

        List<ActiveArrayLight> out = new ArrayList<>(candidates.size());
        for (LivingEntity living : candidates) {
            ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
            if (state == null) {
                continue;
            }
            float sigilSum = 0.0f;
            float fireSum = 0.0f;
            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                if (state.sigilLifeTicks[i] > 0) {
                    float age = (float) SIGIL_LIFE_TICKS - Math.max(0.0f, state.sigilLifeTicks[i] - partialTick);
                    sigilSum += SpellMath.barrageMiniSigilAlpha(age);
                }
                if (state.muzzleTicks[i] > 0) {
                    fireSum += Mth.clamp((state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0f, 1.0f);
                }
            }
            float activity = Mth.clamp(sigilSum * 0.14f, 0.0f, 1.0f);
            if (activity <= 0.01f && fireSum <= 0.01f) {
                continue;
            }
            float fireActivity = Mth.clamp(fireSum * 0.32f, 0.0f, 1.0f);
            float formScale = FernBarrageSpell.getFormationScale(living);
            Vec3 eyePos = living.getEyePosition(partialTick);
            Vec3 forward = living.getViewVector(partialTick);
            if (forward.lengthSqr() < 1.0E-5) {
                forward = new Vec3(0.0, 0.0, 1.0);
            } else {
                forward = forward.normalize();
            }
            Vec3 centerWorld = eyePos.add(forward.scale(0.9 * formScale)).add(0.0, 1.9 * formScale, 0.0);
            float power = Mth.clamp(activity * 0.78f + fireActivity * 0.52f, 0.0f, 1.28f);
            float radius = Math.max(11.0f, 16.5f * formScale);
            out.add(new ActiveArrayLight(centerWorld, forward, formScale, state.colorTheme == 1, power, radius));
        }
        return out;
    }

    public static void resetState() {
        ACTIVE_ARRAYS.clear();
        clearDeferred();
    }

    public static void onCircleFired(LivingEntity caster, int circleIndex) {
        if (caster == null || circleIndex < 0 || circleIndex >= FernBarrageSpell.BARRAGE_CIRCLE_COUNT) return;
        ArrayState state = ACTIVE_ARRAYS.computeIfAbsent(caster.getUUID(), k -> new ArrayState());
        long tick = caster.level() != null ? caster.level().getGameTime() : Long.MIN_VALUE;
        // If this slot wasn't freshly pre-popped by client prediction (e.g. Qual Boss or remote caster),
        // snap it straight to peak pop-in (age ~ 1.0t) so it fires instantaneously with zero delay.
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

    public static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE_ARRAYS.clear();
            return;
        }

        long currentTick = mc.level.getGameTime();
        Iterator<Map.Entry<UUID, ArrayState>> iter = ACTIVE_ARRAYS.entrySet().iterator();

        while (iter.hasNext()) {
            Map.Entry<UUID, ArrayState> entry = iter.next();
            ArrayState state = entry.getValue();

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

        // Pre-sync active barrage casters at tick time so Forward Shader Packs uploading at AFTER_SKY
        // see fresh Pop-In Mini Sigil array lights with zero 1-frame delay and zero heap alloc.
        if (mc.player != null) {
            SCRATCH_TICK_ENTITIES.clear();
            syncActiveCastersForTick(mc, currentTick, SCRATCH_TICK_ENTITIES);
            SCRATCH_TICK_ENTITIES.clear();
        }
    }

    private static boolean syncActiveCastersForTick(Minecraft mc, long gameTick, List<LivingEntity> outEntities) {
        List<LivingEntity> checkEntities = (outEntities != null) ? outEntities : SCRATCH_TICK_ENTITIES;
        if (outEntities == null) {
            checkEntities.clear();
        }
        checkEntities.add(mc.player);
        for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
            if (p != mc.player && p.distanceToSqr(mc.player) < 256.0 * 256.0) {
                checkEntities.add(p);
            }
        }
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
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

            if (living == mc.player) {
                if (ClientMagicData.isCasting()) {
                    String spellId = ClientMagicData.getCastingSpellId();
                    if (spellId != null && (spellId.equals("zoltraak_cinematic:zoltraak_barrage") || spellId.endsWith("zoltraak_barrage"))) {
                        isBarrage = true;
                        colorTheme = 0;
                    } else if (spellId != null && (spellId.equals("zoltraak_cinematic:corrupted_barrage") || spellId.endsWith("corrupted_barrage"))) {
                        isBarrage = true;
                        colorTheme = 1;
                    }
                }
            } else if (living instanceof QualBossEntity qual) {
                if (qual.getCastingState() == QualBossEntity.CAST_STATE_BARRAGE) {
                    isBarrage = true;
                    colorTheme = 1;
                }
            } else {
                SyncedSpellData synced = ClientMagicData.getSyncedSpellData(living);
                if (synced != null && synced.isCasting()) {
                    String spellId = synced.getCastingSpellId();
                    if (spellId != null && (spellId.equals("zoltraak_cinematic:zoltraak_barrage") || spellId.endsWith("zoltraak_barrage"))) {
                        isBarrage = true;
                        colorTheme = 0;
                    } else if (spellId != null && (spellId.equals("zoltraak_cinematic:corrupted_barrage") || spellId.endsWith("corrupted_barrage"))) {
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
                    // Pop-In-On-Fire: trigger each Mini Sigil 1 tick before its scheduled launch (zero pre-fire charge phase!)
                    int futureElapsed = state.castElapsedTicks + POPIN_LEAD_TICKS;
                    if (futureElapsed >= SpellMath.BARRAGE_INITIAL_DELAY) {
                        int futureStep = futureElapsed - SpellMath.BARRAGE_INITIAL_DELAY;
                        int cycleTicks = Math.max(2, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageFireInterval());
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

    private static PoseStack deferredPose;
    private static org.joml.Matrix4f deferredModelView;
    private static org.joml.Matrix4f deferredProjection;
    private static Camera deferredCamera;
    private static float deferredPartial;
    private static final List<LivingEntity> deferredEntities = new ArrayList<>();

    public static boolean hasDeferredDraw() {
        return deferredPose != null && !deferredEntities.isEmpty();
    }

    public static void clearDeferred() {
        deferredPose = null;
        deferredModelView = null;
        deferredProjection = null;
        deferredCamera = null;
        deferredEntities.clear();
    }

    public static void renderIrisPhase1(MultiBufferSource.BufferSource bufferSource, org.joml.Matrix4fStack modelView) {
        if (!hasDeferredDraw() || !ZoltraakCinematicClientConfig.isWorldGlowActive(true)) return;
        modelView.set(deferredModelView);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(deferredProjection, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);

        float bloomScale = ZoltraakCinematicClientConfig.getBarrageGlow();
        ZoltraakRenderPass.renderIrisScaled(bufferSource, bloomScale,
                () -> renderCirclesInternal(deferredPose, bufferSource, deferredCamera, deferredPartial, deferredEntities, true));
    }

    public static void renderDeferred(MultiBufferSource.BufferSource bufferSource, org.joml.Matrix4fStack modelView) {
        if (!hasDeferredDraw()) return;
        modelView.set(deferredModelView);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(deferredProjection, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);

        renderCirclesAndFlashes(deferredPose, bufferSource, deferredCamera, deferredPartial, deferredEntities);
    }

    public static void renderArray(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        if (ShaderCompatibility.isShadowPass()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        float partialTick = (float) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        PoseStack poseStack = event.getPoseStack();

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        long gameTick = mc.level.getGameTime();

        List<LivingEntity> checkEntities = new ArrayList<>();
        boolean anyActive = syncActiveCastersForTick(mc, gameTick, checkEntities);

        if (!anyActive) {
            clearDeferred();
            return;
        }

        if (ZoltraakRenderPass.shouldDefer()) {
            deferredPose = new PoseStack();
            deferredPose.last().pose().set(poseStack.last().pose());
            deferredPose.last().normal().set(poseStack.last().normal());
            deferredModelView = new org.joml.Matrix4f(RenderSystem.getModelViewMatrix());
            deferredProjection = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
            deferredCamera = camera;
            deferredPartial = partialTick;
            deferredEntities.clear();
            deferredEntities.addAll(checkEntities);
            return;
        }

        renderCirclesAndFlashes(poseStack, bufferSource, camera, partialTick, checkEntities);
    }

    private static void renderCirclesAndFlashes(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
                                                Camera camera, float partialTick, List<LivingEntity> checkEntities) {
        if (ZoltraakCinematicClientConfig.getBarrageGlow() <= 0.004f) return;
        renderCirclesInternal(poseStack, bufferSource, camera, partialTick, checkEntities, false);
    }

    private static CachedCasterFrame acquireFrame(int index) {
        while (SCRATCH_FRAMES.size() <= index) {
            SCRATCH_FRAMES.add(new CachedCasterFrame());
        }
        return SCRATCH_FRAMES.get(index);
    }

    /** Computes aimPoint and wall-clear Mini Sigil positions ONCE per caster per frame for active slots only. */
    private static int buildCachedCasterFrames(List<LivingEntity> checkEntities, Vec3 camPos, float partialTick, boolean sortFarToNear) {
        int frameCount = 0;
        for (int eIdx = 0; eIdx < checkEntities.size(); eIdx++) {
            LivingEntity living = checkEntities.get(eIdx);
            ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
            if (state == null || !state.hasAnyActiveVisual()) continue;

            CachedCasterFrame f = acquireFrame(frameCount);
            f.living = living;
            f.state = state;
            f.dark = state.colorTheme == 1;
            f.yRot = living.getViewYRot(partialTick);
            f.xRot = living.getViewXRot(partialTick);
            f.formScale = FernBarrageSpell.getFormationScale(living);
            f.activeCount = 0;

            Vec3 eyePos = living.getEyePosition(partialTick);
            f.aimPoint = resolveCasterAimPoint(living, eyePos, partialTick);
            boolean airborne = !living.onGround();

            // Halo-plane basis for organic per-shot micro-jitter (keeps bolts inside the Mini Sigil aperture)
            float arrayPitch = SpellMath.computeBarragePitchDegrees(f.xRot, airborne);
            Vec3 haloForward = Vec3.directionFromRotation(arrayPitch, f.yRot).normalize();
            Vec3 haloRight = Vec3.directionFromRotation(0.0f, f.yRot + 90.0f).normalize();
            Vec3 haloUpRaw = haloRight.cross(haloForward);
            Vec3 haloUp = haloUpRaw.lengthSqr() > 1.0e-5 ? haloUpRaw.normalize() : new Vec3(0.0, 1.0, 0.0);

            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                boolean hasSigil = state.sigilLifeTicks[i] > 0;
                boolean hasMuzzle = state.muzzleTicks[i] > 0;
                if (!hasSigil && !hasMuzzle) {
                    f.muzzleProg[i] = -1.0f;
                    f.sigilAlpha[i] = 0.0f;
                    continue;
                }

                float sAge = hasSigil
                        ? ((float) SIGIL_LIFE_TICKS - Math.max(0.0f, state.sigilLifeTicks[i] - partialTick))
                        : SpellMath.BARRAGE_MINI_SIGIL_LIFE_TICKS;
                float sAlpha = hasSigil ? SpellMath.barrageMiniSigilAlpha(sAge) : 0.0f;
                float mProg = hasMuzzle
                        ? Mth.clamp(1.0f - (state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0f, 1.0f)
                        : -1.0f;
                if (sAlpha <= 0.005f && mProg < 0.0f) {
                    f.muzzleProg[i] = -1.0f;
                    f.sigilAlpha[i] = 0.0f;
                    continue;
                }

                float baseR = FernBarrageSpell.BARRAGE_CIRCLE_SCALES[i] * SpellMath.BARRAGE_MINI_SIGIL_SCALE_MULT * f.formScale;
                Vec3 desiredPos = SpellMath.computeBarrageCircleWorldPos(eyePos, f.yRot, f.xRot, airborne, i, 1.0f, f.formScale);

                // Subtle deterministic per-volley organic micro-jitter (<= 0.14m, preserves >= 0.29m rim clearance at full size)
                int hash = state.sigilShotSerial[i] * 73 + i * 31;
                double jitAmp = Math.min(0.14, baseR * 0.22);
                double jx = (((hash & 31) / 31.0) * 2.0 - 1.0) * jitAmp;
                double jy = ((((hash >>> 5) & 31) / 31.0) * 2.0 - 1.0) * jitAmp;
                desiredPos = desiredPos.add(haloRight.scale(jx)).add(haloUp.scale(jy));

                Vec3 circlePos = FernBarrageSpell.resolveClearCirclePos(living.level(), living, eyePos, desiredPos);
                double dSq = circlePos.distanceToSqr(camPos);
                // Smooth proximity fade when tight caves pull a sigil within 1.2m of the camera lens
                float nFade = dSq < 1.44 ? Mth.clamp((float) ((Math.sqrt(dSq) - 0.55) / 0.65), 0.0f, 1.0f) : 1.0f;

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

            // Translucent Mini Sigils draw far-to-near (insertion sort on <= 24 items) for clean 3D depth layering
            if (sortFarToNear && f.activeCount > 1) {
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
            }
            frameCount++;
        }
        return frameCount;
    }

    private static void renderCirclesInternal(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
                                              Camera camera, float partialTick, List<LivingEntity> checkEntities,
                                              boolean irisBridge) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 camPos = camera.getPosition();
        int gameTick = mc.player != null ? mc.player.tickCount : 0;
        float gameTime = gameTick + partialTick;
        float bloomScale = ZoltraakCinematicClientConfig.getBarrageGlow();
        int unifiedModeB = Math.round(ProceduralMagicCircleEmitter.encodeLayerMode(
                ProceduralMagicCircleEmitter.LAYER_UNIFIED, false) * 255.0f);

        int frameCount = buildCachedCasterFrames(checkEntities, camPos, partialTick, !irisBridge);
        if (frameCount <= 0) return;

        if (irisBridge) {
            RenderType activeIrisType = ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD;
            VertexConsumer activeIrisVc = bufferSource.getBuffer(activeIrisType);
            for (int fi = 0; fi < frameCount; fi++) {
                emitCasterMiniSigils(poseStack, activeIrisVc, SCRATCH_FRAMES.get(fi), camPos, gameTime, unifiedModeB, true);
            }
            bufferSource.endBatch(activeIrisType);
            return;
        }

        // Pass 1 & 2: Full-Detail Original Procedural SDF Circles (Pop-In-On-Fire) grouped by color theme (1-2 draw calls)
        for (int passTheme = 0; passTheme <= 1; passTheme++) {
            boolean wantDark = passTheme == 1;
            RenderType circleType = wantDark ? ZoltraakRenderTypes.BLACK_CIRCLE : ZoltraakRenderTypes.ZOL_CIRCLE;
            VertexConsumer circleBuilder = null;
            for (int fi = 0; fi < frameCount; fi++) {
                CachedCasterFrame frame = SCRATCH_FRAMES.get(fi);
                if (frame.dark != wantDark) continue;
                if (circleBuilder == null) {
                    circleBuilder = bufferSource.getBuffer(circleType);
                }
                emitCasterMiniSigils(poseStack, circleBuilder, frame, camPos, gameTime, unifiedModeB, false);
            }
            if (circleBuilder != null) {
                ZoltraakRenderPass.endBatchWithBloom(bufferSource, circleType, bloomScale);
            }
        }

        // Pass 3: Instant 2-Beat Muzzle Discharge + O(1) Analytic Sparks (reuses cached positions — zero extra raycasts!)
        VertexConsumer fxBuilder = null;
        for (int fi = 0; fi < frameCount; fi++) {
            CachedCasterFrame frame = SCRATCH_FRAMES.get(fi);
            int darkG = frame.dark ? 255 : 0;
            for (int n = 0; n < frame.activeCount; n++) {
                int i = frame.drawOrder[n];
                float fireProg = frame.muzzleProg[i];
                if (fireProg < 0.0f) continue;

                float fxAlphaFloat = (1.0f - Mth.clamp((fireProg - 0.68f) / 0.32f, 0.0f, 1.0f)) * frame.nearFade[i];
                if (fxAlphaFloat <= 0.01f) continue;

                if (fxBuilder == null) {
                    fxBuilder = bufferSource.getBuffer(ZoltraakRenderTypes.BARRAGE_ATLAS);
                }

                Vec3 circlePos = frame.positions[i];
                float zOffset = 0.09f + fireProg * 0.16f;
                poseStack.pushPose();
                poseStack.translate(circlePos.x - camPos.x, circlePos.y - camPos.y, circlePos.z - camPos.z);
                orientCircleTowardAim(poseStack, circlePos, frame.aimPoint, frame.yRot, frame.xRot);
                poseStack.translate(0.0f, 0.0f, zOffset);

                int progR = Mth.clamp(Math.round(fireProg * 255.0f), 0, 255);
                int seedB = ((i * 37) + (frame.state.sigilShotSerial[i] * 53)) & 255;
                int fxAlpha = Mth.clamp(Math.round(238.0f * fxAlphaFloat), 0, 255);
                renderDisc(poseStack, fxBuilder, frame.baseRadius[i] * 1.44f, fxAlpha, progR, darkG, seedB);
                poseStack.popPose();
            }
        }
        if (fxBuilder != null) {
            ZoltraakRenderPass.endBatchWithBloom(bufferSource, ZoltraakRenderTypes.BARRAGE_ATLAS, bloomScale);
        }
    }

    private static Vec3 resolveCasterAimPoint(LivingEntity living, Vec3 eyePos, float partialTick) {
        Vec3 look = living.getViewVector(partialTick).normalize();
        Vec3 aimPoint = eyePos.add(look.scale(34.0));
        net.minecraft.world.phys.HitResult aimClip = living.level().clip(new net.minecraft.world.level.ClipContext(
                eyePos, aimPoint,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                living
        ));
        if (aimClip != null && aimClip.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            aimPoint = aimClip.getLocation();
        }
        return aimPoint;
    }

    /** Orients a circle quad cleanly toward the actual aim point (clamped +/-26 deg from caster view to avoid flips). */
    private static void orientCircleTowardAim(PoseStack poseStack, Vec3 circlePos, Vec3 aimPoint,
                                              float casterYRot, float casterXRot) {
        float finalYaw = casterYRot;
        float finalPitch = casterXRot;
        Vec3 toAim = aimPoint.subtract(circlePos);
        if (toAim.lengthSqr() > 4.0) {
            float aimYaw = (float) Math.toDegrees(Math.atan2(-toAim.x, toAim.z));
            float aimPitch = (float) Math.toDegrees(Math.atan2(-toAim.y, Math.hypot(toAim.x, toAim.z)));
            float dYaw = Mth.clamp(Mth.wrapDegrees(aimYaw - casterYRot), -26.0f, 26.0f);
            float dPitch = Mth.clamp(aimPitch - casterXRot, -26.0f, 26.0f);
            finalYaw = casterYRot + dYaw;
            finalPitch = Mth.clamp(casterXRot + dPitch, -89.0f, 89.0f);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(-finalYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(finalPitch));
    }

    private static void emitCasterMiniSigils(PoseStack poseStack, VertexConsumer circleBuilder,
                                             CachedCasterFrame frame, Vec3 camPos,
                                             float gameTime, int miniSigilModeB, boolean irisBridge) {
        boolean black = frame.dark;
        for (int n = 0; n < frame.activeCount; n++) {
            int i = frame.drawOrder[n];
            float sAlpha = frame.sigilAlpha[i] * frame.nearFade[i];
            if (sAlpha <= 0.005f) continue;

            float sAge = frame.sigilAge[i];
            float scaleEase = SpellMath.barrageMiniSigilScale(sAge);
            if (scaleEase <= 0.005f) continue;

            Vec3 circlePos = frame.positions[i];
            float baseR = frame.baseRadius[i];
            float fireProg = frame.muzzleProg[i];
            float recoilSin = fireProg >= 0.0f
                    ? Mth.sin(Mth.clamp(fireProg * 2.2f, 0.0f, 1.0f) * (float) Math.PI)
                    : 0.0f;

            poseStack.pushPose();
            poseStack.translate(circlePos.x - camPos.x, circlePos.y - camPos.y, circlePos.z - camPos.z);
            orientCircleTowardAim(poseStack, circlePos, frame.aimPoint, frame.yRot, frame.xRot);
            if (recoilSin > 0.001f) {
                poseStack.translate(0.0f, 0.0f, -0.14f * recoilSin);
            }

            // Crisp snap-in spin whip settling immediately into brisk steady rotation
            float snapSpin = (1.0f - (float) Math.exp(-sAge * 1.45f)) * 55.0f;
            float spin = (snapSpin + gameTime * (12.0f + (i % 6) * 2.5f)) * ((i & 1) == 0 ? 1.0f : -1.0f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(spin));

            float currentRadius = baseR * scaleEase * (1.0f + 0.10f * recoilSin);

            if (irisBridge) {
                float a = 0.68f * sAlpha;
                if (a > 0.015f && currentRadius > 0.01f) {
                    float guard = ZoltraakRenderPass.irisFadeGuard(sAlpha);
                    // Unified Studio MADHOUSE Iris Phase 1 Palette (Zero Magenta): Ice-Cyan (#B7EBF9/#ADECFC) + Cold Indigo-Periwinkle (#7463D5)
                    float cr = (black ? 0.678f : 0.718f) * guard;
                    float cg = (black ? 0.925f : 0.922f) * guard;
                    float cb = (black ? 0.990f : 0.976f) * guard;
                    float haloR = (black ? 0.455f : 0.302f) * guard;
                    float haloG = (black ? 0.390f : 0.651f) * guard;
                    float haloB = (black ? 0.835f : 1.000f) * guard;
                    Matrix4f mat = poseStack.last().pose();
                    Vec3 uUnit = new Vec3(1.0, 0.0, 0.0);
                    Vec3 vUnit = new Vec3(0.0, 1.0, 0.0);
                    ZoltraakRenderPass.emitFeatheredRing(
                            circleBuilder, mat, Vec3.ZERO, uUnit, vUnit,
                            currentRadius * 0.78, currentRadius * 0.93, currentRadius * 1.12, 20,
                            haloR, haloG, haloB, 0.38f * sAlpha
                    );
                    ZoltraakRenderPass.emitFeatheredStarBurst(
                            circleBuilder, mat, Vec3.ZERO, uUnit, vUnit, currentRadius * 0.72,
                            cr, cg, cb, 0.42f * sAlpha
                    );
                    if (fireProg >= 0.0f) {
                        float fireFade = (1.0f - fireProg) * sAlpha;
                        float shockR = currentRadius * (1.02f + fireProg * 0.40f);
                        ZoltraakRenderPass.emitFeatheredRing(
                                circleBuilder, mat, new Vec3(0.0, 0.0, 0.12), uUnit, vUnit,
                                shockR * 0.88, shockR, shockR * 1.14, 20,
                                cr, cg, cb, 0.62f * fireFade
                        );
                    }
                }
            } else {
                float baseAlpha = 236.0f + 19.0f * recoilSin;
                int alpha = Mth.clamp(Math.round(baseAlpha * sAlpha), 0, 255);
                float stageT = ProceduralMagicCircleEmitter.barragePopInStageT(sAge, fireProg);
                int stageR = Mth.clamp(Math.round(stageT * 255.0f), 0, 255);
                renderDisc(poseStack, circleBuilder, currentRadius, alpha, stageR, 255, miniSigilModeB);
            }
            poseStack.popPose();
        }
    }

    private static void renderDisc(PoseStack poseStack, VertexConsumer builder, float radius, int alpha, int r, int g, int b) {
        Matrix4f mat = poseStack.last().pose();

        renderVertex(builder, mat, -radius, -radius, 0, 0.0f, 1.0f, r, g, b, alpha);
        renderVertex(builder, mat,  radius, -radius, 0, 1.0f, 1.0f, r, g, b, alpha);
        renderVertex(builder, mat,  radius,  radius, 0, 1.0f, 0.0f, r, g, b, alpha);
        renderVertex(builder, mat, -radius,  radius, 0, 0.0f, 0.0f, r, g, b, alpha);
    }

    private static void renderVertex(VertexConsumer builder, Matrix4f mat,
                                     float x, float y, float z, float u, float v,
                                     int r, int g, int b, int a) {
        builder.addVertex(mat, x, y, z)
                .setUv(u, v)
                .setColor(r, g, b, a);
    }
}
