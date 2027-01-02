// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MC 26.4 Renderpearl {@link BlockEntityRenderer} for {@link QualSealingStoneBlockEntity}
 * (ZERO raw OpenGL, ZERO live BlockEntity refs retained past extraction).
 *
 * <p>Renders the 5.0-second ancient unsealing ritual via {@link SubmitNodeCollector#submitCustomGeometry}:
 * rotating ground magic circle ({@link ZoltraakRenderPipelines#UNSEALING_MAGIC_CIRCLE}), lifting seamless
 * cylindrical runic ring, skyward fire column ({@link ZoltraakRenderPipelines#UNSEALING_FIRE_COLUMN}),
 * inward charge ribbons, helical mana tendrils, shockwave rings, and anamorphic lens flares.</p>
 */
public class QualSealingStoneRenderer
        implements BlockEntityRenderer<QualSealingStoneBlockEntity, QualSealingStoneRenderer.QualSealingStoneRenderState> {

    public static final Identifier TEX_MAGIC_CIRCLE =
            ZoltraakCinematicMod.id("textures/spell/unsealing_magic_circle.png");
    public static final Identifier TEX_RUNE_RING =
            ZoltraakCinematicMod.id("textures/spell/unsealing_rune_ring.png");
    public static final Identifier TEX_FIRE_BEAM =
            ZoltraakCinematicMod.id("textures/spell/unsealing_fire_beam.png");

    public static final RenderType RENDER_TYPE_CIRCLE = ZoltraakRenderTypes.unsealingCircle(TEX_MAGIC_CIRCLE);
    public static final RenderType RENDER_TYPE_RUNE_RING = ZoltraakRenderTypes.unsealingCircle(TEX_RUNE_RING);
    public static final RenderType RENDER_TYPE_FIRE_BEAM = ZoltraakRenderTypes.unsealingFireBeam(TEX_FIRE_BEAM);

    private static final int TOTAL_UNSEAL_TICKS = 100;
    private static final long SEAL_LIGHT_TTL_NANOS = 1_000_000_000L; // 1.0s TTL

    private static final int ARC_SEGS = 48;
    private static final float[] ARC48_COS = new float[ARC_SEGS + 1];
    private static final float[] ARC48_SIN = new float[ARC_SEGS + 1];
    private static final float[] ARC48_MID_COS = new float[ARC_SEGS];
    private static final float[] ARC48_MID_SIN = new float[ARC_SEGS];

    private static final int RING_SEGS = 16;
    private static final float[] RING16_COS = new float[RING_SEGS + 1];
    private static final float[] RING16_SIN = new float[RING_SEGS + 1];

    static {
        for (int i = 0; i <= ARC_SEGS; i++) {
            double ang = (i * Math.PI * 2.0d) / ARC_SEGS;
            ARC48_COS[i] = (float) Math.cos(ang);
            ARC48_SIN[i] = (float) Math.sin(ang);
        }
        for (int i = 0; i < ARC_SEGS; i++) {
            double mid = ((i + 0.5d) * Math.PI * 2.0d) / ARC_SEGS;
            ARC48_MID_COS[i] = (float) Math.cos(mid);
            ARC48_MID_SIN[i] = (float) Math.sin(mid);
        }
        for (int i = 0; i <= RING_SEGS; i++) {
            double ang = (i * Math.PI * 2.0d) / RING_SEGS;
            RING16_COS[i] = (float) Math.cos(ang);
            RING16_SIN[i] = (float) Math.sin(ang);
        }
    }

    /** Entity-free tracked seal entry for off-screen dynamic lighting (holds ZERO BlockEntity refs). */
    private static final class TrackedSeal {
        final BlockPos pos;
        int unsealTicks;
        long lastSeenNanos;

        TrackedSeal(BlockPos pos, int unsealTicks, long lastSeenNanos) {
            this.pos = pos;
            this.unsealTicks = unsealTicks;
            this.lastSeenNanos = lastSeenNanos;
        }
    }

    private static final Map<BlockPos, TrackedSeal> ACTIVE_SEAL_LIGHTS = new ConcurrentHashMap<>();

    /** Immutable, entity-free BlockEntityRenderState extracted per frame for {@link QualSealingStoneBlockEntity}. */
    public static final class QualSealingStoneRenderState extends BlockEntityRenderState {
        public boolean unsealing = false;
        public float progress = 0.0f;
        public float ticks = 0.0f;
    }

    public QualSealingStoneRenderer(BlockEntityRendererProvider.Context context) {
        // Stateless MC 26.4 renderer
    }

    /**
     * Refreshes an actively unsealing stone from {@code QualClientHelper} / {@code extractRenderState}
     * without retaining any live {@link QualSealingStoneBlockEntity} reference.
     */
    public static void trackActiveSeal(@Nullable QualSealingStoneBlockEntity blockEntity) {
        if (blockEntity == null || blockEntity.isRemoved() || !blockEntity.isUnsealing()) {
            return;
        }
        BlockPos immPos = blockEntity.getBlockPos().immutable();
        int ticks = blockEntity.getUnsealTicks();
        long now = System.nanoTime();
        TrackedSeal existing = ACTIVE_SEAL_LIGHTS.get(immPos);
        if (existing != null) {
            existing.unsealTicks = ticks;
            existing.lastSeenNanos = now;
        } else {
            ACTIVE_SEAL_LIGHTS.put(immPos, new TrackedSeal(immPos, ticks, now));
        }
    }

    /** Supplies active unsealing stone lights to {@link ZoltraakClientLightCollector#setSealLightProvider}. */
    public static List<ZoltraakClientLightCollector.ActiveSealLight> getActiveSealLights(float partialTick) {
        if (ACTIVE_SEAL_LIGHTS.isEmpty()) {
            return Collections.emptyList();
        }
        long now = System.nanoTime();
        List<ZoltraakClientLightCollector.ActiveSealLight> result = new ArrayList<>(ACTIVE_SEAL_LIGHTS.size());
        Iterator<Map.Entry<BlockPos, TrackedSeal>> iter = ACTIVE_SEAL_LIGHTS.entrySet().iterator();
        while (iter.hasNext()) {
            TrackedSeal entry = iter.next().getValue();
            if (now - entry.lastSeenNanos > SEAL_LIGHT_TTL_NANOS) {
                iter.remove();
            } else {
                float progress = Math.clamp((entry.unsealTicks + partialTick) / (float) TOTAL_UNSEAL_TICKS, 0.0f, 1.0f);
                result.add(new ZoltraakClientLightCollector.ActiveSealLight(entry.pos, progress));
            }
        }
        return result;
    }

    public static void resetState() {
        ACTIVE_SEAL_LIGHTS.clear();
    }

    @Override
    public QualSealingStoneRenderState createRenderState() {
        return new QualSealingStoneRenderState();
    }

    @Override
    public void extractRenderState(
            QualSealingStoneBlockEntity blockEntity,
            QualSealingStoneRenderState state,
            float partialTick,
            Vec3 cameraPos,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        boolean unsealing = blockEntity.isUnsealing();
        state.unsealing = unsealing;
        if (unsealing) {
            state.progress = blockEntity.getUnsealProgress(partialTick);
            state.ticks = blockEntity.getUnsealTicks() + partialTick;
            if (!ShaderPackBridgeManager.isShadowPass()) {
                trackActiveSeal(blockEntity);
            }
        } else {
            state.progress = 0.0f;
            state.ticks = 0.0f;
        }
    }

    @Override
    public void submit(
            QualSealingStoneRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (!state.unsealing || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }

        float bloomScale = ZoltraakCinematicClientConfig.getQualGlow();
        if (bloomScale <= 0.004f) {
            return;
        }
        float glowAlphaScale = Math.clamp(bloomScale, 0.0f, 1.5f);

        float progress = state.progress;
        float ticks = state.ticks;

        Vector3f camRight = new Vector3f(1.0f, 0.0f, 0.0f);
        Vector3f camUp = new Vector3f(0.0f, 1.0f, 0.0f);
        if (cameraState != null && cameraState.orientation != null) {
            camRight.rotate(cameraState.orientation);
            camUp.rotate(cameraState.orientation);
        }

        poseStack.pushPose();
        // Translate to the center top of the stone altar plinth (Y = 0.465)
        poseStack.translate(0.5d, 0.465d, 0.5d);

        float circleScale = Math.min(progress * 4.0f, 1.0f) * 1.65f;
        float pulse = 0.82f + 0.18f * Mth.sin(ticks * 0.35f);
        float circleAlpha = Math.clamp(Math.min(progress * 5.0f, 1.0f) * pulse * glowAlphaScale, 0.0f, 1.0f);
        float corruptShift = Math.clamp(progress * 1.8f, 0.0f, 1.0f);
        float cr = Mth.lerp(corruptShift, 0.25f, 0.85f);
        float cg = Mth.lerp(corruptShift, 0.75f, 0.15f + 0.10f * pulse);
        float cb = Mth.lerp(corruptShift, 1.00f, 0.95f);

        boolean hasCircle = circleScale > 0.01f && circleAlpha > 0.005f;
        boolean hasRing = progress >= 0.15f;
        float ringLift = hasRing ? Math.clamp((progress - 0.15f) / 0.5f, 0.0f, 1.0f) : 0.0f;
        float ringY = ringLift * 1.05f + 0.05f;
        float ringH = 0.38f;
        float ringRadius = 1.35f;
        float ringAlpha = hasRing ? Math.clamp(Math.clamp((progress - 0.15f) * 3.0f, 0.0f, 1.0f) * 0.95f * glowAlphaScale, 0.0f, 1.0f) : 0.0f;

        float beamProgress = progress > 0.60f ? Math.clamp((progress - 0.60f) / 0.35f, 0.0f, 1.0f) : 0.0f;
        float beamHeight = beamProgress * 28.0f;
        boolean hasBeam = progress > 0.60f && beamHeight >= 0.05f;

        // 1. Ground Unsealing Magic Circle (UNSEALING_MAGIC_CIRCLE pipeline)
        if (hasCircle) {
            poseStack.pushPose();
            poseStack.translate(0.0d, 0.015d, 0.0d);
            poseStack.rotateDegrees(Axis.YP, ticks * 14.0f);
            collector.submitCustomGeometry(poseStack, RENDER_TYPE_CIRCLE, (pose, vc) -> {
                Matrix4f mat = pose.pose();
                vc.addVertex(mat, -circleScale, 0.0f, -circleScale).setUv(0.0f, 0.0f).setColor(cr, cg, cb, circleAlpha);
                vc.addVertex(mat,  circleScale, 0.0f, -circleScale).setUv(1.0f, 0.0f).setColor(cr, cg, cb, circleAlpha);
                vc.addVertex(mat,  circleScale, 0.0f,  circleScale).setUv(1.0f, 1.0f).setColor(cr, cg, cb, circleAlpha);
                vc.addVertex(mat, -circleScale, 0.0f,  circleScale).setUv(0.0f, 1.0f).setColor(cr, cg, cb, circleAlpha);
            });
            poseStack.popPose();
        }

        // 2. Lifting Cylindrical Runic Ring (UNSEALING_MAGIC_CIRCLE pipeline, V offset +2.0 for seamless U-wrap)
        if (hasRing && ringAlpha > 0.005f) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, -ticks * 20.0f);
            collector.submitCustomGeometry(poseStack, RENDER_TYPE_RUNE_RING, (pose, vc) -> {
                Matrix4f mat = pose.pose();
                float rr = 0.82f, rg = 0.18f, rb = 0.96f;
                for (int i = 0; i < RING_SEGS; i++) {
                    float x1 = RING16_COS[i] * ringRadius;
                    float z1 = RING16_SIN[i] * ringRadius;
                    float x2 = RING16_COS[i + 1] * ringRadius;
                    float z2 = RING16_SIN[i + 1] * ringRadius;
                    float u1 = (float) i / RING_SEGS;
                    float u2 = (float) (i + 1) / RING_SEGS;
                    vc.addVertex(mat, x1, ringY,         z1).setUv(u1, 3.0f).setColor(rr, rg, rb, ringAlpha);
                    vc.addVertex(mat, x2, ringY,         z2).setUv(u2, 3.0f).setColor(rr, rg, rb, ringAlpha);
                    vc.addVertex(mat, x2, ringY + ringH, z2).setUv(u2, 2.0f).setColor(rr, rg, rb, ringAlpha);
                    vc.addVertex(mat, x1, ringY + ringH, z1).setUv(u1, 2.0f).setColor(rr, rg, rb, ringAlpha);
                }
            });
            poseStack.popPose();
        }

        // 3. Skyward Unsealing Fire Column (UNSEALING_FIRE_COLUMN pipeline, 4 intersecting rotated planes)
        if (hasBeam) {
            float halfW = (0.52f + 0.12f * Mth.sin(ticks * 0.7f)) * beamProgress;
            float vTop = Math.max(0.1f, beamHeight / 14.0f);
            float br = 0.82f, bg = 0.20f, bb = 0.98f;
            float ba = Math.clamp(beamProgress * 0.95f * glowAlphaScale, 0.0f, 1.0f);
            for (int i = 0; i < 4; i++) {
                float angle = i * 45.0f + ticks * 4.0f;
                poseStack.pushPose();
                poseStack.rotateDegrees(Axis.YP, angle);
                collector.submitCustomGeometry(poseStack, RENDER_TYPE_FIRE_BEAM, (pose, vc) -> {
                    Matrix4f mat = pose.pose();
                    vc.addVertex(mat, -halfW, 0.0f,       0.0f).setUv(0.0f, 0.0f).setColor(br, bg, bb, ba);
                    vc.addVertex(mat,  halfW, 0.0f,       0.0f).setUv(1.0f, 0.0f).setColor(br, bg, bb, ba);
                    vc.addVertex(mat,  halfW, beamHeight, 0.0f).setUv(1.0f, vTop).setColor(br, bg, bb, ba * 0.6f);
                    vc.addVertex(mat, -halfW, beamHeight, 0.0f).setUv(0.0f, vTop).setColor(br, bg, bb, ba * 0.6f);
                });
                poseStack.popPose();
            }
        }

        // 4. Unified Additive Procedural Arcs, Spirals & Shockwave Rings (ZoltraakRenderTypes.LIGHT)
        if (hasCircle || hasRing || hasBeam) {
            collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.LIGHT, (pose, lines) -> {
                Matrix4f baseMat = pose.pose();

                if (hasCircle) {
                    arcXZ(lines, baseMat, 0.02f, circleScale * 1.02f, 0.022f, circleAlpha * 0.85f, cr, cg, cb);
                    arcXZ(lines, baseMat, 0.02f, circleScale * 0.58f, 0.016f, circleAlpha * 0.70f, 0.90f, 0.35f, 1.0f);

                    for (int k = 0; k < 6; k++) {
                        double baseA = k * (Math.PI * 2.0d / 6.0d) - ticks * 0.14d;
                        float prevA = (float) baseA;
                        float prevR = circleScale + 0.08f;
                        float prevX = Mth.cos(prevA) * prevR;
                        float prevZ = Mth.sin(prevA) * prevR;
                        for (int j = 0; j < 14; j++) {
                            double p = j / 14.0d;
                            double q = (j + 1) / 14.0d;
                            float nextA = (float) (baseA + q * 1.5d);
                            float nextR = (float) (circleScale * (1.0d - q) + 0.08d);
                            float nextX = Mth.cos(nextA) * nextR;
                            float nextZ = Mth.sin(nextA) * nextR;
                            float w = (float) (0.024d * Math.sin(p * Math.PI));
                            ribbonPrim(lines, baseMat, prevX, 0.025f, prevZ, nextX, 0.025f, nextZ,
                                    0.0f, 1.0f, 0.0f, w, circleAlpha * 0.75f, cr, cg, cb);
                            prevX = nextX;
                            prevZ = nextZ;
                        }
                    }
                }

                if (hasRing && ringAlpha > 0.005f) {
                    arcXZ(lines, baseMat, ringY,         ringRadius + 0.01f, 0.015f, ringAlpha * 0.85f, 0.85f, 0.25f, 0.98f);
                    arcXZ(lines, baseMat, ringY + ringH, ringRadius + 0.01f, 0.015f, ringAlpha * 0.85f, 0.85f, 0.25f, 0.98f);

                    float helixR = ringRadius + 0.06f;
                    float topY = ringY + ringH;
                    for (int h = 0; h < 2; h++) {
                        double offsetAngle = h * Math.PI + ticks * 0.22d;
                        float prevAng = (float) offsetAngle;
                        float prevX = Mth.cos(prevAng) * helixR;
                        float prevZ = Mth.sin(prevAng) * helixR;
                        float prevY = 0.0f;
                        for (int j = 0; j < 20; j++) {
                            double q = (j + 1) / 20.0d;
                            float nextAng = (float) (q * Math.PI * 3.5d + offsetAngle);
                            float nextX = Mth.cos(nextAng) * helixR;
                            float nextZ = Mth.sin(nextAng) * helixR;
                            float nextY = (float) (q * topY);
                            float midAng = (prevAng + nextAng) * 0.5f;
                            ribbonPrim(lines, baseMat, prevX, prevY, prevZ, nextX, nextY, nextZ,
                                    Mth.cos(midAng), 0.0f, Mth.sin(midAng), 0.018f, ringAlpha * 0.70f, 0.80f, 0.15f, 0.95f);
                            prevAng = nextAng;
                            prevX = nextX;
                            prevY = nextY;
                            prevZ = nextZ;
                        }
                    }
                }

                if (hasBeam) {
                    float tendrilW = 0.022f * beamProgress;
                    float tendrilA = Math.clamp(beamProgress * 0.75f * glowAlphaScale, 0.0f, 1.0f);
                    for (int k = 0; k < 6; k++) {
                        double baseAngle = k * (Math.PI / 3.0d) + ticks * 0.22d;
                        float prevY = 0.0f;
                        float prevAng = (float) baseAngle;
                        float prevR = (0.58f + 0.12f * Mth.sin(ticks * 0.5f)) * beamProgress;
                        float prevX = Mth.cos(prevAng) * prevR;
                        float prevZ = Mth.sin(prevAng) * prevR;
                        for (int j = 0; j < 32; j++) {
                            float nextY = ((j + 1) / 32.0f) * beamHeight;
                            float nextAng = (float) (nextY * 0.42d + baseAngle);
                            float nextR = (0.58f + 0.12f * Mth.sin(nextY * 0.35f + ticks * 0.5f)) * beamProgress;
                            float nextX = Mth.cos(nextAng) * nextR;
                            float nextZ = Mth.sin(nextAng) * nextR;
                            float midAng = (prevAng + nextAng) * 0.5f;
                            ribbonPrim(lines, baseMat, prevX, prevY, prevZ, nextX, nextY, nextZ,
                                    Mth.cos(midAng), 0.0f, Mth.sin(midAng), tendrilW, tendrilA, 0.80f, 0.15f, 0.95f);
                            prevY = nextY;
                            prevAng = nextAng;
                            prevX = nextX;
                            prevZ = nextZ;
                        }
                    }

                    double safeHeight = Math.max(1.0d, beamHeight);
                    for (int k = 0; k < 4; k++) {
                        double rawPhase = (ticks * (0.85d / 28.0d)) + (k * 0.25d);
                        double phase = rawPhase - Math.floor(rawPhase);
                        float shockY = (float) (phase * safeHeight);
                        float shockR = (float) ((0.60d + 0.10d * phase) * beamProgress);
                        float shockFade = (float) (1.0d - phase);
                        arcXZ(lines, baseMat, shockY, shockR, 0.028f,
                                Math.clamp(beamProgress * shockFade * 0.75f * glowAlphaScale, 0.0f, 1.0f), 0.90f, 0.35f, 1.0f);
                    }

                    for (int k = 0; k < 3; k++) {
                        double waveAge = (ticks * 0.40d + k * 8.0d) % 24.0d;
                        float waveR = (float) ((0.6d + waveAge * 0.28d) * beamProgress);
                        float waveAlpha = Math.clamp((float) Math.max(0.0d, (1.0d - waveAge / 24.0d) * beamProgress * 0.65d * glowAlphaScale), 0.0f, 1.0f);
                        arcXZ(lines, baseMat, 0.03f, waveR, 0.026f, waveAlpha, 0.80f, 0.15f, 0.95f);
                    }
                }
            });
        }

        // 5. Anamorphic Lens Flares (ZoltraakRenderTypes.ZOL_GLOW)
        if ((hasCircle || hasRing || hasBeam) && ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
            collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.ZOL_GLOW, (pose, glow) -> {
                Matrix4f baseMat = pose.pose();

                if (hasCircle) {
                    float glowSize = (0.35f + 0.25f * pulse) * Math.min(progress * 4.0f, 1.0f);
                    quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 2.6f,  glowSize * 2.6f,  0.75f, 0.15f, 0.95f, circleAlpha * 0.55f);
                    quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 0.85f, glowSize * 0.85f, 0.95f, 0.85f, 1.0f,  circleAlpha * 0.95f);
                    quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 4.6f,  glowSize * 0.12f, 0.85f, 0.35f, 1.0f,  circleAlpha * 0.80f);
                    quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 0.12f, glowSize * 2.0f,  0.70f, 0.20f, 0.90f, circleAlpha * 0.65f);
                }

                if (hasRing && ringAlpha > 0.005f) {
                    float ringCenterY = ringY + ringH * 0.5f;
                    float ringGlowSize = 0.5f * ringAlpha;
                    quadBillboard(glow, baseMat, ringCenterY, camRight, camUp, ringGlowSize * 2.2f, ringGlowSize * 2.2f, 0.75f, 0.15f, 0.95f, ringAlpha * 0.5f);
                    quadBillboard(glow, baseMat, ringCenterY, camRight, camUp, ringGlowSize * 0.7f, ringGlowSize * 0.7f, 0.95f, 0.85f, 1.0f,  ringAlpha * 0.9f);
                    quadBillboard(glow, baseMat, ringCenterY, camRight, camUp, ringGlowSize * 3.2f, ringGlowSize * 0.1f, 0.85f, 0.35f, 1.0f,  ringAlpha * 0.7f);
                }

                if (hasBeam) {
                    float beamA = Math.clamp(beamProgress * glowAlphaScale, 0.0f, 1.0f);
                    float eruptionSize = 1.4f * beamProgress;
                    quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 3.2f,  eruptionSize * 3.2f,  0.75f, 0.15f, 0.95f, beamA * 0.65f);
                    quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 1.1f,  eruptionSize * 1.1f,  0.95f, 0.85f, 1.0f,  beamA * 0.95f);
                    quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 6.5f,  eruptionSize * 0.18f, 0.85f, 0.35f, 1.0f,  beamA * 0.90f);
                    quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 0.18f, eruptionSize * 3.8f,  0.70f, 0.18f, 0.90f, beamA * 0.70f);
                    float topSize = 0.9f * beamProgress;
                    quadBillboard(glow, baseMat, beamHeight, camRight, camUp, topSize * 2.0f,       topSize * 2.0f,       0.75f, 0.20f, 0.95f, beamA * 0.60f);
                    quadBillboard(glow, baseMat, beamHeight, camRight, camUp, topSize * 3.5f,       topSize * 0.12f,      0.90f, 0.40f, 1.0f,  beamA * 0.75f);
                }
            });
        }

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public AABB getRenderBoundingBox(QualSealingStoneBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        if (blockEntity.isUnsealing()) {
            return new AABB(
                    pos.getX() - 6.0d, pos.getY() - 1.0d, pos.getZ() - 6.0d,
                    pos.getX() + 7.0d, pos.getY() + 30.0d, pos.getZ() + 7.0d
            );
        }
        return new AABB(pos).inflate(1.0d);
    }

    // =========================================================================
    // Zero-GC Primitive Geometric & Billboard Emitters
    // =========================================================================
    private static void arcXZ(
            VertexConsumer b, Matrix4f m, float cy, float r,
            float width, float alpha, float red, float green, float blue
    ) {
        for (int i = 0; i < ARC_SEGS; i++) {
            float px = ARC48_COS[i] * r;
            float pz = ARC48_SIN[i] * r;
            float qx = ARC48_COS[i + 1] * r;
            float qz = ARC48_SIN[i + 1] * r;
            ribbonPrim(b, m, px, cy, pz, qx, cy, qz, ARC48_MID_COS[i], 0.0f, ARC48_MID_SIN[i], width, alpha, red, green, blue);
        }
    }

    private static void ribbonPrim(
            VertexConsumer b, Matrix4f m,
            float ax, float ay, float az,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            float width, float alpha, float r, float g, float blue
    ) {
        float wx = sx * width;
        float wy = sy * width;
        float wz = sz * width;
        float amx = ax - wx, amy = ay - wy, amz = az - wz;
        float apx = ax + wx, apy = ay + wy, apz = az + wz;
        float cpx = cx + wx, cpy = cy + wy, cpz = cz + wz;
        float cmx = cx - wx, cmy = cy - wy, cmz = cz - wz;
        b.addVertex(m, amx, amy, amz).setColor(r, g, blue, alpha);
        b.addVertex(m, apx, apy, apz).setColor(r, g, blue, alpha);
        b.addVertex(m, cpx, cpy, cpz).setColor(r, g, blue, alpha);
        b.addVertex(m, amx, amy, amz).setColor(r, g, blue, alpha);
        b.addVertex(m, cpx, cpy, cpz).setColor(r, g, blue, alpha);
        b.addVertex(m, cmx, cmy, cmz).setColor(r, g, blue, alpha);
    }

    private static void quadBillboard(
            VertexConsumer b, Matrix4f m, float cy,
            Vector3f camRight, Vector3f camUp, float scaleU, float scaleV,
            float r, float g, float blue, float a
    ) {
        float ux = camRight.x * scaleU, uy = camRight.y * scaleU, uz = camRight.z * scaleU;
        float vx = camUp.x * scaleV,    vy = camUp.y * scaleV,    vz = camUp.z * scaleV;
        b.addVertex(m, -ux - vx, cy - uy - vy, -uz - vz).setUv(0.0f, 1.0f).setColor(r, g, blue, a);
        b.addVertex(m,  ux - vx, cy + uy - vy,  uz - vz).setUv(1.0f, 1.0f).setColor(r, g, blue, a);
        b.addVertex(m,  ux + vx, cy + uy + vy,  uz + vz).setUv(1.0f, 0.0f).setColor(r, g, blue, a);
        b.addVertex(m, -ux + vx, cy - uy + vy, -uz + vz).setUv(0.0f, 0.0f).setColor(r, g, blue, a);
    }
}
