// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalHelper;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MC 26.4 Renderpearl {@link BlockEntityRenderer} for {@link SpiegelPedestalBlockEntity}
 * (ZERO raw OpenGL, ZERO live BlockEntity refs retained past extraction).
 *
 * <p>Renders the 3.0s (60-tick) water-mirror awakening rune ripple circle and rising
 * amethyst-silver crystalline resonance spire above the altar, and feeds dynamic ABI v2.0
 * awakening lights into {@link ZoltraakClientLightCollector}.</p>
 */
public class SpiegelPedestalRenderer
        implements BlockEntityRenderer<SpiegelPedestalBlockEntity, SpiegelPedestalRenderer.SpiegelPedestalRenderState> {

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

    private static final class TrackedRitual {
        final Vec3 center;
        float progress;
        long lastSeenMs;

        TrackedRitual(Vec3 center, float progress, long nowMs) {
            this.center = center;
            this.progress = progress;
            this.lastSeenMs = nowMs;
        }
    }

    private static final Map<BlockPos, TrackedRitual> ACTIVE_RITUALS = new ConcurrentHashMap<>();

    /** Immutable, entity-free BlockEntityRenderState extracted per frame for {@link SpiegelPedestalBlockEntity}. */
    public static final class SpiegelPedestalRenderState extends BlockEntityRenderState {
        public boolean awakening = false;
        public float progress = 0.0f;
        public float spinDegrees = 0.0f;
    }

    public SpiegelPedestalRenderer(BlockEntityRendererProvider.Context context) {
        // Stateless MC 26.4 renderer
    }

    public static void resetState() {
        ACTIVE_RITUALS.clear();
    }

    /** Supplies active Spiegel Pedestal awakening lights to {@link ZoltraakClientLightCollector#setAwakenLightProvider}. */
    public static List<ZoltraakClientLightCollector.ActiveAwakenLight> getActiveAwakenLights() {
        if (ACTIVE_RITUALS.isEmpty()) {
            return Collections.emptyList();
        }
        long now = System.currentTimeMillis();
        List<ZoltraakClientLightCollector.ActiveAwakenLight> out = new ArrayList<>(ACTIVE_RITUALS.size());
        Iterator<Map.Entry<BlockPos, TrackedRitual>> it = ACTIVE_RITUALS.entrySet().iterator();
        while (it.hasNext()) {
            TrackedRitual tr = it.next().getValue();
            if (now - tr.lastSeenMs > 500L) {
                it.remove();
            } else {
                out.add(new ZoltraakClientLightCollector.ActiveAwakenLight(tr.center, tr.progress));
            }
        }
        return out;
    }

    @Override
    public SpiegelPedestalRenderState createRenderState() {
        return new SpiegelPedestalRenderState();
    }

    @Override
    public void extractRenderState(
            SpiegelPedestalBlockEntity tile,
            SpiegelPedestalRenderState state,
            float partialTick,
            Vec3 cameraPos,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);
        boolean awakening = tile.isAwakening();
        state.awakening = awakening;
        if (!awakening) {
            state.progress = 0.0f;
            state.spinDegrees = 0.0f;
            if (!ACTIVE_RITUALS.isEmpty()) {
                ACTIVE_RITUALS.remove(tile.getBlockPos());
            }
            return;
        }

        float progress = Math.clamp(
                (tile.getRitualTicks() + partialTick) / (float) SpiegelPedestalHelper.TOTAL_AWAKEN_TICKS,
                0.0f, 1.0f
        );
        state.progress = progress;
        state.spinDegrees = ((tile.getRitualTicks() + partialTick) * 6.0f) % 360.0f;

        if (!ShaderPackBridgeManager.isShadowPass()) {
            long nowMs = System.currentTimeMillis();
            BlockPos immPos = tile.getBlockPos().immutable();
            TrackedRitual existing = ACTIVE_RITUALS.get(immPos);
            if (existing != null) {
                existing.progress = progress;
                existing.lastSeenMs = nowMs;
            } else {
                Vec3 center = new Vec3(immPos.getX() + 0.5d, immPos.getY() + 1.05d, immPos.getZ() + 0.5d);
                ACTIVE_RITUALS.put(immPos, new TrackedRitual(center, progress, nowMs));
            }
        }
    }

    @Override
    public void submit(
            SpiegelPedestalRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (!state.awakening || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }
        float glow = ZoltraakCinematicClientConfig.getQualGlow();
        if (glow <= 0.01f) {
            return;
        }

        float p = state.progress;
        RenderType rt = ShaderPackBridgeManager.isShaderPackActive()
                ? ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD
                : RenderTypes.entityTranslucent(ZoltraakRenderTypes.TEX_WHITE);
        float glowAlphaScale = Math.clamp(glow, 0.0f, 1.5f);

        float ringRadius = 0.55f + 1.55f * p;
        int ringAlpha = Math.clamp((int) (210.0f * (1.0f - p * 0.45f) * glowAlphaScale), 12, 255);
        float beamHeight = 0.6f + 2.6f * p;
        float beamHalfW = 0.14f + 0.18f * (1.0f - p * 0.35f);
        int beamAlpha = Math.clamp((int) (185.0f * Math.sin(p * Math.PI) * glowAlphaScale), 16, 255);

        poseStack.pushPose();
        poseStack.translate(0.5d, 1.02d, 0.5d);

        // 1. Expanding rotating water-mirror rune ripple rings above the basin
        poseStack.pushPose();
        poseStack.rotateDegrees(Axis.YP, state.spinDegrees);
        collector.submitCustomGeometry(poseStack, rt, (pose, vc) -> {
            emitRing(vc, pose, ringRadius, 0.075f, RING24_COS, RING24_SIN, 24, 155, 225, 255, ringAlpha);
            emitRing(vc, pose, ringRadius * 0.65f, 0.055f, RING20_COS, RING20_SIN, 20, 210, 150, 255, (int) (ringAlpha * 0.85f));
        });
        poseStack.popPose();

        // 2. Rising crystalline resonance spire connecting basin -> Spiegel Core anchor
        collector.submitCustomGeometry(poseStack, rt, (pose, vc) -> {
            emitCrossSpire(vc, pose, beamHalfW, beamHeight, 195, 165, 255, beamAlpha);
            emitCrossSpire(vc, pose, beamHalfW * 0.45f, beamHeight * 0.92f, 225, 248, 255, Math.min(255, beamAlpha + 40));
        });

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(SpiegelPedestalBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        if (blockEntity.isAwakening()) {
            return new AABB(
                    pos.getX() - 2.5d, pos.getY(), pos.getZ() - 2.5d,
                    pos.getX() + 3.5d, pos.getY() + 5.0d, pos.getZ() + 3.5d
            );
        }
        return new AABB(pos).inflate(0.5d);
    }

    private static void emitRing(
            VertexConsumer vc, PoseStack.Pose pose, float radius, float halfThickness,
            float[] cosLut, float[] sinLut, int segs,
            int r, int g, int b, int a
    ) {
        float inner = Math.max(0.05f, radius - halfThickness);
        float outer = radius + halfThickness;
        int light = LightCoordsUtil.FULL_BRIGHT;
        for (int i = 0; i < segs; i++) {
            float c0 = cosLut[i], s0 = sinLut[i];
            float c1 = cosLut[i + 1], s1 = sinLut[i + 1];
            vc.addVertex(pose, c0 * inner, 0.0f, s0 * inner).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
            vc.addVertex(pose, c0 * outer, 0.0f, s0 * outer).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
            vc.addVertex(pose, c1 * outer, 0.0f, s1 * outer).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
            vc.addVertex(pose, c1 * inner, 0.0f, s1 * inner).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
        }
    }

    private static void emitCrossSpire(
            VertexConsumer vc, PoseStack.Pose pose, float hw, float h, int r, int g, int b, int a
    ) {
        int light = LightCoordsUtil.FULL_BRIGHT;
        // X-plane spire quad
        vc.addVertex(pose, -hw, 0.0f, 0.0f).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, 1.0f);
        vc.addVertex(pose,  hw, 0.0f, 0.0f).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, 1.0f);
        vc.addVertex(pose,  hw * 0.65f, h, 0.0f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, 1.0f);
        vc.addVertex(pose, -hw * 0.65f, h, 0.0f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, 1.0f);

        // Z-plane spire quad
        vc.addVertex(pose, 0.0f, 0.0f, -hw).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1.0f, 0.0f, 0.0f);
        vc.addVertex(pose, 0.0f, 0.0f,  hw).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1.0f, 0.0f, 0.0f);
        vc.addVertex(pose, 0.0f, h,  hw * 0.65f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1.0f, 0.0f, 0.0f);
        vc.addVertex(pose, 0.0f, h, -hw * 0.65f).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1.0f, 0.0f, 0.0f);
    }
}
