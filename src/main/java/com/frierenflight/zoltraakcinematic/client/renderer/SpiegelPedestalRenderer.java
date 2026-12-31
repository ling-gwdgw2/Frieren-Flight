// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalHelper;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 26.4-Ready Pre-Split {@code RenderState} {@link BlockEntityRenderer} for {@link SpiegelPedestalBlockEntity}.
 * Zero raw OpenGL: renders the 3.0s (60-tick) water-mirror awakening ripple ring and rising
 * amethyst-silver resonance shaft above the altar, and feeds ABI v2.0 dynamic lights into
 * {@link ZoltraakClientLightCollector}.
 */
public class SpiegelPedestalRenderer implements BlockEntityRenderer<SpiegelPedestalBlockEntity> {

    public record PedestalRenderState(
            boolean awakening,
            float progress,
            float spinDegrees,
            BlockPos pos
    ) {}

    public record ActiveAwakenLight(Vec3 centerWorld, float progress) {}

    private static final class TrackedRitual {
        Vec3 center;
        float progress;
        long lastSeenMs;

        TrackedRitual(Vec3 center, float progress, long nowMs) {
            this.center = center;
            this.progress = progress;
            this.lastSeenMs = nowMs;
        }
    }

    private static final float[] RING24_COS = new float[25];
    private static final float[] RING24_SIN = new float[25];
    private static final float[] RING20_COS = new float[21];
    private static final float[] RING20_SIN = new float[21];

    static {
        for (int i = 0; i <= 24; i++) {
            double ang = (i * Math.PI * 2.0d) / 24.0d;
            RING24_COS[i] = (float) Math.cos(ang);
            RING24_SIN[i] = (float) Math.sin(ang);
        }
        for (int i = 0; i <= 20; i++) {
            double ang = (i * Math.PI * 2.0d) / 20.0d;
            RING20_COS[i] = (float) Math.cos(ang);
            RING20_SIN[i] = (float) Math.sin(ang);
        }
    }

    private static final Map<BlockPos, TrackedRitual> ACTIVE_RITUALS = new ConcurrentHashMap<>();

    public SpiegelPedestalRenderer(BlockEntityRendererProvider.Context context) {
        // Stateless renderer
    }

    public static void resetState() {
        ACTIVE_RITUALS.clear();
    }

    public static List<ActiveAwakenLight> getActiveAwakenLights() {
        if (ACTIVE_RITUALS.isEmpty()) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        List<ActiveAwakenLight> out = new ArrayList<>(ACTIVE_RITUALS.size());
        Iterator<Map.Entry<BlockPos, TrackedRitual>> it = ACTIVE_RITUALS.entrySet().iterator();
        while (it.hasNext()) {
            TrackedRitual tr = it.next().getValue();
            if (now - tr.lastSeenMs > 500L) {
                it.remove();
            } else {
                out.add(new ActiveAwakenLight(tr.center, tr.progress));
            }
        }
        return out;
    }

    public PedestalRenderState extractState(SpiegelPedestalBlockEntity tile, float partialTick) {
        boolean awakening = tile.isAwakening();
        float progress = awakening
                ? Mth.clamp((tile.getRitualTicks() + partialTick) / (float) SpiegelPedestalHelper.TOTAL_AWAKEN_TICKS, 0.0f, 1.0f)
                : 0.0f;
        float spin = ((tile.getRitualTicks() + partialTick) * 6.0f) % 360.0f;
        return new PedestalRenderState(awakening, progress, spin, tile.getBlockPos());
    }

    @Override
    public void render(
            SpiegelPedestalBlockEntity tile,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (ShaderCompatibility.isShadowPass()) {
            return;
        }
        if (!tile.isAwakening()) {
            if (!ACTIVE_RITUALS.isEmpty()) {
                ACTIVE_RITUALS.remove(tile.getBlockPos());
            }
            return;
        }
        PedestalRenderState state = extractState(tile, partialTick);

        long nowMs = System.currentTimeMillis();
        TrackedRitual existing = ACTIVE_RITUALS.get(state.pos());
        if (existing != null) {
            existing.progress = state.progress();
            existing.lastSeenMs = nowMs;
        } else {
            BlockPos immPos = state.pos().immutable();
            Vec3 center = new Vec3(immPos.getX() + 0.5d, immPos.getY() + 1.05d, immPos.getZ() + 0.5d);
            ACTIVE_RITUALS.put(immPos, new TrackedRitual(center, state.progress(), nowMs));
        }
        draw(state, poseStack, bufferSource);
    }

    private void draw(PedestalRenderState state, PoseStack poseStack, MultiBufferSource bufferSource) {
        float glow = ZoltraakCinematicClientConfig.getQualGlow();
        if (glow <= 0.01f) {
            return;
        }
        float p = state.progress();
        RenderType rt = ShaderCompatibility.useFullDetailPass()
                ? ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD
                : RenderType.entityTranslucent(ZoltraakRenderTypes.TEX_WHITE);
        VertexConsumer vc = bufferSource.getBuffer(rt);
        int fullBright = LightTexture.FULL_BRIGHT;
        float glowAlphaScale = Mth.clamp(glow, 0.0f, 1.5f);

        poseStack.pushPose();
        poseStack.translate(0.5d, 1.02d, 0.5d);

        // 1. Expanding horizontal water-mirror ripple rings above the basin
        float ringRadius = 0.55f + 1.55f * p;
        int ringAlpha = Mth.clamp((int) (210.0f * (1.0f - p * 0.45f) * glowAlphaScale), 12, 255);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDegrees()));
        emitRing(vc, poseStack.last().pose(), ringRadius, 0.075f, RING24_COS, RING24_SIN, 24, 155, 225, 255, ringAlpha, fullBright);
        emitRing(vc, poseStack.last().pose(), ringRadius * 0.65f, 0.055f, RING20_COS, RING20_SIN, 20, 210, 150, 255, (int) (ringAlpha * 0.85f), fullBright);
        poseStack.popPose();

        // 2. Ascending crystalline resonance light column connecting basin -> Spiegel Core anchor (+1.35m..+3.2m)
        float beamHeight = 0.6f + 2.6f * p;
        float beamHalfW = 0.14f + 0.18f * (1.0f - p * 0.35f);
        int beamAlpha = Mth.clamp((int) (185.0f * Math.sin(p * Math.PI) * glowAlphaScale), 16, 255);
        Matrix4f mat = poseStack.last().pose();
        emitCrossBeam(vc, mat, beamHalfW, beamHeight, 195, 165, 255, beamAlpha, fullBright);
        emitCrossBeam(vc, mat, beamHalfW * 0.45f, beamHeight * 0.92f, 225, 248, 255, Math.min(255, beamAlpha + 40), fullBright);

        poseStack.popPose();
    }

    private static void emitRing(
            VertexConsumer vc, Matrix4f mat, float radius, float halfThickness,
            float[] cosLut, float[] sinLut, int segs,
            int r, int g, int b, int a, int light
    ) {
        float inner = Math.max(0.05f, radius - halfThickness);
        float outer = radius + halfThickness;
        for (int i = 0; i < segs; i++) {
            float c0 = cosLut[i];
            float s0 = sinLut[i];
            float c1 = cosLut[i + 1];
            float s1 = sinLut[i + 1];
            vc.addVertex(mat, c0 * inner, 0.0f, s0 * inner).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 1.0f, 0.0f);
            vc.addVertex(mat, c0 * outer, 0.0f, s0 * outer).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 1.0f, 0.0f);
            vc.addVertex(mat, c1 * outer, 0.0f, s1 * outer).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 1.0f, 0.0f);
            vc.addVertex(mat, c1 * inner, 0.0f, s1 * inner).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 1.0f, 0.0f);
        }
    }

    private static void emitCrossBeam(
            VertexConsumer vc, Matrix4f mat, float hw, float h, int r, int g, int b, int a, int light
    ) {
        // X-plane quad
        vc.addVertex(mat, -hw, 0.0f, 0.0f).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        vc.addVertex(mat, hw, 0.0f, 0.0f).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        vc.addVertex(mat, hw * 0.65f, h, 0.0f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        vc.addVertex(mat, -hw * 0.65f, h, 0.0f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, 1.0f);

        // Z-plane quad
        vc.addVertex(mat, 0.0f, 0.0f, -hw).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1.0f, 0.0f, 0.0f);
        vc.addVertex(mat, 0.0f, 0.0f, hw).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1.0f, 0.0f, 0.0f);
        vc.addVertex(mat, 0.0f, h, hw * 0.65f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1.0f, 0.0f, 0.0f);
        vc.addVertex(mat, 0.0f, h, -hw * 0.65f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1.0f, 0.0f, 0.0f);
    }

    @Override
    public boolean shouldRenderOffScreen(SpiegelPedestalBlockEntity blockEntity) {
        return blockEntity.isAwakening();
    }
}
