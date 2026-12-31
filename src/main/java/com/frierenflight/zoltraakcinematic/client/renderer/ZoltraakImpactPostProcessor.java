// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.AuxPointLight;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.AuxSegLight;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.BeamLightJob;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector.ScreenSpaceSceneBundle;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.util.List;

/**
 * Unified Full-Screen Studio MADHOUSE Post-Processor (Vanilla + ALL Iris/Oculus Shader Packs):
 * 1. Real-Time 3D Dynamic World Terrain Lighting across ALL active Zoltraak Beams, Fern/Corrupted Barrages,
 *    Defense Barriers & 360-Degree Domes, Qual Boss Auras, Qual Sealing Stone Rituals, and Gargantua Incantations
 *    (auto-hands off to external Light Bridge mods when native HDR shader terrain lighting is active)
 * 2. Depth-Aware Volumetric Anime HDR Bloom & Atmospheric Light Wrap (preserves Void Black #050208 cores;
 *    independently toggled via {@link ZoltraakLightBridge#isNativeVolumetricBloomActive()})
 * 3. 2-Frame (~86ms) High-Contrast B&W Sakuga Impact Frame Snap with Radial Speedlines
 * Carries zero GPU overhead when no spell, barrier, boss, sealing ritual, or impact frame is active.
 */
public final class ZoltraakImpactPostProcessor {

    private static final long IMPACT_DURATION_NANOS = 86_000_000L; // ~2.06 anime frames @ 24 fps

    private static TextureTarget sceneCopy;
    private static TextureTarget postTarget;

    private static long activeStartNanos = 0L;
    private static Vec3 activeImpactWorld = Vec3.ZERO;
    private static boolean activeBlack = false;
    private static float activeScale = 1.0f;
    private static boolean activeIsCaster = false;
    private static int activeSeed = 0;

    private static boolean hasCapturedIrisProjection = false;
    private static boolean irisRenderedThisFrame = false;
    private static boolean loggedErrorOnce = false;
    private static final Matrix4f PENDING_IRIS_PROJECTION = new Matrix4f();
    private static float pendingIrisPartial = 0.0f;

    private static final Matrix4f SCRATCH_INV_PROJ = new Matrix4f();
    private static final Matrix4f SCRATCH_VIEW_ROT = new Matrix4f();
    private static final Vector3f SCRATCH_REL_POS = new Vector3f();
    private static final Vector3f SCRATCH_EYE_START = new Vector3f();
    private static final Vector3f SCRATCH_EYE_END = new Vector3f();
    private static final Vector3f SCRATCH_EYE_BLAST = new Vector3f();
    private static final Vector3f SCRATCH_AUX_EYE = new Vector3f();
    private static final Vector3f SCRATCH_AUX_EYE2 = new Vector3f();
    private static final Vector4f SCRATCH_CLIP = new Vector4f();

    private ZoltraakImpactPostProcessor() {}

    /** Triggers a 2-frame (~86ms) B&W Sakuga Impact Frame anchored at {@code impactWorldPos}. */
    public static void trigger(Vec3 impactWorldPos, boolean black, float scale, boolean isCaster) {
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

    public static void clearDeferredIrisPass() {
        hasCapturedIrisProjection = false;
        irisRenderedThisFrame = false;
    }

    private static float currentPhase() {
        if (activeStartNanos == 0L || !ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return -1.0f;
        }
        if (ZoltraakCinematicShaders.zoltraakImpactFrame == null) {
            return -1.0f;
        }
        long elapsed = System.nanoTime() - activeStartNanos;
        if (elapsed < 0L || elapsed >= IMPACT_DURATION_NANOS) {
            activeStartNanos = 0L;
            return -1.0f;
        }
        return (float) elapsed / (float) IMPACT_DURATION_NANOS;
    }

    /**
     * Encodes independent Terrain Light + Volumetric Bloom toggles into {@code LightStyle.w}
     * while preserving 100% backward compatibility with legacy {@code 0.0} / {@code 1.0} shader inputs:
     * <ul>
     *   <li>{@code 1.0}: Terrain ON,  Volumetric ON</li>
     *   <li>{@code 0.0}: Terrain OFF, Volumetric ON</li>
     *   <li>{@code -1.0}: Terrain OFF, Volumetric OFF</li>
     *   <li>{@code 2.0}: Terrain ON,  Volumetric OFF</li>
     * </ul>
     */
    static float encodePostLightFlags(boolean enableTerrainLight, boolean enableVolumetricBloom) {
        if (enableTerrainLight && enableVolumetricBloom) return 1.0f;
        if (!enableTerrainLight && enableVolumetricBloom) return 0.0f;
        if (enableTerrainLight) return 2.0f;
        return -1.0f;
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (ShaderCompatibility.isShadowPass()) {
            return;
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            if (!ShaderCompatibility.useFullDetailPass()) {
                return;
            }
            Matrix4f projection = event.getProjectionMatrix() != null ? event.getProjectionMatrix() : RenderSystem.getProjectionMatrix();
            PENDING_IRIS_PROJECTION.set(projection);
            pendingIrisPartial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            hasCapturedIrisProjection = true;
            return;
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || ZoltraakCinematicShaders.zoltraakImpactFrame == null) {
                return;
            }
            if (ShaderCompatibility.useFullDetailPass() && irisRenderedThisFrame) {
                return;
            }
            Camera camera = event.getCamera() != null ? event.getCamera()
                    : (mc.gameRenderer != null ? mc.gameRenderer.getMainCamera() : null);
            if (camera == null) {
                return;
            }
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float phase = currentPhase();
            boolean isShaderPack = ShaderCompatibility.useFullDetailPass();
            boolean wantTerrain = !ZoltraakLightBridge.isNativeTerrainLightingActive()
                    && ZoltraakCinematicClientConfig.isWorldGlowActive(isShaderPack);
            boolean wantVolumetric = !ZoltraakLightBridge.isNativeVolumetricBloomActive();
            if (phase < 0.0f && !wantTerrain && !wantVolumetric) {
                return;
            }

            ScreenSpaceSceneBundle bundle = (wantTerrain || wantVolumetric)
                    ? ZoltraakClientLightCollector.collectForImpactPost(mc, camera.getPosition(), partial, wantTerrain)
                    : null;
            if (phase < 0.0f && (bundle == null || bundle.isEmpty())) {
                return;
            }
            irisRenderedThisFrame = true;

            Matrix4f projection = event.getProjectionMatrix() != null ? event.getProjectionMatrix() : RenderSystem.getProjectionMatrix();
            Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());
            renderPostPass(mc, projection, view, camera, phase, bundle, wantTerrain, wantVolumetric);
        }
    }

    public static void renderDeferredIrisPass() {
        if (!ShaderCompatibility.useFullDetailPass() || ShaderCompatibility.isShadowPass() || irisRenderedThisFrame) {
            return;
        }
        if (ZoltraakCinematicShaders.zoltraakImpactFrame == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.gameRenderer == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        if (camera == null) {
            return;
        }
        float partial = hasCapturedIrisProjection ? pendingIrisPartial : 0.0f;
        float phase = currentPhase();
        boolean wantTerrain = !ZoltraakLightBridge.isNativeTerrainLightingActive()
                && ZoltraakCinematicClientConfig.isWorldGlowActive(true);
        boolean wantVolumetric = !ZoltraakLightBridge.isNativeVolumetricBloomActive();
        if (phase < 0.0f && !wantTerrain && !wantVolumetric) {
            return;
        }

        ScreenSpaceSceneBundle bundle = (wantTerrain || wantVolumetric)
                ? ZoltraakClientLightCollector.collectForImpactPost(mc, camera.getPosition(), partial, wantTerrain)
                : null;
        if (phase < 0.0f && (bundle == null || bundle.isEmpty())) {
            return;
        }

        Matrix4f projection = hasCapturedIrisProjection
                ? new Matrix4f(PENDING_IRIS_PROJECTION)
                : new Matrix4f(RenderSystem.getProjectionMatrix());
        irisRenderedThisFrame = true;

        Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());
        renderPostPass(mc, projection, view, camera, phase, bundle, wantTerrain, wantVolumetric);
    }

    private static void renderPostPass(Minecraft mc, Matrix4f projection, Matrix4f view, Camera camera,
                                       float phase, ScreenSpaceSceneBundle bundle,
                                       boolean wantTerrain, boolean wantVolumetric) {
        ShaderInstance shader = ZoltraakCinematicShaders.zoltraakImpactFrame;
        if (shader == null || !RenderSystem.isOnRenderThread()) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) {
            return;
        }

        Vec3 camPos = camera.getPosition();
        float impactStrength = 0.0f;
        if (phase >= 0.0f) {
            double dist = camPos.distanceTo(activeImpactWorld);
            double maxDist = 72.0 * activeScale;
            float distFactor = activeIsCaster
                    ? Math.max(0.78f, (float) Math.pow(Mth.clamp(1.0 - dist / (maxDist * 2.0), 0.0, 1.0), 0.65))
                    : (float) Math.pow(Mth.clamp(1.0 - dist / maxDist, 0.0, 1.0), 0.90);
            impactStrength = Mth.clamp(distFactor * ZoltraakCinematicClientConfig.getFlashStrength(), 0.0f, 1.0f);
        }

        boolean isShaderPack = ShaderCompatibility.useFullDetailPass();
        float lightFlags = encodePostLightFlags(wantTerrain, wantVolumetric);
        BeamLightJob job = bundle != null ? bundle.primary() : null;
        boolean hasLightWork = (wantTerrain || wantVolumetric) && bundle != null && !bundle.isEmpty();
        if (impactStrength <= 0.01f && !hasLightWork) {
            return;
        }

        int prevReadFbo = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDrawFbo = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean prevStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
        ShaderInstance prevShader = RenderSystem.getShader();
        float[] curShaderColor = RenderSystem.getShaderColor();
        float prevSr = curShaderColor[0], prevSg = curShaderColor[1], prevSb = curShaderColor[2], prevSa = curShaderColor[3];
        int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int depthCompareSavedTex = -1;
        int depthCompareSavedMode = GL14.GL_NONE;

        try {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            ensureTargets(main.width, main.height);

            if (prevScissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (prevStencil) GL11.glDisable(GL11.GL_STENCIL_TEST);
            RenderSystem.colorMask(true, true, true, true);

            int irisDepthTex = ShaderCompatibility.getShaderDepthTexture();
            int activeDrawFbo = isShaderPack ? main.frameBufferId : ((prevDrawFbo != 0) ? prevDrawFbo : main.frameBufferId);

            int depthSamplerId = (irisDepthTex > 0 && GL11.glIsTexture(irisDepthTex)) ? irisDepthTex : main.getDepthTextureId();
            if ((depthSamplerId <= 0 || !GL11.glIsTexture(depthSamplerId)) && activeDrawFbo > 0) {
                int oldFbo = GL30.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, activeDrawFbo);
                depthSamplerId = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME);
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, oldFbo);
            }

            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            int savedTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (depthSamplerId > 0 && GL11.glIsTexture(depthSamplerId)) {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthSamplerId);
                int cmpMode = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE);
                if (cmpMode != GL14.GL_NONE) {
                    depthCompareSavedTex = depthSamplerId;
                    depthCompareSavedMode = cmpMode;
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL14.GL_NONE);
                }
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, savedTex0);
            }
            GlStateManager._activeTexture(prevActiveTex != 0 ? prevActiveTex : GL13.GL_TEXTURE0);

            // Copy active scene into sceneCopy
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, activeDrawFbo);
            int prevReadBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
            if (activeDrawFbo > 0 && prevReadBuffer != GL30.GL_COLOR_ATTACHMENT0) {
                GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneCopy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(
                    0, 0, main.width, main.height,
                    0, 0, sceneCopy.width, sceneCopy.height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
            );
            if (activeDrawFbo > 0 && prevReadBuffer != GL30.GL_COLOR_ATTACHMENT0) {
                GL11.glReadBuffer(prevReadBuffer);
            }

            SCRATCH_INV_PROJ.set(projection).invert();
            SCRATCH_VIEW_ROT.set(view).setTranslation(0.0f, 0.0f, 0.0f);

            if (job != null) {
                SCRATCH_REL_POS.set(
                        (float) (job.startWorld().x - camPos.x),
                        (float) (job.startWorld().y - camPos.y),
                        (float) (job.startWorld().z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_EYE_START);

                SCRATCH_REL_POS.set(
                        (float) (job.endWorld().x - camPos.x),
                        (float) (job.endWorld().y - camPos.y),
                        (float) (job.endWorld().z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_EYE_END);

                SCRATCH_REL_POS.set(
                        (float) (job.blastWorld().x - camPos.x),
                        (float) (job.blastWorld().y - camPos.y),
                        (float) (job.blastWorld().z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_EYE_BLAST);
            } else {
                SCRATCH_EYE_START.set(0.0f, 0.0f, -10.0f);
                SCRATCH_EYE_END.set(0.0f, 0.0f, -20.0f);
                SCRATCH_EYE_BLAST.set(0.0f, 0.0f, -20.0f);
            }

            // Project 3D impact point into screen UV for radial sakuga speedlines & epicenter burst
            float screenU = 0.5f;
            float screenV = 0.5f;
            float inFrontWeight = 0.0f;
            if (impactStrength > 0.01f) {
                SCRATCH_REL_POS.set(
                        (float) (activeImpactWorld.x - camPos.x),
                        (float) (activeImpactWorld.y - camPos.y),
                        (float) (activeImpactWorld.z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS);
                SCRATCH_CLIP.set(SCRATCH_REL_POS.x, SCRATCH_REL_POS.y, SCRATCH_REL_POS.z, 1.0f);
                projection.transform(SCRATCH_CLIP);
                if (SCRATCH_REL_POS.z < -0.20f && SCRATCH_CLIP.w > 1.0e-4f) {
                    float ndcX = SCRATCH_CLIP.x / SCRATCH_CLIP.w;
                    float ndcY = SCRATCH_CLIP.y / SCRATCH_CLIP.w;
                    screenU = ndcX * 0.5f + 0.5f;
                    screenV = ndcY * 0.5f + 0.5f;
                    float edgeDist = Math.max(Math.abs(ndcX), Math.abs(ndcY));
                    inFrontWeight = Mth.clamp(1.0f - Math.max(0.0f, (edgeDist - 0.95f) / 0.85f), 0.0f, 1.0f);
                }
            }
            float aspect = (float) main.width / Math.max(1.0f, (float) main.height);

            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

            postTarget.bindWrite(true);
            shader.setSampler("SceneSampler", sceneCopy.getColorTextureId());
            shader.setSampler("DepthSampler", depthSamplerId);
            if (ZoltraakCinematicShaders.uImpactInvProj != null) ZoltraakCinematicShaders.uImpactInvProj.set(SCRATCH_INV_PROJ);
            if (ZoltraakCinematicShaders.uImpactBeamStart != null) ZoltraakCinematicShaders.uImpactBeamStart.set(SCRATCH_EYE_START.x, SCRATCH_EYE_START.y, SCRATCH_EYE_START.z, job != null ? job.circlePower() : 0.0f);
            if (ZoltraakCinematicShaders.uImpactBeamEnd != null) ZoltraakCinematicShaders.uImpactBeamEnd.set(SCRATCH_EYE_END.x, SCRATCH_EYE_END.y, SCRATCH_EYE_END.z, job != null ? job.beamPower() : 0.0f);
            if (ZoltraakCinematicShaders.uImpactBlastPoint != null) ZoltraakCinematicShaders.uImpactBlastPoint.set(SCRATCH_EYE_BLAST.x, SCRATCH_EYE_BLAST.y, SCRATCH_EYE_BLAST.z, job != null ? job.impactPower() : 0.0f);
            if (ZoltraakCinematicShaders.uImpactLightStyle != null) ZoltraakCinematicShaders.uImpactLightStyle.set(
                    job != null && job.black() ? 1.0f : 0.0f,
                    job != null ? job.scale() : 1.0f,
                    job != null ? job.bloomScale() : 0.0f,
                    lightFlags
            );
            if (ZoltraakCinematicShaders.uImpactLightTiming != null) ZoltraakCinematicShaders.uImpactLightTiming.set(
                    job != null ? job.impactProgress() : -1.0f,
                    job != null ? job.fpReduce() : 0.0f,
                    job != null ? job.voidCoreRadius() : 0.25f,
                    job != null ? job.distFactor() : 0.0f
            );

            // Upload top 4 auxiliary 3D point lights via cached uniform handles (0 HashMap lookups/frame)
            List<AuxPointLight> auxList = bundle != null ? bundle.auxPoints() : null;
            int auxCount = auxList != null ? Math.min(4, auxList.size()) : 0;
            for (int i = 0; i < 4; i++) {
                com.mojang.blaze3d.shaders.AbstractUniform uPos = ZoltraakCinematicShaders.uImpactAuxPos[i];
                com.mojang.blaze3d.shaders.AbstractUniform uCol = ZoltraakCinematicShaders.uImpactAuxCol[i];
                if (i < auxCount) {
                    AuxPointLight p = auxList.get(i);
                    SCRATCH_REL_POS.set(
                            (float) (p.posWorld().x - camPos.x),
                            (float) (p.posWorld().y - camPos.y),
                            (float) (p.posWorld().z - camPos.z)
                    );
                    SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_AUX_EYE);
                    if (uPos != null) uPos.set(SCRATCH_AUX_EYE.x, SCRATCH_AUX_EYE.y, SCRATCH_AUX_EYE.z, p.radius());
                    if (uCol != null) uCol.set(p.r(), p.g(), p.b(), p.bloomWeight());
                } else {
                    if (uPos != null) uPos.set(0.0f, 0.0f, -10.0f, 0.0f);
                    if (uCol != null) uCol.set(0.0f, 0.0f, 0.0f, 0.0f);
                }
            }

            // Upload top auxiliary 3D capsule segment light via cached uniform handles
            AuxSegLight auxSeg = bundle != null ? bundle.auxSeg() : null;
            if (auxSeg != null) {
                SCRATCH_REL_POS.set(
                        (float) (auxSeg.startWorld().x - camPos.x),
                        (float) (auxSeg.startWorld().y - camPos.y),
                        (float) (auxSeg.startWorld().z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_AUX_EYE);
                SCRATCH_REL_POS.set(
                        (float) (auxSeg.endWorld().x - camPos.x),
                        (float) (auxSeg.endWorld().y - camPos.y),
                        (float) (auxSeg.endWorld().z - camPos.z)
                );
                SCRATCH_VIEW_ROT.transformPosition(SCRATCH_REL_POS, SCRATCH_AUX_EYE2);
                if (ZoltraakCinematicShaders.uImpactAuxSegStart != null) ZoltraakCinematicShaders.uImpactAuxSegStart.set(SCRATCH_AUX_EYE.x, SCRATCH_AUX_EYE.y, SCRATCH_AUX_EYE.z, auxSeg.radius());
                if (ZoltraakCinematicShaders.uImpactAuxSegEnd != null) ZoltraakCinematicShaders.uImpactAuxSegEnd.set(SCRATCH_AUX_EYE2.x, SCRATCH_AUX_EYE2.y, SCRATCH_AUX_EYE2.z, auxSeg.bloomWeight());
                if (ZoltraakCinematicShaders.uImpactAuxSegCol != null) ZoltraakCinematicShaders.uImpactAuxSegCol.set(auxSeg.r(), auxSeg.g(), auxSeg.b(), auxSeg.dark() ? 1.0f : 0.0f);
            } else {
                if (ZoltraakCinematicShaders.uImpactAuxSegStart != null) ZoltraakCinematicShaders.uImpactAuxSegStart.set(0.0f, 0.0f, -10.0f, 0.0f);
                if (ZoltraakCinematicShaders.uImpactAuxSegEnd != null) ZoltraakCinematicShaders.uImpactAuxSegEnd.set(0.0f, 0.0f, -20.0f, 0.0f);
                if (ZoltraakCinematicShaders.uImpactAuxSegCol != null) ZoltraakCinematicShaders.uImpactAuxSegCol.set(0.0f, 0.0f, 0.0f, 0.0f);
            }

            if (ZoltraakCinematicShaders.uImpactScreen != null) ZoltraakCinematicShaders.uImpactScreen.set(screenU, screenV, inFrontWeight, aspect);
            if (ZoltraakCinematicShaders.uImpactParams != null) ZoltraakCinematicShaders.uImpactParams.set(Math.max(0.0f, phase), impactStrength, activeBlack ? 1.0f : 0.0f, (float) activeSeed);

            RenderSystem.setShader(() -> shader);
            GargantuaPostProcessor.drawScreenQuad(-1.0f, -1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 1.0f, 1.0f);

            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, postTarget.frameBufferId);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, activeDrawFbo);
            GlStateManager._glBlitFrameBuffer(
                    0, 0, postTarget.width, postTarget.height,
                    0, 0, main.width, main.height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
            );
        } catch (Throwable t) {
            if (!loggedErrorOnce) {
                loggedErrorOnce = true;
                System.err.println("[ZoltraakCinematic] Zoltraak post-processing error: " + t.getMessage());
            }
        } finally {
            if (depthCompareSavedTex > 0) {
                GlStateManager._activeTexture(GL13.GL_TEXTURE0);
                int prevTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthCompareSavedTex);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, depthCompareSavedMode);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex0);
            }
            GlStateManager._activeTexture(prevActiveTex != 0 ? prevActiveTex : GL13.GL_TEXTURE0);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GlStateManager._viewport(0, 0, main.viewWidth, main.viewHeight);
            if (prevScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (prevStencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
            if (prevDepthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (prevCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(prevDepthMask);
            RenderSystem.setShaderColor(prevSr, prevSg, prevSb, prevSa);
            RenderSystem.setShader(() -> prevShader);
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void ensureTargets(int width, int height) {
        if (postTarget == null || postTarget.width != width || postTarget.height != height) {
            if (postTarget != null) postTarget.destroyBuffers();
            postTarget = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            postTarget.setFilterMode(GL11.GL_LINEAR);
        }
        if (sceneCopy == null || sceneCopy.width != width || sceneCopy.height != height) {
            if (sceneCopy != null) sceneCopy.destroyBuffers();
            sceneCopy = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            sceneCopy.setFilterMode(GL11.GL_LINEAR);
        }
    }

    public static void release() {
        activeStartNanos = 0L;
        hasCapturedIrisProjection = false;
        irisRenderedThisFrame = false;
        loggedErrorOnce = false;
        if (postTarget != null) {
            postTarget.destroyBuffers();
            postTarget = null;
        }
        if (sceneCopy != null) {
            sceneCopy.destroyBuffers();
            sceneCopy = null;
        }
    }
}
