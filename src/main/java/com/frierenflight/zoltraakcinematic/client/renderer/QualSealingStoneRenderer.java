// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Block entity renderer for the Qual sealing stone unsealing ritual:
 * magic circle, floating rune ring, shockwave rings, and skyward fire beam.
 */
public class QualSealingStoneRenderer implements BlockEntityRenderer<QualSealingStoneBlockEntity> {

    public static final ResourceLocation TEX_MAGIC_CIRCLE = ResourceLocation.fromNamespaceAndPath(
            ZoltraakCinematicMod.MODID, "textures/spell/unsealing_magic_circle.png");
    public static final ResourceLocation TEX_RUNE_RING = ResourceLocation.fromNamespaceAndPath(
            ZoltraakCinematicMod.MODID, "textures/spell/unsealing_rune_ring.png");
    public static final ResourceLocation TEX_FIRE_BEAM = ResourceLocation.fromNamespaceAndPath(
            ZoltraakCinematicMod.MODID, "textures/spell/unsealing_fire_beam.png");

    public static final RenderType RENDER_TYPE_CIRCLE = ZoltraakRenderTypes.unsealingCircle(TEX_MAGIC_CIRCLE);
    public static final RenderType RENDER_TYPE_RUNE_RING = ZoltraakRenderTypes.unsealingCircle(TEX_RUNE_RING);
    public static final RenderType RENDER_TYPE_FIRE_BEAM = ZoltraakRenderTypes.unsealingFireBeam(TEX_FIRE_BEAM);

    private static final int ARC_SEGS = 48;
    private static final float[] ARC48_COS = new float[ARC_SEGS + 1];
    private static final float[] ARC48_SIN = new float[ARC_SEGS + 1];
    private static final float[] ARC48_MID_COS = new float[ARC_SEGS];
    private static final float[] ARC48_MID_SIN = new float[ARC_SEGS];

    private static final int RING_SEGS = 16;
    private static final float[] RING16_COS = new float[RING_SEGS + 1];
    private static final float[] RING16_SIN = new float[RING_SEGS + 1];
    private static final float[] RING16_MID_COS = new float[RING_SEGS];
    private static final float[] RING16_MID_SIN = new float[RING_SEGS];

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
        for (int i = 0; i < RING_SEGS; i++) {
            double mid = ((i + 0.5d) * Math.PI * 2.0d) / RING_SEGS;
            RING16_MID_COS[i] = (float) Math.cos(mid);
            RING16_MID_SIN[i] = (float) Math.sin(mid);
        }
    }

    private static final Map<BlockPos, DeferredSealingDraw> DEFERRED_DRAWS = new LinkedHashMap<>();
    private static final long SEAL_LIGHT_TTL_NANOS = 1_000_000_000L; // 1.0 s (refreshed every clientTick + render)
    private static final Map<BlockPos, TrackedSeal> ACTIVE_SEAL_LIGHTS = new LinkedHashMap<>();

    public record ActiveSealLight(BlockPos pos, float progress, long lastSeenNanos) {}

    private static final class TrackedSeal {
        java.lang.ref.WeakReference<QualSealingStoneBlockEntity> blockEntityRef;
        final BlockPos pos;
        long lastSeenNanos;

        TrackedSeal(QualSealingStoneBlockEntity be, BlockPos pos, long lastSeenNanos) {
            this.blockEntityRef = new java.lang.ref.WeakReference<>(be);
            this.pos = pos;
            this.lastSeenNanos = lastSeenNanos;
        }
    }

    public record DeferredSealingDraw(
            QualSealingStoneBlockEntity blockEntity,
            float partialTick,
            PoseStack pose,
            Matrix4f modelView,
            Matrix4f projection,
            int packedLight,
            int packedOverlay
    ) {}

    public static boolean hasDeferredDraw() {
        return !DEFERRED_DRAWS.isEmpty();
    }

    public static void clearDeferred() {
        DEFERRED_DRAWS.clear();
    }

    public static void resetState() {
        ACTIVE_SEAL_LIGHTS.clear();
        clearDeferred();
    }

    public static List<ActiveSealLight> getActiveSealLights() {
        return getActiveSealLights(0.0f);
    }

    /**
     * Tracks an actively unsealing stone from both {@code QualSealingStoneBlockEntity.clientTick()}
     * and {@code render(...)} so AFTER_SKY uploads are live on frame 1 and never drop when the
     * player looks away (frustum-culled behind camera).
     */
    public static void trackActiveSeal(QualSealingStoneBlockEntity blockEntity) {
        if (blockEntity == null || blockEntity.isRemoved() || !blockEntity.isUnsealing()) {
            return;
        }
        long now = System.nanoTime();
        TrackedSeal existing = ACTIVE_SEAL_LIGHTS.get(blockEntity.getBlockPos());
        if (existing != null) {
            if (existing.blockEntityRef.get() != blockEntity) {
                existing.blockEntityRef = new java.lang.ref.WeakReference<>(blockEntity);
            }
            existing.lastSeenNanos = now;
        } else {
            BlockPos immPos = blockEntity.getBlockPos().immutable();
            ACTIVE_SEAL_LIGHTS.put(immPos, new TrackedSeal(blockEntity, immPos, now));
        }
    }

    public static List<ActiveSealLight> getActiveSealLights(float partialTick) {
        if (ACTIVE_SEAL_LIGHTS.isEmpty()) {
            return Collections.emptyList();
        }
        long now = System.nanoTime();
        List<ActiveSealLight> result = new ArrayList<>(ACTIVE_SEAL_LIGHTS.size());
        Iterator<Map.Entry<BlockPos, TrackedSeal>> iter = ACTIVE_SEAL_LIGHTS.entrySet().iterator();
        while (iter.hasNext()) {
            TrackedSeal entry = iter.next().getValue();
            QualSealingStoneBlockEntity be = entry.blockEntityRef.get();
            if (be == null || be.isRemoved() || !be.isUnsealing() || (now - entry.lastSeenNanos > SEAL_LIGHT_TTL_NANOS)) {
                iter.remove();
            } else {
                float liveProgress = be.getUnsealProgress(partialTick);
                result.add(new ActiveSealLight(entry.pos, liveProgress, entry.lastSeenNanos));
            }
        }
        return result;
    }

    public static void renderIrisPhase1(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) return;
        float bloomScale = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getQualGlow();
        for (DeferredSealingDraw draw : DEFERRED_DRAWS.values()) {
            if (draw.blockEntity.isRemoved() || !draw.blockEntity.isUnsealing()) continue;
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            ZoltraakRenderPass.renderIrisScaled(bufferSource, bloomScale,
                    () -> emitIrisEmissiveProxy(draw.blockEntity, draw.partialTick, draw.pose, bufferSource));
        }
    }

    public static void renderDeferred(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) return;
        for (DeferredSealingDraw draw : DEFERRED_DRAWS.values()) {
            if (draw.blockEntity.isRemoved() || !draw.blockEntity.isUnsealing()) continue;
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            renderInternal(draw.blockEntity, draw.partialTick, draw.pose, bufferSource, draw.packedLight, draw.packedOverlay);
        }
        DEFERRED_DRAWS.clear();
    }

    public QualSealingStoneRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(QualSealingStoneBlockEntity blockEntity) {
        return blockEntity.isUnsealing();
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public void render(QualSealingStoneBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (!blockEntity.isUnsealing()) {
            return;
        }

        if (!ShaderCompatibility.isShadowPass()) {
            trackActiveSeal(blockEntity);
        }

        // Universal Deferred Pipeline: defer to AFTER_LEVEL (both Vanilla & Iris/Oculus) after water/clouds/weather
        if (ShaderCompatibility.isShadowPass()) {
            return;
        }
        if (ZoltraakRenderPass.shouldDefer()) {
            PoseStack copy = new PoseStack();
            copy.last().pose().set(poseStack.last().pose());
            copy.last().normal().set(poseStack.last().normal());

            DEFERRED_DRAWS.put(blockEntity.getBlockPos().immutable(), new DeferredSealingDraw(
                    blockEntity,
                    partialTick,
                    copy,
                    new Matrix4f(RenderSystem.getModelViewMatrix()),
                    new Matrix4f(RenderSystem.getProjectionMatrix()),
                    packedLight,
                    packedOverlay
            ));
            return;
        }

        // Vanilla / Shaders disabled direct pass
        renderInternal(blockEntity, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
    }

    private static void emitIrisEmissiveProxy(QualSealingStoneBlockEntity blockEntity, float partialTick,
                                              PoseStack poseStack, MultiBufferSource bufferSource) {
        float progress = blockEntity.getUnsealProgress(partialTick);
        if (progress <= 0.01f) return;

        float ticks = blockEntity.getUnsealTicks() + partialTick;
        float pulse = 0.82f + 0.18f * Mth.sin(ticks * 0.35f);
        float circleScale = Math.min(progress * 4.0f, 1.0f) * 1.65f;
        float circleAlpha = Mth.clamp(Math.min(progress * 5.0f, 1.0f) * pulse * 0.74f, 0.0f, 0.76f);
        float circleGuard = ZoltraakRenderPass.irisFadeGuard(circleAlpha);
        float corruptShift = Mth.clamp(progress * 1.8f, 0.0f, 1.0f);
        float cr = Mth.lerp(corruptShift, 0.35f, 0.88f);
        float cg = Mth.lerp(corruptShift, 0.86f, 0.22f + 0.12f * pulse);
        float cb = 1.00f;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.465, 0.5);

        // 1. Ground Magic Circle (Rot = ticks * 14, matching Phase 2 exactly)
        if (circleScale > 0.01f && circleAlpha > 0.01f) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.015, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(ticks * 14.0f));
            Matrix4f circleMat = poseStack.last().pose();
            RenderType circleType = ZoltraakRenderTypes.irisEmissiveTextured(TEX_MAGIC_CIRCLE);
            VertexConsumer circleVc = bufferSource.getBuffer(circleType);
            float fr = cr * circleGuard;
            float fg = cg * circleGuard;
            float fb = cb * circleGuard;
            ZoltraakRenderPass.addProxyVertex(circleVc, circleMat, -circleScale, 0.0, -circleScale, 0.0f, 0.0f, fr, fg, fb, circleAlpha, 0.0f, 1.0f, 0.0f);
            ZoltraakRenderPass.addProxyVertex(circleVc, circleMat,  circleScale, 0.0, -circleScale, 1.0f, 0.0f, fr, fg, fb, circleAlpha, 0.0f, 1.0f, 0.0f);
            ZoltraakRenderPass.addProxyVertex(circleVc, circleMat,  circleScale, 0.0,  circleScale, 1.0f, 1.0f, fr, fg, fb, circleAlpha, 0.0f, 1.0f, 0.0f);
            ZoltraakRenderPass.addProxyVertex(circleVc, circleMat, -circleScale, 0.0,  circleScale, 0.0f, 1.0f, fr, fg, fb, circleAlpha, 0.0f, 1.0f, 0.0f);
            ZoltraakRenderTypes.endIrisBatch(bufferSource, circleType);
            poseStack.popPose();
        }

        // 2. Floating Cylindrical Runic Ring (progress >= 0.15f, matching Phase 2)
        if (progress >= 0.15f) {
            float liftProgress = Mth.clamp((progress - 0.15f) / 0.5f, 0.0f, 1.0f);
            float ringY = liftProgress * 1.05f + 0.05f;
            float ringH = 0.38f;
            float radius = 1.35f;
            float ra = Mth.clamp((progress - 0.15f) * 3.0f, 0.0f, 1.0f) * 0.92f;
            if (ra > 0.01f) {
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(-ticks * 20.0f));
                Matrix4f ringMat = poseStack.last().pose();
                RenderType ringType = ZoltraakRenderTypes.irisEmissiveTextured(TEX_RUNE_RING);
                VertexConsumer ringVc = bufferSource.getBuffer(ringType);
                float ringGuard = ZoltraakRenderPass.irisFadeGuard(ra);
                float rr = 0.88f * ringGuard;
                float rg = 0.24f * ringGuard;
                float rb = 1.00f * ringGuard;
                for (int i = 0; i < RING_SEGS; i++) {
                    float x1 = RING16_COS[i] * radius;
                    float z1 = RING16_SIN[i] * radius;
                    float x2 = RING16_COS[i + 1] * radius;
                    float z2 = RING16_SIN[i + 1] * radius;
                    float u1 = (float) i / RING_SEGS;
                    float u2 = (float) (i + 1) / RING_SEGS;
                    float nx = RING16_MID_COS[i];
                    float nz = RING16_MID_SIN[i];
                    ZoltraakRenderPass.addProxyVertex(ringVc, ringMat, x1, ringY,         z1, u1, 1.0f, rr, rg, rb, ra, nx, 0.0f, nz);
                    ZoltraakRenderPass.addProxyVertex(ringVc, ringMat, x2, ringY,         z2, u2, 1.0f, rr, rg, rb, ra, nx, 0.0f, nz);
                    ZoltraakRenderPass.addProxyVertex(ringVc, ringMat, x2, ringY + ringH, z2, u2, 0.0f, rr, rg, rb, ra, nx, 0.0f, nz);
                    ZoltraakRenderPass.addProxyVertex(ringVc, ringMat, x1, ringY + ringH, z1, u1, 0.0f, rr, rg, rb, ra, nx, 0.0f, nz);
                }
                ZoltraakRenderTypes.endIrisBatch(bufferSource, ringType);
                poseStack.popPose();
            }
        }

        // 3. Ground aura ring & Skyward Corrupted Beam Column
        Matrix4f mat = poseStack.last().pose();
        VertexConsumer quadVc = bufferSource.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
        boolean emittedQuads = false;
        if (circleScale > 0.01f && circleAlpha > 0.01f) {
            ZoltraakRenderPass.emitFeatheredRing(
                    quadVc, mat, new Vec3(0.0, 0.03, 0.0), new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 0.0, 1.0),
                    Math.max(0.1, circleScale - 0.35), circleScale, circleScale + 0.60, 28,
                    cr * circleGuard, cg * circleGuard, cb * circleGuard, Mth.clamp(circleAlpha * 0.50f, 0.0f, 0.40f)
            );
            emittedQuads = true;
        }
        if (progress >= 0.60f) {
            float beamProgress = Mth.clamp((progress - 0.60f) / 0.35f, 0.0f, 1.0f);
            double height = 28.0 * beamProgress;
            double hw = 0.52 * beamProgress;
            float ba = Mth.clamp(0.76f * beamProgress, 0.0f, 0.78f);
            if (height > 0.1 && ba > 0.01f) {
                float bg = ZoltraakRenderPass.irisFadeGuard(ba);
                Vec3 base = Vec3.ZERO;
                Vec3 apex = new Vec3(0.0, height, 0.0);
                Vec3 camDir = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                        .subtract(blockEntity.getBlockPos().getX() + 0.5, blockEntity.getBlockPos().getY() + 0.465, blockEntity.getBlockPos().getZ() + 0.5);
                Vec3 side = new Vec3(0.0, 1.0, 0.0).cross(camDir);
                side = side.lengthSqr() < 1.0E-5 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();

                ZoltraakRenderPass.emitFeatheredBeamSegment(
                        quadVc, mat, base, apex, side,
                        hw * 0.65, hw * 2.65,
                        0.82f * bg, 0.34f * bg, 1.00f * bg, ba * 0.85f,
                        0.58f * bg, 0.14f * bg, 0.96f * bg, ba * 0.60f
                );
                ZoltraakRenderPass.emitFeatheredBeamSegment(
                        quadVc, mat, base, apex, side,
                        hw * 0.30, hw * 1.25,
                        0.96f * bg, 0.62f * bg, 1.00f * bg, ba,
                        0.82f * bg, 0.30f * bg, 1.00f * bg, ba * 0.72f
                );
                emittedQuads = true;
            }
        }
        if (emittedQuads) {
            ZoltraakRenderTypes.endIrisBatch(bufferSource, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
        }

        poseStack.popPose();
    }

    /**
     * Master internal renderer implementing Zoltraak's visual complexity with zero-GC primitives
     * and batched additive flushes (9 flushes -> 5 flushes, 100% mathematically identical pixels).
     */
    private static void renderInternal(QualSealingStoneBlockEntity blockEntity, float partialTick,
                                       PoseStack poseStack, MultiBufferSource bufferSource,
                                       int packedLight, int packedOverlay) {
        float bloomScale = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getQualGlow();
        if (bloomScale <= 0.004f) {
            return;
        }
        float progress = blockEntity.getUnsealProgress(partialTick);
        float ticks = blockEntity.getUnsealTicks() + partialTick;

        Minecraft mc = Minecraft.getInstance();
        Quaternionf camRot = mc.getEntityRenderDispatcher().cameraOrientation();
        // Keep explicit `new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot)` form for Forge 1.20.1 Rule #19b chirality parity
        Vector3f camRight = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);
        Vector3f camUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);

        poseStack.pushPose();
        // Translate to the center top of the stone altar plinth (Y = 0.465)
        poseStack.translate(0.5, 0.465, 0.5);
        Matrix4f baseMat = poseStack.last().pose();

        float circleScale = Math.min(progress * 4.0f, 1.0f) * 1.65f;
        float pulse = 0.82f + 0.18f * Mth.sin(ticks * 0.35f);
        float circleAlpha = Math.min(progress * 5.0f, 1.0f) * pulse;
        float corruptShift = Mth.clamp(progress * 1.8f, 0.0f, 1.0f);
        float cr = Mth.lerp(corruptShift, 0.25f, 0.85f);
        float cg = Mth.lerp(corruptShift, 0.75f, 0.15f + 0.10f * pulse);
        float cb = Mth.lerp(corruptShift, 1.00f, 0.95f);

        boolean hasCircle = circleScale > 0.01f;
        boolean hasRing = progress >= 0.15f;
        float ringLift = hasRing ? Mth.clamp((progress - 0.15f) / 0.5f, 0.0f, 1.0f) : 0.0f;
        float ringY = ringLift * 1.05f + 0.05f;
        float ringH = 0.38f;
        float ringRadius = 1.35f;
        float ringAlpha = hasRing ? Mth.clamp((progress - 0.15f) * 3.0f, 0.0f, 1.0f) * 0.95f : 0.0f;

        float beamProgress = progress > 0.60f ? Mth.clamp((progress - 0.60f) / 0.35f, 0.0f, 1.0f) : 0.0f;
        float beamHeight = beamProgress * 28.0f;
        boolean hasBeam = progress > 0.60f && beamHeight >= 0.05f;

        // 1. Textured Additive Shader Layers (each requires its own dedicated shader pipeline flush)
        if (hasCircle) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.015, 0.0);
            poseStack.mulPose(Axis.YP.rotationDegrees(ticks * 14.0f));
            Matrix4f circlePose = poseStack.last().pose();
            VertexConsumer circleBuilder = bufferSource.getBuffer(RENDER_TYPE_CIRCLE);
            circleBuilder.addVertex(circlePose, -circleScale, 0.0f, -circleScale).setUv(0.0f, 0.0f).setColor(cr, cg, cb, circleAlpha);
            circleBuilder.addVertex(circlePose,  circleScale, 0.0f, -circleScale).setUv(1.0f, 0.0f).setColor(cr, cg, cb, circleAlpha);
            circleBuilder.addVertex(circlePose,  circleScale, 0.0f,  circleScale).setUv(1.0f, 1.0f).setColor(cr, cg, cb, circleAlpha);
            circleBuilder.addVertex(circlePose, -circleScale, 0.0f,  circleScale).setUv(0.0f, 1.0f).setColor(cr, cg, cb, circleAlpha);
            poseStack.popPose();
            ZoltraakRenderPass.endBatchWithBloom(bufferSource, RENDER_TYPE_CIRCLE, bloomScale);
        }

        if (hasRing) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-ticks * 20.0f));
            Matrix4f ringPose = poseStack.last().pose();
            VertexConsumer ringBuilder = bufferSource.getBuffer(RENDER_TYPE_RUNE_RING);
            float rr = 0.82f, rg = 0.18f, rb = 0.96f;
            for (int i = 0; i < RING_SEGS; i++) {
                float x1 = RING16_COS[i] * ringRadius;
                float z1 = RING16_SIN[i] * ringRadius;
                float x2 = RING16_COS[i + 1] * ringRadius;
                float z2 = RING16_SIN[i + 1] * ringRadius;
                float u1 = (float) i / RING_SEGS;
                float u2 = (float) (i + 1) / RING_SEGS;
                // Offset V by +2.0 to signal seamless U-wrapped cylinder mode in unsealing_magic_circle.fsh
                ringBuilder.addVertex(ringPose, x1, ringY,         z1).setUv(u1, 3.0f).setColor(rr, rg, rb, ringAlpha);
                ringBuilder.addVertex(ringPose, x2, ringY,         z2).setUv(u2, 3.0f).setColor(rr, rg, rb, ringAlpha);
                ringBuilder.addVertex(ringPose, x2, ringY + ringH, z2).setUv(u2, 2.0f).setColor(rr, rg, rb, ringAlpha);
                ringBuilder.addVertex(ringPose, x1, ringY + ringH, z1).setUv(u1, 2.0f).setColor(rr, rg, rb, ringAlpha);
            }
            poseStack.popPose();
            ZoltraakRenderPass.endBatchWithBloom(bufferSource, RENDER_TYPE_RUNE_RING, bloomScale);
        }

        if (hasBeam) {
            float halfW = (0.52f + 0.12f * Mth.sin(ticks * 0.7f)) * beamProgress;
            float vTop = Math.max(0.1f, beamHeight / 14.0f);
            float br = 0.82f, bg = 0.20f, bb = 0.98f, ba = beamProgress * 0.95f;
            VertexConsumer beamBuilder = bufferSource.getBuffer(RENDER_TYPE_FIRE_BEAM);
            for (int i = 0; i < 4; i++) {
                float angle = i * 45.0f + ticks * 4.0f;
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotationDegrees(angle));
                Matrix4f p = poseStack.last().pose();
                beamBuilder.addVertex(p, -halfW, 0.0f,       0.0f).setUv(0.0f, 0.0f).setColor(br, bg, bb, ba);
                beamBuilder.addVertex(p,  halfW, 0.0f,       0.0f).setUv(1.0f, 0.0f).setColor(br, bg, bb, ba);
                beamBuilder.addVertex(p,  halfW, beamHeight, 0.0f).setUv(1.0f, vTop).setColor(br, bg, bb, ba * 0.6f);
                beamBuilder.addVertex(p, -halfW, beamHeight, 0.0f).setUv(0.0f, vTop).setColor(br, bg, bb, ba * 0.6f);
                poseStack.popPose();
            }
            ZoltraakRenderPass.endBatchWithBloom(bufferSource, RENDER_TYPE_FIRE_BEAM, bloomScale);
        }

        // 2. Unified Additive Procedural Lines & Spirals Batch (ZoltraakRenderTypes.LIGHT — 1 flush instead of 3!)
        if (hasCircle || hasRing || hasBeam) {
            VertexConsumer lines = bufferSource.getBuffer(ZoltraakRenderTypes.LIGHT);

            if (hasCircle) {
                arcXZ(lines, baseMat, 0.02f, circleScale * 1.02f, 0.022f, circleAlpha * 0.85f, cr, cg, cb);
                arcXZ(lines, baseMat, 0.02f, circleScale * 0.58f, 0.016f, circleAlpha * 0.70f, 0.90f, 0.35f, 1.0f);

                // 6 Collapsing / Inward-spiraling energy charge ribbons (zero-GC primitive math)
                for (int k = 0; k < 6; k++) {
                    double baseA = k * (Math.PI * 2.0 / 6.0) - ticks * 0.14;
                    float prevA = (float) baseA;
                    float prevR = circleScale + 0.08f;
                    float prevX = Mth.cos(prevA) * prevR;
                    float prevZ = Mth.sin(prevA) * prevR;
                    for (int j = 0; j < 14; j++) {
                        double p = j / 14.0;
                        double q = (j + 1) / 14.0;
                        float nextA = (float) (baseA + q * 1.5);
                        float nextR = (float) (circleScale * (1.0 - q) + 0.08);
                        float nextX = Mth.cos(nextA) * nextR;
                        float nextZ = Mth.sin(nextA) * nextR;
                        float w = (float) (0.024 * Math.sin(p * Math.PI));
                        ribbonPrim(lines, baseMat, prevX, 0.025f, prevZ, nextX, 0.025f, nextZ, 0.0f, 1.0f, 0.0f, w, circleAlpha * 0.75f, cr, cg, cb);
                        prevX = nextX;
                        prevZ = nextZ;
                    }
                }
            }

            if (hasRing) {
                arcXZ(lines, baseMat, ringY,         ringRadius + 0.01f, 0.015f, ringAlpha * 0.85f, 0.85f, 0.25f, 0.98f);
                arcXZ(lines, baseMat, ringY + ringH, ringRadius + 0.01f, 0.015f, ringAlpha * 0.85f, 0.85f, 0.25f, 0.98f);

                // Double helical corrupted mana spirals wrapping around the cylinder
                float helixR = ringRadius + 0.06f;
                float topY = ringY + ringH;
                for (int h = 0; h < 2; h++) {
                    double offsetAngle = h * Math.PI + ticks * 0.22;
                    float prevAng = (float) offsetAngle;
                    float prevX = Mth.cos(prevAng) * helixR;
                    float prevZ = Mth.sin(prevAng) * helixR;
                    float prevY = 0.0f;
                    for (int j = 0; j < 20; j++) {
                        double q = (j + 1) / 20.0;
                        float nextAng = (float) (q * Math.PI * 3.5 + offsetAngle);
                        float nextX = Mth.cos(nextAng) * helixR;
                        float nextZ = Mth.sin(nextAng) * helixR;
                        float nextY = (float) (q * topY);
                        float midAng = (prevAng + nextAng) * 0.5f;
                        ribbonPrim(lines, baseMat, prevX, prevY, prevZ, nextX, nextY, nextZ, Mth.cos(midAng), 0.0f, Mth.sin(midAng), 0.018f, ringAlpha * 0.70f, 0.80f, 0.15f, 0.95f);
                        prevAng = nextAng;
                        prevX = nextX;
                        prevY = nextY;
                        prevZ = nextZ;
                    }
                }
            }

            if (hasBeam) {
                // 6 Helical Spiraling Energy Tendrils coiling around the pillar up into the sky
                float tendrilW = 0.022f * beamProgress;
                float tendrilA = beamProgress * 0.75f;
                for (int k = 0; k < 6; k++) {
                    double baseAngle = k * (Math.PI / 3.0) + ticks * 0.22;
                    float prevY = 0.0f;
                    float prevAng = (float) baseAngle;
                    float prevR = (0.58f + 0.12f * Mth.sin(ticks * 0.5f)) * beamProgress;
                    float prevX = Mth.cos(prevAng) * prevR;
                    float prevZ = Mth.sin(prevAng) * prevR;
                    for (int j = 0; j < 32; j++) {
                        float nextY = ((j + 1) / 32.0f) * beamHeight;
                        float nextAng = (float) (nextY * 0.42 + baseAngle);
                        float nextR = (0.58f + 0.12f * Mth.sin(nextY * 0.35f + ticks * 0.5f)) * beamProgress;
                        float nextX = Mth.cos(nextAng) * nextR;
                        float nextZ = Mth.sin(nextAng) * nextR;
                        float midAng = (prevAng + nextAng) * 0.5f;
                        ribbonPrim(lines, baseMat, prevX, prevY, prevZ, nextX, nextY, nextZ, Mth.cos(midAng), 0.0f, Mth.sin(midAng), tendrilW, tendrilA, 0.80f, 0.15f, 0.95f);
                        prevY = nextY;
                        prevAng = nextAng;
                        prevX = nextX;
                        prevZ = nextZ;
                    }
                }

                // 4 Rushing Skyward Shockwave Rings shooting up the beam
                double safeHeight = Math.max(1.0, beamHeight);
                for (int k = 0; k < 4; k++) {
                    double rawPhase = (ticks * (0.85 / 28.0)) + (k * 0.25);
                    double phase = rawPhase - Math.floor(rawPhase);
                    float shockY = (float) (phase * safeHeight);
                    float shockR = (float) ((0.60 + 0.10 * phase) * beamProgress);
                    float shockFade = (float) (1.0 - phase);
                    arcXZ(lines, baseMat, shockY, shockR, 0.028f, beamProgress * shockFade * 0.75f, 0.90f, 0.35f, 1.0f);
                }

                // 3 Ground Expanding Shockwave Rings
                for (int k = 0; k < 3; k++) {
                    double waveAge = (ticks * 0.40 + k * 8.0) % 24.0;
                    float waveR = (float) ((0.6 + waveAge * 0.28) * beamProgress);
                    float waveAlpha = (float) Math.max(0.0, (1.0 - waveAge / 24.0) * beamProgress * 0.65);
                    arcXZ(lines, baseMat, 0.03f, waveR, 0.026f, waveAlpha, 0.80f, 0.15f, 0.95f);
                }
            }

            ZoltraakRenderPass.endBatchWithBloom(bufferSource, ZoltraakRenderTypes.LIGHT, bloomScale);
        }

        // 3. Unified Additive Lens Flare Batch (ZoltraakRenderTypes.ZOL_GLOW — 1 flush instead of 3!)
        if ((hasCircle || hasRing || hasBeam)
                && com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isLensFlaresEnabled()) {
            VertexConsumer glow = bufferSource.getBuffer(ZoltraakRenderTypes.ZOL_GLOW);

            if (hasCircle) {
                float glowSize = (0.35f + 0.25f * pulse) * Math.min(progress * 4.0f, 1.0f);
                quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 2.6f,  glowSize * 2.6f,  0.75f, 0.15f, 0.95f, circleAlpha * 0.55f);
                quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 0.85f, glowSize * 0.85f, 0.95f, 0.85f, 1.0f,  circleAlpha * 0.95f);
                quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 4.6f,  glowSize * 0.12f, 0.85f, 0.35f, 1.0f,  circleAlpha * 0.80f);
                quadBillboard(glow, baseMat, 0.04f, camRight, camUp, glowSize * 0.12f, glowSize * 2.0f,  0.70f, 0.20f, 0.90f, circleAlpha * 0.65f);
            }

            if (hasRing) {
                float ringCenterY = ringY + ringH * 0.5f;
                float ringGlowSize = 0.5f * ringAlpha;
                quadBillboard(glow, baseMat, ringCenterY, camRight, camUp, ringGlowSize * 2.2f, ringGlowSize * 2.2f, 0.75f, 0.15f, 0.95f, ringAlpha * 0.5f);
                quadBillboard(glow, baseMat, ringCenterY, camRight, camUp, ringGlowSize * 0.7f, ringGlowSize * 0.7f, 0.95f, 0.85f, 1.0f,  ringAlpha * 0.9f);
                quadBillboard(glow, baseMat, ringCenterY, camRight, camUp, ringGlowSize * 3.2f, ringGlowSize * 0.1f, 0.85f, 0.35f, 1.0f,  ringAlpha * 0.7f);
            }

            if (hasBeam) {
                float eruptionSize = 1.4f * beamProgress;
                quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 3.2f,  eruptionSize * 3.2f,  0.75f, 0.15f, 0.95f, beamProgress * 0.65f);
                quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 1.1f,  eruptionSize * 1.1f,  0.95f, 0.85f, 1.0f,  beamProgress * 0.95f);
                quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 6.5f,  eruptionSize * 0.18f, 0.85f, 0.35f, 1.0f,  beamProgress * 0.90f);
                quadBillboard(glow, baseMat, 0.25f,      camRight, camUp, eruptionSize * 0.18f, eruptionSize * 3.8f,  0.70f, 0.18f, 0.90f, beamProgress * 0.70f);
                float topSize = 0.9f * beamProgress;
                quadBillboard(glow, baseMat, beamHeight, camRight, camUp, topSize * 2.0f,       topSize * 2.0f,       0.75f, 0.20f, 0.95f, beamProgress * 0.60f);
                quadBillboard(glow, baseMat, beamHeight, camRight, camUp, topSize * 3.5f,       topSize * 0.12f,      0.90f, 0.40f, 1.0f,  beamProgress * 0.75f);
            }

            ZoltraakRenderPass.endBatchWithBloom(bufferSource, ZoltraakRenderTypes.ZOL_GLOW, bloomScale);
        }

        poseStack.popPose();
    }

    // =========================================================================
    // Zero-GC Primitive Geometric & Billboard Emitters
    // =========================================================================

    private static void arcXZ(VertexConsumer b, Matrix4f m, float cy, float r,
                              float width, float alpha, float red, float green, float blue) {
        for (int i = 0; i < ARC_SEGS; i++) {
            float px = ARC48_COS[i] * r;
            float pz = ARC48_SIN[i] * r;
            float qx = ARC48_COS[i + 1] * r;
            float qz = ARC48_SIN[i + 1] * r;
            ribbonPrim(b, m, px, cy, pz, qx, cy, qz, ARC48_MID_COS[i], 0.0f, ARC48_MID_SIN[i], width, alpha, red, green, blue);
        }
    }

    private static void ribbonPrim(VertexConsumer b, Matrix4f m,
                                   float ax, float ay, float az,
                                   float cx, float cy, float cz,
                                   float sx, float sy, float sz,
                                   float width, float alpha, float r, float g, float blue) {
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

    private static void quadBillboard(VertexConsumer b, Matrix4f m, float cy,
                                      Vector3f camRight, Vector3f camUp, float scaleU, float scaleV,
                                      float r, float g, float blue, float a) {
        float ux = camRight.x * scaleU, uy = camRight.y * scaleU, uz = camRight.z * scaleU;
        float vx = camUp.x * scaleV,    vy = camUp.y * scaleV,    vz = camUp.z * scaleV;
        b.addVertex(m, -ux - vx, cy - uy - vy, -uz - vz).setUv(0.0F, 1.0F).setColor(r, g, blue, a);
        b.addVertex(m,  ux - vx, cy + uy - vy,  uz - vz).setUv(1.0F, 1.0F).setColor(r, g, blue, a);
        b.addVertex(m,  ux + vx, cy + uy + vy,  uz + vz).setUv(1.0F, 0.0F).setColor(r, g, blue, a);
        b.addVertex(m, -ux + vx, cy - uy + vy, -uz + vz).setUv(0.0F, 0.0F).setColor(r, g, blue, a);
    }
}
