// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * 26.4-Ready Pre-Split {@code RenderState} procedural renderer for {@code SpiegelCoreEntity}.
 * Renders a floating amethyst diamond crystal encircled by two counter-rotating golden rings
 * using vanilla {@link RenderType#entityTranslucent(ResourceLocation)} + {@link VertexConsumer}
 * (zero raw OpenGL; upgraded in Phase C to full GeckoLib 4 crystal model &amp; glowmask).
 */
public class SpiegelCoreRenderer extends EntityRenderer<SpiegelCoreEntity> {

    private static final ResourceLocation CRYSTAL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/entity/spiegel_core_crystal.png");

    public record SpiegelCoreRenderState(
            float spinDegrees,
            float bobOffsetY,
            boolean exposed,
            boolean blindspotActive,
            float deflectFlash
    ) {}

    public SpiegelCoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.45f;
    }

    public SpiegelCoreRenderState extractState(SpiegelCoreEntity entity, float partialTick) {
        float age = entity.tickCount + partialTick;
        float spin = (age * (entity.isExposed() ? 6.5f : 2.2f)) % 360.0f;
        float bob = (float) Math.sin(age * 0.08f) * 0.14f;
        float flash = entity.getDeflectFlashTicks() > 0 ? Math.min(1.0f, entity.getDeflectFlashTicks() / 10.0f) : 0.0f;
        return new SpiegelCoreRenderState(spin, bob, entity.isExposed(), entity.isBlindspotActive(), flash);
    }

    @Override
    public void render(
            SpiegelCoreEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        SpiegelCoreRenderState state = extractState(entity, partialTick);
        draw(state, poseStack, bufferSource);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void draw(SpiegelCoreRenderState state, PoseStack poseStack, MultiBufferSource bufferSource) {
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(CRYSTAL_TEXTURE));
        int fullBright = LightTexture.FULL_BRIGHT;

        poseStack.pushPose();
        poseStack.translate(0.0d, 0.95d + state.bobOffsetY(), 0.0d);

        // 1. Inner purple-amethyst diamond octahedron (flashes crimson/gold when exposed or blindspot active)
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDegrees()));
        int r = state.exposed() ? 245 : (state.blindspotActive() ? 230 : 168);
        int g = state.exposed() ? 90 : (state.blindspotActive() ? 195 : 85);
        int b = state.exposed() ? 210 : (state.blindspotActive() ? 255 : 247);
        int a = 235;
        emitOctahedron(vc, poseStack.last().pose(), 0.48f, 0.85f, r, g, b, a, fullBright);
        poseStack.popPose();

        // 2. Counter-rotating golden ornamental rings (shrink/break visually while exposed)
        if (!state.exposed()) {
            float ringAlphaF = 0.78f + 0.22f * state.deflectFlash();
            int ringA = Math.min(255, (int) (ringAlphaF * 255.0f));
            int ringR = state.deflectFlash() > 0.1f ? 255 : 242;
            int ringG = state.deflectFlash() > 0.1f ? 245 : 196;
            int ringB = state.deflectFlash() > 0.1f ? 255 : 78;

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-state.spinDegrees() * 1.4f));
            poseStack.mulPose(Axis.XP.rotationDegrees(26.0f));
            emitRing(vc, poseStack.last().pose(), 0.78f, 0.07f, 16, ringR, ringG, ringB, ringA, fullBright);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(state.spinDegrees() * 1.1f));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-32.0f));
            emitRing(vc, poseStack.last().pose(), 0.96f, 0.055f, 16, 196, 145, 255, (int) (ringA * 0.75f), fullBright);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void emitOctahedron(VertexConsumer vc, Matrix4f mat, float radius, float halfHeight,
                                       int r, int g, int b, int a, int light) {
        float[][] eq = {
                {radius, 0.0f, 0.0f},
                {0.0f, 0.0f, radius},
                {-radius, 0.0f, 0.0f},
                {0.0f, 0.0f, -radius}
        };
        for (int i = 0; i < 4; i++) {
            float[] p0 = eq[i];
            float[] p1 = eq[(i + 1) & 3];
            // Upper pyramid facet (degenerate quad for vanilla QUADS format)
            emitQuad(vc, mat,
                    0.0f, halfHeight, 0.0f,
                    0.0f, halfHeight, 0.0f,
                    p0[0], 0.0f, p0[2],
                    p1[0], 0.0f, p1[2],
                    r, g, b, a, light, 0.0f, 1.0f, 0.0f);
            // Lower pyramid facet
            int dr = (int) (r * 0.72f);
            int dg = (int) (g * 0.72f);
            int db = (int) (b * 0.80f);
            emitQuad(vc, mat,
                    p1[0], 0.0f, p1[2],
                    p0[0], 0.0f, p0[2],
                    0.0f, -halfHeight, 0.0f,
                    0.0f, -halfHeight, 0.0f,
                    dr, dg, db, a, light, 0.0f, -1.0f, 0.0f);
        }
    }

    private static void emitRing(VertexConsumer vc, Matrix4f mat, float radius, float halfThickness, int segs,
                                 int r, int g, int b, int a, int light) {
        float inner = Math.max(0.05f, radius - halfThickness);
        float outer = radius + halfThickness;
        for (int i = 0; i < segs; i++) {
            double a0 = (i * Math.PI * 2.0d) / segs;
            double a1 = ((i + 1) * Math.PI * 2.0d) / segs;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            // Double-sided flat band
            emitQuad(vc, mat,
                    c0 * inner, 0.0f, s0 * inner,
                    c0 * outer, 0.0f, s0 * outer,
                    c1 * outer, 0.0f, s1 * outer,
                    c1 * inner, 0.0f, s1 * inner,
                    r, g, b, a, light, 0.0f, 1.0f, 0.0f);
            emitQuad(vc, mat,
                    c1 * inner, 0.0f, s1 * inner,
                    c1 * outer, 0.0f, s1 * outer,
                    c0 * outer, 0.0f, s0 * outer,
                    c0 * inner, 0.0f, s0 * inner,
                    r, g, b, a, light, 0.0f, -1.0f, 0.0f);
        }
    }

    private static void emitQuad(
            VertexConsumer vc, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a, int light,
            float nx, float ny, float nz
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }

    @Override
    public ResourceLocation getTextureLocation(SpiegelCoreEntity entity) {
        return CRYSTAL_TEXTURE;
    }
}
