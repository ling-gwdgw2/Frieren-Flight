// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.client.renderer.bridge.ShaderPackBridgeManager;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.logic.SpiegelVisualMath;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Full Raymarched SDF v3 (MC 26.4 Vulkan / Renderpearl) renderer for {@link SpiegelCoreEntity}
 * (ZERO GeckoLib, ZERO raw OpenGL, ZERO live Entity refs retained past extraction).
 *
 * <ul>
 *   <li><b>Strict Extraction / Submission Split</b>: {@link SpiegelCoreRenderState} carries only immutable
 *       scalar telemetry extracted via {@link SpiegelVisualMath}.</li>
 *   <li><b>Two-Layer Depth-True Split Quad</b>: submits Pass A ({@code passMode = 0.0}, O(1) analytic sunburst
 *       aura at {@code centerViewZ - 0.08m}) and Pass B ({@code passMode = 1.0}, tight front raymarch quad
 *       at exact octahedron support offset) with exact {@code 112B (7 x vec4)} Vulkan push constants on
 *       {@link ZoltraakRenderPipelines#SPIEGEL_CORE_SDF} via {@link ZoltraakRenderPass#submitDeferredDraw}.</li>
 *   <li><b>Iris Phase 1 Feathered Diamond Bloom Callback</b>: when a shaderpack is active (or as graceful
 *       fallback if the SDF pipeline is unavailable), emits a calibrated emissive octahedron + feathered
 *       sunburst halo ring via {@link ZoltraakRenderTypes#IRIS_EMISSIVE_QUAD} whose outer edge feathers
 *       smoothly to {@code (0, 0, 0, 0)} with zero cutoff-disk artifacts.</li>
 * </ul>
 */
public class SpiegelCoreRenderer extends EntityRenderer<SpiegelCoreEntity, SpiegelCoreRenderer.SpiegelCoreRenderState> {

    private static final int PUSH_CONSTANT_BYTES = 112; // 7 x vec4 (exact match with spiegel_core_sdf.vsh/.fsh)

    private static final int HALO_SEGS = 18;
    private static final float[] HALO_COS = new float[HALO_SEGS + 1];
    private static final float[] HALO_SIN = new float[HALO_SEGS + 1];

    static {
        for (int i = 0; i <= HALO_SEGS; i++) {
            double ang = (i * Math.PI * 2.0d) / HALO_SEGS;
            HALO_COS[i] = (float) Math.cos(ang);
            HALO_SIN[i] = (float) Math.sin(ang);
        }
    }

    // Reusable scratch math objects (render thread only)
    private final Matrix4f scratchViewFromLocal = new Matrix4f();
    private final Matrix4f scratchLocalFromView = new Matrix4f();
    private final Vector3f scratchCamLocal = new Vector3f();
    private final Vector3f scratchScreenRight = new Vector3f();
    private final Vector3f scratchScreenUp = new Vector3f();
    private final Vector3f scratchScreenBack = new Vector3f();
    private final ByteBuffer pushConstScratch = ByteBuffer.allocate(PUSH_CONSTANT_BYTES).order(ByteOrder.nativeOrder());

    /** Immutable, entity-free render state extracted once per frame for {@link SpiegelCoreEntity}. */
    public static final class SpiegelCoreRenderState extends EntityRenderState {
        public float timeSec = 0.0f;
        public float spinRad = 0.0f;
        public float bobOffset = 0.0f;
        public float exposed01 = 0.0f;
        public float blindspot01 = 0.0f;
        public float deflectFlash01 = 0.0f;
        public float shatter01 = 0.0f;
        public float scale = SpiegelVisualMath.BASE_SCALE;
        public float flashSeed = 0.0f;
        public float activeCloneCount = 0.0f;
        public float sealRingEnergy = 1.0f;
        public float crackIntensity = 0.0f;
        public float refractionStrength = 0.88f;
        public float auraIntensity = 1.0f;
    }

    public SpiegelCoreRenderer(EntityRendererProvider.Context context) {
        super(context);
        // Ethereal floating magic crystal — disable flat grey vanilla shadow disc
        this.shadowRadius = 0.0f;
    }

    @Override
    public SpiegelCoreRenderState createRenderState() {
        return new SpiegelCoreRenderState();
    }

    @Override
    public void extractRenderState(SpiegelCoreEntity entity, SpiegelCoreRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        float age = entity.tickCount + partialTick;
        float timeSec = age / 20.0f;
        boolean exposed = entity.isExposed();
        boolean blindspot = entity.isBlindspotActive();

        float exposed01 = exposed ? 1.0f : 0.0f;
        float blindspot01 = blindspot ? 1.0f : 0.0f;
        float deflectFlash01 = SpiegelVisualMath.computeDeflectFlash01(entity.getDeflectFlashTicks(), partialTick);
        float shatter01 = SpiegelVisualMath.computeShatter01(entity.deathTime, partialTick);

        state.timeSec = timeSec;
        state.spinRad = SpiegelVisualMath.computeSpinRad(timeSec, exposed, blindspot);
        state.bobOffset = SpiegelVisualMath.computeBobOffset(timeSec, shatter01);
        state.exposed01 = exposed01;
        state.blindspot01 = blindspot01;
        state.deflectFlash01 = deflectFlash01;
        state.shatter01 = shatter01;
        state.scale = SpiegelVisualMath.BASE_SCALE;
        state.flashSeed = (entity.getId() * 1.37f) % 17.0f;
        state.activeCloneCount = (float) SpiegelVisualMath.clampCloneCount(entity.getActiveCloneCount());
        state.sealRingEnergy = SpiegelVisualMath.computeSealRingEnergy(exposed01, blindspot01, shatter01);
        state.crackIntensity = SpiegelVisualMath.computeCrackIntensity(exposed01, deflectFlash01, shatter01);
        state.refractionStrength = SpiegelVisualMath.computeRefractionStrength(exposed01, blindspot01, shatter01);
        state.auraIntensity = SpiegelVisualMath.computeAuraIntensity(exposed01, blindspot01, deflectFlash01);
    }

    @Override
    public void submit(
            SpiegelCoreRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (state.isInvisible || ShaderPackBridgeManager.isShadowPass()) {
            return;
        }

        float bloomScale = ZoltraakCinematicClientConfig.getQualGlow();
        CompiledRenderPipeline compiledSdf = ZoltraakRenderPipelines.getCompiled(
                ZoltraakRenderPipelines.SPIEGEL_CORE_SDF,
                ZoltraakRenderPipelines.WORLD_COLOR_DEPTH
        );
        boolean sdfAvailable = compiledSdf != null && !compiledSdf.isClosed();
        boolean shaderPackActive = ShaderPackBridgeManager.isShaderPackActive();

        poseStack.pushPose();
        poseStack.translate(0.0d, SpiegelVisualMath.CRYSTAL_CENTER_Y + state.bobOffset, 0.0d);

        // Iris Phase 1 Feathered Diamond Bloom Proxy (runs inside entity pass before AfterLevel SDF composite,
        // or acts as graceful fallback if the SDF pipeline is not yet compiled).
        if (shaderPackActive || !sdfAvailable) {
            submitIrisFeatheredDiamondBloom(state, poseStack, collector, cameraState, bloomScale);
        }

        // Phase 2 Full Raymarched SDF v3 Two-Layer Depth-True Split Quad via ZoltraakRenderPass
        if (sdfAvailable) {
            submitRaymarchedSdfPasses(state, poseStack, cameraState, bloomScale);
        }

        poseStack.popPose();
    }

    private void submitRaymarchedSdfPasses(
            SpiegelCoreRenderState state,
            PoseStack poseStack,
            CameraRenderState cameraState,
            float bloomScale
    ) {
        Matrix4f poseMat = poseStack.last().pose();
        if (cameraState != null && cameraState.viewRotationMatrix != null) {
            scratchViewFromLocal.set(cameraState.viewRotationMatrix).mul(poseMat);
        } else {
            scratchViewFromLocal.set(poseMat);
        }

        float scale = state.scale;
        float boxHalf = SpiegelVisualMath.BOX_HALF_EXTENT * scale;
        float centerViewZ = -scratchViewFromLocal.m32();
        if (centerViewZ < -boxHalf) {
            return;
        }

        float det = scratchViewFromLocal.determinant();
        if (Math.abs(det) <= 1.0e-6f || !Float.isFinite(det)) {
            return;
        }
        scratchViewFromLocal.invert(scratchLocalFromView);

        scratchCamLocal.set(0.0f, 0.0f, 0.0f);
        scratchLocalFromView.transformPosition(scratchCamLocal);

        scratchScreenRight.set(1.0f, 0.0f, 0.0f);
        scratchLocalFromView.transformDirection(scratchScreenRight).normalize();
        scratchScreenUp.set(0.0f, 1.0f, 0.0f);
        scratchLocalFromView.transformDirection(scratchScreenUp).normalize();
        scratchScreenBack.set(0.0f, 0.0f, 1.0f);
        scratchLocalFromView.transformDirection(scratchScreenBack).normalize();

        float alphaMod = Math.max(SpiegelVisualMath.BLOOM_MIN_ALPHA_FLOOR, Math.clamp(bloomScale, 0.0f, 1.5f));
        Vector4f colorMod = new Vector4f(1.0f, 1.0f, 1.0f, Math.clamp(alphaMod, 0.0f, 1.0f));
        Matrix4f modelView = new Matrix4f(scratchViewFromLocal);

        // Pass A (passMode = 0.0): Back Aura Quad @ centerViewZ - 0.08m (O(1) analytic sunburst aura)
        float auraHalf = SpiegelVisualMath.AURA_QUAD_HALF_EXTENT * scale;
        float auraOffset = SpiegelVisualMath.computeAuraQuadOffset(centerViewZ, scale);
        packPushConstants(
                state, boxHalf,
                auraHalf, auraOffset, 0.0f
        );
        submitSingleSdfQuad(modelView, colorMod, auraOffset, auraHalf);

        // Pass B (passMode = 1.0): Tight Front Core + 3D Seal Rings + Orbiting Mirror-Clone Shards
        float coreOffset = SpiegelVisualMath.computeCoreQuadOffset(
                centerViewZ,
                scratchScreenBack.x,
                scratchScreenBack.y,
                scratchScreenBack.z,
                scale,
                state.shatter01
        );
        float coreHalf = SpiegelVisualMath.computeCoreQuadHalfExtent(
                centerViewZ,
                coreOffset,
                scale,
                state.shatter01,
                state.sealRingEnergy,
                state.activeCloneCount
        );
        packPushConstants(
                state, boxHalf,
                coreHalf, coreOffset, 1.0f
        );
        submitSingleSdfQuad(modelView, colorMod, coreOffset, coreHalf);
    }

    /**
     * Packs exact 112-byte ({@code 7 x vec4}) {@code SpiegelPushConstants} matching
     * {@code spiegel_core_sdf.vsh} and {@code spiegel_core_sdf.fsh}.
     */
    private void packPushConstants(
            SpiegelCoreRenderState state,
            float boxHalf,
            float quadHalf,
            float quadOffset,
            float passMode
    ) {
        pushConstScratch.clear();
        // offset  0: vec4 SpiegelTime (timeSec, spinRad, bobOffset, scale)
        pushConstScratch.putFloat(state.timeSec);
        pushConstScratch.putFloat(state.spinRad);
        pushConstScratch.putFloat(state.bobOffset);
        pushConstScratch.putFloat(state.scale);
        // offset 16: vec4 SpiegelState (exposed01, blindspot01, deflectFlash01, shatter01)
        pushConstScratch.putFloat(state.exposed01);
        pushConstScratch.putFloat(state.blindspot01);
        pushConstScratch.putFloat(state.deflectFlash01);
        pushConstScratch.putFloat(state.shatter01);
        // offset 32: vec4 CameraLocal (camLocal.xyz, boxHalfExtent)
        pushConstScratch.putFloat(scratchCamLocal.x);
        pushConstScratch.putFloat(scratchCamLocal.y);
        pushConstScratch.putFloat(scratchCamLocal.z);
        pushConstScratch.putFloat(boxHalf);
        // offset 48: vec4 SpiegelParams (auraIntensity, spikeCount, flashSeed, alphaScale)
        pushConstScratch.putFloat(state.auraIntensity);
        pushConstScratch.putFloat(SpiegelVisualMath.DEFAULT_SPIKE_COUNT);
        pushConstScratch.putFloat(state.flashSeed);
        pushConstScratch.putFloat(1.0f);
        // offset 64: vec4 QuadRight (screenRight.xyz * quadHalf, quadOffset)
        pushConstScratch.putFloat(scratchScreenRight.x * quadHalf);
        pushConstScratch.putFloat(scratchScreenRight.y * quadHalf);
        pushConstScratch.putFloat(scratchScreenRight.z * quadHalf);
        pushConstScratch.putFloat(quadOffset);
        // offset 80: vec4 QuadUp (screenUp.xyz * quadHalf, passMode)
        pushConstScratch.putFloat(scratchScreenUp.x * quadHalf);
        pushConstScratch.putFloat(scratchScreenUp.y * quadHalf);
        pushConstScratch.putFloat(scratchScreenUp.z * quadHalf);
        pushConstScratch.putFloat(passMode);
        // offset 96: vec4 SpiegelAux (activeCloneCount, sealRingEnergy, crackIntensity, refractionStrength)
        pushConstScratch.putFloat(state.activeCloneCount);
        pushConstScratch.putFloat(state.sealRingEnergy);
        pushConstScratch.putFloat(state.crackIntensity);
        pushConstScratch.putFloat(state.refractionStrength);
        pushConstScratch.flip();
    }

    private void submitSingleSdfQuad(
            Matrix4f modelView,
            Vector4f colorMod,
            float quadOffset,
            float quadHalf
    ) {
        float cx = scratchScreenBack.x * quadOffset;
        float cy = scratchScreenBack.y * quadOffset;
        float cz = scratchScreenBack.z * quadOffset;
        float rx = scratchScreenRight.x * quadHalf;
        float ry = scratchScreenRight.y * quadHalf;
        float rz = scratchScreenRight.z * quadHalf;
        float ux = scratchScreenUp.x * quadHalf;
        float uy = scratchScreenUp.y * quadHalf;
        float uz = scratchScreenUp.z * quadHalf;

        try (ByteBufferBuilder bbb = new ByteBufferBuilder(512)) {
            BufferBuilder bb = new BufferBuilder(bbb, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            bb.addVertex(cx - rx - ux, cy - ry - uy, cz - rz - uz).setUv(-1.0f, -1.0f).setColor(255, 255, 255, 255);
            bb.addVertex(cx + rx - ux, cy + ry - uy, cz + rz - uz).setUv( 1.0f, -1.0f).setColor(255, 255, 255, 255);
            bb.addVertex(cx + rx + ux, cy + ry + uy, cz + rz + uz).setUv( 1.0f,  1.0f).setColor(255, 255, 255, 255);
            bb.addVertex(cx - rx + ux, cy - ry + uy, cz - rz + uz).setUv(-1.0f,  1.0f).setColor(255, 255, 255, 255);

            try (MeshData mesh = bb.build()) {
                if (mesh != null) {
                    ZoltraakRenderPass.submitDeferredDraw(
                            ZoltraakRenderPipelines.SPIEGEL_CORE_SDF,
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

    /**
     * Calibrated Iris Phase 1 feathered diamond bloom callback: submits a camera-aligned feathered
     * sunburst halo ring + spinning emissive octahedron seed through {@link ZoltraakRenderTypes#IRIS_EMISSIVE_QUAD}.
     * Outer ring vertices feather BOTH RGB and alpha to {@code (0, 0, 0, 0)} so shaderpacks never show a cutoff disk.
     */
    private void submitIrisFeatheredDiamondBloom(
            SpiegelCoreRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState,
            float bloomScale
    ) {
        float clampedGlow = Math.clamp(bloomScale, 0.0f, 1.5f);
        if (clampedGlow <= 0.004f) {
            return;
        }
        float fade = 1.0f - Math.clamp(state.shatter01, 0.0f, 1.0f);
        float flash = state.deflectFlash01;
        float coreAlpha = Math.clamp((0.46f + 0.30f * flash) * fade * clampedGlow, 0.0f, 1.0f);
        if (coreAlpha <= 0.01f) {
            return;
        }

        float r = state.exposed01 > 0.5f ? 1.00f : (state.blindspot01 > 0.5f ? 0.45f : 0.74f);
        float g = state.exposed01 > 0.5f ? 0.30f : (state.blindspot01 > 0.5f ? 0.88f : 0.32f);
        float b = state.exposed01 > 0.5f ? 0.62f : 1.00f;
        if (flash > 0.01f) {
            r = Mth.lerp(flash * 0.75f, r, 1.0f);
            g = Mth.lerp(flash * 0.75f, g, 0.92f);
            b = Mth.lerp(flash * 0.75f, b, 1.0f);
        }

        float guard = Math.clamp(fade * 1.4f, 0.0f, 1.0f);
        final float gr = r * guard;
        final float gg = g * guard;
        final float gb = b * guard;
        final float haloInner = (0.58f + state.shatter01 * 0.75f) * state.scale;
        final float haloOuter = (1.92f + state.shatter01 * 0.65f) * state.scale;
        final float haloAlpha = Math.clamp((0.26f + 0.22f * flash) * fade * clampedGlow, 0.0f, 0.85f);

        Vector3f camRight = new Vector3f(1.0f, 0.0f, 0.0f);
        Vector3f camUp = new Vector3f(0.0f, 1.0f, 0.0f);
        if (cameraState != null && cameraState.orientation != null) {
            camRight.rotate(cameraState.orientation);
            camUp.rotate(cameraState.orientation);
        }

        // 1. Feathered camera-aligned sunburst halo ring
        collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD, (pose, vc) -> {
            for (int i = 0; i < HALO_SEGS; i++) {
                float c0 = HALO_COS[i], s0 = HALO_SIN[i];
                float c1 = HALO_COS[i + 1], s1 = HALO_SIN[i + 1];

                float d0x = camRight.x * c0 + camUp.x * s0;
                float d0y = camRight.y * c0 + camUp.y * s0;
                float d0z = camRight.z * c0 + camUp.z * s0;
                float d1x = camRight.x * c1 + camUp.x * s1;
                float d1y = camRight.y * c1 + camUp.y * s1;
                float d1z = camRight.z * c1 + camUp.z * s1;

                emitEmissiveEntityVertex(vc, pose, d0x * haloInner, d0y * haloInner, d0z * haloInner, gr, gg, gb, haloAlpha);
                emitEmissiveEntityVertex(vc, pose, d0x * haloOuter, d0y * haloOuter, d0z * haloOuter, 0.0f, 0.0f, 0.0f, 0.0f);
                emitEmissiveEntityVertex(vc, pose, d1x * haloOuter, d1y * haloOuter, d1z * haloOuter, 0.0f, 0.0f, 0.0f, 0.0f);
                emitEmissiveEntityVertex(vc, pose, d1x * haloInner, d1y * haloInner, d1z * haloInner, gr, gg, gb, haloAlpha);
            }
        });

        // 2. Spinning emissive diamond octahedron seed inside crystal bounds
        float expand = (1.0f + state.shatter01 * 0.65f) * state.scale;
        final float rx = SpiegelVisualMath.CORE_HALF_X * expand;
        final float ry = SpiegelVisualMath.CORE_HALF_Y * expand;
        final float rz = SpiegelVisualMath.CORE_HALF_Z * expand;

        poseStack.pushPose();
        poseStack.rotate(Axis.YP, state.spinRad);
        collector.submitCustomGeometry(poseStack, ZoltraakRenderTypes.IRIS_EMISSIVE_QUAD, (pose, vc) -> {
            emitOctaFace(vc, pose,  0,  ry,  0, -rx, 0,  0,   0, 0,  rz, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0,  ry,  0,   0, 0,  rz,  rx, 0,  0, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0,  ry,  0,  rx, 0,  0,   0, 0, -rz, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0,  ry,  0,   0, 0, -rz, -rx, 0,  0, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0, -ry,  0,   0, 0,  rz, -rx, 0,  0, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0, -ry,  0,  rx, 0,  0,   0, 0,  rz, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0, -ry,  0,   0, 0, -rz,  rx, 0,  0, gr, gg, gb, coreAlpha);
            emitOctaFace(vc, pose,  0, -ry,  0, -rx, 0,  0,   0, 0, -rz, gr, gg, gb, coreAlpha);
        });
        poseStack.popPose();
    }

    private static void emitOctaFace(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float r, float g, float b, float a
    ) {
        emitEmissiveEntityVertex(vc, pose, x0, y0, z0, r, g, b, a);
        emitEmissiveEntityVertex(vc, pose, x1, y1, z1, r, g, b, a);
        emitEmissiveEntityVertex(vc, pose, x2, y2, z2, r, g, b, a);
        emitEmissiveEntityVertex(vc, pose, x2, y2, z2, r, g, b, a);
    }

    private static void emitEmissiveEntityVertex(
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
