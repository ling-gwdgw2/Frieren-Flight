// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Global client-side playback and camera takeover controller for spell camera tracks.
 */
public final class CinematicRigController {

    /** Minimum squared displacement (0.45m^2) before detaching a first-person camera to show the player body and hide held hands. */
    public static final double DETACH_DISTANCE_SQR = 0.2025d;

    private static boolean runtimeEnabled = true;
    private static CameraTrack activeTrack = null;
    private static CameraTrack queuedTrack = null;

    private static float lastWeight = 0.0f;
    private static float lastRollDeg = 0.0f;
    private static float lastFovDeg = 70.0f;
    private static boolean lastFrameDetached = false;

    private CinematicRigController() {}

    public static boolean isEnabled() {
        return runtimeEnabled && ZoltraakCinematicClientConfig.isCutsceneCameraEnabled();
    }

    private static boolean isTrackAllowed(CameraTrack track) {
        return runtimeEnabled && track != null && (track.bypassesCutsceneToggle() || ZoltraakCinematicClientConfig.isCutsceneCameraEnabled());
    }

    public static void setEnabled(boolean value) {
        runtimeEnabled = value;
    }

    public static boolean isPlaying() {
        return activeTrack != null && !activeTrack.isComplete() && isTrackAllowed(activeTrack);
    }

    public static int activePriority() {
        return isPlaying() ? activeTrack.priority() : -1;
    }

    public static boolean isOverShoulderPriority(int priority) {
        return priority == ZoltraakCutscenes.OVER_SHOULDER_PRIORITY
                || priority == ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY;
    }

    /**
     * Returns true when the active cutscene track requires Minecraft's {@code THIRD_PERSON_BACK} camera type.
     * Over-the-shoulder tracks (Single & Barrage) glide directly from first-person eye position using
     * {@code Camera.detached} so they never double-jump through vanilla's 4m third-person offset.
     */
    public static boolean requiresThirdPersonCamera() {
        return isPlaying() && !isOverShoulderPriority(activePriority());
    }

    /**
     * Returns true when the blended camera pose is far enough from the vanilla camera position (or on a
     * full third-person cutscene) that {@code Camera.detached} should be enabled and first-person hands hidden.
     */
    public static boolean shouldDetachCamera(Vec3 baseCamPos, Vec3 blendedCamPos) {
        if (!isPlaying()) {
            return false;
        }
        if (!isOverShoulderPriority(activePriority())) {
            return true;
        }
        if (baseCamPos == null || blendedCamPos == null) {
            return false;
        }
        return blendedCamPos.distanceToSqr(baseCamPos) > DETACH_DISTANCE_SQR;
    }

    public static boolean isCameraDetached() {
        return isPlaying() && lastFrameDetached;
    }

    public static float rigWeight() {
        return isPlaying() ? lastWeight : 0.0f;
    }

    public static float rollDegrees() {
        return isPlaying() ? lastRollDeg * lastWeight : 0.0f;
    }

    public static float blendFov(float vanillaFov) {
        if (!isPlaying() || lastFovDeg <= 1.0f) {
            return vanillaFov;
        }
        return Mth.lerp(lastWeight, vanillaFov, lastFovDeg);
    }

    /**
     * Evaluates the active track's weight and target FOV directly for {@code partialTick} so
     * FOV blending is zero-lag regardless of whether ComputeFov runs before or after Camera#setup.
     */
    public static float blendFov(float vanillaFov, float partialTick) {
        if (!isPlaying()) {
            return vanillaFov;
        }
        float weight = activeTrack.computeWeight(partialTick);
        if (weight <= 0.001f) {
            return vanillaFov;
        }
        CameraTransform target = activeTrack.evaluateTransform(partialTick);
        if (target == null || target.fovDeg() <= 1.0f) {
            return vanillaFov;
        }
        return Mth.lerp(weight, vanillaFov, target.fovDeg());
    }

    /** Submits a new camera track according to priority arbitration rules. */
    public static void submit(CameraTrack track) {
        submitInternal(track, false);
    }

    /** Submits a track, seamlessly refreshing an active track of identical priority without interrupting higher priorities. */
    public static void submitOrReplaceSamePriority(CameraTrack track) {
        submitInternal(track, true);
    }

    /** Resumes an already-active sustained track matching {@code priority} (including mid-release), returning true if handled. */
    public static boolean resumeSustainedIfActive(int priority) {
        if (activeTrack != null && !activeTrack.isComplete()
                && activeTrack.priority() == priority && activeTrack.isSustained()) {
            if (!activeTrack.isHolding()) {
                activeTrack.resumeHold();
            }
            return true;
        }
        return false;
    }

    /** Releases a sustained continuous-channel camera track matching {@code priority} into smooth fade-out. */
    public static void releaseSustained(int priority) {
        if (activeTrack != null && activeTrack.priority() == priority && activeTrack.isSustained()) {
            activeTrack.releaseHold();
        }
        if (queuedTrack != null && queuedTrack.priority() == priority && queuedTrack.isSustained()) {
            queuedTrack = null;
        }
    }

    private static void submitInternal(CameraTrack track, boolean replaceSamePriority) {
        if (!isTrackAllowed(track)) {
            return;
        }
        if (activeTrack != null && !activeTrack.isComplete()) {
            if (track.priority() > activeTrack.priority()) {
                activeTrack = track;
                queuedTrack = null;
                lastWeight = 0.0f;
                lastRollDeg = 0.0f;
                lastFovDeg = 70.0f;
                lastFrameDetached = false;
            } else if (track.priority() == activeTrack.priority()) {
                if (replaceSamePriority) {
                    if (lastWeight > 0.5f) {
                        track.startAlreadyFadedIn();
                    }
                    activeTrack = track;
                }
                return;
            } else if (queuedTrack == null || track.priority() > queuedTrack.priority()) {
                queuedTrack = track;
            }
            return;
        }
        activeTrack = track;
        lastWeight = 0.0f;
        lastRollDeg = 0.0f;
        lastFovDeg = 70.0f;
        lastFrameDetached = false;
    }

    public static void cancelActive() {
        if (activeTrack != null) {
            activeTrack.requestSkip();
        }
    }

    public static void reset() {
        activeTrack = null;
        queuedTrack = null;
        lastWeight = 0.0f;
        lastRollDeg = 0.0f;
        lastFovDeg = 70.0f;
        lastFrameDetached = false;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        advanceTrackState();
    }

    /** Advances active/queued camera tracks by one tick without requiring a live Minecraft instance. */
    public static void advanceTrackState() {
        if (activeTrack != null) {
            activeTrack.advanceTick();
            if (activeTrack.isComplete()) {
                activeTrack = queuedTrack;
                queuedTrack = null;
                lastWeight = 0.0f;
                lastRollDeg = 0.0f;
                lastFovDeg = 70.0f;
                lastFrameDetached = false;
            }
        } else if (queuedTrack != null) {
            activeTrack = queuedTrack;
            queuedTrack = null;
            lastWeight = 0.0f;
            lastRollDeg = 0.0f;
            lastFovDeg = 70.0f;
            lastFrameDetached = false;
            activeTrack.advanceTick();
        } else {
            lastWeight = 0.0f;
            lastRollDeg = 0.0f;
            lastFovDeg = 70.0f;
            lastFrameDetached = false;
        }
    }

    /** Evaluates the current blended, collision-cleared camera transform for this frame, or null when idle. */
    public static CameraTransform evaluateFrame(Vec3 playerCamPos, float playerYaw, float playerPitch, float partialTick) {
        if (activeTrack == null || activeTrack.isComplete() || !isTrackAllowed(activeTrack)) {
            lastWeight = Math.max(0.0f, lastWeight - 0.1f);
            if (lastWeight <= 0.001f) {
                lastWeight = 0.0f;
                lastRollDeg = 0.0f;
            }
            lastFrameDetached = false;
            return null;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset();
            return null;
        }

        float weight = activeTrack.computeWeight(partialTick);
        lastWeight = weight;
        if (weight <= 0.001f) {
            lastRollDeg = 0.0f;
            lastFrameDetached = false;
            return null;
        }

        CameraTransform target = activeTrack.evaluateTransform(partialTick);
        if (target == null) {
            lastWeight = 0.0f;
            lastRollDeg = 0.0f;
            lastFrameDetached = false;
            return null;
        }

        Vec3 safePos = CameraObstacleSolver.solve(mc, target.position(), target.focalPoint(), partialTick);
        target = target.withPosition(safePos);

        lastRollDeg = target.rollDeg();
        lastFovDeg = target.fovDeg();

        CameraTransform base = CameraTransform.fromAngles(playerCamPos, playerYaw, playerPitch, target.fovDeg(), 0.0f);
        CameraTransform blended = base.blendTo(target, weight);
        lastFrameDetached = shouldDetachCamera(playerCamPos, blended.position());
        return blended;
    }
}
