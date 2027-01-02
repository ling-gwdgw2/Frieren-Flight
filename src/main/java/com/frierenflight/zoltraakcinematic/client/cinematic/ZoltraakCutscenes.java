// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.logic.MathUtil;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;

/**
 * Pure-Java keyframe timeline choreography builders for Zoltraak, Barrage, Convergent Zoltraak,
 * and 4-phase Great Zoltraak (105 ticks) cutscenes.
 */
public final class ZoltraakCutscenes {

    public static final int CONVERGENT_OVER_SHOULDER_PRIORITY = 7;
    public static final int OVER_SHOULDER_PRIORITY = 8;
    public static final int BARRAGE_OVER_SHOULDER_PRIORITY = 9;

    private static volatile float convergentChargeRatio = 0.0f;

    private ZoltraakCutscenes() {}

    public static void setConvergentChargeRatio(float chargeRatio) {
        convergentChargeRatio = MathUtil.clamp(chargeRatio, 0.0f, 1.0f);
    }

    public static float getConvergentChargeRatio() {
        return convergentChargeRatio;
    }

    public static CameraTrack convergentOverShoulderTrack(CameraRigFrame rig) {
        return CameraTrack.builder(rig, CONVERGENT_OVER_SHOULDER_PRIORITY)
                .fadeEnvelope(5, 7)
                .sustainedHold(true)
                .bypassCutsceneToggle(true)
                .addCutPhase(12, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    float chg = CameraRigFrame.smoothHermite(convergentChargeRatio);
                    Vec3d eye = r.eye(pt);
                    Vec3d lookTarget = r.target(pt);
                    Vec3d toTarget = lookTarget.subtract(eye);
                    Vec3d aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3d right = aimDir.cross(new Vec3d(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3d up = right.cross(aimDir).normalize();
                    double baseBack = MathUtil.lerp(e, -2.15, -2.45);
                    double back = MathUtil.lerp(chg, baseBack, -4.15);
                    double side = MathUtil.lerp(chg, MathUtil.lerp(e, 0.85, 0.96), 1.38);
                    double lift = MathUtil.lerp(chg, MathUtil.lerp(e, 0.36, 0.46), 0.86);
                    Vec3d camPos = eye.add(aimDir.scale(back)).add(right.scale(side)).add(up.scale(lift));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, MathUtil.lerp(chg, -0.35f, -1.15f));
                })
                .build();
    }

    public static CameraTrack barrageOverShoulderTrack(CameraRigFrame rig) {
        return CameraTrack.builder(rig, BARRAGE_OVER_SHOULDER_PRIORITY)
                .fadeEnvelope(6, 7)
                .sustainedHold(true)
                .bypassCutsceneToggle(true)
                .addCutPhase(12, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    Vec3d eye = r.eye(pt);
                    Vec3d lookTarget = r.target(pt);
                    Vec3d toTarget = lookTarget.subtract(eye);
                    Vec3d aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3d right = aimDir.cross(new Vec3d(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3d up = right.cross(aimDir).normalize();
                    double back = MathUtil.lerp(e, -2.95, -3.45);
                    double side = MathUtil.lerp(e, 0.85, 0.95);
                    double lift = MathUtil.lerp(e, 0.50, 0.62);
                    Vec3d camPos = eye.add(aimDir.scale(back)).add(right.scale(side)).add(up.scale(lift));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, 0.0f);
                })
                .build();
    }

    public static CameraTrack overShoulderZoltraakTrack(CameraRigFrame rig, int chargeTicks) {
        int chargeDur = Math.max(8, Math.min(30, chargeTicks));
        return CameraTrack.builder(rig, OVER_SHOULDER_PRIORITY)
                .fadeEnvelope(4, 7)
                .bypassCutsceneToggle(true)
                .addCutPhase(chargeDur, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    Vec3d eye = r.eye(pt);
                    Vec3d lookTarget = r.target(pt);
                    Vec3d toTarget = lookTarget.subtract(eye);
                    Vec3d aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3d right = aimDir.cross(new Vec3d(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3d up = right.cross(aimDir).normalize();
                    double back = MathUtil.lerp(e, -2.05, -2.40);
                    double side = MathUtil.lerp(e, 0.86, 0.96);
                    double lift = MathUtil.lerp(e, 0.34, 0.42);
                    Vec3d camPos = eye.add(aimDir.scale(back)).add(right.scale(side)).add(up.scale(lift));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, MathUtil.lerp(e, 0.0f, -0.55f));
                })
                .addBlendedPhase(20, 3, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    Vec3d eye = r.eye(pt);
                    Vec3d lookTarget = r.target(pt);
                    Vec3d toTarget = lookTarget.subtract(eye);
                    Vec3d aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3d right = aimDir.cross(new Vec3d(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3d up = right.cross(aimDir).normalize();
                    double back = MathUtil.lerp(e, -2.45, -2.72);
                    Vec3d camPos = eye.add(aimDir.scale(back)).add(right.scale(0.96)).add(up.scale(0.42));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, MathUtil.lerp(e, -0.85f, 0.0f));
                })
                .build();
    }

    public static CameraTrack greatZoltraakTrack(CameraRigFrame rig) {
        return CameraTrack.builder(rig, 15)
                .fadeEnvelope(2, 10)
                // Phase 1 (Ticks 0..20): Incantation Over-The-Shoulder
                .addCutPhase(20, (r, pt, k) -> {
                    Vec3d eye = r.eye(pt);
                    Vec3d camPos = r.offsetLocal(eye, pt, MathUtil.lerp(k, -1.8, -1.3), 0.35, MathUtil.lerp(k, 1.1, 0.85));
                    Vec3d lookTarget = r.target(pt).add(0.0, 1.2, 0.0);
                    return CameraTransform.aimAt(camPos, lookTarget, MathUtil.lerp(k, 70.0f, 56.0f), MathUtil.lerp(k, 0.0f, -1.5f));
                })
                // Phase 2 (Ticks 20..48): Instant-Cut Low-Angle Discharge Tracking
                .addCutPhase(28, (r, pt, k) -> {
                    Vec3d feet = r.feet(pt);
                    Vec3d camPos = r.offsetLocal(feet, pt, -2.2, -0.4, -1.2);
                    Vec3d toEnd = r.target(pt).subtract(feet);
                    Vec3d aimDir = toEnd.lengthSqr() > 0.001 ? toEnd.normalize() : r.flatForward(pt);
                    Vec3d lookTarget = feet.add(aimDir.scale(48.0));
                    return CameraTransform.aimAt(camPos, lookTarget, MathUtil.lerp(k, 82.0f, 76.0f), MathUtil.lerp(k, 2.0f, 0.5f));
                })
                // Phase 3 (Ticks 48..85): Orbital Impact & Plasma Plume Panorama
                .addBlendedPhase(37, 8, (r, pt, k) -> {
                    Vec3d impact = r.target(pt);
                    double angle = (double) k * 0.95 + 0.35;
                    double dist = MathUtil.lerp(k, 56.0, 72.0);
                    double height = MathUtil.lerp(k, 18.0, 28.0);
                    Vec3d camPos = impact.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
                    return CameraTransform.aimAt(camPos, impact.add(0.0, 4.5, 0.0), 68.0f, -0.8f);
                })
                // Phase 4 (Ticks 85..105): High-Crane Pullback & Return
                .addBlendedPhase(20, 10, (r, pt, k) -> {
                    Vec3d eye = r.eye(pt);
                    Vec3d camPos = r.offsetLocal(eye, pt, -4.5, MathUtil.lerp(k, 2.5, 0.6), 0.0);
                    return CameraTransform.aimAt(camPos, r.target(pt), MathUtil.lerp(k, 68.0f, 70.0f), 0.0f);
                })
                .build();
    }
}
