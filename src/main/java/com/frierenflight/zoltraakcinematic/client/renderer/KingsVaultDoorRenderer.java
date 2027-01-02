// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper;
import com.frierenflight.zoltraakcinematic.block.entity.KingsVaultDoorBlockEntity;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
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
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * MC 26.4 Renderpearl {@link BlockEntityRenderer} for the monumental 7W x 9H (63-block)
 * King's Vault Gate ({@link KingsVaultDoorBlockEntity}) (ZERO raw OpenGL, ZERO live BlockEntity refs).
 *
 * <p>Renders twin antiqued olive-bronze Sunburst Astrolabe gate leaves ({@link #TEX_DOOR}) parting
 * smoothly over {@value KingsVaultDoorHelper#OPENING_DURATION_TICKS} ticks alongside a subtle
 * Astrolabe water-mirror unseal shimmer halo.</p>
 */
public class KingsVaultDoorRenderer
        implements BlockEntityRenderer<KingsVaultDoorBlockEntity, KingsVaultDoorRenderer.KingsVaultDoorRenderState> {

    public static final Identifier TEX_DOOR =
            ZoltraakCinematicMod.id("textures/entity/kings_vault_door_gate.png");

    /** Immutable, entity-free BlockEntityRenderState extracted per frame for {@link KingsVaultDoorBlockEntity}. */
    public static final class KingsVaultDoorRenderState extends BlockEntityRenderState {
        public Direction facing = Direction.SOUTH;
        public float openProgress = 0.0f;
        public boolean fullyOpen = false;
        public boolean opening = false;
        public float animTime = 0.0f;
    }

    public KingsVaultDoorRenderer(BlockEntityRendererProvider.Context context) {
        // Stateless MC 26.4 renderer
    }

    @Override
    public KingsVaultDoorRenderState createRenderState() {
        return new KingsVaultDoorRenderState();
    }

    @Override
    public void extractRenderState(
            KingsVaultDoorBlockEntity tile,
            KingsVaultDoorRenderState state,
            float partialTick,
            Vec3 cameraPos,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress
    ) {
        BlockEntityRenderState.extractBase(tile, state, breakProgress);

        BlockState blockState = tile.getBlockState();
        Direction facing = blockState.hasProperty(KingsVaultDoorBlock.FACING)
                ? blockState.getValue(KingsVaultDoorBlock.FACING)
                : Direction.SOUTH;
        boolean fullyOpen = blockState.hasProperty(KingsVaultDoorBlock.OPEN)
                && blockState.getValue(KingsVaultDoorBlock.OPEN);
        boolean opening = tile.isOpening();

        float rawProgress;
        if (fullyOpen || tile.isUnlocked()) {
            rawProgress = 1.0f;
        } else if (opening) {
            rawProgress = Math.clamp(
                    (tile.getOpeningTicks() + partialTick) / (float) KingsVaultDoorHelper.OPENING_DURATION_TICKS,
                    0.0f, 1.0f
            );
        } else {
            rawProgress = 0.0f;
        }

        // Smooth cubic ease-in-out for monumental heavy bronze weight
        state.facing = facing;
        state.openProgress = rawProgress * rawProgress * (3.0f - 2.0f * rawProgress);
        state.fullyOpen = fullyOpen && !opening;
        state.opening = opening;
        state.animTime = (tile.getLevel() != null ? tile.getLevel().getGameTime() : 0L) + partialTick;
    }

    @Override
    public void submit(
            KingsVaultDoorRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        float p = state.openProgress;
        float halfW = KingsTombLayout.VAULT_GATE_HALF_W + 0.5f; // 3.5 blocks per leaf -> 7.0 total
        float height = (float) KingsTombLayout.VAULT_GATE_HEIGHT; // 9.0 blocks tall
        float slide = p * halfW; // leaves sit flush with the 7W opening when fully open
        float thickness = 0.42f;

        int doorLight = LightCoordsUtil.pack(
                Math.max(LightCoordsUtil.block(state.lightCoords), 6),
                Math.max(LightCoordsUtil.sky(state.lightCoords), 6)
        );

        poseStack.pushPose();
        poseStack.translate(0.5d, 0.0d, 0.5d);
        poseStack.rotateDegrees(Axis.YP, facingToYaw(state.facing));

        // 1. Twin embossed olive-bronze Sunburst Astrolabe gate leaves (left & right)
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(TEX_DOOR), (pose, vc) -> {
            // Left leaf: X in [-halfW - slide, -slide], U in [0.0, 0.5]
            emitDoorLeaf(vc, pose, -halfW - slide, -slide, 0.0f, height, -thickness * 0.5f, thickness * 0.5f,
                    0.0f, 0.5f, doorLight);
            // Right leaf: X in [slide, halfW + slide], U in [0.5, 1.0]
            emitDoorLeaf(vc, pose, slide, halfW + slide, 0.0f, height, -thickness * 0.5f, thickness * 0.5f,
                    0.5f, 1.0f, doorLight);
        });

        // 2. Subtle water-mirror Astrolabe shimmer halo (flares dynamically while Spiegel's seal dissolves)
        if (!state.fullyOpen && p < 0.98f && !ShaderPackBridgeManager.isShadowPass()) {
            float sealAlphaFactor = 1.0f - p;
            float pulse = 0.80f + 0.20f * Mth.sin(state.animTime * (state.opening ? 0.30f : 0.055f));
            float baseAlpha = state.opening ? 195.0f : 64.0f;
            int alpha = Math.clamp((int) (baseAlpha * sealAlphaFactor * pulse), 0, 220);
            if (alpha > 4) {
                RenderType sealRt = ShaderPackBridgeManager.isShaderPackActive()
                        ? ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD
                        : RenderTypes.entityTranslucent(ZoltraakRenderTypes.TEX_WHITE);
                float cy = height * (1.0f - 74.5f / 144.0f); // Exact Astrolabe wheel center
                float radius = 2.62f + (state.opening ? p * 0.85f : 0.0f);
                int r = state.opening ? 200 : 172;
                int g = state.opening ? 245 : 228;
                int b = 255;
                boolean isOpening = state.opening;

                collector.submitCustomGeometry(poseStack, sealRt, (pose, svc) -> {
                    emitVerticalRing(svc, pose, 0.0f, cy, thickness * 0.5f + 0.03f, radius, 0.12f, 28, r, g, b, alpha, 1.0f);
                    emitVerticalRing(svc, pose, 0.0f, cy, -thickness * 0.5f - 0.03f, radius, 0.12f, 28, r, g, b, alpha, -1.0f);
                    if (isOpening) {
                        int innerAlpha = (int) (alpha * 0.85f);
                        emitVerticalRing(svc, pose, 0.0f, cy, thickness * 0.5f + 0.04f, radius * 0.54f, 0.09f, 20, 215, 185, 255, innerAlpha, 1.0f);
                        emitVerticalRing(svc, pose, 0.0f, cy, -thickness * 0.5f - 0.04f, radius * 0.54f, 0.09f, 20, 215, 185, 255, innerAlpha, -1.0f);
                    }
                });
            }
        }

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
    public AABB getRenderBoundingBox(KingsVaultDoorBlockEntity blockEntity) {
        return KingsVaultDoorHelper.computeGateBounds(blockEntity.getBlockPos(), blockEntity.getDoorFacing())
                .inflate(4.0d, 1.0d, 4.0d);
    }

    private static float facingToYaw(Direction facing) {
        return switch (facing) {
            case NORTH -> 180.0f;
            case EAST -> 90.0f;
            case WEST -> -90.0f;
            default -> 0.0f;
        };
    }

    private static void emitDoorLeaf(
            VertexConsumer vc, PoseStack.Pose pose,
            float x0, float x1, float y0, float y1, float z0, float z1,
            float u0, float u1, int light
    ) {
        // Front face (+Z)
        emitQuad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, 1.0f, u1, 0.0f, 0.0f, 0.0f, 1.0f, light);
        // Back face (-Z): swap u0/u1 so medallion halves stay centered from inside the treasury
        emitQuad(vc, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u1, 1.0f, u0, 0.0f, 0.0f, 0.0f, -1.0f, light);
        // Inner & outer bronze thickness edges
        float edgeU = (u0 + u1) * 0.5f;
        emitQuad(vc, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, edgeU, 1.0f, edgeU, 0.0f, 1.0f, 0.0f, 0.0f, light);
        emitQuad(vc, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, edgeU, 1.0f, edgeU, 0.0f, -1.0f, 0.0f, 0.0f, light);
    }

    private static void emitQuad(
            VertexConsumer vc, PoseStack.Pose pose,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float dx, float dy, float dz,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz, int light
    ) {
        vc.addVertex(pose, ax, ay, az).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void emitVerticalRing(
            VertexConsumer vc, PoseStack.Pose pose,
            float cx, float cy, float z,
            float radius, float halfThickness, int segs,
            int r, int g, int b, int a, float nz
    ) {
        float inner = Math.max(0.05f, radius - halfThickness);
        float outer = radius + halfThickness;
        int light = LightCoordsUtil.FULL_BRIGHT;
        for (int i = 0; i < segs; i++) {
            double a0 = (i * Math.PI * 2.0d) / segs;
            double a1 = ((i + 1) * Math.PI * 2.0d) / segs;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            if (nz < 0.0f) {
                // Reverse winding so geometric front-face normal matches -Z
                vc.addVertex(pose, cx + c1 * inner, cy + s1 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
                vc.addVertex(pose, cx + c1 * outer, cy + s1 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
                vc.addVertex(pose, cx + c0 * outer, cy + s0 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
                vc.addVertex(pose, cx + c0 * inner, cy + s0 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            } else {
                vc.addVertex(pose, cx + c0 * inner, cy + s0 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
                vc.addVertex(pose, cx + c0 * outer, cy + s0 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
                vc.addVertex(pose, cx + c1 * outer, cy + s1 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
                vc.addVertex(pose, cx + c1 * inner, cy + s1 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, nz);
            }
        }
    }
}
