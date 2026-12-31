// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.spiegel.AbstractMirrorHumanoidEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.UUID;

/**
 * 26.4-Ready Pre-Split {@code RenderState} humanoid renderer shared by {@code MirrorCloneEntity}
 * and {@code FrierenEchoEntity}. Zero raw OpenGL:
 * <ul>
 *   <li>Uses anime-faithful {@code textures/entity/frieren_echo.png} (slim) for Frieren Echo, and
 *       resolves copied player skins via {@link MirrorCloneSkinResolver} for Mirror Clones.</li>
 *   <li>Applies the custom {@code mirror_clone} Core GLSL 150 Shader (water-mirror desaturation,
 *       caustic ripples, Fresnel rim, Blindspot cyan flicker, Height of Magic telegraph surge,
 *       and distinct azure-gold ally tint vs amethyst-silver hostile tint) in Vanilla/Sodium/Embeddium,
 *       flushing per entity so concurrent clones keep independent uniforms.</li>
 *   <li>Gracefully falls back to vanilla {@link RenderType#entityTranslucent(ResourceLocation)} +
 *       subtle {@code IRIS_EMISSIVE_QUAD} shimmer halo when Iris/Oculus shaderpacks are active.</li>
 * </ul>
 */
public class MirrorHumanoidRenderer<T extends AbstractMirrorHumanoidEntity> extends HumanoidMobRenderer<T, PlayerModel<T>> {

    private static final ResourceLocation FRIEREN_ECHO_SKIN =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "textures/entity/frieren_echo.png");

    private static final int AURA_SEGS = 16;
    private static final float[] AURA16_COS = new float[AURA_SEGS + 1];
    private static final float[] AURA16_SIN = new float[AURA_SEGS + 1];

    static {
        for (int i = 0; i <= AURA_SEGS; i++) {
            double ang = (i * Math.PI * 2.0d) / AURA_SEGS;
            AURA16_COS[i] = (float) Math.cos(ang);
            AURA16_SIN[i] = (float) Math.sin(ang);
        }
    }

    public record MirrorHumanoidRenderState(
            ResourceLocation skinTexture,
            boolean slimModel,
            boolean frierenEcho,
            boolean playerSummoned,
            float blindspotStrength,
            float telegraphStrength,
            float shimmerPhase,
            float partialTick
    ) {}

    private final PlayerModel<T> wideModel;
    private final PlayerModel<T> slimModel;
    private int cachedSkinEntityId = Integer.MIN_VALUE;
    @Nullable
    private ResourceLocation cachedSkinTexture;
    @Nullable
    private RenderType cachedCustomRenderType;

    public MirrorHumanoidRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        this.wideModel = this.model;
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()
        ));
    }

    public MirrorHumanoidRenderState extractState(T entity, float partialTick) {
        boolean isEcho = entity.isFrierenEchoVisual();
        ResourceLocation skin;
        boolean slim;
        if (isEcho) {
            skin = FRIEREN_ECHO_SKIN;
            slim = true;
        } else {
            UUID copiedUuid = entity.getCopiedPlayerUuid();
            MirrorCloneSkinResolver.ResolvedSkin resolved = MirrorCloneSkinResolver.resolve(copiedUuid, entity.isSlimModel());
            skin = resolved.texture();
            slim = resolved.slim();
        }
        float blindspot = entity.isInBlindspot() ? Math.min(1.0f, entity.getBlindspotTicks() / 10.0f) : 0.0f;
        float telegraph = entity.getTelegraphTicks() > 0 ? Math.min(1.0f, entity.getTelegraphTicks() / 12.0f) : 0.0f;
        float phase = ((entity.getId() * 1.37f) % 6.28318f);
        return new MirrorHumanoidRenderState(
                skin,
                slim,
                isEcho,
                entity.isPlayerSummoned(),
                blindspot,
                telegraph,
                phase,
                partialTick
        );
    }

    @Override
    public void render(
            T entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        MirrorHumanoidRenderState state = extractState(entity, partialTick);
        draw(entity, state, entityYaw, poseStack, bufferSource, packedLight);
    }

    private void draw(
            T entity,
            MirrorHumanoidRenderState state,
            float entityYaw,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        this.model = state.slimModel() ? this.slimModel : this.wideModel;

        boolean useCustomShader = shouldUseMirrorCloneShader();
        RenderType activeRt = null;
        if (useCustomShader) {
            applyMirrorShaderUniforms(state);
            activeRt = ZoltraakRenderTypes.mirrorClone(state.skinTexture());
        }

        int prevId = this.cachedSkinEntityId;
        ResourceLocation prevTex = this.cachedSkinTexture;
        RenderType prevRt = this.cachedCustomRenderType;
        this.cachedSkinEntityId = entity.getId();
        this.cachedSkinTexture = state.skinTexture();
        this.cachedCustomRenderType = activeRt;
        try {
            super.render(entity, entityYaw, state.partialTick(), poseStack, bufferSource, packedLight);
        } finally {
            this.cachedSkinEntityId = prevId;
            this.cachedSkinTexture = prevTex;
            this.cachedCustomRenderType = prevRt;
        }

        // Flush per-entity custom shader batch immediately so concurrent clones/echo keep distinct uniforms
        if (useCustomShader && activeRt != null && bufferSource instanceof MultiBufferSource.BufferSource bs) {
            bs.endBatch(activeRt);
        }

        // Under Iris/Oculus shaderpacks (or during Blindspot/Telegraph surges), add subtle ground mirror ring aura
        if (!entity.isInvisible() && !ShaderCompatibility.isShadowPass()
                && (ShaderCompatibility.useFullDetailPass() || state.blindspotStrength() > 0.05f || state.telegraphStrength() > 0.05f)) {
            emitWaterMirrorAura(state, poseStack, bufferSource);
        }
    }

    private static boolean shouldUseMirrorCloneShader() {
        return !ShaderCompatibility.useFullDetailPass()
                && !ShaderCompatibility.isShadowPass()
                && ZoltraakCinematicShaders.mirrorClone != null;
    }

    private static void applyMirrorShaderUniforms(MirrorHumanoidRenderState state) {
        if (ZoltraakCinematicShaders.mirrorClone == null) {
            return;
        }
        float mode = state.playerSummoned() ? 2.0f : (state.frierenEcho() ? 1.0f : 0.0f);
        float tr;
        float tg;
        float tb;
        float ta;
        if (state.playerSummoned()) {
            // Allied player-summoned clone: crisp azure-cyan & gold-leaning water-mirror rim
            tr = 0.45f; tg = 0.88f; tb = 1.00f; ta = 0.88f;
        } else if (state.frierenEcho()) {
            // Frieren Echo: serene pale ivory-lavender water-mirror rim
            tr = 0.84f; tg = 0.78f; tb = 1.00f; ta = 0.94f;
        } else {
            // Hostile Spiegel clone: pale silver-amethyst mirror rim
            tr = 0.76f; tg = 0.56f; tb = 1.00f; ta = 0.90f;
        }
        ZoltraakCinematicShaders.setMirrorCloneUniforms(
                mode, state.blindspotStrength(), state.telegraphStrength(), state.shimmerPhase(),
                tr, tg, tb, ta
        );
    }

    private static void emitWaterMirrorAura(
            MirrorHumanoidRenderState state,
            PoseStack poseStack,
            MultiBufferSource bufferSource
    ) {
        VertexConsumer vc = bufferSource.getBuffer(ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD);
        Matrix4f mat = poseStack.last().pose();
        int fullBright = LightTexture.FULL_BRIGHT;

        int r;
        int g;
        int b;
        int a;
        float radius;
        if (state.blindspotStrength() > 0.05f) {
            r = 120; g = 238; b = 255; a = (int) (165.0f * state.blindspotStrength());
            radius = 0.85f;
        } else if (state.telegraphStrength() > 0.05f) {
            r = 235; g = 188; b = 92; a = (int) (175.0f * state.telegraphStrength());
            radius = 0.95f;
        } else if (state.playerSummoned()) {
            r = 95; g = 215; b = 255; a = 95;
            radius = 0.68f;
        } else {
            r = 185; g = 135; b = 255; a = 88;
            radius = 0.68f;
        }

        float inner = radius * 0.78f;
        float y = 0.06f;
        for (int i = 0; i < AURA_SEGS; i++) {
            float c0 = AURA16_COS[i];
            float s0 = AURA16_SIN[i];
            float c1 = AURA16_COS[i + 1];
            float s1 = AURA16_SIN[i + 1];
            vc.addVertex(mat, c0 * inner, y, s0 * inner).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0.0f, 1.0f, 0.0f);
            vc.addVertex(mat, c0 * radius, y, s0 * radius).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0.0f, 1.0f, 0.0f);
            vc.addVertex(mat, c1 * radius, y, s1 * radius).setColor(r, g, b, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0.0f, 1.0f, 0.0f);
            vc.addVertex(mat, c1 * inner, y, s1 * inner).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(0.0f, 1.0f, 0.0f);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        if (entity.getId() == this.cachedSkinEntityId && this.cachedSkinTexture != null) {
            return this.cachedSkinTexture;
        }
        if (entity.isFrierenEchoVisual()) {
            return FRIEREN_ECHO_SKIN;
        }
        UUID copiedUuid = entity.getCopiedPlayerUuid();
        return MirrorCloneSkinResolver.resolve(copiedUuid, entity.isSlimModel()).texture();
    }

    @Nullable
    @Override
    protected RenderType getRenderType(T entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        ResourceLocation tex = getTextureLocation(entity);
        if (!bodyVisible && !translucent) {
            return glowing ? RenderType.outline(tex) : null;
        }
        if (shouldUseMirrorCloneShader()) {
            if (entity.getId() == this.cachedSkinEntityId && this.cachedCustomRenderType != null) {
                return this.cachedCustomRenderType;
            }
            return ZoltraakRenderTypes.mirrorClone(tex);
        }
        return RenderType.entityTranslucent(tex);
    }
}
