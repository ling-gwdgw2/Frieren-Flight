// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 26.4-Ready Pre-Split {@code RenderState} procedural renderer for {@link MirrorRefractionEntity}.
 * Zero raw OpenGL; draws a glowing water-mirror octagonal glass pane with antique-gold rim and
 * reflect-flash surge via standard {@link RenderType#entityTranslucent(ResourceLocation)}.
 * Phase C upgrades this pass to the dedicated {@code mirror_refraction} Core GLSL 150 SDF shader.
 */
public class MirrorRefractionRenderer extends EntityRenderer<MirrorRefractionEntity> {

    private static final ResourceLocation PANE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/entity/spiegel_core_crystal.png");

    public record MirrorRefractionRenderState(
            Vec3 normal,
            float ageTicks,
            float flashStrength,
            float shatterProgress
    ) {}

    public MirrorRefractionRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    public MirrorRefractionRenderState extractState(MirrorRefractionEntity entity, float partialTick) {
        float age = entity.tickCount + partialTick;
        float flash = entity.getReflectFlashTicks() > 0
                ? Math.min(1.0f, entity.getReflectFlashTicks() / 8.0f)
                : 0.0f;
        float shatter = entity.isShattering()
                ? Math.min(1.0f, (entity.getShatterTicks() + partialTick) / 6.0f)
                : 0.0f;
        return new MirrorRefractionRenderState(entity.getNormal(), age, flash, shatter);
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
        MirrorRefractionRenderState state = extractState(entity, partialTick);
        draw(state, poseStack, bufferSource);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void draw(MirrorRefractionRenderState state, PoseStack poseStack, MultiBufferSource bufferSource) {
        Vec3 n = state.normal();
        Vec3 right = n.cross(new Vec3(0.0d, 1.0d, 0.0d));
        if (right.lengthSqr() < 0.001d) {
            right = new Vec3(1.0d, 0.0d, 0.0d);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(n).normalize();

        float openScale = Math.min(1.0f, (state.ageTicks() + 1.0f) / 4.0f);
        float radius = (float) MirrorSpellMath.MIRROR_PANE_RADIUS * openScale * (1.0f + state.shatterProgress() * 0.35f);
        float alphaFade = Math.max(0.0f, 1.0f - state.shatterProgress());

        int glassA = Math.min(220, (int) ((115.0f + 90.0f * state.flashStrength()) * alphaFade));
        int glassR = Math.min(255, (int) (165.0f + 85.0f * state.flashStrength()));
        int glassG = Math.min(255, (int) (135.0f + 110.0f * state.flashStrength()));
        int glassB = 255;

        int rimA = Math.min(255, (int) (235.0f * alphaFade));
        int rimR = 242;
        int rimG = 200;
        int rimB = 96;

        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(PANE_TEXTURE));
        Matrix4f mat = poseStack.last().pose();
        int fullBright = LightTexture.FULL_BRIGHT;
        int segs = 12;

        float innerRim = radius * 0.88f;
        for (int i = 0; i < segs; i++) {
            double a0 = (i * Math.PI * 2.0d) / segs;
            double a1 = ((i + 1) * Math.PI * 2.0d) / segs;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);

            Vec3 p0In = right.scale(c0 * innerRim).add(up.scale(s0 * innerRim));
            Vec3 p1In = right.scale(c1 * innerRim).add(up.scale(s1 * innerRim));
            Vec3 p0Out = right.scale(c0 * radius).add(up.scale(s0 * radius));
            Vec3 p1Out = right.scale(c1 * radius).add(up.scale(s1 * radius));

            // Translucent water-mirror interior wedge (double-sided)
            emitDoubleQuad(vc, mat, Vec3.ZERO, Vec3.ZERO, p0In, p1In, glassR, glassG, glassB, glassA, fullBright, n);
            // Golden octagonal water-mirror rim band (double-sided)
            emitDoubleQuad(vc, mat, p0In, p0Out, p1Out, p1In, rimR, rimG, rimB, rimA, fullBright, n);
        }
    }

    private static void emitDoubleQuad(
            VertexConsumer vc, Matrix4f mat,
            Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
            int r, int g, int b, int a, int light, Vec3 n
    ) {
        float nx = (float) n.x;
        float ny = (float) n.y;
        float nz = (float) n.z;
        vc.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, a).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, a).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);

        vc.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, a).setUv(0.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-nx, -ny, -nz);
        vc.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a).setUv(1.0f, 1.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-nx, -ny, -nz);
        vc.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a).setUv(1.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-nx, -ny, -nz);
        vc.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, a).setUv(0.0f, 0.0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-nx, -ny, -nz);
    }

    @Override
    public ResourceLocation getTextureLocation(MirrorRefractionEntity entity) {
        return PANE_TEXTURE;
    }
}
