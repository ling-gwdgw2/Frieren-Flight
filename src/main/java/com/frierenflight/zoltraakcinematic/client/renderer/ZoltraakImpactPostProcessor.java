// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.AuxPointLight;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.AuxSegLight;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.BeamLightJob;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.ScreenSpaceSceneBundle;
import com.frierenflight.zoltraakcinematic.client.renderer.bridge.IShaderPackBridge;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.logic.VulkanRenderMath;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Native MC 26.4 Renderpearl (Vulkan 1.2 &amp; OpenGL fallback) unified Studio MADHOUSE post-processor:
 * <ol>
 *   <li>Real-time 3D dynamic world terrain lighting across active Zoltraak beams, barrages, defense barriers,
 *       Qual boss auras, sealing rituals, and Gargantua incantations (consuming {@link ZoltraakLevelRenderState}'s
 *       calibrated {@link ScreenSpaceSceneBundle} into the 352B UBO without double-lighting Gargantua/Explosion).</li>
 *   <li>Depth-aware volumetric anime HDR bloom &amp; atmospheric light wrap preserving Void Black cores.</li>
 *   <li>2-frame (~86ms) high-contrast B&amp;W Sakuga impact frame snap with radial speedlines.</li>
 * </ol>
 * Carries ZERO raw OpenGL or {@code GlStateManager} calls and zero GPU overhead on idle frames.
 */
public final class ZoltraakImpactPostProcessor implements AutoCloseable {

    private static final long IMPACT_DURATION_NANOS = 86_000_000L; // ~2.06 anime frames @ 24 fps
    private static final int RENDER_TARGET_USAGE =
            GpuTexture.USAGE_COPY_DST
                    | GpuTexture.USAGE_COPY_SRC
                    | GpuTexture.USAGE_TEXTURE_BINDING
                    | GpuTexture.USAGE_RENDER_ATTACHMENT;
    private static final int RING_UBO_USAGE = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE;

    private static final ZoltraakImpactPostProcessor INSTANCE = new ZoltraakImpactPostProcessor();

    // Active 2-frame Sakuga B&W impact state
    private long activeStartNanos = 0L;
    private Vec3 activeImpactWorld = Vec3.ZERO;
    private boolean activeBlack = false;
    private float activeScale = 1.0f;
    private boolean activeIsCaster = false;
    private int activeSeed = 0;

    // Allocated Renderpearl resources (all cleanly released on resize/close)
    private GpuSampler linearClampSampler;
    private GpuSampler nearestDepthSampler;
    private MappableRingBuffer impactUbo;

    private int sceneWidth = -1;
    private int sceneHeight = -1;
    private GpuFormat sceneCopyFormat;
    private GpuTexture sceneCopyTex;
    private GpuTextureView sceneCopyView;
    private GpuTexture postTargetTex;
    private GpuTextureView postTargetView;

    private boolean loggedErrorOnce = false;

    // Reusable scratch buffers (zero hot-path allocations)
    private final Matrix4f scratchInvProj = new Matrix4f();
    private final Matrix4f scratchViewRot = new Matrix4f();
    private final Vector3f scratchRelPos = new Vector3f();
    private final Vector3f scratchEyeStart = new Vector3f();
    private final Vector3f scratchEyeEnd = new Vector3f();
    private final Vector3f scratchEyeBlast = new Vector3f();
    private final Vector3f scratchAuxEye = new Vector3f();
    private final Vector3f scratchAuxEye2 = new Vector3f();
    private final Vector4f scratchClip = new Vector4f();
    private final float[] auxPosPacked = new float[VulkanRenderMath.IMPACT_AUX_POINT_LIGHT_SLOTS * 4];
    private final float[] auxColPacked = new float[VulkanRenderMath.IMPACT_AUX_POINT_LIGHT_SLOTS * 4];

    private ZoltraakImpactPostProcessor() {}

    public static ZoltraakImpactPostProcessor getInstance() {
        return INSTANCE;
    }

    /** Triggers a 2-frame (~86ms) B&amp;W Sakuga Impact Frame anchored at {@code impactWorldPos}. */
    public static void trigger(Vec3 impactWorldPos, boolean black, float scale, boolean isCaster) {
        INSTANCE.triggerImpact(impactWorldPos, black, scale, isCaster);
    }

    public static void render(ZoltraakLevelRenderState state, IShaderPackBridge bridge) {
        INSTANCE.renderFrame(state, bridge);
    }

    public static void onWindowResize(int width, int height) {
        INSTANCE.handleResize(width, height);
    }

    public static void onWorldUnload() {
        INSTANCE.handleWorldUnload();
    }

    public static void release() {
        INSTANCE.close();
    }

    static float encodePostLightFlags(boolean enableTerrainLight, boolean enableVolumetricBloom) {
        return VulkanRenderMath.encodeImpactPostLightFlags(enableTerrainLight, enableVolumetricBloom);
    }

    private void triggerImpact(Vec3 impactWorldPos, boolean black, float scale, boolean isCaster) {
        if (impactWorldPos == null || !ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return;
        }
        if (ZoltraakCinematicClientConfig.getFlashStrength() <= 0.01f) {
            return;
        }
        activeStartNanos = System.nanoTime();
        activeImpactWorld = impactWorldPos;
        activeBlack = black;
        activeScale = Math.max(0.5f, scale);
        activeIsCaster = isCaster;
        activeSeed = (activeSeed + 1) & 255;
    }

    private float currentPhase() {
        if (activeStartNanos == 0L || !ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return -1.0f;
        }
        long elapsed = System.nanoTime() - activeStartNanos;
        if (elapsed < 0L || elapsed >= IMPACT_DURATION_NANOS) {
            activeStartNanos = 0L;
            return -1.0f;
        }
        return (float) elapsed / (float) IMPACT_DURATION_NANOS;
    }

    private void renderFrame(ZoltraakLevelRenderState state, IShaderPackBridge bridge) {
        if (state == null || state.isShadowPass() || !RenderSystem.isOnRenderThread()) {
            return;
        }
        if (bridge != null && bridge.isShadowPass()) {
            return;
        }

        Vec3 camPos = state.cameraPos();
        Matrix4fc projection = state.projectionMatrix();
        Matrix4fc viewRot = state.viewRotationMatrix();
        if (camPos == null || projection == null || viewRot == null) {
            return;
        }

        float phase = currentPhase();
        float impactStrength = 0.0f;
        if (phase >= 0.0f) {
            double dist = camPos.distanceTo(activeImpactWorld);
            double maxDist = 72.0 * activeScale;
            float distFactor = activeIsCaster
                    ? Math.max(0.78f, (float) Math.pow(Math.clamp(1.0 - dist / (maxDist * 2.0), 0.0, 1.0), 0.65))
                    : (float) Math.pow(Math.clamp(1.0 - dist / maxDist, 0.0, 1.0), 0.90);
            impactStrength = Math.clamp(distFactor * ZoltraakCinematicClientConfig.getFlashStrength(), 0.0f, 1.0f);
        }

        boolean isShaderPack = state.isShaderPackActive() || (bridge != null && bridge.isShaderPackActive());
        boolean wantTerrain = !ZoltraakLightBridge.isNativeTerrainLightingActive()
                && ZoltraakCinematicClientConfig.isWorldGlowActive(isShaderPack);
        boolean wantVolumetric = !ZoltraakLightBridge.isNativeVolumetricBloomActive();
        float lightFlags = encodePostLightFlags(wantTerrain, wantVolumetric);

        ScreenSpaceSceneBundle bundle = state.impactLightBundle();
        boolean hasLightWork = (wantTerrain || wantVolumetric) && bundle != null && !bundle.isEmpty();
        if (impactStrength <= 0.01f && !hasLightWork) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || mc.gameRenderer == null) {
            return;
        }
        RenderTarget main = mc.gameRenderer.mainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) {
            return;
        }
        GpuTexture mainColorTex = main.getColorTexture();
        GpuTextureView mainColorView = main.getColorTextureView();
        if (mainColorTex == null || mainColorTex.isClosed() || mainColorView == null || mainColorView.isClosed()) {
            return;
        }

        GpuTextureView depthView = bridge != null ? bridge.getSceneDepthTextureView() : null;
        if (depthView == null || depthView.isClosed()) {
            depthView = main.getDepthTextureView();
        }
        if (depthView == null || depthView.isClosed()) {
            return;
        }

        RenderPassLayout ldrLayout = ZoltraakRenderPipelines.LDR_COLOR_ONLY;
        CompiledRenderPipeline pipeline = ZoltraakRenderPipelines.getCompiled(
                ZoltraakRenderPipelines.ZOLTRAAK_IMPACT_FRAME, ldrLayout);
        if (pipeline == null) {
            return;
        }

        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return;
        }

        boolean usedUbo = false;
        try {
            ensureResources(device, main.width, main.height, mainColorTex.getFormat());

            boolean directToMain = (mainColorTex.getFormat() == GpuFormat.RGBA8_UNORM);
            GpuTextureView targetView = directToMain ? mainColorView : postTargetView;
            if (targetView == null || targetView.isClosed()) {
                return;
            }

            scratchInvProj.set(projection).invert();
            scratchViewRot.set(viewRot).setTranslation(0.0f, 0.0f, 0.0f);

            BeamLightJob job = bundle != null ? bundle.primary() : null;
            if (job != null) {
                toEyeSpace(job.startWorld().x, job.startWorld().y, job.startWorld().z, camPos, scratchEyeStart);
                toEyeSpace(job.endWorld().x, job.endWorld().y, job.endWorld().z, camPos, scratchEyeEnd);
                toEyeSpace(job.blastWorld().x, job.blastWorld().y, job.blastWorld().z, camPos, scratchEyeBlast);
            } else {
                scratchEyeStart.set(0.0f, 0.0f, -10.0f);
                scratchEyeEnd.set(0.0f, 0.0f, -20.0f);
                scratchEyeBlast.set(0.0f, 0.0f, -20.0f);
            }

            // Pack up to 4 auxiliary 3D point lights strictly from calibrated ScreenSpaceSceneBundle
            // (excludes Gargantua/Explosion Linear-HDR bridge lights so their dedicated post-processors never double-light)
            packAuxiliaryPointLights(bundle, camPos, wantTerrain || wantVolumetric);

            // Pack top auxiliary 3D capsule segment light strictly from calibrated ScreenSpaceSceneBundle
            float segStartX = 0.0f, segStartY = 0.0f, segStartZ = -10.0f, segRadius = 0.0f;
            float segEndX = 0.0f, segEndY = 0.0f, segEndZ = -20.0f, segBloom = 0.0f;
            float segR = 0.0f, segG = 0.0f, segB = 0.0f, segDark = 0.0f;
            if (wantTerrain || wantVolumetric) {
                AuxSegLight auxSeg = bundle != null ? bundle.auxSeg() : null;
                if (auxSeg != null) {
                    toEyeSpace(auxSeg.startWorld().x, auxSeg.startWorld().y, auxSeg.startWorld().z, camPos, scratchAuxEye);
                    toEyeSpace(auxSeg.endWorld().x, auxSeg.endWorld().y, auxSeg.endWorld().z, camPos, scratchAuxEye2);
                    segStartX = scratchAuxEye.x;
                    segStartY = scratchAuxEye.y;
                    segStartZ = scratchAuxEye.z;
                    segRadius = auxSeg.radius();
                    segEndX = scratchAuxEye2.x;
                    segEndY = scratchAuxEye2.y;
                    segEndZ = scratchAuxEye2.z;
                    segBloom = auxSeg.bloomWeight();
                    segR = auxSeg.r();
                    segG = auxSeg.g();
                    segB = auxSeg.b();
                    segDark = auxSeg.dark() ? 1.0f : 0.0f;
                }
            }

            // Project 3D impact epicenter to screen UV for radial sakuga speedlines
            float screenU = 0.5f;
            float screenV = 0.5f;
            float inFrontWeight = 0.0f;
            if (impactStrength > 0.01f) {
                scratchRelPos.set(
                        (float) (activeImpactWorld.x - camPos.x),
                        (float) (activeImpactWorld.y - camPos.y),
                        (float) (activeImpactWorld.z - camPos.z)
                );
                scratchViewRot.transformPosition(scratchRelPos);
                scratchClip.set(scratchRelPos.x, scratchRelPos.y, scratchRelPos.z, 1.0f);
                projection.transform(scratchClip);
                if (scratchRelPos.z < -0.20f && scratchClip.w > 1.0e-4f) {
                    float ndcX = scratchClip.x / scratchClip.w;
                    float ndcY = scratchClip.y / scratchClip.w;
                    screenU = ndcX * 0.5f + 0.5f;
                    screenV = ndcY * 0.5f + 0.5f;
                    float edgeDist = Math.max(Math.abs(ndcX), Math.abs(ndcY));
                    inFrontWeight = Math.clamp(1.0f - Math.max(0.0f, (edgeDist - 0.95f) / 0.85f), 0.0f, 1.0f);
                }
            }
            float aspect = (float) main.width / Math.max(1.0f, (float) main.height);

            // Pack exact 352-byte std140 ImpactFrameParams UBO (19 fields)
            GpuBuffer uboBuf = impactUbo.currentBuffer();
            try (GpuBufferSlice.MappedView mapped = uboBuf.map(false, true)) {
                Std140Builder builder = Std140Builder.intoBuffer(mapped.data())
                        .putMat4f(scratchInvProj)
                        .putVec4(scratchEyeStart.x, scratchEyeStart.y, scratchEyeStart.z, job != null ? job.circlePower() : 0.0f)
                        .putVec4(scratchEyeEnd.x, scratchEyeEnd.y, scratchEyeEnd.z, job != null ? job.beamPower() : 0.0f)
                        .putVec4(scratchEyeBlast.x, scratchEyeBlast.y, scratchEyeBlast.z, job != null ? job.impactPower() : 0.0f)
                        .putVec4(
                                job != null && job.black() ? 1.0f : 0.0f,
                                job != null ? job.scale() : 1.0f,
                                job != null ? job.bloomScale() : 0.0f,
                                lightFlags
                        )
                        .putVec4(
                                job != null ? job.impactProgress() : -1.0f,
                                job != null ? job.fpReduce() : 0.0f,
                                job != null ? job.voidCoreRadius() : 0.25f,
                                job != null ? job.distFactor() : 0.0f
                        );
                for (int i = 0; i < VulkanRenderMath.IMPACT_AUX_POINT_LIGHT_SLOTS; i++) {
                    int base = i * 4;
                    builder.putVec4(auxPosPacked[base], auxPosPacked[base + 1], auxPosPacked[base + 2], auxPosPacked[base + 3]);
                    builder.putVec4(auxColPacked[base], auxColPacked[base + 1], auxColPacked[base + 2], auxColPacked[base + 3]);
                }
                builder.putVec4(segStartX, segStartY, segStartZ, segRadius)
                        .putVec4(segEndX, segEndY, segEndZ, segBloom)
                        .putVec4(segR, segG, segB, segDark)
                        .putVec4(screenU, screenV, inFrontWeight, aspect)
                        .putVec4(Math.max(0.0f, phase), impactStrength, activeBlack ? 1.0f : 0.0f, (float) activeSeed);
            }
            usedUbo = true;

            CommandEncoder encoder = device.createCommandEncoder();
            encoder.copyTextureToTexture(mainColorTex, sceneCopyTex, 0, 0, 0, 0, 0, main.width, main.height);

            try (RenderPass pass = encoder.createRenderPass(
                    () -> "zoltraak_impact_frame", ldrLayout, targetView, Optional.empty())) {
                pass.setPipeline(pipeline);
                pass.setUniform("ImpactFrameParams", uboBuf);
                pass.setUniform("SceneSampler", sceneCopyView, linearClampSampler);
                pass.setUniform("DepthSampler", depthView, nearestDepthSampler);
                pass.draw(3, 1, 0, 0);
            }

            if (!directToMain && postTargetTex != null && !postTargetTex.isClosed()) {
                encoder.copyTextureToTexture(postTargetTex, mainColorTex, 0, 0, 0, 0, 0, main.width, main.height);
            }
        } catch (Throwable t) {
            if (!loggedErrorOnce) {
                loggedErrorOnce = true;
                System.err.println("[ZoltraakCinematic] Zoltraak Impact Renderpearl post-processing error: " + t.getMessage());
            }
        } finally {
            if (usedUbo && impactUbo != null) {
                impactUbo.rotate();
            }
        }
    }

    private void packAuxiliaryPointLights(ScreenSpaceSceneBundle bundle, Vec3 camPos, boolean lightingEnabled) {
        int slots = VulkanRenderMath.IMPACT_AUX_POINT_LIGHT_SLOTS;
        for (int i = 0; i < slots; i++) {
            int b = i * 4;
            auxPosPacked[b] = 0.0f;
            auxPosPacked[b + 1] = 0.0f;
            auxPosPacked[b + 2] = -10.0f;
            auxPosPacked[b + 3] = 0.0f;
            auxColPacked[b] = 0.0f;
            auxColPacked[b + 1] = 0.0f;
            auxColPacked[b + 2] = 0.0f;
            auxColPacked[b + 3] = 0.0f;
        }
        if (!lightingEnabled || bundle == null) {
            return;
        }

        List<AuxPointLight> auxList = bundle.auxPoints();
        if (auxList == null || auxList.isEmpty()) {
            return;
        }
        int filled = 0;
        int count = Math.min(slots, auxList.size());
        for (int i = 0; i < count; i++) {
            AuxPointLight p = auxList.get(i);
            if (p == null) continue;
            toEyeSpace(p.posWorld().x, p.posWorld().y, p.posWorld().z, camPos, scratchAuxEye);
            int b = filled * 4;
            auxPosPacked[b] = scratchAuxEye.x;
            auxPosPacked[b + 1] = scratchAuxEye.y;
            auxPosPacked[b + 2] = scratchAuxEye.z;
            auxPosPacked[b + 3] = p.radius();
            auxColPacked[b] = p.r();
            auxColPacked[b + 1] = p.g();
            auxColPacked[b + 2] = p.b();
            auxColPacked[b + 3] = p.bloomWeight();
            filled++;
        }
    }

    private void toEyeSpace(double wx, double wy, double wz, Vec3 camPos, Vector3f outEye) {
        scratchRelPos.set(
                (float) (wx - camPos.x),
                (float) (wy - camPos.y),
                (float) (wz - camPos.z)
        );
        scratchViewRot.transformPosition(scratchRelPos, outEye);
    }

    private void ensureResources(GpuDevice device, int width, int height, GpuFormat mainColorFormat) {
        if (linearClampSampler == null || linearClampSampler.isClosed()) {
            linearClampSampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
        }
        if (nearestDepthSampler == null || nearestDepthSampler.isClosed()) {
            nearestDepthSampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        }
        if (impactUbo == null) {
            impactUbo = new MappableRingBuffer(
                    () -> "zoltraak_impact_frame_ubo", RING_UBO_USAGE, VulkanRenderMath.UBO_ZOLTRAAK_IMPACT_FRAME_BYTES);
        }

        GpuFormat desiredFormat = mainColorFormat != null ? mainColorFormat : GpuFormat.RGBA8_UNORM;
        boolean needFallbackPost = (desiredFormat != GpuFormat.RGBA8_UNORM);
        if (sceneCopyTex == null || sceneCopyTex.isClosed()
                || sceneWidth != width || sceneHeight != height
                || sceneCopyFormat != desiredFormat
                || (needFallbackPost && (postTargetTex == null || postTargetTex.isClosed()))) {
            destroySceneTargets();
            sceneWidth = width;
            sceneHeight = height;
            sceneCopyFormat = desiredFormat;
            sceneCopyTex = device.createTexture(
                    () -> "zoltraak_impact_scene_copy", RENDER_TARGET_USAGE, desiredFormat, width, height, 1, 1);
            sceneCopyView = device.createTextureView(sceneCopyTex);
            if (needFallbackPost) {
                postTargetTex = device.createTexture(
                        () -> "zoltraak_impact_post_ldr", RENDER_TARGET_USAGE, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
                postTargetView = device.createTextureView(postTargetTex);
            }
        }
    }

    private void handleResize(int width, int height) {
        if (width != sceneWidth || height != sceneHeight) {
            destroySceneTargets();
        }
    }

    private void handleWorldUnload() {
        activeStartNanos = 0L;
        loggedErrorOnce = false;
    }

    private void destroySceneTargets() {
        if (sceneCopyView != null) {
            if (!sceneCopyView.isClosed()) sceneCopyView.close();
            sceneCopyView = null;
        }
        if (sceneCopyTex != null) {
            if (!sceneCopyTex.isClosed()) sceneCopyTex.close();
            sceneCopyTex = null;
        }
        if (postTargetView != null) {
            if (!postTargetView.isClosed()) postTargetView.close();
            postTargetView = null;
        }
        if (postTargetTex != null) {
            if (!postTargetTex.isClosed()) postTargetTex.close();
            postTargetTex = null;
        }
        sceneWidth = -1;
        sceneHeight = -1;
        sceneCopyFormat = null;
    }

    @Override
    public void close() {
        activeStartNanos = 0L;
        loggedErrorOnce = false;
        destroySceneTargets();
        if (impactUbo != null) {
            impactUbo.close();
            impactUbo = null;
        }
        if (linearClampSampler != null) {
            if (!linearClampSampler.isClosed()) linearClampSampler.close();
            linearClampSampler = null;
        }
        if (nearestDepthSampler != null) {
            if (!nearestDepthSampler.isClosed()) nearestDepthSampler.close();
            nearestDepthSampler = null;
        }
    }
}
