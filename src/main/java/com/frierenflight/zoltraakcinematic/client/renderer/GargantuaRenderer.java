// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/**
 * MC 26.4 {@link EntityRenderer} for {@link GargantuaEntity}.
 *
 * <p>All Kerr gravitational lensing, accretion disk raymarching, and Karis-weighted HDR bloom
 * execute in {@link GargantuaPostProcessor} from immutable {@link ZoltraakLevelRenderState}
 * snapshots extracted during {@code ExtractLevelRenderStateEvent}; this renderer keeps the
 * entity registered and frustum-uncullable with ZERO live entity retention.</p>
 */
public final class GargantuaRenderer
        extends EntityRenderer<GargantuaEntity, GargantuaRenderer.GargantuaRenderState> {

    /** Empty entity-free render state for {@link GargantuaEntity}. */
    public static final class GargantuaRenderState extends EntityRenderState {}

    public GargantuaRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public GargantuaRenderState createRenderState() {
        return new GargantuaRenderState();
    }

    @Override
    protected boolean affectedByCulling(GargantuaEntity entity) {
        return false;
    }

    @Override
    public boolean shouldRender(GargantuaEntity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick) {
        return true;
    }

    @Override
    public void submit(GargantuaRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        // Rendered via GargantuaPostProcessor in ZoltraakRenderPass (AfterLevel).
    }
}
