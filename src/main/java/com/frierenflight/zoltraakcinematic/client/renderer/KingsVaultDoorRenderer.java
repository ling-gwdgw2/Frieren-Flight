// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper;
import com.frierenflight.zoltraakcinematic.block.entity.KingsVaultDoorBlockEntity;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * 26.4-Ready Pre-Split {@code RenderState} {@link BlockEntityRenderer} for the monumental
 * 7W x 9H (63-block) King's Vault Gate. Zero raw OpenGL: renders twin embossed bronze doors
 * parting smoothly over {@value KingsVaultDoorHelper#OPENING_DURATION_TICKS} ticks alongside
 * a glowing octagonal water-mirror seal that dissolves as the vault unseals.
 */
public class KingsVaultDoorRenderer implements BlockEntityRenderer<KingsVaultDoorBlockEntity> {

    private static final ResourceLocation TEX_DOOR =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/entity/kings_vault_door_gate.png");

    public record VaultDoorRenderState(
            Direction facing,
            float openProgress,
            boolean fullyOpen,
            boolean opening,
            float animTime
    ) {}

    public KingsVaultDoorRenderer(BlockEntityRendererProvider.Context context) {
        // Stateless renderer
    }

    public VaultDoorRenderState extractState(KingsVaultDoorBlockEntity tile, float partialTick) {
        BlockState state = tile.getBlockState();
        Direction facing = state.hasProperty(KingsVaultDoorBlock.FACING)
                ? state.getValue(KingsVaultDoorBlock.FACING)
                : Direction.SOUTH;
        boolean fullyOpen = state.hasProperty(KingsVaultDoorBlock.OPEN) && state.getValue(KingsVaultDoorBlock.OPEN);
        boolean opening = tile.isOpening();
        float rawProgress;
        if (fullyOpen || tile.isUnlocked()) {
            rawProgress = 1.0f;
        } else if (opening) {
            rawProgress = Mth.clamp((tile.getOpeningTicks() + partialTick) / (float) KingsVaultDoorHelper.OPENING_DURATION_TICKS, 0.0f, 1.0f);
        } else {
            rawProgress = 0.0f;
        }
        // Smooth cubic ease-in-out for monumental heavy bronze weight
        float eased = rawProgress * rawProgress * (3.0f - 2.0f * rawProgress);
        float animTime = (tile.getLevel() != null ? tile.getLevel().getGameTime() : 0L) + partialTick;
        return new VaultDoorRenderState(facing, eased, fullyOpen && !opening, opening, animTime);
    }

    @Override
    public void render(
            KingsVaultDoorBlockEntity tile,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        VaultDoorRenderState state = extractState(tile, partialTick);
        float p = state.openProgress();
        float halfW = KingsTombLayout.VAULT_GATE_HALF_W + 0.5f; // 3.5 blocks per leaf -> 7.0 total
        float height = (float) KingsTombLayout.VAULT_GATE_HEIGHT; // 9.0 blocks tall
        float slide = p * halfW; // leaves sit flush with the 7W opening when fully open
        float thickness = 0.42f;

        poseStack.pushPose();
        poseStack.translate(0.5d, 0.0d, 0.5d);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingToYaw(state.facing())));

        // 1. Twin embossed bronze gate leaves (left & right)
        RenderType doorRt = RenderType.entitySolid(TEX_DOOR);
        VertexConsumer vc = bufferSource.getBuffer(doorRt);
        Matrix4f mat = poseStack.last().pose();
        int doorLight = LightTexture.pack(
                Math.max(LightTexture.block(packedLight), 6),
                Math.max(LightTexture.sky(packedLight), 6)
        );

        // Left leaf: X in [-halfW - slide, -slide], U in [0.0, 0.5]
        emitDoorLeaf(vc, mat, -halfW - slide, -slide, 0.0f, height, -thickness * 0.5f, thickness * 0.5f,
                0.0f, 0.5f, doorLight);
        // Right leaf: X in [slide, halfW + slide], U in [0.5, 1.0]
        emitDoorLeaf(vc, mat, slide, halfW + slide, 0.0f, height, -thickness * 0.5f, thickness * 0.5f,
                0.5f, 1.0f, doorLight);

        // 2. Refined anime water-mirror seal halo aligned to the 112x144 Astrolabe wheel (cy = 4.34m):
        //    stays subtle while sealed so the olive-bronze relief reads crisply, then flares during unseal.
        if (!state.fullyOpen() && p < 0.98f && !ShaderCompatibility.isShadowPass()) {
            float sealAlphaFactor = 1.0f - p;
            float pulse = 0.80f + 0.20f * Mth.sin(state.animTime() * (state.opening() ? 0.30f : 0.055f));
            float baseAlpha = state.opening() ? 195.0f : 64.0f;
            int alpha = Mth.clamp((int) (baseAlpha * sealAlphaFactor * pulse), 0, 220);
            if (alpha > 4) {
                RenderType sealRt = ShaderCompatibility.useFullDetailPass()
                        ? ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD
                        : RenderType.entityTranslucent(ZoltraakRenderTypes.TEX_WHITE);
                VertexConsumer svc = bufferSource.getBuffer(sealRt);
                int fullBright = LightTexture.FULL_BRIGHT;
                float cy = height * (1.0f - 74.5f / 144.0f); // Exact Astrolabe wheel center
                float radius = 2.62f + (state.opening() ? p * 0.85f : 0.0f);
                int r = state.opening() ? 200 : 172;
                int g = state.opening() ? 245 : 228;
                int b = 255;

                // Front & back subtle outer water-mirror shimmer halo hugging the Astrolabe ring
                emitVerticalRing(svc, mat, 0.0f, cy, thickness * 0.5f + 0.03f, radius, 0.12f, 28, r, g, b, alpha, fullBright, 1.0f);
                emitVerticalRing(svc, mat, 0.0f, cy, -thickness * 0.5f - 0.03f, radius, 0.12f, 28, r, g, b, alpha, fullBright, -1.0f);
                if (state.opening()) {
                    // Inner flare ring only while Spiegel's seal is actively shattering
                    emitVerticalRing(svc, mat, 0.0f, cy, thickness * 0.5f + 0.04f, radius * 0.54f, 0.09f, 20, 215, 185, 255, (int) (alpha * 0.85f), fullBright, 1.0f);
                    emitVerticalRing(svc, mat, 0.0f, cy, -thickness * 0.5f - 0.04f, radius * 0.54f, 0.09f, 20, 215, 185, 255, (int) (alpha * 0.85f), fullBright, -1.0f);
                }
            }
        }

        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(KingsVaultDoorBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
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
            VertexConsumer vc, Matrix4f mat,
            float x0, float x1, float y0, float y1, float z0, float z1,
            float u0, float u1, int light
    ) {
        // Front face (+Z)
        emitQuad(vc, mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u0, 1.0f, u1, 0.0f, 0.0f, 0.0f, 1.0f, light);
        // Back face (-Z): swap u0/u1 so medallion halves stay centered from inside the treasury
        emitQuad(vc, mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u1, 1.0f, u0, 0.0f, 0.0f, 0.0f, -1.0f, light);
        // Inner edge facing center seam
        float edgeU = (u0 + u1) * 0.5f;
        emitQuad(vc, mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, edgeU, 1.0f, edgeU, 0.0f, 1.0f, 0.0f, 0.0f, light);
        emitQuad(vc, mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, edgeU, 1.0f, edgeU, 0.0f, -1.0f, 0.0f, 0.0f, light);
    }

    private static void emitQuad(
            VertexConsumer vc, Matrix4f mat,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float dx, float dy, float dz,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz, int light
    ) {
        vc.addVertex(mat, ax, ay, az).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, bx, by, bz).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, cx, cy, cz).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, dx, dy, dz).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }

    private static void emitVerticalRing(
            VertexConsumer vc, Matrix4f mat,
            float cx, float cy, float z,
            float radius, float halfThickness, int segs,
            int r, int g, int b, int a, int light, float nz
    ) {
        float inner = Math.max(0.05f, radius - halfThickness);
        float outer = radius + halfThickness;
        for (int i = 0; i < segs; i++) {
            double a0 = (i * Math.PI * 2.0d) / segs;
            double a1 = ((i + 1) * Math.PI * 2.0d) / segs;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            if (nz < 0.0f) {
                // Reverse winding so geometric front-face normal matches -Z
                vc.addVertex(mat, cx + c1 * inner, cy + s1 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
                vc.addVertex(mat, cx + c1 * outer, cy + s1 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
                vc.addVertex(mat, cx + c0 * outer, cy + s0 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
                vc.addVertex(mat, cx + c0 * inner, cy + s0 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
            } else {
                vc.addVertex(mat, cx + c0 * inner, cy + s0 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
                vc.addVertex(mat, cx + c0 * outer, cy + s0 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
                vc.addVertex(mat, cx + c1 * outer, cy + s1 * outer, z).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
                vc.addVertex(mat, cx + c1 * inner, cy + s1 * inner, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 0.0f, nz);
            }
        }
    }
}
