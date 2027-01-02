// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakLevelRenderState.ExplosionSnapshot;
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

import java.util.Optional;

/**
 * Native MC 26.4 Renderpearl (Vulkan 1.2 &amp; OpenGL fallback) fullscreen anime cinema post-processor
 * for Explosion Magic. Renders dynamic terrain firelight, sweeping ground shockwave illumination,
 * sky eclipse, horizon Mie glow, radial shockwave refraction + CA, god rays, and Nakamura impact frames
 * using ZERO raw OpenGL or {@code GlStateManager} calls.
 */
public final class ExplosionPostProcessor implements AutoCloseable {

    private static final int RENDER_TARGET_USAGE =
            GpuTexture.USAGE_COPY_DST
                    | GpuTexture.USAGE_COPY_SRC
                    | GpuTexture.USAGE_TEXTURE_BINDING
                    | GpuTexture.USAGE_RENDER_ATTACHMENT;
    private static final int RING_UBO_USAGE = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE;

    private static final ExplosionPostProcessor INSTANCE = new ExplosionPostProcessor();

    // Allocated Renderpearl resources (all cleanly released on resize/close)
    private GpuSampler linearClampSampler;
    private GpuSampler nearestDepthSampler;
    private MappableRingBuffer explosionUbo;

    private int sceneWidth = -1;
    private int sceneHeight = -1;
    private GpuFormat sceneCopyFormat;
    private GpuTexture sceneCopyTex;
    private GpuTextureView sceneCopyView;
    private GpuTexture postTargetTex;
    private GpuTextureView postTargetView;

    private boolean loggedErrorOnce = false;

    // Reusable scratch vectors/matrices (zero hot-path allocations)
    private final Matrix4f scratchInvProj = new Matrix4f();
    private final Matrix4f scratchViewRot = new Matrix4f();
    private final Vector3f scratchRelPos = new Vector3f();
    private final Vector3f scratchEyeBlast = new Vector3f();
    private final Vector3f scratchEyeApex = new Vector3f();
    private final Vector4f scratchClip = new Vector4f();

    private ExplosionPostProcessor() {}

    public static ExplosionPostProcessor getInstance() {
        return INSTANCE;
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

    private void renderFrame(ZoltraakLevelRenderState state, IShaderPackBridge bridge) {
        if (state == null || state.isShadowPass() || !RenderSystem.isOnRenderThread()) {
            return;
        }
        if (bridge != null && bridge.isShadowPass()) {
            return;
        }
        ExplosionSnapshot job = state.primaryExplosion();
        if (job == null) {
            return;
        }

        Vec3 camPos = state.cameraPos();
        Matrix4fc projection = state.projectionMatrix();
        Matrix4fc viewRot = state.viewRotationMatrix();
        if (camPos == null || projection == null || viewRot == null) {
            return;
        }

        double dx = job.blastX() - camPos.x;
        double dy = job.blastY() - camPos.y;
        double dz = job.blastZ() - camPos.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double maxDist = Math.max(160.0, job.visualRadius() * 7.5);
        if (dist >= maxDist) {
            return;
        }
        float distFactor = (float) Math.pow(Math.clamp(1.0 - dist / maxDist, 0.0, 1.0), 0.72);

        boolean isShaderPack = state.isShaderPackActive() || (bridge != null && bridge.isShaderPackActive());
        boolean wantWorldGlow = !ZoltraakLightBridge.isNativeTerrainLightingActive()
                && ZoltraakCinematicClientConfig.isWorldGlowActive(isShaderPack);
        boolean impactEnabled = ZoltraakCinematicClientConfig.isScreenFlashEnabled();
        boolean hasShockOrHeat = job.dt() >= 0.0f && job.dt() < 95.0f;
        boolean hasMieGlow = job.dt() >= 0.0f && job.blastProgress() < 0.88f;
        boolean hasEclipseOrTension = job.chargeIntensity() > 0.32f || (job.normTime() >= 0.0f && job.dt() < 12.0f);
        boolean hasImpact = impactEnabled && job.dt() >= 0.0f && job.dt() < 4.5f;
        if (!wantWorldGlow && !hasShockOrHeat && !hasMieGlow && !hasEclipseOrTension && !hasImpact) {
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
                ZoltraakRenderPipelines.EXPLOSION_POST, ldrLayout);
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

            scratchRelPos.set((float) dx, (float) dy, (float) dz);
            scratchViewRot.transformPosition(scratchRelPos, scratchEyeBlast);

            scratchRelPos.set(
                    (float) (job.skyApexX() - camPos.x),
                    (float) (job.skyApexY() - camPos.y),
                    (float) (job.skyApexZ() - camPos.z)
            );
            scratchViewRot.transformPosition(scratchRelPos, scratchEyeApex);

            // Project elevated blast core to 2D screen UV for god rays & radial impact rays
            scratchRelPos.set(
                    (float) dx,
                    (float) (dy + job.visualRadius() * 0.38),
                    (float) dz
            );
            scratchViewRot.transformPosition(scratchRelPos);
            scratchClip.set(scratchRelPos.x, scratchRelPos.y, scratchRelPos.z, 1.0f);
            projection.transform(scratchClip);

            float screenU = 0.5f;
            float screenV = 0.5f;
            float inFrontWeight = 0.0f;
            if (scratchRelPos.z < -0.25f && scratchClip.w > 1.0e-4f) {
                float ndcX = scratchClip.x / scratchClip.w;
                float ndcY = scratchClip.y / scratchClip.w;
                screenU = ndcX * 0.5f + 0.5f;
                screenV = ndcY * 0.5f + 0.5f;
                float edgeDist = Math.max(Math.abs(ndcX), Math.abs(ndcY));
                inFrontWeight = Math.clamp(1.0f - Math.max(0.0f, (edgeDist - 0.95f) / 0.85f), 0.0f, 1.0f);
            }

            float bloomScale = ZoltraakCinematicClientConfig.getExplosionGlow();
            float flashStrength = impactEnabled ? ZoltraakCinematicClientConfig.getFlashStrength() : 0.0f;
            float worldGlowFlag = wantWorldGlow ? 1.0f : 0.0f;
            float caFlag = ZoltraakCinematicClientConfig.isColorFringeEnabled() ? 1.0f : 0.0f;
            float impactFlag = impactEnabled ? 1.0f : 0.0f;

            GpuBuffer uboBuf = explosionUbo.currentBuffer();
            try (GpuBufferSlice.MappedView mapped = uboBuf.map(false, true)) {
                Std140Builder.intoBuffer(mapped.data())
                        .putMat4f(scratchInvProj)
                        .putVec4(scratchEyeBlast.x, scratchEyeBlast.y, scratchEyeBlast.z, job.visualRadius())
                        .putVec4(scratchEyeApex.x, scratchEyeApex.y, scratchEyeApex.z, job.chargeIntensity())
                        .putVec4(job.normTime(), job.dt(), job.blastProgress(), bloomScale)
                        .putVec4(screenU, screenV, inFrontWeight, flashStrength)
                        .putVec4(worldGlowFlag, caFlag, impactFlag, distFactor);
            }
            usedUbo = true;

            CommandEncoder encoder = device.createCommandEncoder();
            encoder.copyTextureToTexture(mainColorTex, sceneCopyTex, 0, 0, 0, 0, 0, main.width, main.height);

            try (RenderPass pass = encoder.createRenderPass(
                    () -> "zoltraak_explosion_post", ldrLayout, targetView, Optional.empty())) {
                pass.setPipeline(pipeline);
                pass.setUniform("ExplosionPostParams", uboBuf);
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
                System.err.println("[ZoltraakCinematic] Explosion Renderpearl post-processing error: " + t.getMessage());
                t.printStackTrace();
            }
        } finally {
            if (usedUbo && explosionUbo != null) {
                explosionUbo.rotate();
            }
        }
    }

    private void ensureResources(GpuDevice device, int width, int height, GpuFormat mainColorFormat) {
        if (linearClampSampler == null || linearClampSampler.isClosed()) {
            linearClampSampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.LINEAR, 1, java.util.OptionalDouble.empty());
        }
        if (nearestDepthSampler == null || nearestDepthSampler.isClosed()) {
            nearestDepthSampler = device.createSampler(
                    AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.NEAREST, FilterMode.NEAREST, 1, java.util.OptionalDouble.empty());
        }
        if (explosionUbo == null) {
            explosionUbo = new MappableRingBuffer(
                    () -> "zoltraak_explosion_post_ubo", RING_UBO_USAGE, VulkanRenderMath.UBO_EXPLOSION_POST_BYTES);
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
                    () -> "zoltraak_explosion_scene_copy", RENDER_TARGET_USAGE, desiredFormat, width, height, 1, 1);
            sceneCopyView = device.createTextureView(sceneCopyTex);
            if (needFallbackPost) {
                postTargetTex = device.createTexture(
                        () -> "zoltraak_explosion_post_ldr", RENDER_TARGET_USAGE, GpuFormat.RGBA8_UNORM, width, height, 1, 1);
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
        loggedErrorOnce = false;
        destroySceneTargets();
        if (explosionUbo != null) {
            explosionUbo.close();
            explosionUbo = null;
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
