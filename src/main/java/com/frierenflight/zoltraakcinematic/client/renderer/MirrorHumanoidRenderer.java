// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.entity.spiegel.AbstractMirrorHumanoidEntity;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * MC 26.4 Renderpearl humanoid renderer shared by {@code FrierenEchoEntity} and {@code MirrorCloneEntity}
 * (ZERO GeckoLib, ZERO raw OpenGL, ZERO live Entity refs retained past extraction).
 *
 * <ul>
 *   <li>Uses dedicated {@link MirrorHumanoidRenderState} (extending {@link HumanoidRenderState}, NOT
 *       {@code AvatarRenderState}, so MC 26.4 {@code EntityRenderDispatcher#getRenderer(S)} routes cleanly
 *       through {@code renderers.get(state.entityType)} to this renderer).</li>
 *   <li>Supports both wide ({@link ModelLayers#PLAYER}) and slim ({@link ModelLayers#PLAYER_SLIM}) player meshes
 *       via {@link MirrorPlayerModel} — preserving all nested outer-layer parts ({@code jacket}, {@code left_sleeve},
 *       {@code right_sleeve}, {@code left_pants}, {@code right_pants}, {@code hat}) plus copied player armor
 *       ({@link HumanoidArmorLayer}) and held {@code FrierenStaffItem} / weapons with exact slim hand offset.</li>
 *   <li>On Vanilla / Sodium Renderpearl, submits the posed humanoid mesh with exact {@code 32B (2 x vec4)}
 *       Vulkan push constants on {@link ZoltraakRenderPipelines#MIRROR_CLONE} via
 *       {@link ZoltraakRenderPass#submitDeferredEntityDraw} for water-mirror desaturation, caustic ripples,
 *       Fresnel sheen, Blindspot cyan flicker, and Height-of-Magic telegraph surges.</li>
 *   <li>Under Iris shaderpacks (or if the custom pipeline is unavailable), gracefully renders with
 *       {@link RenderTypes#entityTranslucent(Identifier)} plus a ground water-mirror shimmer halo.</li>
 * </ul>
 */
public class MirrorHumanoidRenderer<T extends AbstractMirrorHumanoidEntity>
        extends HumanoidMobRenderer<T, MirrorHumanoidRenderer.MirrorHumanoidRenderState, MirrorHumanoidRenderer.MirrorPlayerModel> {

    private static final int PUSH_CONSTANT_BYTES = 32; // MirrorState (16B) + MirrorTint (16B)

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

    /**
     * Immutable, entity-free {@link HumanoidRenderState} subclass for Mirror Clones and Frieren Echo.
     * Deliberately extends {@link HumanoidRenderState} (NOT {@code AvatarRenderState}) so MC 26.4's
     * {@code EntityRenderDispatcher} dispatches directly to {@link MirrorHumanoidRenderer#submit}.
     */
    public static final class MirrorHumanoidRenderState extends HumanoidRenderState {
        public Identifier skinTexture = MirrorCloneSkinResolver.FRIEREN_ECHO_SKIN;
        public boolean slimModel = false;
        public boolean frierenEcho = false;
        public boolean playerSummoned = false;
        public float blindspotStrength = 0.0f;
        public float telegraphStrength = 0.0f;
        public float shimmerPhase = 0.0f;
    }

    /**
     * Player-layered humanoid model baked from {@link ModelLayers#PLAYER} / {@link ModelLayers#PLAYER_SLIM}.
     * Preserves all nested outer skin layers (hat, jacket, sleeves, pants) and exact slim arm hand offset.
     */
    public static final class MirrorPlayerModel extends HumanoidModel<MirrorHumanoidRenderState> {
        private final boolean slim;

        public MirrorPlayerModel(ModelPart root, boolean slim) {
            super(root, RenderTypes::entityTranslucent);
            this.slim = slim;
        }

        @Override
        public void translateToHand(MirrorHumanoidRenderState state, HumanoidArm arm, PoseStack poseStack) {
            this.root().translateAndRotate(poseStack);
            ModelPart armPart = this.getArm(arm);
            if (this.slim) {
                float offset = 0.5f * (arm == HumanoidArm.RIGHT ? 1 : -1);
                armPart.x += offset;
                armPart.translateAndRotate(poseStack);
                armPart.x -= offset;
            } else {
                armPart.translateAndRotate(poseStack);
            }
        }
    }

    private final MirrorPlayerModel wideModel;
    private final MirrorPlayerModel slimModel;
    private final ByteBuffer pushConstScratch = ByteBuffer.allocate(PUSH_CONSTANT_BYTES).order(ByteOrder.nativeOrder());
    private final PoseStack identityPose = new PoseStack();

    public MirrorHumanoidRenderer(EntityRendererProvider.Context context) {
        super(context, new MirrorPlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        this.wideModel = this.model;
        this.slimModel = new MirrorPlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                ArmorModelSet.bake(
                        ModelLayers.PLAYER_ARMOR,
                        context.getModelSet(),
                        HumanoidModel::new
                ),
                context.getEquipmentRenderer()
        ));
    }

    @Override
    public MirrorHumanoidRenderState createRenderState() {
        return new MirrorHumanoidRenderState();
    }

    @Override
    public void extractRenderState(T entity, MirrorHumanoidRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        boolean isEcho = entity.isFrierenEchoVisual();
        MirrorCloneSkinResolver.ResolvedSkin resolved = MirrorCloneSkinResolver.resolve(
                isEcho,
                entity.getCopiedPlayerUuid(),
                entity.getCopiedPlayerName(),
                entity.isSlimModel()
        );

        state.skinTexture = resolved.texture();
        state.slimModel = resolved.slim();
        state.frierenEcho = isEcho;
        state.playerSummoned = entity.isPlayerSummoned();
        state.blindspotStrength = entity.isInBlindspot()
                ? Math.min(1.0f, entity.getBlindspotTicks() / 10.0f)
                : 0.0f;
        state.telegraphStrength = entity.getTelegraphTicks() > 0
                ? Math.min(1.0f, entity.getTelegraphTicks() / 12.0f)
                : 0.0f;
        state.shimmerPhase = (entity.getId() * 1.37f) % 6.2831853f;
    }

    @Override
    public Identifier getTextureLocation(MirrorHumanoidRenderState state) {
        return state.skinTexture != null ? state.skinTexture : MirrorCloneSkinResolver.FRIEREN_ECHO_SKIN;
    }

    @Nullable
    @Override
    protected RenderType getRenderType(MirrorHumanoidRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
        Identifier tex = getTextureLocation(state);
        if (!bodyVisible && !translucent) {
            return glowing ? RenderTypes.outline(tex) : null;
        }
        return RenderTypes.entityTranslucent(tex);
    }

    @Override
    public void submit(
            MirrorHumanoidRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        MirrorPlayerModel activeModel = state.slimModel ? this.slimModel : this.wideModel;
        this.model = activeModel;

        boolean bodyVisible = isBodyVisible(state);
        boolean translucent = !bodyVisible && !state.isInvisibleToPlayer;
        boolean useCustomMirrorShader = (bodyVisible || translucent) && shouldUseMirrorCloneShader();

        poseStack.pushPose();
        if (state.hasPose(Pose.SLEEPING)) {
            Direction bedDir = state.bedOrientation;
            if (bedDir != null) {
                float offset = state.eyeHeight - 0.1f;
                poseStack.translate(-bedDir.getStepX() * offset, 0.0f, -bedDir.getStepZ() * offset);
            }
        }

        float entityScale = state.scale;
        poseStack.scale(entityScale, entityScale, entityScale);
        setupRotations(state, poseStack, state.bodyRot, entityScale);
        poseStack.scale(-1.0f, -1.0f, 1.0f);
        scale(state, poseStack);
        poseStack.translate(0.0f, -1.501f, 0.0f);

        int overlay = getOverlayCoords(state, getWhiteOverlayProgress(state));
        int baseTint = translucent ? 0x26FFFFFF : 0xFFFFFFFF;
        int tint = ARGB.multiply(baseTint, getModelTint(state));

        // Always pose the active slim/wide MirrorPlayerModel before layers (ItemInHandLayer / HumanoidArmorLayer)
        activeModel.resetPose();
        activeModel.setupAnim(state);

        if (useCustomMirrorShader) {
            submitMirrorCloneShaderBody(activeModel, state, poseStack, cameraState, overlay, tint);
        } else {
            RenderType rt = getRenderType(state, bodyVisible, translucent, state.appearsGlowing());
            if (rt != null) {
                collector.submitModel(
                        activeModel,
                        state,
                        poseStack,
                        rt,
                        state.lightCoords,
                        overlay,
                        tint,
                        null,
                        state.outlineColor
                );
            }
        }

        if (shouldRenderLayers(state)) {
            for (RenderLayer<MirrorHumanoidRenderState, MirrorPlayerModel> layer : this.layers) {
                layer.submit(poseStack, collector, state.lightCoords, state, state.yRot, state.xRot);
            }
        }
        poseStack.popPose();

        // Ground water-mirror shimmer aura under shaderpacks or during Blindspot / Height-of-Magic surges
        if (!state.isInvisible && !ShaderPackBridgeManager.isShadowPass()
                && (ShaderPackBridgeManager.isShaderPackActive()
                || state.blindspotStrength > 0.05f
                || state.telegraphStrength > 0.05f)) {
            submitWaterMirrorAura(state, poseStack, collector);
        }

        if (state.nameTag != null) {
            submitNameDisplay(state, poseStack, collector, cameraState);
        }
    }

    private static boolean shouldUseMirrorCloneShader() {
        if (ShaderPackBridgeManager.isShaderPackActive() || ShaderPackBridgeManager.isShadowPass()) {
            return false;
        }
        CompiledRenderPipeline compiled = ZoltraakRenderPipelines.getCompiled(
                ZoltraakRenderPipelines.MIRROR_CLONE,
                ZoltraakRenderPipelines.WORLD_COLOR_DEPTH
        );
        return compiled != null && !compiled.isClosed();
    }

    /**
     * Renders the posed {@link MirrorPlayerModel} into an {@code ENTITY}-format vertex buffer and enqueues it on
     * {@link ZoltraakRenderPipelines#MIRROR_CLONE} with exact 32-byte push constants via
     * {@link ZoltraakRenderPass#submitDeferredEntityDraw}.
     */
    private void submitMirrorCloneShaderBody(
            MirrorPlayerModel activeModel,
            MirrorHumanoidRenderState state,
            PoseStack poseStack,
            CameraRenderState cameraState,
            int overlay,
            int tint
    ) {
        float mode = state.playerSummoned ? 2.0f : (state.frierenEcho ? 1.0f : 0.0f);
        float tr;
        float tg;
        float tb;
        float ta;
        if (state.playerSummoned) {
            // Allied player-summoned clone: crisp azure-cyan water-mirror rim
            tr = 0.45f; tg = 0.88f; tb = 1.00f; ta = 0.88f;
        } else if (state.frierenEcho) {
            // Frieren Echo: serene pale ivory-lavender water-mirror rim
            tr = 0.84f; tg = 0.78f; tb = 1.00f; ta = 0.94f;
        } else {
            // Hostile Spiegel clone: pale silver-amethyst mirror rim
            tr = 0.76f; tg = 0.56f; tb = 1.00f; ta = 0.90f;
        }

        // Exact 32B push constant block matching mirror_clone.fsh:
        // offset  0: vec4 MirrorState (mode, blindspot, telegraph, shimmerPhase)
        // offset 16: vec4 MirrorTint  (r, g, b, baseOpacity)
        pushConstScratch.clear();
        pushConstScratch.putFloat(mode);
        pushConstScratch.putFloat(state.blindspotStrength);
        pushConstScratch.putFloat(state.telegraphStrength);
        pushConstScratch.putFloat(state.shimmerPhase);
        pushConstScratch.putFloat(tr);
        pushConstScratch.putFloat(tg);
        pushConstScratch.putFloat(tb);
        pushConstScratch.putFloat(ta);
        pushConstScratch.flip();

        Matrix4f modelView = new Matrix4f();
        if (cameraState != null && cameraState.viewRotationMatrix != null) {
            modelView.set(cameraState.viewRotationMatrix).mul(poseStack.last().pose());
        } else {
            modelView.set(poseStack.last().pose());
        }

        Identifier skinTex = getTextureLocation(state);
        try (ByteBufferBuilder bbb = new ByteBufferBuilder(16384)) {
            BufferBuilder bb = new BufferBuilder(bbb, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
            identityPose.setIdentity();
            activeModel.renderToBuffer(identityPose, bb, state.lightCoords, overlay, tint);
            try (MeshData mesh = bb.build()) {
                if (mesh != null) {
                    ZoltraakRenderPass.submitDeferredEntityDraw(
                            ZoltraakRenderPipelines.MIRROR_CLONE,
                            mesh.vertexBuffer(),
                            mesh.drawState().vertexCount(),
                            pushConstScratch,
                            modelView,
                            new Vector4f(1.0f, 1.0f, 1.0f, 1.0f),
                            skinTex
                    );
                }
            }
        }
    }

    private static void submitWaterMirrorAura(
            MirrorHumanoidRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        final int r;
        final int g;
        final int b;
        final int a;
        final float radius;
        if (state.blindspotStrength > 0.05f) {
            r = 120; g = 238; b = 255; a = Math.clamp(Math.round(165.0f * state.blindspotStrength), 0, 255);
            radius = 0.85f;
        } else if (state.telegraphStrength > 0.05f) {
            r = 235; g = 188; b = 92; a = Math.clamp(Math.round(175.0f * state.telegraphStrength), 0, 255);
            radius = 0.95f;
        } else if (state.playerSummoned) {
            r = 95; g = 215; b = 255; a = 95;
            radius = 0.68f;
        } else {
            r = 185; g = 135; b = 255; a = 88;
            radius = 0.68f;
        }
        final float inner = radius * 0.78f;
        final float y = 0.06f;

        collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD, (pose, vc) -> {
            for (int i = 0; i < AURA_SEGS; i++) {
                float c0 = AURA16_COS[i], s0 = AURA16_SIN[i];
                float c1 = AURA16_COS[i + 1], s1 = AURA16_SIN[i + 1];
                emitAuraVertex(vc, pose, c0 * inner,  y, s0 * inner,  r, g, b, a);
                emitAuraVertex(vc, pose, c0 * radius, y, s0 * radius, 0, 0, 0, 0);
                emitAuraVertex(vc, pose, c1 * radius, y, s1 * radius, 0, 0, 0, 0);
                emitAuraVertex(vc, pose, c1 * inner,  y, s1 * inner,  r, g, b, a);
            }
        });
    }

    private static void emitAuraVertex(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x, float y, float z,
            int r, int g, int b, int a
    ) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
