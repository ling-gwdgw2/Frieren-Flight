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
 * 24-circle casting array renderer for Fern's Grand Barrage (outer arc, wings, and inner cross).
 * Tilts circles toward aim target, clears the center in first-person, and adds muzzle shockwaves.
 */
public class ZoltraakBarrageArrayRenderer {

    public static class ArrayState {
        public int introTicks = 0;
        public int prevIntroTicks = 0;
        public int castElapsedTicks = 0;
        public final int[] telegraphTicks = new int[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final int[] muzzleTicks = new int[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final long[] telegraphSetTick = new long[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public final long[] muzzleSetTick = new long[FernBarrageSpell.BARRAGE_CIRCLE_COUNT];
        public long lastSeenTick = -1L;
        public long lastIntroTick = Long.MIN_VALUE;
        public int colorTheme = 0;
        public boolean wasCasting = false;

        public ArrayState() {
            Arrays.fill(telegraphSetTick, Long.MIN_VALUE);
            Arrays.fill(muzzleSetTick, Long.MIN_VALUE);
        }
    }

    private static final Map<UUID, ArrayState> ACTIVE_ARRAYS = new HashMap<>();
    private static final List<LivingEntity> SCRATCH_TICK_ENTITIES = new ArrayList<>(4);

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
            if (state == null || (state.introTicks <= 0 && state.prevIntroTicks <= 0)) {
                continue;
            }
            float introTime = computeIntroTimeTicks(state, partialTick);
            float introFrac = Mth.clamp(introTime / (float) Math.max(1, SpellMath.BARRAGE_BLOOM_TICKS), 0.0f, 1.0f);
            if (introFrac <= 0.01f) {
                continue;
            }
            float fireSum = 0.0f;
            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                if (state.muzzleTicks[i] > 0) {
                    fireSum += Mth.clamp((state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0f, 1.0f);
                }
            }
            float fireActivity = Mth.clamp(fireSum * 0.35f, 0.0f, 1.0f);
            float formScale = FernBarrageSpell.getFormationScale(living);
            Vec3 eyePos = living.getEyePosition(partialTick);
            Vec3 forward = living.getViewVector(partialTick);
            if (forward.lengthSqr() < 1.0E-5) {
                forward = new Vec3(0.0, 0.0, 1.0);
            } else {
                forward = forward.normalize();
            }
            Vec3 centerWorld = eyePos.add(forward.scale(0.9 * formScale)).add(0.0, 1.9 * formScale, 0.0);
            float power = Mth.clamp(introFrac * (0.72f + 0.52f * fireActivity), 0.0f, 1.35f);
            float radius = Math.max(12.0f, 18.0f * formScale);
            out.add(new ActiveArrayLight(centerWorld, forward, formScale, state.colorTheme == 1, power, radius));
        }
        return out;
    }

    public static void resetState() {
        ACTIVE_ARRAYS.clear();
        clearDeferred();
    }

    private static final int TELEGRAPH_LEAD_TICKS = 3;
    private static final int MUZZLE_FLASH_TICKS = 8; // Beats 2+3: 4t dual muzzle/rim eruption + 4t razor aftershock ring

    public static void onCircleFired(LivingEntity caster, int circleIndex) {
        if (caster == null || circleIndex < 0 || circleIndex >= FernBarrageSpell.BARRAGE_CIRCLE_COUNT) return;
        ArrayState state = ACTIVE_ARRAYS.computeIfAbsent(caster.getUUID(), k -> new ArrayState());
        state.telegraphTicks[circleIndex] = 0;
        state.muzzleTicks[circleIndex] = MUZZLE_FLASH_TICKS;
        if (caster.level() != null) {
            long tick = caster.level().getGameTime();
            state.muzzleSetTick[circleIndex] = tick;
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

            // Tick telegraph and muzzle/aftershock timers, skipping entries freshly stamped on this same gameTick
            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                if (state.telegraphTicks[i] > 0 && state.telegraphSetTick[i] != currentTick) {
                    state.telegraphTicks[i]--;
                }
                if (state.muzzleTicks[i] > 0 && state.muzzleSetTick[i] != currentTick) {
                    state.muzzleTicks[i]--;
                }
            }

            // Clean up stale arrays if not updated within 10 ticks (monotonic level gameTime survives player respawn)
            if (state.lastSeenTick >= 0 && (currentTick < state.lastSeenTick || currentTick - state.lastSeenTick > 10L)) {
                iter.remove();
            }
        }

        // Pre-sync active barrage casters at tick time so Forward Shader Packs uploading at AFTER_SKY
        // (e.g. Complementary r5) see fresh 24-circle array lights with zero 1-frame delay and zero heap alloc.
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

            boolean newTick = state.lastIntroTick != gameTick;
            if (isBarrage) {
                state.colorTheme = colorTheme;
                boolean justStarted = !state.wasCasting;
                state.wasCasting = true;
                if (justStarted) {
                    state.castElapsedTicks = 0;
                }
                if (newTick) {
                    state.lastIntroTick = gameTick;
                    state.prevIntroTicks = state.introTicks;
                    if (state.introTicks < SpellMath.BARRAGE_BLOOM_TICKS) state.introTicks++;
                    // Client-predicted 3-tick Pre-Fire Telegraph matching server sequential firing cadence
                    int futureElapsed = state.castElapsedTicks + TELEGRAPH_LEAD_TICKS;
                    if (futureElapsed >= SpellMath.BARRAGE_INITIAL_DELAY) {
                        int futureStep = futureElapsed - SpellMath.BARRAGE_INITIAL_DELAY;
                        int cycleTicks = Math.max(2, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageFireInterval());
                        int prevShots = SpellMath.barrageScheduledShotsBefore(futureStep, cycleTicks);
                        int currShots = SpellMath.barrageScheduledShotsBefore(futureStep + 1, cycleTicks);
                        for (int shot = prevShots; shot < currShots; shot++) {
                            int idx = SpellMath.barrageCircleIndexForShot(shot);
                            if (state.muzzleTicks[idx] <= 2) {
                                state.telegraphTicks[idx] = TELEGRAPH_LEAD_TICKS;
                                state.telegraphSetTick[idx] = gameTick;
                            }
                        }
                    }
                    state.castElapsedTicks++;
                }
            } else {
                if (state.wasCasting) {
                    state.wasCasting = false;
                    state.castElapsedTicks = 0;
                    Arrays.fill(state.telegraphTicks, 0);
                }
                if (newTick) {
                    state.lastIntroTick = gameTick;
                    state.prevIntroTicks = state.introTicks;
                    state.introTicks = Math.max(0, state.introTicks - 2);
                }
            }

            if (state.introTicks > 0 || state.prevIntroTicks > 0) {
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

        // Check local player, nearby players, and nearby Qual Bosses casting Corrupted Barrage
        // (tick-gated inside syncActiveCastersForTick so animation speed is FPS-independent)
        List<LivingEntity> checkEntities = new ArrayList<>();
        boolean anyActive = syncActiveCastersForTick(mc, gameTick, checkEntities);

        if (!anyActive) {
            clearDeferred();
            return;
        }

        // Universal Deferred Pipeline: defer to AFTER_LEVEL (both Vanilla & Iris/Oculus) so water, clouds & weather never swallow the 24-circle matrix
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

        // Standard pass (shaders disabled)
        renderCirclesAndFlashes(poseStack, bufferSource, camera, partialTick, checkEntities);
    }

    private static void renderCirclesAndFlashes(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
                                                Camera camera, float partialTick, List<LivingEntity> checkEntities) {
        if (ZoltraakCinematicClientConfig.getBarrageGlow() <= 0.004f) return;
        renderCirclesInternal(poseStack, bufferSource, camera, partialTick, checkEntities, false);
    }

    private static float computeIntroTimeTicks(ArrayState state, float partialTick) {
        return Mth.clamp(Mth.lerp(partialTick, state.prevIntroTicks, state.introTicks), 0.0f, (float) SpellMath.BARRAGE_BLOOM_TICKS);
    }

    private static float computeCircleBloom(ArrayState state, float introTimeTicks, int circleIndex) {
        float bloom = SpellMath.barrageCircleBloomProgress(introTimeTicks, circleIndex);
        if (state.muzzleTicks[circleIndex] > 0) {
            return 1.0f;
        }
        return bloom;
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
        int unifiedModeB = (int) (ProceduralMagicCircleEmitter.encodeLayerMode(
                ProceduralMagicCircleEmitter.LAYER_UNIFIED, false) * 255.0f);

        if (irisBridge) {
            RenderType activeIrisType = ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD;
            VertexConsumer activeIrisVc = bufferSource.getBuffer(activeIrisType);
            for (LivingEntity living : checkEntities) {
                ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
                if (state == null || (state.introTicks <= 0 && state.prevIntroTicks <= 0)) continue;
                float introTime = computeIntroTimeTicks(state, partialTick);
                if (introTime <= 0.001f) continue;
                emitCasterCircles(poseStack, activeIrisVc, living, state, camPos, partialTick, gameTime, introTime, unifiedModeB, true);
            }
            bufferSource.endBatch(activeIrisType);
            return;
        }

        // Group non-Iris circles by color theme so mixed-theme casters never interleave RenderTypes and bypass bloomScale
        for (int passTheme = 0; passTheme <= 1; passTheme++) {
            RenderType circleType = passTheme == 1 ? ZoltraakRenderTypes.BLACK_CIRCLE : ZoltraakRenderTypes.ZOL_CIRCLE;
            VertexConsumer circleBuilder = null;
            for (LivingEntity living : checkEntities) {
                ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
                if (state == null || state.colorTheme != passTheme || (state.introTicks <= 0 && state.prevIntroTicks <= 0)) continue;
                float introTime = computeIntroTimeTicks(state, partialTick);
                if (introTime <= 0.001f) continue;
                if (circleBuilder == null) {
                    circleBuilder = bufferSource.getBuffer(circleType);
                }
                emitCasterCircles(poseStack, circleBuilder, living, state, camPos, partialTick, gameTime, introTime, unifiedModeB, false);
            }
            if (circleBuilder != null) {
                ZoltraakRenderPass.endBatchWithBloom(bufferSource, circleType, bloomScale);
            }
        }

        boolean anyFx = false;
        VertexConsumer fxBuilder = null;
        boolean anyPrecursor = false;
        VertexConsumer lightBuilder = null;
        for (LivingEntity living : checkEntities) {
            ArrayState state = ACTIVE_ARRAYS.get(living.getUUID());
            if (state == null || (state.introTicks <= 0 && state.prevIntroTicks <= 0)) continue;

            float introTime = computeIntroTimeTicks(state, partialTick);
            if (introTime <= 0.001f) continue;
            Vec3 eyePos = living.getEyePosition(partialTick);
            float yRot = living.getViewYRot(partialTick);
            float xRot = living.getViewXRot(partialTick);
            boolean airborne = !living.onGround();
            float formScale = FernBarrageSpell.getFormationScale(living);
            boolean isDark = state.colorTheme == 1;
            int darkG = isDark ? 255 : 0;

            Vec3 aimPoint = resolveCasterAimPoint(living, eyePos, partialTick);

            for (int i = 0; i < FernBarrageSpell.BARRAGE_CIRCLE_COUNT; i++) {
                boolean hasMuzzle = state.muzzleTicks[i] > 0;
                boolean hasTelegraph = !hasMuzzle && state.telegraphTicks[i] > 0;
                if (!hasMuzzle && !hasTelegraph) continue;

                float circleBloom = computeCircleBloom(state, introTime, i);
                if (hasTelegraph && circleBloom <= 0.12f) continue;

                float phaseProg;
                float fxAlphaFloat;
                float zOffset;
                if (hasTelegraph) {
                    float teleProg = Mth.clamp(1.0f - (state.telegraphTicks[i] - partialTick) / (float) TELEGRAPH_LEAD_TICKS, 0.0f, 1.0f);
                    phaseProg = teleProg * 0.35f; // Beat 1 [0.00..0.35]
                    fxAlphaFloat = 0.85f * Mth.clamp(teleProg * 1.35f, 0.15f, 1.0f) * circleBloom;
                    zOffset = 0.08f;
                } else {
                    float fireProg = Mth.clamp(1.0f - (state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0f, 1.0f);
                    phaseProg = 0.35f + fireProg * 0.65f; // Beat 2 [0.35..0.68] -> Beat 3 [0.68..1.00]
                    fxAlphaFloat = 1.0f - Mth.clamp((fireProg - 0.72f) / 0.28f, 0.0f, 1.0f);
                    zOffset = 0.12f + fireProg * 0.20f;
                }
                if (fxAlphaFloat <= 0.01f) continue;

                float fanScale = SpellMath.barrageCircleFanScale(circleBloom);
                float baseR = FernBarrageSpell.BARRAGE_CIRCLE_SCALES[i] * formScale;
                Vec3 desiredPos = SpellMath.computeBarrageCircleWorldPos(eyePos, yRot, xRot, airborne, i, fanScale, formScale);
                Vec3 circlePos = FernBarrageSpell.resolveClearCirclePos(living.level(), living, eyePos, desiredPos);

                if (fxBuilder == null) {
                    fxBuilder = bufferSource.getBuffer(ZoltraakRenderTypes.BARRAGE_ATLAS);
                    anyFx = true;
                }

                poseStack.pushPose();
                poseStack.translate(circlePos.x - camPos.x, circlePos.y - camPos.y, circlePos.z - camPos.z);
                orientCircleTowardAim(poseStack, circlePos, aimPoint, yRot, xRot);
                poseStack.translate(0.0f, 0.0f, zOffset);

                int progR = Mth.clamp(Math.round(phaseProg * 255.0f), 0, 255);
                int seedB = (i * 37) & 255;
                int fxAlpha = Mth.clamp(Math.round(240.0f * fxAlphaFloat), 0, 255);
                // Fixed 1.48x radius quad gives clean room for 1.06x charge ring -> 1.42x razor aftershock ring
                renderDisc(poseStack, fxBuilder, baseR * 1.48f, fxAlpha, progR, darkG, seedB);
                poseStack.popPose();

                // Beat 1 Razor-Thin Precursor Targeting Laser shooting out ahead of the full Zoltraak lance
                if (hasTelegraph) {
                    float teleProg = Mth.clamp(1.0f - (state.telegraphTicks[i] - partialTick) / (float) TELEGRAPH_LEAD_TICKS, 0.0f, 1.0f);
                    float laserAlpha = Mth.sin(teleProg * (float) Math.PI) * 0.58f * circleBloom;
                    if (laserAlpha > 0.02f) {
                        Vec3 pStart = circlePos.subtract(camPos);
                        Vec3 toAim = aimPoint.subtract(circlePos);
                        double aimLen = Math.min(26.0, toAim.length());
                        if (aimLen > 1.0) {
                            Vec3 rayDir = toAim.normalize();
                            Vec3 pEnd = pStart.add(rayDir.scale(aimLen * Mth.clamp(teleProg * 1.45f, 0.25f, 1.0f)));
                            Vec3 viewToMid = pStart.add(pEnd).scale(-0.5);
                            Vec3 side = rayDir.cross(viewToMid);
                            side = side.lengthSqr() > 1.0E-5 ? side.normalize() : new Vec3(0.0, 1.0, 0.0);
                            if (lightBuilder == null) {
                                lightBuilder = bufferSource.getBuffer(ZoltraakRenderTypes.LIGHT);
                                anyPrecursor = true;
                            }
                            float halfW = (0.016f + 0.014f * teleProg) * formScale;
                            float lr = isDark ? 0.784f : 0.682f;
                            float lg = isDark ? 0.427f : 0.886f;
                            float lb = isDark ? 0.843f : 1.000f;
                            emitPrecursorRibbon(lightBuilder, poseStack.last().pose(), pStart, pEnd, side.scale(halfW), lr, lg, lb, laserAlpha);
                        }
                    }
                }
            }
        }
        if (anyFx) {
            ZoltraakRenderPass.endBatchWithBloom(bufferSource, ZoltraakRenderTypes.BARRAGE_ATLAS, bloomScale);
        }
        if (anyPrecursor) {
            ZoltraakRenderPass.endBatchWithBloom(bufferSource, ZoltraakRenderTypes.LIGHT, bloomScale);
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

    private static void emitCasterCircles(PoseStack poseStack, VertexConsumer circleBuilder,
                                          LivingEntity living, ArrayState state, Vec3 camPos, float partialTick,
                                          float gameTime, float introTime, int unifiedModeB, boolean irisBridge) {
        Vec3 eyePos = living.getEyePosition(partialTick);
        float yRot = living.getViewYRot(partialTick);
        float xRot = living.getViewXRot(partialTick);
        boolean airborne = !living.onGround();
        float formScale = FernBarrageSpell.getFormationScale(living);
        boolean closing = !state.wasCasting;
        boolean black = state.colorTheme == 1;
        Vec3 aimPoint = resolveCasterAimPoint(living, eyePos, partialTick);

        int count = FernBarrageSpell.BARRAGE_CIRCLE_COUNT;
        Vec3[] positions = new Vec3[count];
        float[] blooms = new float[count];
        int[] order = new int[count];
        double[] distSq = new double[count];
        int activeCount = 0;

        for (int i = 0; i < count; i++) {
            float circleBloom = computeCircleBloom(state, introTime, i);
            if (circleBloom <= 0.005f) continue;
            float fanScale = SpellMath.barrageCircleFanScale(circleBloom);
            Vec3 desiredPos = SpellMath.computeBarrageCircleWorldPos(eyePos, yRot, xRot, airborne, i, fanScale, formScale);
            Vec3 circlePos = FernBarrageSpell.resolveClearCirclePos(living.level(), living, eyePos, desiredPos);
            positions[i] = circlePos;
            blooms[i] = circleBloom;
            order[activeCount] = i;
            distSq[activeCount] = circlePos.distanceToSqr(camPos);
            activeCount++;
        }

        // Translucent circles draw far-to-near (insertion sort on <= 24 items) for clean 3D depth layering
        if (!irisBridge && activeCount > 1) {
            for (int a = 1; a < activeCount; a++) {
                int keyIdx = order[a];
                double keyDist = distSq[a];
                int b = a - 1;
                while (b >= 0 && distSq[b] < keyDist) {
                    order[b + 1] = order[b];
                    distSq[b + 1] = distSq[b];
                    b--;
                }
                order[b + 1] = keyIdx;
                distSq[b + 1] = keyDist;
            }
        }

        for (int n = 0; n < activeCount; n++) {
            int i = order[n];
            float circleBloom = blooms[i];
            Vec3 circlePos = positions[i];
            // Fern Barrage compressed 2-3 frame snap-in (0% -> 112% -> 100%)
            float scaleEase = SpellMath.barrageCircleSnapScale(circleBloom, closing);
            float baseR = FernBarrageSpell.BARRAGE_CIRCLE_SCALES[i] * formScale;

            float muzzleFrac = state.muzzleTicks[i] > 0
                    ? Mth.clamp((state.muzzleTicks[i] - partialTick - 3.0f) / 5.0f, 0.0f, 1.0f)
                    : 0.0f;
            float fullFireFrac = state.muzzleTicks[i] > 0
                    ? Mth.clamp((state.muzzleTicks[i] - partialTick) / (float) MUZZLE_FLASH_TICKS, 0.0f, 1.0f)
                    : 0.0f;
            float teleFrac = (state.muzzleTicks[i] <= 0 && state.telegraphTicks[i] > 0 && circleBloom > 0.12f)
                    ? Mth.clamp(1.0f - (state.telegraphTicks[i] - partialTick) / (float) TELEGRAPH_LEAD_TICKS, 0.0f, 1.0f)
                    : 0.0f;
            float recoilSin = Mth.sin(muzzleFrac * (float) Math.PI);

            poseStack.pushPose();
            poseStack.translate(circlePos.x - camPos.x, circlePos.y - camPos.y, circlePos.z - camPos.z);
            orientCircleTowardAim(poseStack, circlePos, aimPoint, yRot, xRot);
            // Brief 2-frame pre-fire micro-tremor right before rapid barrage shot snaps out
            if (teleFrac > 0.05f) {
                float jitX = (float) Math.sin(gameTime * 38.0f + i * 2.1f) * 0.014f * teleFrac * formScale;
                float jitY = (float) Math.cos(gameTime * 44.0f + i * 1.7f) * 0.014f * teleFrac * formScale;
                poseStack.translate(jitX, jitY, 0.0f);
            }
            // Physical 3D Z-kickback along local circle normal when discharging a Zoltraak lance
            if (recoilSin > 0.001f) {
                poseStack.translate(0.0f, 0.0f, -0.16f * recoilSin);
            }

            // Fast initial snap-spin whip on open -> smooth steady spin during machine-gun firing
            float snapSpinBurst = (1.0f - (float) Math.exp(-circleBloom * 5.0f)) * 70.0f;
            float spin = (snapSpinBurst + gameTime * (10.0f + (i % 6) * 2.5f)) * (i % 2 == 0 ? 1 : -1);
            poseStack.mulPose(Axis.ZP.rotationDegrees(spin));

            float teleSqueeze = 1.0f - 0.055f * (teleFrac * teleFrac);
            float recoilBoost = 1.0f + 0.14f * recoilSin;
            float currentRadius = baseR * scaleEase * teleSqueeze * recoilBoost;

            if (irisBridge) {
                float a = 0.72f * scaleEase;
                if (a > 0.015f && currentRadius > 0.01f) {
                    float guard = ZoltraakRenderPass.irisFadeGuard(scaleEase);
                    float cr = (black ? 0.784f : 0.682f) * guard;
                    float cg = (black ? 0.427f : 0.886f) * guard;
                    float cb = (black ? 0.843f : 1.000f) * guard;
                    Matrix4f mat = poseStack.last().pose();
                    Vec3 uUnit = new Vec3(1.0, 0.0, 0.0);
                    Vec3 vUnit = new Vec3(0.0, 1.0, 0.0);
                    float haloR = (black ? 0.541f : 0.302f) * guard;
                    float haloG = (black ? 0.169f : 0.651f) * guard;
                    float haloB = (black ? 0.886f : 1.000f) * guard;
                    ZoltraakRenderPass.emitFeatheredRing(
                            circleBuilder, mat, Vec3.ZERO, uUnit, vUnit,
                            currentRadius * 0.80, currentRadius * 0.95, currentRadius * 1.15, 22,
                            haloR, haloG, haloB, 0.40f * scaleEase
                    );
                    ZoltraakRenderPass.emitFeatheredStarBurst(
                            circleBuilder, mat, Vec3.ZERO, uUnit, vUnit, currentRadius * 0.72,
                            cr, cg, cb, 0.42f * scaleEase
                    );
                    if (teleFrac > 0.01f) {
                        float chargeA = Mth.sin(teleFrac * (float) Math.PI) * 0.52f * scaleEase;
                        ZoltraakRenderPass.emitFeatheredRing(
                                circleBuilder, mat, new Vec3(0.0, 0.0, 0.08), uUnit, vUnit,
                                currentRadius * 0.94, currentRadius * 1.06, currentRadius * 1.20, 22,
                                cr, cg, cb, chargeA
                        );
                    }
                    if (fullFireFrac > 0.01f) {
                        float shockR = currentRadius * (1.04f + (1.0f - fullFireFrac) * 0.42f);
                        ZoltraakRenderPass.emitFeatheredRing(
                                circleBuilder, mat, new Vec3(0.0, 0.0, 0.14), uUnit, vUnit,
                                shockR * 0.88, shockR, shockR * 1.14, 22,
                                cr, cg, cb, 0.68f * fullFireFrac * scaleEase
                        );
                        if (muzzleFrac > 0.01f) {
                            ZoltraakRenderPass.emitFeatheredStarBurst(
                                    circleBuilder, mat, new Vec3(0.0, 0.0, 0.12), uUnit, vUnit, currentRadius * 0.85f,
                                    cr, cg, cb, 0.74f * muzzleFrac * scaleEase
                            );
                        }
                    }
                }
            } else {
                // Translucent circles use high base alpha (236) so bold pure-white vector lines pop cleanly even in daylight
                float baseAlpha = 236.0f;
                int alpha = Math.min(255, (int) ((baseAlpha + (255.0f - baseAlpha) * Math.max(muzzleFrac, teleFrac * 0.45f)) * scaleEase));
                float stageT = ProceduralMagicCircleEmitter.barrageStageT(circleBloom, muzzleFrac, closing);
                int stageR = (int) (Mth.clamp(stageT, 0.0f, 1.0f) * 255.0f);
                renderDisc(poseStack, circleBuilder, currentRadius, alpha, stageR, 255, unifiedModeB);
            }
            poseStack.popPose();
        }
    }

    private static void emitPrecursorRibbon(VertexConsumer b, Matrix4f mat, Vec3 p0, Vec3 p1, Vec3 side,
                                            float r, float g, float blue, float alpha) {
        Vec3 a0 = p0.subtract(side), a1 = p0.add(side);
        Vec3 tipSide = side.scale(0.35);
        Vec3 b0 = p1.subtract(tipSide), b1 = p1.add(tipSide);
        float aTail = alpha * 0.22f;
        b.addVertex(mat, (float) a0.x, (float) a0.y, (float) a0.z).setColor(r, g, blue, alpha);
        b.addVertex(mat, (float) a1.x, (float) a1.y, (float) a1.z).setColor(r, g, blue, alpha);
        b.addVertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).setColor(r, g, blue, aTail);
        b.addVertex(mat, (float) a0.x, (float) a0.y, (float) a0.z).setColor(r, g, blue, alpha);
        b.addVertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).setColor(r, g, blue, aTail);
        b.addVertex(mat, (float) b0.x, (float) b0.y, (float) b0.z).setColor(r, g, blue, aTail);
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
