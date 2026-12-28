// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client;

import com.frierenflight.zoltraakcinematic.client.cinematic.CameraTransform;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.renderer.GargantuaShake;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderPass;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Pure NeoForge 1.21.1 client event hooks replacing GameRendererMixin and removing all
 * @Shadow declarations from CameraMixin for maximum compatibility with Bosses'Rise,
 * Iris, Sodium, Vivecraft, FirstPersonModel, Epic Fight, and other camera/render mods.
 */
public final class NeoForgeClientRenderHooks {

    private static boolean reflectionInitialized = false;
    private static boolean loggedReflectionFailure = false;
    private static Field cameraDetachedField;
    private static Method cameraSetPositionMethod;
    private static Method cameraSetRotation3Method;
    private static Method cameraSetRotation2Method;

    // Per-frame base angles & external/recoil shake deltas captured across ComputeCameraAngles
    // so cutscene takeover applies fresh roll, Zoltraak/Explosion shake, and single-pass GargantuaShake cleanly.
    private static float frameBaseYaw = 0.0f;
    private static float frameBasePitch = 0.0f;
    private static float frameBaseRoll = 0.0f;
    private static float frameDeltaYaw = 0.0f;
    private static float frameDeltaPitch = 0.0f;
    private static float frameDeltaRoll = 0.0f;
    private static boolean hasDeferredCutsceneShake = false;

    private NeoForgeClientRenderHooks() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NeoForgeClientRenderHooks::onRenderFramePre);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NeoForgeClientRenderHooks::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NeoForgeClientRenderHooks::onComputeCameraAnglesPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, NeoForgeClientRenderHooks::onComputeCameraAnglesPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, NeoForgeClientRenderHooks::onComputeFov);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NeoForgeClientRenderHooks::onRenderHand);
    }

    private static void onRenderFramePre(RenderFrameEvent.Pre event) {
        ZoltraakRenderPass.begin();
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            // Fires immediately after LevelRenderer.renderLevel (and Iris finalizeLevelRendering)
            // and before GargantuaPostProcessor/ExplosionPostProcessor's NORMAL-priority AFTER_LEVEL hooks.
            ZoltraakRenderPass.finish();
        }
    }

    private static void onComputeCameraAnglesPre(ViewportEvent.ComputeCameraAngles event) {
        frameBaseYaw = event.getYaw();
        frameBasePitch = event.getPitch();
        frameBaseRoll = event.getRoll();
        frameDeltaYaw = 0.0f;
        frameDeltaPitch = 0.0f;
        frameDeltaRoll = 0.0f;
        hasDeferredCutsceneShake = false;
    }

    private static void onComputeCameraAnglesPost(ViewportEvent.ComputeCameraAngles event) {
        if (CinematicRigController.isPlaying()) {
            // Preserve recoil/explosion shake added by ZoltraakCinematicClientEvents & other mods,
            // then reset event angles to clean base values so Camera#setup feeds un-shaken player angles
            // into CinematicRigController.evaluateFrame (preventing double-applied shake during fades).
            frameDeltaYaw = event.getYaw() - frameBaseYaw;
            frameDeltaPitch = event.getPitch() - frameBasePitch;
            frameDeltaRoll = event.getRoll() - frameBaseRoll;
            hasDeferredCutsceneShake = true;
            event.setYaw(frameBaseYaw);
            event.setPitch(frameBasePitch);
            event.setRoll(frameBaseRoll);
            return;
        }

        // Non-cutscene path: apply GargantuaShake strictly once here.
        float partial = (float) event.getPartialTick();
        float shake = GargantuaShake.currentShake(partial);
        if (shake > 0.001f) {
            float t = (float) (System.nanoTime() % 100000000000L) / 1.0E9f;
            float yaw   = (float) (Math.sin(t * 37.0) * 0.6 + Math.sin(t * 61.0) * 0.4) * 2.6f * shake;
            float pitch = (float) (Math.sin(t * 43.0 + 1.3) * 0.6 + Math.sin(t * 71.0) * 0.4) * 2.2f * shake;
            float roll  = (float) Math.sin(t * 29.0 + 0.7) * 3.0f * shake;

            event.setRoll(event.getRoll() + roll);
            event.setPitch(event.getPitch() + pitch);
            event.setYaw(event.getYaw() + yaw);
        }
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && CinematicRigController.isPlaying()) {
            event.setFOV(CinematicRigController.blendFov((float) event.getFOV(), (float) event.getPartialTick()));
        }
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (CinematicRigController.isPlaying()
                && (CinematicRigController.requiresThirdPersonCamera() || CinematicRigController.isCameraDetached())) {
            event.setCanceled(true);
        }
    }

    /**
     * Applies cutscene camera takeover at the end of Camera.setup without requiring any
     * @Shadow fields or methods on Camera, avoiding visibility/attribute conflicts with
     * Bosses'Rise and other cinematic camera mods.
     */
    public static void applyCutsceneCamera(Camera camera, float partialTick) {
        if (camera == null || (!CinematicRigController.isPlaying() && !hasDeferredCutsceneShake)) {
            return;
        }
        float extYaw = hasDeferredCutsceneShake ? frameDeltaYaw : 0.0f;
        float extPitch = hasDeferredCutsceneShake ? frameDeltaPitch : 0.0f;
        float extRoll = hasDeferredCutsceneShake ? frameDeltaRoll : 0.0f;
        float baseRoll = hasDeferredCutsceneShake ? frameBaseRoll : 0.0f;
        hasDeferredCutsceneShake = false;
        frameDeltaYaw = 0.0f;
        frameDeltaPitch = 0.0f;
        frameDeltaRoll = 0.0f;

        CameraTransform pose = CinematicRigController.isPlaying()
                ? CinematicRigController.evaluateFrame(camera.getPosition(), camera.getYRot(), camera.getXRot(), partialTick)
                : null;

        initCameraReflection();
        try {
            if (pose != null) {
                if (cameraDetachedField != null && CinematicRigController.isCameraDetached()) {
                    cameraDetachedField.setBoolean(camera, true);
                }
                // Move camera to cutscene pose BEFORE evaluating GargantuaShake so distance attenuation
                // uses the orbiting cutscene camera position (matching ForgeClientRenderHooks).
                if (cameraSetPositionMethod != null) {
                    cameraSetPositionMethod.invoke(camera, pose.position());
                }
            }

            float shakeYaw = 0.0f;
            float shakePitch = 0.0f;
            float shakeRoll = 0.0f;
            float shake = GargantuaShake.currentShake(partialTick);
            if (shake > 0.001f) {
                float t = (float) (System.nanoTime() % 100000000000L) / 1.0E9f;
                shakeYaw   = (float) (Math.sin(t * 37.0) * 0.6 + Math.sin(t * 61.0) * 0.4) * 2.6f * shake;
                shakePitch = (float) (Math.sin(t * 43.0 + 1.3) * 0.6 + Math.sin(t * 71.0) * 0.4) * 2.2f * shake;
                shakeRoll  = (float) Math.sin(t * 29.0 + 0.7) * 3.0f * shake;
            }

            if (pose != null) {
                // Read fresh cinematic roll AFTER evaluateFrame updates lastWeight/lastRollDeg,
                // using clean baseRoll instead of camera.getRoll() (which F5 mirrored view negates or sleep zeroes).
                float yaw = pose.yawDeg() + extYaw + shakeYaw;
                float pitch = pose.pitchDeg() + extPitch + shakePitch;
                float roll = baseRoll + extRoll + CinematicRigController.rollDegrees() + shakeRoll;

                if (cameraSetRotation3Method != null) {
                    cameraSetRotation3Method.invoke(camera, yaw, pitch, roll);
                } else if (cameraSetRotation2Method != null) {
                    cameraSetRotation2Method.invoke(camera, yaw, pitch);
                }
            } else if (Math.abs(extYaw + shakeYaw) > 0.001f
                    || Math.abs(extPitch + shakePitch) > 0.001f
                    || Math.abs(extRoll + shakeRoll) > 0.001f) {
                float yaw = camera.getYRot() + extYaw + shakeYaw;
                float pitch = camera.getXRot() + extPitch + shakePitch;
                float roll = camera.getRoll() + extRoll + shakeRoll;
                if (cameraSetRotation3Method != null) {
                    cameraSetRotation3Method.invoke(camera, yaw, pitch, roll);
                } else if (cameraSetRotation2Method != null) {
                    cameraSetRotation2Method.invoke(camera, yaw, pitch);
                }
            }
        } catch (Throwable t) {
            logReflectionFailureOnce("Failed to apply cutscene camera override via reflection", t);
        }
    }

    private static void initCameraReflection() {
        if (reflectionInitialized) {
            return;
        }
        reflectionInitialized = true;
        cameraDetachedField = findField(Camera.class, "detached");
        cameraSetPositionMethod = findMethod(Camera.class, "setPosition", Vec3.class);
        cameraSetRotation3Method = findMethod(Camera.class, "setRotation", float.class, float.class, float.class);
        cameraSetRotation2Method = findMethod(Camera.class, "setRotation", float.class, float.class);
        if (cameraDetachedField == null
                || cameraSetPositionMethod == null
                || (cameraSetRotation3Method == null && cameraSetRotation2Method == null)) {
            logReflectionFailureOnce(
                    "Cutscene camera reflection missing handle(s): detached=" + (cameraDetachedField != null)
                            + ", setPosition=" + (cameraSetPositionMethod != null)
                            + ", setRotation3=" + (cameraSetRotation3Method != null)
                            + ", setRotation2=" + (cameraSetRotation2Method != null),
                    null
            );
        }
    }

    private static void logReflectionFailureOnce(String detail, Throwable error) {
        if (loggedReflectionFailure) {
            return;
        }
        loggedReflectionFailure = true;
        String suffix = (error != null) ? " (" + error.getClass().getSimpleName() + ": " + error.getMessage() + ")" : "";
        System.err.println("[ZoltraakCinematic] " + detail + suffix);
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            Method m = owner.getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
