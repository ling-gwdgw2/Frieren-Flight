// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 26.4-Ready Pre-Split {@code RenderState} renderer for {@link MirrorRefractionEntity} powered by
 * the dedicated {@code mirror_refraction} Core GLSL 150 analytic SDF shader (zero raw OpenGL).
 * Integrates with {@link ZoltraakRenderPass} for clean post-water/translucent compositing and
 * Iris/Oculus Phase 1 emissive prism rim bloom.
 */
public class MirrorRefractionRenderer extends EntityRenderer<MirrorRefractionEntity> {

    private static final int OCT_SEGS = 8;
    private static final float[] OCT_COS = new float[OCT_SEGS + 1];
    private static final float[] OCT_SIN = new float[OCT_SEGS + 1];

    static {
        for (int i = 0; i <= OCT_SEGS; i++) {
            double ang = (i * Math.PI * 2.0d) / OCT_SEGS + Math.PI / 8.0d;
            OCT_COS[i] = (float) Math.cos(ang);
            OCT_SIN[i] = (float) Math.sin(ang);
        }
    }

    private static final Map<Integer, DeferredRefractionDraw> DEFERRED_DRAWS = new LinkedHashMap<>();

    public record MirrorRefractionRenderState(
            Vec3 normal,
            float ageTicks,
            float openScale,
            float flashStrength,
            float shatterProgress
    ) {}

    /**
     * Strictly entity-free immutable deferred snapshot (MC 26.4 Pre-Split {@code RenderState} compatible).
     */
    public record DeferredRefractionDraw(
            MirrorRefractionRenderer renderer,
            MirrorRefractionRenderState state,
            PoseStack pose,
            Matrix4f modelView,
            Matrix4f projection
    ) {}

    public static boolean hasDeferredDraw() {
        return !DEFERRED_DRAWS.isEmpty();
    }

    public static void clearDeferred() {
        DEFERRED_DRAWS.clear();
    }

    public static void renderIrisPhase1(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) {
            return;
        }
        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();
        for (DeferredRefractionDraw draw : DEFERRED_DRAWS.values()) {
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            ZoltraakRenderPass.renderIrisScaled(bufferSource, bloomScale,
                    () -> emitIrisEmissiveRim(draw.state, draw.pose, bufferSource));
        }
    }

    public static void renderDeferred(MultiBufferSource.BufferSource bufferSource, Matrix4fStack modelViewStack) {
        if (DEFERRED_DRAWS.isEmpty()) {
            return;
        }
        for (DeferredRefractionDraw draw : DEFERRED_DRAWS.values()) {
            modelViewStack.set(draw.modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(draw.projection, VertexSorting.DISTANCE_TO_ORIGIN);
            draw.renderer.drawSdfPane(draw.state, draw.pose, bufferSource);
        }
        DEFERRED_DRAWS.clear();
    }

    public MirrorRefractionRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    public MirrorRefractionRenderState extractState(MirrorRefractionEntity entity, float partialTick) {
        float age = entity.tickCount + partialTick;
        float openScale = Math.min(1.0f, (age + 1.0f) / 3.5f);
        float flash = entity.getReflectFlashTicks() > 0
                ? Math.min(1.0f, entity.getReflectFlashTicks() / 8.0f)
                : 0.0f;
        float shatter = entity.isShattering()
                ? Math.min(1.0f, (entity.getShatterTicks() + partialTick) / 6.0f)
                : 0.0f;
        return new MirrorRefractionRenderState(entity.getNormal(), age, openScale, flash, shatter);
    }

    @Override
    public void render(
            MirrorRefractionEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        if (ShaderCompatibility.isShadowPass()) {
            return;
        }
        // Single immutable extraction per frame (shared across Iris Phase 1 & Deferred Phase 2)
        MirrorRefractionRenderState state = extractState(entity, partialTick);
        if (ZoltraakRenderPass.shouldDefer()) {
            PoseStack copy = new PoseStack();
            copy.last().pose().set(poseStack.last().pose());
            copy.last().normal().set(poseStack.last().normal());
            DEFERRED_DRAWS.put(entity.getId(), new DeferredRefractionDraw(
                    this,
                    state,
                    copy,
                    new Matrix4f(RenderSystem.getModelViewMatrix()),
                    new Matrix4f(RenderSystem.getProjectionMatrix())
            ));
            return;
        }

        drawSdfPane(state, poseStack, bufferSource);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void drawSdfPane(MirrorRefractionRenderState state, PoseStack poseStack, MultiBufferSource bufferSource) {
        Vec3 n = state.normal();
        double rdx = -n.z;
        double rdz = n.x;
        double rLenSq = rdx * rdx + rdz * rdz;
        float rightX;
        float rightY = 0.0f;
        float rightZ;
        if (rLenSq < 0.001d) {
            rightX = 1.0f;
            rightZ = 0.0f;
        } else {
            double invR = 1.0d / Math.sqrt(rLenSq);
            rightX = (float) (rdx * invR);
            rightZ = (float) (rdz * invR);
        }
        // up = normalize(right x n)
        double udx = -rightZ * n.y;
        double udy = rightZ * n.x - rightX * n.z;
        double udz = rightX * n.y;
        double invU = 1.0d / Math.max(1.0e-6d, Math.sqrt(udx * udx + udy * udy + udz * udz));
        float upX = (float) (udx * invU);
        float upY = (float) (udy * invU);
        float upZ = (float) (udz * invU);

        float radius = (float) MirrorSpellMath.MIRROR_PANE_RADIUS * state.openScale() * (1.0f + state.shatterProgress() * 0.30f);

        ZoltraakCinematicShaders.setMirrorRefractionUniforms(
                state.ageTicks() * 0.05f, state.openScale(), state.flashStrength(), state.shatterProgress()
        );

        VertexConsumer vc = bufferSource.getBuffer(ZoltraakRenderTypes.MIRROR_REFRACTION);
        Matrix4f mat = poseStack.last().pose();

        float rx = rightX * radius;
        float ry = rightY * radius;
        float rz = rightZ * radius;
        float ux = upX * radius;
        float uy = upY * radius;
        float uz = upZ * radius;

        vc.addVertex(mat, -rx - ux, -ry - uy, -rz - uz).setUv(0.0f, 0.0f).setColor(255, 255, 255, 255);
        vc.addVertex(mat,  rx - ux,  ry - uy,  rz - uz).setUv(1.0f, 0.0f).setColor(255, 255, 255, 255);
        vc.addVertex(mat,  rx + ux,  ry + uy,  rz + uz).setUv(1.0f, 1.0f).setColor(255, 255, 255, 255);
        vc.addVertex(mat, -rx + ux, -ry + uy, -rz + uz).setUv(0.0f, 1.0f).setColor(255, 255, 255, 255);

        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();
        ZoltraakRenderPass.endBatchWithBloom(bufferSource, ZoltraakRenderTypes.MIRROR_REFRACTION, bloomScale);
    }

    private static void emitIrisEmissiveRim(
            MirrorRefractionRenderState state,
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource
    ) {
        float alphaFade = Math.max(0.0f, 1.0f - state.shatterProgress()) * state.openScale();
        if (alphaFade <= 0.02f) {
            return;
        }
        Vec3 n = state.normal();
        double rdx = -n.z;
        double rdz = n.x;
        double rLenSq = rdx * rdx + rdz * rdz;
        float rightX;
        float rightZ;
        if (rLenSq < 0.001d) {
            rightX = 1.0f;
            rightZ = 0.0f;
        } else {
            double invR = 1.0d / Math.sqrt(rLenSq);
            rightX = (float) (rdx * invR);
            rightZ = (float) (rdz * invR);
        }
        double udx = -rightZ * n.y;
        double udy = rightZ * n.x - rightX * n.z;
        double udz = rightX * n.y;
        double invU = 1.0d / Math.max(1.0e-6d, Math.sqrt(udx * udx + udy * udy + udz * udz));
        float upX = (float) (udx * invU);
        float upY = (float) (udy * invU);
        float upZ = (float) (udz * invU);

        float radius = (float) MirrorSpellMath.MIRROR_PANE_RADIUS * 0.90f * state.openScale() * (1.0f + state.shatterProgress() * 0.30f);
        float inner = radius * 0.84f;

        VertexConsumer vc = bufferSource.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
        Matrix4f mat = poseStack.last().pose();
        float r = 0.82f + 0.18f * state.flashStrength();
        float g = 0.72f + 0.25f * state.flashStrength();
        float b = 1.00f;
        float a = Math.min(0.85f, (0.58f + 0.32f * state.flashStrength()) * alphaFade);

        for (int i = 0; i < OCT_SEGS; i++) {
            float c0 = OCT_COS[i];
            float s0 = OCT_SIN[i];
            float c1 = OCT_COS[i + 1];
            float s1 = OCT_SIN[i + 1];

            float d0x = rightX * c0 + upX * s0;
            float d0y = upY * s0;
            float d0z = rightZ * c0 + upZ * s0;
            float d1x = rightX * c1 + upX * s1;
            float d1y = upY * s1;
            float d1z = rightZ * c1 + upZ * s1;

            // Route through addColorVertex so activeIrisBloomScale obeys barrierGlow, feathering outer edge to (0,0,0,0)
            ZoltraakRenderPass.addColorVertex(vc, mat, d0x * inner,  d0y * inner,  d0z * inner,  r, g, b, a);
            ZoltraakRenderPass.addColorVertex(vc, mat, d0x * radius, d0y * radius, d0z * radius, 0.0f, 0.0f, 0.0f, 0.0f);
            ZoltraakRenderPass.addColorVertex(vc, mat, d1x * radius, d1y * radius, d1z * radius, 0.0f, 0.0f, 0.0f, 0.0f);
            ZoltraakRenderPass.addColorVertex(vc, mat, d1x * inner,  d1y * inner,  d1z * inner,  r, g, b, a);
        }
        ZoltraakRenderTypes.endIrisBatch(bufferSource, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
    }

    @Override
    public ResourceLocation getTextureLocation(MirrorRefractionEntity entity) {
        return ZoltraakRenderTypes.TEX_WHITE;
    }
}
