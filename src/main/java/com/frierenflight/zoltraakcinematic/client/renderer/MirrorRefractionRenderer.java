// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * MC 26.4 Renderpearl renderer for {@link MirrorRefractionEntity} (ZERO raw OpenGL, ZERO live Entity refs).
 *
 * <ul>
 *   <li>Submits the octagonal crystal-water mirror pane with exact {@code 16B (1 x vec4)} Vulkan push
 *       constants ({@code RefractionState = vec4(ageSec, openScale, flashStrength, shatterProgress)}) on
 *       {@link ZoltraakRenderPipelines#MIRROR_REFRACTION} via {@link ZoltraakRenderPass#submitDeferredDraw}.</li>
 *   <li>Emits an Iris Phase 1 octagonal emissive prism rim via {@link ZoltraakRenderTypes#IRIS_EMISSIVE_QUAD}
 *       when a shaderpack is active (or as graceful fallback if the custom pipeline is unavailable).</li>
 * </ul>
 */
public class MirrorRefractionRenderer
        extends EntityRenderer<MirrorRefractionEntity, MirrorRefractionRenderer.MirrorRefractionRenderState> {

    private static final int PUSH_CONSTANT_BYTES = 16; // vec4 RefractionState (exact match with mirror_refraction.fsh)

    private static final int OCT_SEGS = 8;
    private static final float[] OCT_COS = new float[OCT_SEGS + 1];
    private static final float[] OCT_SIN = new float[OCT_SEGS + 1];

    static {
        for (int i = 0; i <= OCT_SEGS; i++) {
            double ang = (i * Math.PI * 2.0d) / OCT_SEGS + Math.PI / 8.0d;
            OCT_COS[i] = (float) Math.cos(ang);
            OCT_SIN[i] = (float) Math.sin(ang);
        }
    }

    private final ByteBuffer pushConstScratch = ByteBuffer.allocate(PUSH_CONSTANT_BYTES).order(ByteOrder.nativeOrder());

    /** Immutable, entity-free render state extracted once per frame for {@link MirrorRefractionEntity}. */
    public static final class MirrorRefractionRenderState extends EntityRenderState {
        public float normalX = 0.0f;
        public float normalY = 0.0f;
        public float normalZ = 1.0f;
        public float ageTicks = 0.0f;
        public float openScale = 1.0f;
        public float flashStrength = 0.0f;
        public float shatterProgress = 0.0f;
    }

    public MirrorRefractionRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public MirrorRefractionRenderState createRenderState() {
        return new MirrorRefractionRenderState();
    }

    @Override
    public void extractRenderState(MirrorRefractionEntity entity, MirrorRefractionRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        Vec3 normal = entity.getNormal();
        state.normalX = (float) normal.x;
        state.normalY = (float) normal.y;
        state.normalZ = (float) normal.z;

        float age = entity.tickCount + partialTick;
        state.ageTicks = age;
        state.openScale = Math.min(1.0f, (age + 1.0f) / 3.5f);
        state.flashStrength = entity.getReflectFlashTicks() > 0
                ? Math.clamp((entity.getReflectFlashTicks() - partialTick) / 8.0f, 0.0f, 1.0f)
                : 0.0f;
        state.shatterProgress = entity.isShattering()
                ? Math.clamp((entity.getShatterTicks() + partialTick) / 6.0f, 0.0f, 1.0f)
                : 0.0f;
    }

    @Override
    public void submit(
            MirrorRefractionRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (state.isInvisible || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }

        // Compute orthonormal pane tangent basis (right, up) perpendicular to mirror normal
        double nx = state.normalX;
        double ny = state.normalY;
        double nz = state.normalZ;
        double rdx = -nz;
        double rdz = nx;
        double rLenSq = rdx * rdx + rdz * rdz;
        float rightX;
        float rightZ;
        if (rLenSq < 0.001d) {
            rightX = 1.0f;
            rightZ = 0.0f;
        } else {
            double invR = 1.0d / Math.sqrt(rLenSq);
            rightX = (float) (rdx * invR);
            rightZ = (float) (rdz * invR);
        }
        double udx = -rightZ * ny;
        double udy = rightZ * nx - rightX * nz;
        double udz = rightX * ny;
        double invU = 1.0d / Math.max(1.0e-6d, Math.sqrt(udx * udx + udy * udy + udz * udz));
        float upX = (float) (udx * invU);
        float upY = (float) (udy * invU);
        float upZ = (float) (udz * invU);

        CompiledRenderPipeline compiled = ZoltraakRenderPipelines.getCompiled(
                ZoltraakRenderPipelines.MIRROR_REFRACTION,
                ZoltraakRenderPipelines.WORLD_COLOR_DEPTH
        );
        boolean shaderReady = compiled != null && !compiled.isClosed();
        float bloomScale = ZoltraakCinematicClientConfig.getBarrierGlow();

        // Iris Phase 1 emissive octagonal rim (or graceful fallback if custom pipeline isn't compiled)
        if (ShaderPackBridgeManager.isShaderPackActive() || !shaderReady) {
            submitIrisEmissiveRim(state, rightX, rightZ, upX, upY, upZ, poseStack, collector, bloomScale);
        }

        if (shaderReady) {
            submitSdfRefractionPane(state, rightX, rightZ, upX, upY, upZ, poseStack, cameraState, bloomScale);
        }
    }

    private void submitSdfRefractionPane(
            MirrorRefractionRenderState state,
            float rightX, float rightZ,
            float upX, float upY, float upZ,
            PoseStack poseStack,
            CameraRenderState cameraState,
            float bloomScale
    ) {
        float radius = (float) MirrorSpellMath.MIRROR_PANE_RADIUS
                * state.openScale
                * (1.0f + state.shatterProgress * 0.30f);

        float rx = rightX * radius;
        float rz = rightZ * radius;
        float ux = upX * radius;
        float uy = upY * radius;
        float uz = upZ * radius;

        // Exact 16B push constant block matching mirror_refraction.fsh:
        // offset 0: vec4 RefractionState (ageSec, openScale, flashStrength, shatterProgress)
        pushConstScratch.clear();
        pushConstScratch.putFloat(state.ageTicks * 0.05f);
        pushConstScratch.putFloat(state.openScale);
        pushConstScratch.putFloat(state.flashStrength);
        pushConstScratch.putFloat(state.shatterProgress);
        pushConstScratch.flip();

        Matrix4f modelView = new Matrix4f();
        if (cameraState != null && cameraState.viewRotationMatrix != null) {
            modelView.set(cameraState.viewRotationMatrix).mul(poseStack.last().pose());
        } else {
            modelView.set(poseStack.last().pose());
        }

        float alphaMod = Math.clamp(Math.max(0.35f, bloomScale), 0.0f, 1.0f);
        Vector4f colorMod = new Vector4f(1.0f, 1.0f, 1.0f, alphaMod);

        try (ByteBufferBuilder bbb = new ByteBufferBuilder(512)) {
            BufferBuilder bb = new BufferBuilder(bbb, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            bb.addVertex(-rx - ux, -uy, -rz - uz).setUv(0.0f, 0.0f).setColor(255, 255, 255, 255);
            bb.addVertex( rx - ux, -uy,  rz - uz).setUv(1.0f, 0.0f).setColor(255, 255, 255, 255);
            bb.addVertex( rx + ux,  uy,  rz + uz).setUv(1.0f, 1.0f).setColor(255, 255, 255, 255);
            bb.addVertex(-rx + ux,  uy, -rz + uz).setUv(0.0f, 1.0f).setColor(255, 255, 255, 255);

            try (MeshData mesh = bb.build()) {
                if (mesh != null) {
                    ZoltraakRenderPass.submitDeferredDraw(
                            ZoltraakRenderPipelines.MIRROR_REFRACTION,
                            mesh.vertexBuffer(),
                            mesh.drawState().vertexCount(),
                            pushConstScratch,
                            modelView,
                            colorMod,
                            null
                    );
                }
            }
        }
    }

    private static void submitIrisEmissiveRim(
            MirrorRefractionRenderState state,
            float rightX, float rightZ,
            float upX, float upY, float upZ,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            float bloomScale
    ) {
        float clampedGlow = Math.clamp(bloomScale, 0.0f, 1.5f);
        float alphaFade = Math.max(0.0f, 1.0f - state.shatterProgress) * state.openScale;
        if (clampedGlow <= 0.004f || alphaFade <= 0.02f) {
            return;
        }

        final float radius = (float) MirrorSpellMath.MIRROR_PANE_RADIUS
                * 0.90f * state.openScale * (1.0f + state.shatterProgress * 0.30f);
        final float inner = radius * 0.84f;
        final float r = Math.clamp(0.82f + 0.18f * state.flashStrength, 0.0f, 1.0f);
        final float g = Math.clamp(0.72f + 0.25f * state.flashStrength, 0.0f, 1.0f);
        final float b = 1.00f;
        final float a = Math.clamp((0.58f + 0.32f * state.flashStrength) * alphaFade * clampedGlow, 0.0f, 0.85f);

        collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD, (pose, vc) -> {
            for (int i = 0; i < OCT_SEGS; i++) {
                float c0 = OCT_COS[i], s0 = OCT_SIN[i];
                float c1 = OCT_COS[i + 1], s1 = OCT_SIN[i + 1];

                float d0x = rightX * c0 + upX * s0;
                float d0y = upY * s0;
                float d0z = rightZ * c0 + upZ * s0;
                float d1x = rightX * c1 + upX * s1;
                float d1y = upY * s1;
                float d1z = rightZ * c1 + upZ * s1;

                // Feather outer edge to (0, 0, 0, 0) for clean shaderpack bloom without cutoff artifacts
                emitEmissiveVertex(vc, pose, d0x * inner,  d0y * inner,  d0z * inner,  r, g, b, a);
                emitEmissiveVertex(vc, pose, d0x * radius, d0y * radius, d0z * radius, 0.0f, 0.0f, 0.0f, 0.0f);
                emitEmissiveVertex(vc, pose, d1x * radius, d1y * radius, d1z * radius, 0.0f, 0.0f, 0.0f, 0.0f);
                emitEmissiveVertex(vc, pose, d1x * inner,  d1y * inner,  d1z * inner,  r, g, b, a);
            }
        });
    }

    private static void emitEmissiveVertex(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x, float y, float z,
            float r, float g, float b, float a
    ) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
