// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Unified Full-Screen Studio MADHOUSE Post-Processor (Vanilla + ALL Iris/Oculus Shader Packs):
 * 1. Real-Time 3D Dynamic World Terrain Lighting across ALL active Zoltraak Beams, Fern/Corrupted Barrages,
 *    Defense Barriers & 360-Degree Domes, Qual Boss Auras, Qual Sealing Stone Rituals, and Gargantua Incantations
 * 2. Depth-Aware Volumetric Anime HDR Bloom & Atmospheric Light Wrap (preserves Void Black #050208 cores)
 * 3. 2-Frame (~86ms) High-Contrast B&W Sakuga Impact Frame Snap with Radial Speedlines
 * Carries zero GPU overhead when no spell, barrier, boss, sealing ritual, or impact frame is active.
 */
public final class ZoltraakImpactPostProcessor {

    private static final long IMPACT_DURATION_NANOS = 86_000_000L; // ~2.06 anime frames @ 24 fps

    private static TextureTarget sceneCopy;
    private static TextureTarget postTarget;

    private static long activeStartNanos = 0L;
    private static Vec3 activeImpactWorld = Vec3.ZERO;
    private static boolean activeBlack = false;
    private static float activeScale = 1.0f;
    private static boolean activeIsCaster = false;
    private static int activeSeed = 0;

    private static boolean hasCapturedIrisProjection = false;
    private static boolean irisRenderedThisFrame = false;
    private static boolean loggedErrorOnce = false;
    private static final Matrix4f PENDING_IRIS_PROJECTION = new Matrix4f();
    private static float pendingIrisPartial = 0.0f;

    private static final Matrix4f SCRATCH_INV_PROJ = new Matrix4f();
    private static final Matrix4f SCRATCH_VIEW_ROT = new Matrix4f();
    private static final Vector3f SCRATCH_REL_POS = new Vector3f();
    private static final Vector3f SCRATCH_EYE_START = new Vector3f();
    private static final Vector3f SCRATCH_EYE_END = new Vector3f();
    private static final Vector3f SCRATCH_EYE_BLAST = new Vector3f();
    private static final Vector3f SCRATCH_AUX_EYE = new Vector3f();
    private static final Vector3f SCRATCH_AUX_EYE2 = new Vector3f();
    private static final Vector4f SCRATCH_CLIP = new Vector4f();
    private static final float[] SCRATCH_CLEAR_COLOR = new float[4];

    private static final String[] AUX_POS_UNIFORMS = {"AuxLight0Pos", "AuxLight1Pos", "AuxLight2Pos", "AuxLight3Pos"};
    private static final String[] AUX_COL_UNIFORMS = {"AuxLight0Col", "AuxLight1Col", "AuxLight2Col", "AuxLight3Col"};

    private record BeamLightJob(
            Vec3 startWorld,
            Vec3 endWorld,
            Vec3 blastWorld,
            float circlePower,
            float beamPower,
            float impactPower,
            float impactProgress,
            boolean black,
            float scale,
            float bloomScale,
            float fpReduce,
            float voidCoreRadius,
            float distFactor
    ) {}

    private record AuxPointLight(
            Vec3 posWorld,
            float radius,
            float r,
            float g,
            float b,
            float bloomWeight,
            double score
    ) {}

    private record AuxSegLight(
            Vec3 startWorld,
            Vec3 endWorld,
            float radius,
            float r,
            float g,
            float b,
            float bloomWeight,
            boolean dark,
            double score
    ) {}

    private record SceneLightBundle(
            BeamLightJob primary,
            List<AuxPointLight> auxPoints,
            AuxSegLight auxSeg
    ) {
        boolean isEmpty() {
            return primary == null && (auxPoints == null || auxPoints.isEmpty()) && auxSeg == null;
        }
    }

    private ZoltraakImpactPostProcessor() {}

    /** Triggers a 2-frame (~86ms) B&W Sakuga Impact Frame anchored at {@code impactWorldPos}. */
    public static void trigger(Vec3 impactWorldPos, boolean black, float scale, boolean isCaster) {
        if (impactWorldPos == null || !ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return;
        }
        if (ZoltraakCinematicClientConfig.getFlashStrength() <= 0.01f) {
            return;
        }
        activeStartNanos = System.nanoTime();
        activeImpactWorld = impactWorldPos;
        activeBlack = black;
        activeScale = Math.max(0.5f, scale);
        activeIsCaster = isCaster;
        activeSeed = (activeSeed + 1) & 255;
    }

    public static void clearDeferredIrisPass() {
        hasCapturedIrisProjection = false;
        irisRenderedThisFrame = false;
    }

    private static float currentPhase() {
        if (activeStartNanos == 0L || !ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return -1.0f;
        }
        if (ZoltraakCinematicShaders.zoltraakImpactFrame == null) {
            return -1.0f;
        }
        long elapsed = System.nanoTime() - activeStartNanos;
        if (elapsed < 0L || elapsed >= IMPACT_DURATION_NANOS) {
            activeStartNanos = 0L;
            return -1.0f;
        }
        return (float) elapsed / (float) IMPACT_DURATION_NANOS;
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ShaderCompatibility.isShadowPass()) {
            return;
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            if (!ShaderCompatibility.useFullDetailPass()) {
                return;
            }
            Matrix4f projection = event.getProjectionMatrix() != null ? event.getProjectionMatrix() : RenderSystem.getProjectionMatrix();
            PENDING_IRIS_PROJECTION.set(projection);
            pendingIrisPartial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            hasCapturedIrisProjection = true;
            return;
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || ZoltraakCinematicShaders.zoltraakImpactFrame == null) {
                return;
            }
            if (ShaderCompatibility.useFullDetailPass() && irisRenderedThisFrame) {
                return;
            }
            Camera camera = event.getCamera() != null ? event.getCamera()
                    : (mc.gameRenderer != null ? mc.gameRenderer.getMainCamera() : null);
            if (camera == null) {
                return;
            }
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float phase = currentPhase();
            SceneLightBundle bundle = resolveSceneLights(mc, camera.getPosition(), partial);
            if (phase < 0.0f && (bundle == null || bundle.isEmpty())) {
                return;
            }
            irisRenderedThisFrame = true;

            Matrix4f projection = event.getProjectionMatrix() != null ? event.getProjectionMatrix() : RenderSystem.getProjectionMatrix();
            Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());
            renderPostPass(mc, projection, view, camera, phase, bundle);
        }
    }

    public static void renderDeferredIrisPass() {
        if (!ShaderCompatibility.useFullDetailPass() || ShaderCompatibility.isShadowPass() || irisRenderedThisFrame) {
            return;
        }
        if (ZoltraakCinematicShaders.zoltraakImpactFrame == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.gameRenderer == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        if (camera == null) {
            return;
        }
        float partial = hasCapturedIrisProjection ? pendingIrisPartial : 0.0f;
        float phase = currentPhase();
        SceneLightBundle bundle = resolveSceneLights(mc, camera.getPosition(), partial);
        if (phase < 0.0f && (bundle == null || bundle.isEmpty())) {
            return;
        }

        Matrix4f projection = hasCapturedIrisProjection
                ? new Matrix4f(PENDING_IRIS_PROJECTION)
                : new Matrix4f(RenderSystem.getProjectionMatrix());
        irisRenderedThisFrame = true;

        Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());
        renderPostPass(mc, projection, view, camera, phase, bundle);
    }

    private static double segmentDistance(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double abLenSq = ab.lengthSqr();
        double u = abLenSq > 1.0E-4 ? Mth.clamp(p.subtract(a).dot(ab) / abLenSq, 0.0, 1.0) : 0.0;
        return p.distanceTo(a.add(ab.scale(u)));
    }

    private static SceneLightBundle resolveSceneLights(Minecraft mc, Vec3 camPos, float partial) {
        if (mc.level == null) {
            return null;
        }
        boolean isFirstPersonCam = mc.player != null
                && mc.options != null
                && mc.getCameraEntity() == mc.player
                && mc.options.getCameraType().isFirstPerson();

        float zolGlow = ZoltraakCinematicClientConfig.getZoltraakGlow();
        float greatGlow = ZoltraakCinematicClientConfig.getGreatZoltraakGlow();
        float barrageGlow = ZoltraakCinematicClientConfig.getBarrageGlow();
        float barrierGlow = ZoltraakCinematicClientConfig.getBarrierGlow();
        float qualGlow = ZoltraakCinematicClientConfig.getQualGlow();
        float gargGlow = ZoltraakCinematicClientConfig.getGargantuaGlow();
        boolean barrierFpFull = "FULL".equals(ZoltraakCinematicClientConfig.getBarrierView());

        BeamLightJob bestPrimary = null;
        double bestPrimaryScore = 0.0;
        List<AuxPointLight> auxPoints = null;
        AuxSegLight bestSeg = null;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == null || entity.isRemoved()) {
                continue;
            }

            // 1. Primary Zoltraak / Black Zoltraak / Great Zoltraak Beam
            if (entity instanceof ZoltraakCinematicBeamEntity beam) {
                ZoltraakMode mode = beam.mode();
                if (mode == ZoltraakMode.RAPID) {
                    continue;
                }
                float bloomScale = mode == ZoltraakMode.LARGE ? greatGlow : zolGlow;
                if (bloomScale <= 0.005f) {
                    continue;
                }

                float rawAge = beam.rawAge(partial);
                if (rawAge < 0.0f) {
                    continue;
                }

                Vec3 origin = beam.visualOrigin(partial);
                Vec3 dir = beam.visualDirection(partial);
                if (dir.lengthSqr() < 1.0E-6) {
                    dir = new Vec3(0.0, 0.0, 1.0);
                } else {
                    dir = dir.normalize();
                }

                boolean black = beam.black();
                float circlePow;
                float beamPow;
                float impactPow = 0.0f;
                float impactProg = -1.0f;
                float lightScale;
                float voidCoreR;
                double headDist;
                double tailDist = 0.0;

                if (mode == ZoltraakMode.LARGE) {
                    float release = rawAge - 20.0f;
                    float fade = 1.0f - smooth01((rawAge - 100.0f) / 26.0f);
                    if (fade <= 0.01f) continue;
                    float charge = smooth01(rawAge / 18.0f);
                    circlePow = smooth01(rawAge / 3.0f) * fade * (0.65f + 0.55f * charge);
                    float inflate = smooth01((rawAge - 10.0f) / 10.0f);
                    float bodyFade = 1.0f - smooth01((release - 80.0f) / 12.0f);
                    headDist = beam.fired() ? beam.beamFront(partial) : 0.05;
                    tailDist = release > 80.0f ? (release - 80.0f) * 2.5 : 0.0;
                    beamPow = (beam.fired() && headDist > tailDist + 0.25) ? (inflate * bodyFade * fade * 1.25f) : 0.0f;
                    if (beam.fired() && beam.impact()) {
                        float impDt = rawAge - beam.largeImpactTime();
                        if (impDt >= 0.0f) {
                            impactPow = (float) Math.exp(-impDt * 0.14) * fade * 1.35f;
                            impactProg = Mth.clamp(impDt / 32.0f, 0.0f, 1.0f);
                        }
                    }
                    lightScale = 2.85f;
                    voidCoreR = 22.5f * inflate * 0.29f;
                } else {
                    float chargeTicks = (float) beam.chargeTicks();
                    float visualAge = beam.age(partial);
                    float shot = visualAge - 14.0f;
                    float charge = smooth01(visualAge / 14.0f);
                    float tremor = SpellMath.animeAnticipationTremor(rawAge, chargeTicks);
                    float circleAlpha = SpellMath.animeResidualCircleAlpha(rawAge, shot);
                    circlePow = circleAlpha * (0.45f + 0.45f * charge + 0.35f * tremor);

                    float widthScale = (beam.fired() && shot >= 0.0f) ? SpellMath.animeBeamWidthScale(shot) : 0.0f;
                    float energy = (beam.fired() && shot >= 0.0f) ? SpellMath.animeBeamEnergy(shot) : 0.0f;
                    headDist = (beam.fired() && shot >= 0.0f) ? beam.beamFront(partial) : 0.0;
                    beamPow = (headDist > 0.15 && energy > 0.01f && widthScale > 0.01f)
                            ? Mth.clamp(energy * (0.65f + 0.45f * widthScale), 0.0f, 1.45f)
                            : 0.0f;

                    if (beam.fired() && beam.impact()) {
                        float impDt = visualAge - beam.impactAge();
                        if (impDt >= 0.0f && impDt < ZoltraakImpactFx.IMPACT_DURATION) {
                            float impFade = 1.0f - smooth01(impDt / ZoltraakImpactFx.IMPACT_DURATION);
                            impactPow = (float) Math.exp(-impDt * 0.18) * impFade * 1.25f;
                            impactProg = Mth.clamp(impDt / ZoltraakImpactFx.IMPACT_DURATION, 0.0f, 1.0f);
                        }
                    }
                    lightScale = beam.scale();
                    boolean localFirst = isFirstPersonCam && beam.casterId() == mc.player.getId();
                    float halfW = (localFirst ? 1.12f : 1.55f) * beam.scale() * Math.max(0.18f, widthScale);
                    voidCoreR = halfW * 0.30f;
                }

                float totalPower = circlePow + beamPow * 1.4f + impactPow * 1.2f;
                if (totalPower <= 0.02f) {
                    continue;
                }

                Vec3 startWorld = origin.add(dir.scale(tailDist));
                Vec3 endWorld = origin.add(dir.scale(Math.max(tailDist + 0.1, headDist)));
                Vec3 blastWorld = beam.impact() ? beam.end() : endWorld;

                double minDist = segmentDistance(camPos, startWorld, endWorld);
                if (impactPow > 0.01f) {
                    minDist = Math.min(minDist, camPos.distanceTo(blastWorld));
                }
                double maxViewDist = 185.0 * Math.max(1.0, lightScale * 0.6);
                if (minDist >= maxViewDist) {
                    continue;
                }
                float distFactor = (float) Math.pow(Mth.clamp(1.0 - minDist / maxViewDist, 0.0, 1.0), 0.72);
                double score = totalPower * distFactor / Math.max(4.0, minDist);
                if (score > bestPrimaryScore) {
                    bestPrimaryScore = score;
                    boolean localFirst = isFirstPersonCam && beam.casterId() == mc.player.getId() && mode == ZoltraakMode.SINGLE;
                    bestPrimary = new BeamLightJob(
                            startWorld, endWorld, blastWorld,
                            circlePow, beamPow, impactPow, impactProg,
                            black, lightScale, bloomScale,
                            localFirst ? 1.0f : 0.0f, voidCoreR, distFactor
                    );
                }
                continue;
            }

            // 2. Defense Barrier (19-Cell Directional Shield & 360-Degree Geodesic Dome)
            if (entity instanceof DefenseBarrierEntity barrier) {
                if (barrierGlow <= 0.005f) continue;
                float fade = barrier.fade(partial);
                if (fade <= 0.02f) continue;
                DefenseBarrierEntity.VisualPose pose = barrier.visualPose(partial);
                Vec3 center = pose.center();
                double dist = camPos.distanceTo(center);
                if (dist >= 115.0) continue;

                boolean isDome = barrier.mode() == DefenseBarrierEntity.MODE_DOME;
                float hitAge = barrier.hitAge(partial);
                float hitPulse = (hitAge >= 0.0f && hitAge < 14.0f) ? (float) Math.exp(-hitAge * 0.34) : 0.0f;
                float distFactor = (float) Math.pow(Mth.clamp(1.0 - dist / 115.0, 0.0, 1.0), 0.75);
                float power = fade * ((isDome ? 0.88f : 0.72f) + hitPulse * 0.85f);
                float glowMult = power * distFactor * Mth.clamp(barrierGlow, 0.0f, 2.0f);

                float hitMix = hitPulse * 0.65f;
                float r = Mth.lerp(hitMix, 0.24f, 0.74f) * glowMult;
                float g = Mth.lerp(hitMix, 0.84f, 1.04f) * glowMult;
                float b = Mth.lerp(hitMix, 1.26f, 1.38f) * glowMult;
                float radius = (isDome ? 16.0f : 12.5f) + hitPulse * 4.0f;

                boolean ownFp = isFirstPersonCam && barrier.owner() == mc.player;
                float bloomWeight = (ownFp && !barrierFpFull)
                        ? (0.18f + hitPulse * 0.32f) * distFactor
                        : (0.58f + hitPulse * 0.42f) * distFactor;
                double score = (power * 1.30 * barrierGlow * distFactor) / Math.max(3.5, dist);
                if (auxPoints == null) auxPoints = new ArrayList<>(6);
                auxPoints.add(new AuxPointLight(center, radius, r, g, b, bloomWeight, score));
                continue;
            }

            // 3. Qual Boss (Ambient Corrupted Aura, Phase 4 Overdrive, Cataclysmic Charge & Shadow Blink Flash)
            if (entity instanceof QualBossEntity qual) {
                if (qualGlow <= 0.005f || !qual.isAlive() || qual.isInvisible()) continue;
                Vec3 center = qual.getPosition(partial).add(0.0, 1.55, 0.0);
                double dist = camPos.distanceTo(center);
                if (dist >= 145.0) continue;

                int bossPhase = qual.getPhase();
                boolean cataclysmic = qual.isCataclysmicCharging()
                        || qual.getCastingState() == QualBossEntity.CAST_STATE_CATACLYSMIC;
                int tpTicks = qual.getTeleportFlashTicks();
                float tpBoost = tpTicks > 0 ? Mth.clamp((tpTicks - partial) / 12.0f, 0.0f, 1.0f) : 0.0f;
                float overdrive = bossPhase >= 4 ? 1.0f : 0.0f;
                float surge = Mth.clamp(overdrive * 0.45f + (cataclysmic ? 0.65f : 0.0f) + tpBoost * 0.75f, 0.0f, 1.0f);

                float distFactor = (float) Math.pow(Mth.clamp(1.0 - dist / 145.0, 0.0, 1.0), 0.74);
                float power = 0.56f + overdrive * 0.38f + (cataclysmic ? 0.65f : 0.0f) + tpBoost * 0.72f;
                float glowMult = power * distFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);

                float r = Mth.lerp(surge, 0.74f, 1.06f) * glowMult;
                float g = Mth.lerp(surge, 0.16f, 0.24f) * glowMult;
                float b = Mth.lerp(surge, 1.26f, 1.18f) * glowMult;
                float radius = 15.0f + overdrive * 3.5f + (cataclysmic ? 5.5f : 0.0f) + tpBoost * 4.0f;
                float bloomWeight = (0.48f + overdrive * 0.20f + (cataclysmic ? 0.34f : 0.0f) + tpBoost * 0.35f) * distFactor;
                double score = (power * 1.25 * qualGlow * distFactor) / Math.max(4.5, dist);
                if (auxPoints == null) auxPoints = new ArrayList<>(6);
                auxPoints.add(new AuxPointLight(center, radius, r, g, b, bloomWeight, score));
                continue;
            }

            // 4. Fern's Barrage / Corrupted Barrage Bolts & Impact Bursts
            if (entity instanceof ZoltraakBarrageProjectileEntity proj) {
                if (barrageGlow <= 0.005f) continue;
                float fade = proj.guidedFade(partial);
                if (fade <= 0.02f) continue;
                boolean dark = proj.black();

                if (proj.impact()) {
                    float dt = proj.rawAge(partial) - proj.impactAge();
                    if (dt >= 0.0f && dt < 7.0f) {
                        Vec3 hitPos = proj.end();
                        double dist = camPos.distanceTo(hitPos);
                        if (dist < 110.0) {
                            float distFactor = (float) Math.pow(Mth.clamp(1.0 - dist / 110.0, 0.0, 1.0), 0.75);
                            float impPow = (float) Math.exp(-dt * 0.42) * fade * 1.15f;
                            float glowMult = impPow * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
                            float r = (dark ? 0.96f : 0.62f) * glowMult;
                            float g = (dark ? 0.26f : 0.88f) * glowMult;
                            float b = (dark ? 1.22f : 1.34f) * glowMult;
                            double score = (impPow * 1.15 * barrageGlow * distFactor) / Math.max(3.5, dist);
                            if (auxPoints == null) auxPoints = new ArrayList<>(6);
                            auxPoints.add(new AuxPointLight(hitPos, 11.0f, r, g, b, 0.78f * distFactor, score));
                        }
                    }
                }

                List<Vec3> path = proj.guidedPath(partial);
                if (path != null && path.size() >= 2) {
                    float targetLen = 28.0f * (proj.scale() / 0.6f);
                    if (proj.impact()) {
                        float dt = Math.max(0.0f, proj.rawAge(partial) - proj.impactAge());
                        float collapse = Mth.clamp(1.0f - (dt / 11.0f) * 0.65f, 0.35f, 1.0f);
                        targetLen = Math.max(1.20f, targetLen * collapse);
                    }
                    Vec3 tip = path.get(path.size() - 1);
                    Vec3 tail = path.get(0);
                    double remaining = targetLen;
                    for (int idx = path.size() - 1; idx > 0; idx--) {
                        Vec3 curr = path.get(idx);
                        Vec3 prev = path.get(idx - 1);
                        double segLen = curr.distanceTo(prev);
                        if (segLen >= remaining && segLen > 1.0E-4) {
                            tail = curr.lerp(prev, remaining / segLen);
                            break;
                        }
                        remaining -= segLen;
                    }
                    double segDist = segmentDistance(camPos, tail, tip);
                    if (segDist < 120.0) {
                        float distFactor = (float) Math.pow(Mth.clamp(1.0 - segDist / 120.0, 0.0, 1.0), 0.75);
                        double segScore = (fade * 1.10 * barrageGlow * distFactor) / Math.max(4.0, segDist);
                        if (bestSeg == null || segScore > bestSeg.score) {
                            float glowMult = fade * 0.85f * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
                            bestSeg = new AuxSegLight(
                                    tail, tip, 12.5f,
                                    (dark ? 0.82f : 0.34f) * glowMult,
                                    (dark ? 0.20f : 0.72f) * glowMult,
                                    (dark ? 1.24f : 1.32f) * glowMult,
                                    0.68f * distFactor,
                                    dark,
                                    segScore
                            );
                        }
                    }
                }
            }
        }

        // 5. Active 24-Circle Barrage Casting Arrays (Fern & Corrupted)
        if (barrageGlow > 0.005f) {
            List<ZoltraakBarrageArrayRenderer.ActiveArrayLight> arrays =
                    ZoltraakBarrageArrayRenderer.getActiveArrayLights(mc, partial);
            for (ZoltraakBarrageArrayRenderer.ActiveArrayLight arr : arrays) {
                double dist = camPos.distanceTo(arr.centerWorld());
                if (dist >= 135.0) continue;
                float distFactor = (float) Math.pow(Mth.clamp(1.0 - dist / 135.0, 0.0, 1.0), 0.75);
                float glowMult = arr.power() * 0.92f * distFactor * Mth.clamp(barrageGlow, 0.0f, 2.0f);
                boolean dark = arr.dark();
                float r = (dark ? 0.84f : 0.36f) * glowMult;
                float g = (dark ? 0.22f : 0.76f) * glowMult;
                float b = (dark ? 1.24f : 1.28f) * glowMult;
                double score = (arr.power() * 1.45 * barrageGlow * distFactor) / Math.max(4.0, dist);
                if (auxPoints == null) auxPoints = new ArrayList<>(6);
                auxPoints.add(new AuxPointLight(arr.centerWorld(), arr.radius(), r, g, b, 0.62f * distFactor, score));
            }
        }

        // 6. Active Qual Sealing Stone Unsealing Rituals (Ground Circle + 28m Skyward Fire Pillar)
        if (qualGlow > 0.005f) {
            List<QualSealingStoneRenderer.ActiveSealLight> seals = QualSealingStoneRenderer.getActiveSealLights();
            for (QualSealingStoneRenderer.ActiveSealLight seal : seals) {
                float progress = Mth.clamp(seal.progress(), 0.0f, 1.0f);
                if (progress <= 0.01f) continue;
                Vec3 baseWorld = new Vec3(seal.pos().getX() + 0.5, seal.pos().getY() + 0.65, seal.pos().getZ() + 0.5);
                double dist = camPos.distanceTo(baseWorld);
                if (dist < 160.0) {
                    float distFactor = (float) Math.pow(Mth.clamp(1.0 - dist / 160.0, 0.0, 1.0), 0.74);
                    float corrupt = Mth.clamp(progress * 1.8f, 0.0f, 1.0f);
                    float circPow = Mth.clamp(progress * 3.5f, 0.0f, 1.0f) * (0.78f + 0.45f * progress);
                    float glowMult = circPow * distFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);
                    float r = Mth.lerp(corrupt, 0.28f, 0.96f) * glowMult;
                    float g = Mth.lerp(corrupt, 0.82f, 0.20f) * glowMult;
                    float b = Mth.lerp(corrupt, 1.28f, 1.22f) * glowMult;
                    double score = (circPow * 1.55 * qualGlow * distFactor) / Math.max(4.0, dist);
                    if (auxPoints == null) auxPoints = new ArrayList<>(6);
                    auxPoints.add(new AuxPointLight(
                            baseWorld, 16.0f + progress * 6.0f, r, g, b,
                            (0.62f + 0.30f * progress) * distFactor, score
                    ));
                }

                if (progress >= 0.58f) {
                    float beamProg = Mth.clamp((progress - 0.58f) / 0.37f, 0.0f, 1.0f);
                    if (beamProg > 0.02f) {
                        Vec3 segEnd = baseWorld.add(0.0, Math.max(1.0, 28.0 * beamProg), 0.0);
                        double segDist = segmentDistance(camPos, baseWorld, segEnd);
                        if (segDist < 180.0) {
                            float segDistFactor = (float) Math.pow(Mth.clamp(1.0 - segDist / 180.0, 0.0, 1.0), 0.72);
                            double segScore = (beamProg * 2.40 * qualGlow * segDistFactor) / Math.max(4.5, segDist);
                            if (bestSeg == null || segScore > bestSeg.score) {
                                float segMult = beamProg * 1.28f * segDistFactor * Mth.clamp(qualGlow, 0.0f, 2.0f);
                                bestSeg = new AuxSegLight(
                                        baseWorld, segEnd, 22.0f,
                                        0.94f * segMult, 0.22f * segMult, 1.26f * segMult,
                                        0.86f * segDistFactor,
                                        false,
                                        segScore
                                );
                            }
                        }
                    }
                }
            }
        }

        // 7. Gargantua Active Incantation Singularity Preview (bridging incantation into black hole spawn)
        if (gargGlow > 0.005f) {
            GargantuaPreviewRenderer.ActiveCastingLight gargCast = GargantuaPreviewRenderer.getActiveCastingLight();
            if (gargCast != null) {
                double dist = camPos.distanceTo(gargCast.targetWorld());
                if (dist < 165.0) {
                    float distFactor = (float) Math.pow(Mth.clamp(1.0 - dist / 165.0, 0.0, 1.0), 0.74);
                    float prog = gargCast.progress();
                    float power = 0.45f + 0.75f * prog;
                    float glowMult = power * distFactor * Mth.clamp(gargGlow, 0.0f, 2.0f);
                    double score = (power * 1.35 * gargGlow * distFactor) / Math.max(5.0, dist);
                    if (auxPoints == null) auxPoints = new ArrayList<>(4);
                    auxPoints.add(new AuxPointLight(
                            gargCast.targetWorld(), 18.0f + 10.0f * prog,
                            1.28f * glowMult, 0.76f * glowMult, 0.32f * glowMult,
                            (0.55f + 0.35f * prog) * distFactor, score
                    ));
                }
            }
        }

        if (bestPrimary == null && auxPoints == null && bestSeg == null) {
            return null;
        }
        if (auxPoints != null && auxPoints.size() > 1) {
            auxPoints.sort(Comparator.comparingDouble(AuxPointLight::score).reversed());
        }
        return new SceneLightBundle(bestPrimary, auxPoints, bestSeg);
    }

    private static void renderPostPass(Minecraft mc, Matrix4f projection, Matrix4f view, Camera camera,
                                       float phase, SceneLightBundle bundle) {
        ShaderInstance shader = ZoltraakCinematicShaders.zoltraakImpactFrame;
        if (shader == null || !RenderSystem.isOnRenderThread()) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) {
            return;
        }

        Vec3 camPos = camera.getPosition();
        float impactStrength = 0.0f;
        if (phase >= 0.0f) {
            double dist = camPos.distanceTo(activeImpactWorld);
            double maxDist = 72.0 * activeScale;
            float distFactor = activeIsCaster
                    ? Math.max(0.78f, (float) Math.pow(Mth.clamp(1.0 - dist / (maxDist * 2.0), 0.0, 1.0), 0.65))
                    : (float) Math.pow(Mth.clamp(1.0 - dist / maxDist, 0.0, 1.0), 0.90);
            impactStrength = Mth.clamp(distFactor * ZoltraakCinematicClientConfig.getFlashStrength(), 0.0f, 1.0f);
        }

        boolean isShaderPack = ShaderCompatibility.useFullDetailPass();
        float worldGlowFlag = ZoltraakCinematicClientConfig.isWorldGlowActive(isShaderPack) ? 1.0f : 0.0f;
        BeamLightJob job = bundle != null ? bundle.primary() : null;
        boolean hasLightWork = bundle != null && !bundle.isEmpty();
        if (impactStrength <= 0.01f && !hasLightWork) {
            return;
        }

        int prevReadFbo = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDrawFbo = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean prevStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, SCRATCH_CLEAR_COLOR);
        ShaderInstance prevShader = RenderSystem.getShader();
        float[] prevShaderColor = RenderSystem.getShaderColor().clone();
        int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int depthCompareSavedTex = -1;
        int depthCompareSavedMode = GL14.GL_NONE;

        try {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            ensureTargets(main.width, main.height);

            if (prevScissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (prevStencil) GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.colorMask(true, true, true, true);

            int irisDepthTex = ShaderCompatibility.getShaderDepthTexture();
            int activeDrawFbo = isShaderPack ? main.frameBufferId : ((prevDrawFbo != 0) ? prevDrawFbo : main.frameBufferId);

            int depthSamplerId = (irisDepthTex > 0 && GL11.glIsTexture(irisDepthTex)) ? irisDepthTex : main.getDepthTextureId();
            if ((depthSamplerId <= 0 || !GL11.glIsTexture(depthSamplerId)) && activeDrawFbo > 0) {
                int oldFbo = GL30.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, activeDrawFbo);
                depthSamplerId = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, oldFbo);
            }

            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            int savedTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (depthSamplerId > 0 && GL11.glIsTexture(depthSamplerId)) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthSamplerId);
                int cmpMode = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE);
                if (cmpMode != GL14.GL_NONE) {
                    depthCompareSavedTex = depthSamplerId;
                    depthCompareSavedMode = cmpMode;
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL14.GL_NONE);
                }
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTex0);
            }
            GlStateManager._activeTexture(prevActiveTex != 0 ? prevActiveTex : GL13.GL_TEXTURE0);

            // Copy active scene into sceneCopy
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, activeDrawFbo);
            int prevReadBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
            if (activeDrawFbo > 0 && prevReadBuffer != GL30.GL_COLOR_ATTACHMENT0) {
                GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneCopy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(
                    0, 0, main.width, main.height,
                    0, 0, sceneCopy.width, sceneCopy.height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
            );
            if (activeDrawFbo > 0 && prevReadBuffer != GL30.GL_COLOR_ATTACHMENT0) {
                GL11.glReadBuffer(prevReadBuffer);
            }

            SCRATCH_INV_PROJ.set(projection).invert();
            SCRATCH_VIEW_ROT.set(view).setTranslation(0.0f, 0.0f, 0.0f);

            if (job != null) {
                SCRATCH_REL_POS.set(
                        (float) (job.startWorld.x - camPos.x),
                        (float) (job.startWorld.y - camPos.y),
                        (float) (job.startWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_EYE_START);

                SCRATCH_REL_POS.set(
                        (float) (job.endWorld.x - camPos.x),
                        (float) (job.endWorld.y - camPos.y),
                        (float) (job.endWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_EYE_END);

                SCRATCH_REL_POS.set(
                        (float) (job.blastWorld.x - camPos.x),
                        (float) (job.blastWorld.y - camPos.y),
                        (float) (job.blastWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_EYE_BLAST);
            } else {
                SCRATCH_EYE_START.set(0.0f, 0.0f, -10.0f);
                SCRATCH_EYE_END.set(0.0f, 0.0f, -20.0f);
                SCRATCH_EYE_BLAST.set(0.0f, 0.0f, -20.0f);
            }

            // Project 3D impact point into screen UV for radial sakuga speedlines & epicenter burst
            float screenU = 0.5f;
            float screenV = 0.5f;
            float inFrontWeight = 0.0f;
            if (impactStrength > 0.01f) {
                SCRATCH_REL_POS.set(
                        (float) (activeImpactWorld.x - camPos.x),
                        (float) (activeImpactWorld.y - camPos.y),
                        (float) (activeImpactWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS);
                SCRATCH_CLIP.set(SCRATCH_REL_POS.x, SCRATCH_REL_POS.y, SCRATCH_REL_POS.z, 1.0f);
                projection.transform(SCRATCH_CLIP);
                if (SCRATCH_REL_POS.z < -0.20f && SCRATCH_CLIP.w > 1.0e-4f) {
                    float ndcX = SCRATCH_CLIP.x / SCRATCH_CLIP.w;
                    float ndcY = SCRATCH_CLIP.y / SCRATCH_CLIP.w;
                    screenU = ndcX * 0.5f + 0.5f;
                    screenV = ndcY * 0.5f + 0.5f;
                    float edgeDist = Math.max(Math.abs(ndcX), Math.abs(ndcY));
                    inFrontWeight = Mth.clamp(1.0f - Math.max(0.0f, (edgeDist - 0.95f) / 0.85f), 0.0f, 1.0f);
                }
            }
            float aspect = (float) main.width / Math.max(1.0f, (float) main.height);

            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

            postTarget.bindWrite(true);
            shader.setSampler("SceneSampler", sceneCopy.getColorTextureId());
            shader.setSampler("DepthSampler", depthSamplerId);
            shader.safeGetUniform("InverseProjectionMat").set(SCRATCH_INV_PROJ);
            shader.safeGetUniform("BeamStart").set(SCRATCH_EYE_START.x, SCRATCH_EYE_START.y, SCRATCH_EYE_START.z, job != null ? job.circlePower : 0.0f);
            shader.safeGetUniform("BeamEnd").set(SCRATCH_EYE_END.x, SCRATCH_EYE_END.y, SCRATCH_EYE_END.z, job != null ? job.beamPower : 0.0f);
            shader.safeGetUniform("BlastPoint").set(SCRATCH_EYE_BLAST.x, SCRATCH_EYE_BLAST.y, SCRATCH_EYE_BLAST.z, job != null ? job.impactPower : 0.0f);
            shader.safeGetUniform("LightStyle").set(
                    job != null && job.black ? 1.0f : 0.0f,
                    job != null ? job.scale : 1.0f,
                    job != null ? job.bloomScale : 0.0f,
                    worldGlowFlag
            );
            shader.safeGetUniform("LightTiming").set(
                    job != null ? job.impactProgress : -1.0f,
                    job != null ? job.fpReduce : 0.0f,
                    job != null ? job.voidCoreRadius : 0.25f,
                    job != null ? job.distFactor : 0.0f
            );

            // Upload top 4 auxiliary 3D point lights (Barrier, Barrage Array/Impacts, Qual Boss, Sealing Ritual, Gargantua Cast)
            List<AuxPointLight> auxList = bundle != null ? bundle.auxPoints() : null;
            int auxCount = auxList != null ? Math.min(4, auxList.size()) : 0;
            for (int i = 0; i < 4; i++) {
                if (i < auxCount) {
                    AuxPointLight p = auxList.get(i);
                    SCRATCH_REL_POS.set(
                            (float) (p.posWorld.x - camPos.x),
                            (float) (p.posWorld.y - camPos.y),
                            (float) (p.posWorld.z - camPos.z)
                    );
                    SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_AUX_EYE);
                    shader.safeGetUniform(AUX_POS_UNIFORMS[i]).set(SCRATCH_AUX_EYE.x, SCRATCH_AUX_EYE.y, SCRATCH_AUX_EYE.z, p.radius);
                    shader.safeGetUniform(AUX_COL_UNIFORMS[i]).set(p.r, p.g, p.b, p.bloomWeight);
                } else {
                    shader.safeGetUniform(AUX_POS_UNIFORMS[i]).set(0.0f, 0.0f, -10.0f, 0.0f);
                    shader.safeGetUniform(AUX_COL_UNIFORMS[i]).set(0.0f, 0.0f, 0.0f, 0.0f);
                }
            }

            // Upload top auxiliary 3D capsule segment light (Sealing Stone 28m Skyward Fire Pillar or Rapid Barrage Lance)
            AuxSegLight auxSeg = bundle != null ? bundle.auxSeg() : null;
            if (auxSeg != null) {
                SCRATCH_REL_POS.set(
                        (float) (auxSeg.startWorld.x - camPos.x),
                        (float) (auxSeg.startWorld.y - camPos.y),
                        (float) (auxSeg.startWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_AUX_EYE);
                SCRATCH_REL_POS.set(
                        (float) (auxSeg.endWorld.x - camPos.x),
                        (float) (auxSeg.endWorld.y - camPos.y),
                        (float) (auxSeg.endWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_AUX_EYE2);
                shader.safeGetUniform("AuxSegStart").set(SCRATCH_AUX_EYE.x, SCRATCH_AUX_EYE.y, SCRATCH_AUX_EYE.z, auxSeg.radius);
                shader.safeGetUniform("AuxSegEnd").set(SCRATCH_AUX_EYE2.x, SCRATCH_AUX_EYE2.y, SCRATCH_AUX_EYE2.z, auxSeg.bloomWeight);
                shader.safeGetUniform("AuxSegCol").set(auxSeg.r, auxSeg.g, auxSeg.b, auxSeg.dark ? 1.0f : 0.0f);
            } else {
                shader.safeGetUniform("AuxSegStart").set(0.0f, 0.0f, -10.0f, 0.0f);
                shader.safeGetUniform("AuxSegEnd").set(0.0f, 0.0f, -20.0f, 0.0f);
                shader.safeGetUniform("AuxSegCol").set(0.0f, 0.0f, 0.0f, 0.0f);
            }

            shader.safeGetUniform("ImpactScreen").set(screenU, screenV, inFrontWeight, aspect);
            shader.safeGetUniform("ImpactParams").set(Math.max(0.0f, phase), impactStrength, activeBlack ? 1.0f : 0.0f, (float) activeSeed);

            RenderSystem.setShader(() -> shader);
            GargantuaPostProcessor.drawScreenQuad(-1.0f, -1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 1.0f, 1.0f);

            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, postTarget.frameBufferId);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, activeDrawFbo);
            GlStateManager._glBlitFrameBuffer(
                    0, 0, postTarget.width, postTarget.height,
                    0, 0, main.width, main.height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
            );
        } catch (Throwable t) {
            if (!loggedErrorOnce) {
                loggedErrorOnce = true;
                System.err.println("[ZoltraakCinematic] Zoltraak post-processing error: " + t.getMessage());
            }
        } finally {
            if (depthCompareSavedTex > 0) {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0);
                int prevTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthCompareSavedTex);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, depthCompareSavedMode);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex0);
            }
            GL11.glClearColor(SCRATCH_CLEAR_COLOR[0], SCRATCH_CLEAR_COLOR[1], SCRATCH_CLEAR_COLOR[2], SCRATCH_CLEAR_COLOR[3]);
            GlStateManager._activeTexture(prevActiveTex != 0 ? prevActiveTex : GL13.GL_TEXTURE0);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GlStateManager._viewport(0, 0, main.viewWidth, main.viewHeight);
            if (prevScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (prevStencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
            if (prevDepthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (prevCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(prevDepthMask);
            RenderSystem.setShaderColor(prevShaderColor[0], prevShaderColor[1], prevShaderColor[2], prevShaderColor[3]);
            RenderSystem.setShader(() -> prevShader);
            RenderSystem.defaultBlendFunc();
        }
    }

    private static float smooth01(float x) {
        float t = Mth.clamp(x, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    private static void ensureTargets(int width, int height) {
        if (postTarget == null || postTarget.width != width || postTarget.height != height) {
            if (postTarget != null) postTarget.destroyBuffers();
            postTarget = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            postTarget.setFilterMode(GL11.GL_LINEAR);
        }
        if (sceneCopy == null || sceneCopy.width != width || sceneCopy.height != height) {
            if (sceneCopy != null) sceneCopy.destroyBuffers();
            sceneCopy = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            sceneCopy.setFilterMode(GL11.GL_LINEAR);
        }
    }

    public static void release() {
        activeStartNanos = 0L;
        hasCapturedIrisProjection = false;
        irisRenderedThisFrame = false;
        loggedErrorOnce = false;
        if (postTarget != null) {
            postTarget.destroyBuffers();
            postTarget = null;
        }
        if (sceneCopy != null) {
            sceneCopy.destroyBuffers();
            sceneCopy = null;
        }
    }
}
