// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/**
 * MC 26.4 {@link EntityRenderer} for {@link ZoltraakBarrageProjectileEntity}, delegating
 * cleanly to {@link RapidZoltraakRenderer} without per-bolt launch seals.
 */
public final class ZoltraakBarrageProjectileRenderer
        extends EntityRenderer<ZoltraakBarrageProjectileEntity, RapidZoltraakRenderer.RapidRenderState> {

    public ZoltraakBarrageProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public RapidZoltraakRenderer.RapidRenderState createRenderState() {
        return new RapidZoltraakRenderer.RapidRenderState();
    }

    @Override
    protected boolean affectedByCulling(ZoltraakBarrageProjectileEntity entity) {
        return false;
    }

    @Override
    public boolean shouldRender(ZoltraakBarrageProjectileEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return true;
    }

    @Override
    public void extractRenderState(ZoltraakBarrageProjectileEntity entity, RapidZoltraakRenderer.RapidRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        RapidZoltraakRenderer.extractBoltState(entity, entity, state, partialTick);
    }

    @Override
    public void submit(RapidZoltraakRenderer.RapidRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        RapidZoltraakRenderer.submitBolt(state, poseStack, cameraState, false);
    }
}
