// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.client.cinematic.CameraRigFrame;
import com.frierenflight.zoltraakcinematic.client.cinematic.CameraTrack;
import com.frierenflight.zoltraakcinematic.client.cinematic.CameraTransform;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCasterPose;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx;
import com.frierenflight.zoltraakcinematic.client.cinematic.ZoltraakCutscenes;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for CinematicRigController priority/skip state machine,
 * CameraTrack blending/envelopes, CameraTransform shortest-arc interpolation, and CameraRigFrame (M13 lock).
 */
public final class CinematicCameraTest {

    @UnitTest
    public void cameraTransformAimAtAndShortestYawArcBlend() {
        CameraTransform south = CameraTransform.aimAt(Vec3d.ZERO, new Vec3d(0.0, 0.0, 10.0), 70.0f, 0.0f);
        assertNear(0.0f, south.yawDeg(), 1.0e-3f, "+Z look target has yaw 0 deg");
        assertNear(0.0f, south.pitchDeg(), 1.0e-3f, "Level target has pitch 0 deg");

        CameraTransform straightUp = CameraTransform.aimAt(Vec3d.ZERO, new Vec3d(0.0, 10.0, 0.0), 70.0f, 0.0f);
        assertTrue(straightUp.pitchDeg() >= -89.95f && straightUp.pitchDeg() <= -89.0f,
                "Straight-up target clamps pitch near -89.9 deg");

        CameraTransform a = CameraTransform.fromAngles(Vec3d.ZERO, 170.0f, 0.0f, 70.0f, 0.0f);
        CameraTransform b = CameraTransform.fromAngles(new Vec3d(10.0, 0.0, 0.0), -170.0f, 10.0f, 60.0f, -4.0f);
        CameraTransform mid = a.blendTo(b, 0.5f);
        assertNear(5.0, mid.position().x(), 1.0e-5, "Midpoint X position");
        assertNear(65.0f, mid.fovDeg(), 1.0e-4f, "Midpoint FOV");
        assertNear(-2.0f, mid.rollDeg(), 1.0e-4f, "Midpoint roll");
        assertTrue(Math.abs(mid.yawDeg()) > 175.0f, "Shortest yaw arc across +-180 deg must stay near +-180, got " + mid.yawDeg());
    }

    @UnitTest
    public void cameraRigFrameHandlesStraightUpFallbackAndLocalOffsets() {
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> new Vec3d(0.0, 2.0, 0.0),
                pt -> Vec3d.ZERO,
                pt -> new Vec3d(0.0, 1.0, 0.0),
                pt -> new Vec3d(0.0, 2.0, 10.0)
        );
        Vec3d fw = rig.flatForward(0.5f);
        Vec3d rt = rig.flatRight(0.5f);
        assertNear(1.0, fw.length(), 1.0e-5, "Fallback flatForward is unit vector");
        assertNear(1.0, rt.length(), 1.0e-5, "flatRight is unit vector");
        assertNear(0.0, fw.dot(rt), 1.0e-5, "flatForward and flatRight are orthogonal");
        assertNear(0.0f, CameraRigFrame.smoothHermite(-0.5f), 1.0e-5f, "Hermite clamps below 0");
        assertNear(0.5f, CameraRigFrame.smoothHermite(0.5f), 1.0e-5f, "Hermite midpoint is 0.5");
        assertNear(1.0f, CameraRigFrame.smoothHermite(1.5f), 1.0e-5f, "Hermite clamps above 1");
    }

    @UnitTest
    public void cameraTrackCrossfadeAndSkipFadeCompletion() {
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> Vec3d.ZERO, pt -> Vec3d.ZERO, pt -> new Vec3d(0.0, 0.0, 1.0), pt -> new Vec3d(0.0, 0.0, 10.0));
        CameraTrack track = CameraTrack.builder(rig, 10)
                .fadeEnvelope(2, 4)
                .addCutPhase(10, (r, pt, k) -> CameraTransform.fromAngles(new Vec3d(0.0, 0.0, 0.0), 0.0f, 0.0f, 70.0f, 0.0f))
                .addBlendedPhase(10, 4, (r, pt, k) -> CameraTransform.fromAngles(new Vec3d(10.0, 0.0, 0.0), 0.0f, 0.0f, 50.0f, 0.0f))
                .build();

        assertNear(0.0f, track.computeWeight(0.0f), 1.0e-5f, "Weight starts at 0 before fade-in");
        for (int i = 0; i < 12; i++) {
            track.advanceTick();
        }
        CameraTransform blended = track.evaluateTransform(0.0f);
        assertNear(5.0, blended.position().x(), 1.0e-4, "Blended phase midpoint should crossfade cleanly");
        assertNear(60.0f, blended.fovDeg(), 1.0e-4f, "Blended phase midpoint FOV");

        track.requestSkip();
        float wBefore = track.computeWeight(0.0f);
        assertTrue(wBefore > 0.9f, "Initial frozen weight at skip should be near 1.0");
        for (int i = 0; i < 6; i++) {
            assertFalse(track.isComplete(), "Track still fading out on skip tick " + i);
            track.advanceTick();
        }
        assertTrue(track.isComplete(), "Track must complete after 6 skip-fade ticks");
        assertNear(0.0f, track.computeWeight(0.0f), 1.0e-5f, "Completed track weight is 0.0");
    }

    @UnitTest
    public void controllerPriorityPreemptionQueueAndCancel() {
        CinematicRigController.reset();
        CinematicRigController.setEnabled(true);
        try {
            CameraRigFrame rig = CameraRigFrame.custom(
                    pt -> Vec3d.ZERO, pt -> Vec3d.ZERO, pt -> new Vec3d(0.0, 0.0, 1.0), pt -> new Vec3d(0.0, 0.0, 10.0));
            CameraTrack incantation = CameraTrack.builder(rig, 10)
                    .fadeEnvelope(1, 2)
                    .addCutPhase(30, (r, pt, k) -> CameraTransform.fromAngles(Vec3d.ZERO, 0.0f, 0.0f, 70.0f, 0.0f))
                    .build();
            CameraTrack singularity = CameraTrack.builder(rig, 20)
                    .fadeEnvelope(1, 2)
                    .addCutPhase(12, (r, pt, k) -> CameraTransform.fromAngles(Vec3d.ZERO, 0.0f, 0.0f, 65.0f, 0.0f))
                    .build();
            CameraTrack lowFollowUp = CameraTrack.builder(rig, 5)
                    .fadeEnvelope(1, 1)
                    .addCutPhase(4, (r, pt, k) -> CameraTransform.fromAngles(Vec3d.ZERO, 0.0f, 0.0f, 70.0f, 0.0f))
                    .build();

            assertEquals(-1, CinematicRigController.activePriority(), "Idle controller has priority -1");

            CinematicRigController.submit(incantation);
            assertTrue(CinematicRigController.isPlaying(), "Incantation track is active");
            assertEquals(10, CinematicRigController.activePriority(), "Active priority is Act 0 (10)");

            CinematicRigController.submit(singularity);
            assertEquals(20, CinematicRigController.activePriority(), "Singularity (20) preempts incantation (10)");

            CinematicRigController.submit(lowFollowUp);
            assertEquals(20, CinematicRigController.activePriority(), "Lower priority must not preempt active");

            CinematicRigController.cancelActive();
            for (int i = 0; i < 6; i++) {
                CinematicRigController.advanceTrackState();
            }
            assertEquals(5, CinematicRigController.activePriority(), "Queued track (5) activates after active completes");

            for (int i = 0; i < 4; i++) {
                CinematicRigController.advanceTrackState();
            }
            assertFalse(CinematicRigController.isPlaying(), "Controller becomes idle after queued track finishes");
            assertEquals(-1, CinematicRigController.activePriority(), "Idle priority returns to -1");
        } finally {
            CinematicRigController.reset();
        }
    }

    @UnitTest
    public void clientCleanupResetsAreIdempotentAndNullSafe() {
        GargantuaScreenFx.triggerFlash(10, 0.8f);
        GargantuaScreenFx.resetState();
        GargantuaCasterPose.resetState();
        assertNear(0.0f, GargantuaCasterPose.getPoseWeight(null), 1.0e-5f, "Null entity pose weight is 0.0");
    }

    @UnitTest
    public void gargantuaCutsceneStartAngleMatchesCasterViewAzimuth() {
        Vec3d center = new Vec3d(100.0, 80.0, 100.0);
        assertNear(0.0, SpellMath.computeGargantuaCutsceneStartAngle(
                new Vec3d(140.0, 64.0, 100.0), center), 1.0e-5, "+X caster azimuth is 0 rad");
        assertNear(Math.PI * 0.5, SpellMath.computeGargantuaCutsceneStartAngle(
                new Vec3d(100.0, 64.0, 140.0), center), 1.0e-5, "+Z caster azimuth is +PI/2 rad");
        assertNear(-Math.PI * 0.5, SpellMath.computeGargantuaCutsceneStartAngle(
                new Vec3d(100.0, 64.0, 60.0), center), 1.0e-5, "-Z caster azimuth is -PI/2 rad");
        assertNear(0.549, SpellMath.computeGargantuaCutsceneStartAngle(
                center, center), 1.0e-5, "Coincident caster/center uses safe default angle");
        assertNear(0.549, SpellMath.computeGargantuaCutsceneStartAngle(
                null, center), 1.0e-5, "Null caster uses safe default angle");
    }

    @UnitTest
    public void overShoulderTrackPreservesPlayerFovAndRefreshesSamePrioritySafely() {
        CinematicRigController.reset();
        CinematicRigController.setEnabled(true);
        try {
            Vec3d eye = new Vec3d(0.0, 65.62, 0.0);
            CameraRigFrame rig = CameraRigFrame.custom(
                    pt -> eye,
                    pt -> new Vec3d(0.0, 64.0, 0.0),
                    pt -> new Vec3d(0.0, 0.0, 1.0),
                    pt -> eye.add(0.0, 0.0, 42.0)
            );
            CameraTrack track = ZoltraakCutscenes.overShoulderZoltraakTrack(rig, 18);
            assertEquals(ZoltraakCutscenes.OVER_SHOULDER_PRIORITY, track.priority(), "Over-shoulder track uses priority 8");
            assertEquals(38, track.durationTicks(), "Over-shoulder track spans chargeTicks (18) + 20 hold ticks");
            assertTrue(track.bypassesCutsceneToggle(), "Explicit OVER_SHOULDER mode runs independently of Gargantua cutscene toggle");

            CameraTransform pose0 = track.evaluateTransform(0.0f);
            assertTrue(pose0.position().z() < eye.z() - 1.5, "Camera pulls back behind eye along -Z");
            assertTrue(pose0.position().x() < eye.x() - 0.5, "Camera shifts right over right shoulder (-X when facing +Z)");
            assertTrue(pose0.position().y() > eye.y() + 0.1, "Camera lifts slightly above eye");
            assertNear(0.0f, pose0.fovDeg(), 1.0e-5f, "Over-shoulder track uses 0.0f sentinel to preserve player FOV");

            CinematicRigController.submitOrReplaceSamePriority(track);
            assertTrue(CinematicRigController.isPlaying(), "Over-shoulder track plays immediately");
            assertNear(92.0f, CinematicRigController.blendFov(92.0f, 0.5f), 1.0e-4f, "Player custom 92 deg FOV is preserved");

            CameraTrack refresh = ZoltraakCutscenes.overShoulderZoltraakTrack(rig, 12);
            CinematicRigController.submitOrReplaceSamePriority(refresh);
            assertEquals(ZoltraakCutscenes.OVER_SHOULDER_PRIORITY, CinematicRigController.activePriority(), "Refreshed over-shoulder stays active");

            CameraTrack great = ZoltraakCutscenes.greatZoltraakTrack(rig);
            CinematicRigController.submit(great);
            assertEquals(15, CinematicRigController.activePriority(), "Great Zoltraak (15) preempts Over-Shoulder (8)");

            CinematicRigController.submitOrReplaceSamePriority(ZoltraakCutscenes.overShoulderZoltraakTrack(rig, 18));
            assertEquals(15, CinematicRigController.activePriority(), "Over-Shoulder must never interrupt Great Zoltraak");
        } finally {
            CinematicRigController.reset();
        }
    }

    @UnitTest
    public void overShoulderCameraDetachesByDistanceWithoutForcingThirdPerson() {
        CinematicRigController.reset();
        CinematicRigController.setEnabled(true);
        try {
            Vec3d eye = new Vec3d(0.0, 65.62, 0.0);
            CameraRigFrame rig = CameraRigFrame.custom(
                    pt -> eye,
                    pt -> new Vec3d(0.0, 64.0, 0.0),
                    pt -> new Vec3d(0.0, 0.0, 1.0),
                    pt -> eye.add(0.0, 0.0, 42.0)
            );

            assertFalse(CinematicRigController.requiresThirdPersonCamera(), "Idle controller must not force third-person");
            assertFalse(CinematicRigController.shouldDetachCamera(eye, eye.add(0.0, 0.0, -2.0)), "Idle controller must not detach camera");

            CinematicRigController.submitOrReplaceSamePriority(ZoltraakCutscenes.overShoulderZoltraakTrack(rig, 18));
            assertFalse(CinematicRigController.requiresThirdPersonCamera(), "OVER_SHOULDER must NOT force THIRD_PERSON_BACK (prevents 4m snap)");
            assertFalse(CinematicRigController.shouldDetachCamera(eye, eye), "Zero offset stays attached (prevents inside-skull clip)");
            assertFalse(CinematicRigController.shouldDetachCamera(eye, eye.add(0.0, 0.0, -0.35)), "Sub-0.45m fade-in stays attached");
            assertTrue(CinematicRigController.shouldDetachCamera(eye, eye.add(0.0, 0.0, -0.50)), "Past 0.45m detaches cleanly to render player body");
            assertFalse(CinematicRigController.shouldDetachCamera(null, eye), "Null camera positions handled safely");

            CinematicRigController.submit(ZoltraakCutscenes.greatZoltraakTrack(rig));
            assertTrue(CinematicRigController.requiresThirdPersonCamera(), "Great Zoltraak cutscene requires third-person camera");
            assertTrue(CinematicRigController.shouldDetachCamera(eye, eye), "Full orbit cutscene always detaches camera");
        } finally {
            CinematicRigController.reset();
        }
    }

    @UnitTest
    public void barrageSustainedOverShoulderHoldsReleasesResumesAndNeverForcesThirdPerson() {
        CinematicRigController.reset();
        CinematicRigController.setEnabled(true);
        try {
            Vec3d eye = new Vec3d(0.0, 65.62, 0.0);
            CameraRigFrame rig = CameraRigFrame.custom(
                    pt -> eye,
                    pt -> new Vec3d(0.0, 64.0, 0.0),
                    pt -> new Vec3d(0.0, 0.0, 1.0),
                    pt -> eye.add(0.0, 0.0, 42.0)
            );
            CameraTrack track = ZoltraakCutscenes.barrageOverShoulderTrack(rig);
            assertEquals(ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY, track.priority(), "Barrage over-shoulder uses priority 9");
            assertTrue(track.isSustained(), "Barrage track must use sustained hold mode");
            assertTrue(track.isHolding(), "Barrage track starts actively holding");
            assertTrue(track.bypassesCutsceneToggle(), "Barrage over-shoulder runs independently of Gargantua cutscene toggle");

            CameraTransform pose0 = track.evaluateTransform(0.0f);
            assertTrue(pose0.position().z() < eye.z() - 2.5, "Barrage camera glides back behind eye along -Z");
            assertTrue(pose0.position().x() < eye.x() - 0.7, "Barrage camera offsets over right shoulder (-X when facing +Z)");
            assertTrue(pose0.position().y() > eye.y() + 0.4, "Barrage camera lifts cleanly to frame Halo Arc");
            assertNear(0.0f, pose0.fovDeg(), 1.0e-5f, "Barrage over-shoulder preserves player FOV");

            CinematicRigController.submitOrReplaceSamePriority(track);
            assertTrue(CinematicRigController.isPlaying(), "Barrage track starts playing immediately");
            assertFalse(CinematicRigController.requiresThirdPersonCamera(), "Barrage OVER_SHOULDER must NOT force THIRD_PERSON_BACK");
            assertFalse(CinematicRigController.shouldDetachCamera(eye, eye.add(0.0, 0.0, -0.35)), "Sub-0.45m glide stays attached");
            assertTrue(CinematicRigController.shouldDetachCamera(eye, eye.add(0.0, 0.0, -0.50)), "Past 0.45m detaches smoothly");

            for (int i = 0; i < 25; i++) {
                CinematicRigController.advanceTrackState();
            }
            assertTrue(CinematicRigController.isPlaying(), "Sustained Barrage camera stays active across long channels");
            assertTrue(track.isHolding(), "Track remains in hold state until released");
            assertNear(1.0f, track.computeWeight(0.0f), 1.0e-5f, "Held weight stays pinned at 1.0");

            CinematicRigController.releaseSustained(ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY);
            assertFalse(track.isHolding(), "Release exits holding state");
            for (int i = 0; i < 3; i++) {
                CinematicRigController.advanceTrackState();
            }
            float midWeight = track.computeWeight(0.0f);
            assertTrue(midWeight > 0.30f && midWeight < 0.85f, "Mid-release weight fades smoothly: " + midWeight);

            assertTrue(CinematicRigController.resumeSustainedIfActive(ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY),
                    "Re-casting Barrage mid-release resumes active track smoothly");
            assertTrue(track.isHolding(), "Resumed track returns to holding state");
            for (int i = 0; i < 6; i++) {
                CinematicRigController.advanceTrackState();
            }
            assertNear(1.0f, track.computeWeight(0.0f), 1.0e-5f, "Resumed track glides smoothly back to weight 1.0");

            CinematicRigController.releaseSustained(ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY);
            for (int i = 0; i < 7; i++) {
                CinematicRigController.advanceTrackState();
            }
            assertFalse(CinematicRigController.isPlaying(), "Barrage track completes cleanly after 7-tick release glide");
            assertEquals(-1, CinematicRigController.activePriority(), "Idle priority returns to -1");

            CinematicRigController.submitOrReplaceSamePriority(ZoltraakCutscenes.barrageOverShoulderTrack(rig));
            CinematicRigController.submit(ZoltraakCutscenes.greatZoltraakTrack(rig));
            assertEquals(15, CinematicRigController.activePriority(), "Great Zoltraak (15) preempts Barrage (9)");
        } finally {
            CinematicRigController.reset();
        }
    }
}
