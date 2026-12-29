// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.entity.spiegel.AbstractMirrorHumanoidEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 26.4-Ready Pre-Split {@code RenderState} humanoid renderer shared by {@code MirrorCloneEntity}
 * and {@code FrierenEchoEntity}. Zero raw OpenGL; supports both wide and slim player skins,
 * modded/vanilla armor via {@link HumanoidArmorLayer}, and held items (including Frieren's Staff).
 * Phase C upgrades the render pass to the dedicated {@code mirror_clone} Core GLSL 150 shader.
 */
public class MirrorHumanoidRenderer<T extends AbstractMirrorHumanoidEntity> extends HumanoidMobRenderer<T, PlayerModel<T>> {

    public record MirrorHumanoidRenderState(
            ResourceLocation skinTexture,
            boolean slimModel,
            boolean blindspotActive,
            boolean telegraphActive,
            boolean frierenEcho,
            float partialTick
    ) {}

    private final PlayerModel<T> wideModel;
    private final PlayerModel<T> slimModel;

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
        UUID copiedUuid = entity.getCopiedPlayerUuid();
        MirrorCloneSkinResolver.ResolvedSkin resolved = MirrorCloneSkinResolver.resolve(copiedUuid, entity.isSlimModel());
        return new MirrorHumanoidRenderState(
                resolved.texture(),
                entity.isFrierenEchoVisual() || resolved.slim(),
                entity.isInBlindspot(),
                entity.getTelegraphTicks() > 0,
                entity.isFrierenEchoVisual(),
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
        super.render(entity, entityYaw, state.partialTick(), poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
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
        return RenderType.entityTranslucent(tex);
    }
}
