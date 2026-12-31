// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Keyframe timeline choreography for Great Zoltraak (4 cinematic phases spanning 105 ticks).
 */
public final class ZoltraakCutscenes {

    public static final int CONVERGENT_OVER_SHOULDER_PRIORITY = 7;
    public static final int OVER_SHOULDER_PRIORITY = 8;
    public static final int BARRAGE_OVER_SHOULDER_PRIORITY = 9;

    private static volatile float convergentChargeRatio = 0.0f;

    private ZoltraakCutscenes() {}

    /**
     * Drives a dynamic sustained OVER_SHOULDER camera glide while holding Right-Click on Convergent Zoltraak
     * (when {@code visuals.firstPersonBeamStyle == "OVER_SHOULDER"}). Smoothly pulls back from
     * {@code -2.45m -> -4.15m} as charge builds across 0..5.0s so the monumental magic circle frames the caster.
     */
    public static void updateConvergentOverShoulder(LivingEntity caster, boolean active, float chargeRatio) {
        convergentChargeRatio = Mth.clamp(chargeRatio, 0.0f, 1.0f);
        boolean useOverShoulder = "OVER_SHOULDER".equals(
                com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getFirstPersonBeamStyle()
        );
        if (!active || !useOverShoulder || caster == null || !caster.isAlive()) {
            CinematicRigController.releaseSustained(CONVERGENT_OVER_SHOULDER_PRIORITY);
            return;
        }
        if (CinematicRigController.resumeSustainedIfActive(CONVERGENT_OVER_SHOULDER_PRIORITY)) {
            return;
        }
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc != null && mc.options != null && !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> caster.isAlive() ? caster.getEyePosition(pt) : Vec3.ZERO,
                pt -> caster.isAlive() ? caster.getPosition(pt) : Vec3.ZERO,
                pt -> {
                    Vec3 look = caster.getViewVector(pt);
                    Vec3 flat = new Vec3(look.x, 0.0, look.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> {
                    Vec3 eye = caster.getEyePosition(pt);
                    Vec3 look = caster.getViewVector(pt);
                    Vec3 safeDir = look.lengthSqr() > 1.0E-4 ? look.normalize() : new Vec3(0.0, 0.0, 1.0);
                    return eye.add(safeDir.scale(48.0));
                }
        );
        CinematicRigController.submitOrReplaceSamePriority(convergentOverShoulderTrack(rig));
    }

    public static CameraTrack convergentOverShoulderTrack(CameraRigFrame rig) {
        return CameraTrack.builder(rig, CONVERGENT_OVER_SHOULDER_PRIORITY)
                .fadeEnvelope(5, 7)
                .sustainedHold(true)
                .bypassCutsceneToggle(true)
                .addCutPhase(12, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    float chg = CameraRigFrame.smoothHermite(convergentChargeRatio);
                    Vec3 eye = r.eye(pt);
                    Vec3 lookTarget = r.target(pt);
                    Vec3 toTarget = lookTarget.subtract(eye);
                    Vec3 aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3 right = aimDir.cross(new Vec3(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3 up = right.cross(aimDir).normalize();
                    double baseBack = Mth.lerp(e, -2.15, -2.45);
                    double back = Mth.lerp(chg, baseBack, -4.15);
                    double side = Mth.lerp(chg, Mth.lerp(e, 0.85, 0.96), 1.38);
                    double lift = Mth.lerp(chg, Mth.lerp(e, 0.36, 0.46), 0.86);
                    Vec3 camPos = eye.add(aimDir.scale(back)).add(right.scale(side)).add(up.scale(lift));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, Mth.lerp(chg, -0.35f, -1.15f));
                })
                .build();
    }

    /**
     * Drives the smooth continuous-channel OVER_SHOULDER camera glide for Rapid/Corrupted Barrage.
     * Glides smoothly from 1st-person eye to right-shoulder framing via {@code Camera.detached} (zero F5 jump),
     * holds cleanly while channeling, glides back on release, and leaves existing F5 cameras untouched.
     */
    public static void updateBarrageOverShoulder(LivingEntity caster, boolean casting) {
        if (!casting || caster == null || !caster.isAlive()) {
            CinematicRigController.releaseSustained(BARRAGE_OVER_SHOULDER_PRIORITY);
            return;
        }
        if (CinematicRigController.resumeSustainedIfActive(BARRAGE_OVER_SHOULDER_PRIORITY)) {
            return;
        }
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc != null && mc.options != null && !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> caster.isAlive() ? caster.getEyePosition(pt) : Vec3.ZERO,
                pt -> caster.isAlive() ? caster.getPosition(pt) : Vec3.ZERO,
                pt -> {
                    Vec3 look = caster.getViewVector(pt);
                    Vec3 flat = new Vec3(look.x, 0.0, look.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> {
                    Vec3 eye = caster.getEyePosition(pt);
                    Vec3 look = caster.getViewVector(pt);
                    Vec3 safeDir = look.lengthSqr() > 1.0E-4 ? look.normalize() : new Vec3(0.0, 0.0, 1.0);
                    return eye.add(safeDir.scale(42.0));
                }
        );
        CinematicRigController.submitOrReplaceSamePriority(barrageOverShoulderTrack(rig));
    }

    /**
     * Continuous sustained over-the-shoulder track for Rapid/Corrupted Barrage:
     * glides from 1st-person eye to (-3.45 back, +0.95 right, +0.62 up) over 6 ticks, holds steadily
     * framing the Halo Arc of Pop-In Mini Sigils while preserving player FOV, and glides back over 7 ticks on release.
     */
    public static CameraTrack barrageOverShoulderTrack(CameraRigFrame rig) {
        return CameraTrack.builder(rig, BARRAGE_OVER_SHOULDER_PRIORITY)
                .fadeEnvelope(6, 7)
                .sustainedHold(true)
                .bypassCutsceneToggle(true)
                .addCutPhase(12, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    Vec3 eye = r.eye(pt);
                    Vec3 lookTarget = r.target(pt);
                    Vec3 toTarget = lookTarget.subtract(eye);
                    Vec3 aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3 right = aimDir.cross(new Vec3(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3 up = right.cross(aimDir).normalize();
                    double back = Mth.lerp(e, -2.95, -3.45);
                    double side = Mth.lerp(e, 0.85, 0.95);
                    double lift = Mth.lerp(e, 0.50, 0.62);
                    Vec3 camPos = eye.add(aimDir.scale(back)).add(right.scale(side)).add(up.scale(lift));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, 0.0f);
                })
                .build();
    }

    /** Builds and submits a snappy over-the-shoulder pullback for Standard/Corrupted Zoltraak when OVER_SHOULDER mode is chosen. */
    public static void playSingleOverShoulder(LivingEntity caster, ZoltraakCinematicBeamEntity beam) {
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> caster != null && caster.isAlive() ? caster.getEyePosition(pt) : beam.visualOrigin(pt),
                pt -> caster != null && caster.isAlive() ? caster.getPosition(pt) : beam.visualOrigin(pt).subtract(0.0, 1.62, 0.0),
                pt -> {
                    Vec3 dir = beam.visualDirection(pt);
                    Vec3 flat = new Vec3(dir.x, 0.0, dir.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> {
                    Vec3 eye = caster != null && caster.isAlive() ? caster.getEyePosition(pt) : beam.visualOrigin(pt);
                    Vec3 dir = beam.visualDirection(pt);
                    Vec3 safeDir = dir.lengthSqr() > 1.0E-4 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
                    return eye.add(safeDir.scale(42.0));
                }
        );
        CinematicRigController.submitOrReplaceSamePriority(overShoulderZoltraakTrack(rig, beam.chargeTicks()));
    }

    /**
     * Smoothly pulls the camera behind the caster's right shoulder during charge + discharge so the player
     * sees their full character model, held staff, monumental magic circle, and full-scale 3D beam at all pitch angles,
     * preserving the player's own FOV setting ({@code fovDeg = 0.0f}).
     */
    public static CameraTrack overShoulderZoltraakTrack(CameraRigFrame rig, int chargeTicks) {
        int chargeDur = Math.max(8, Math.min(30, chargeTicks));
        return CameraTrack.builder(rig, OVER_SHOULDER_PRIORITY)
                .fadeEnvelope(4, 7)
                .bypassCutsceneToggle(true)
                // Phase 1: Smooth over-the-shoulder framing following live aim during charge-up
                .addCutPhase(chargeDur, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    Vec3 eye = r.eye(pt);
                    Vec3 lookTarget = r.target(pt);
                    Vec3 toTarget = lookTarget.subtract(eye);
                    Vec3 aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3 right = aimDir.cross(new Vec3(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3 up = right.cross(aimDir).normalize();
                    double back = Mth.lerp(e, -2.05, -2.40);
                    double side = Mth.lerp(e, 0.86, 0.96);
                    double lift = Mth.lerp(e, 0.34, 0.42);
                    Vec3 camPos = eye.add(aimDir.scale(back)).add(right.scale(side)).add(up.scale(lift));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, Mth.lerp(e, 0.0f, -0.55f));
                })
                // Phase 2: Subtle discharge recoil pullback holding the full beam silhouette, then gliding back to 1st-person
                .addBlendedPhase(20, 3, (r, pt, k) -> {
                    float e = CameraRigFrame.smoothHermite(k);
                    Vec3 eye = r.eye(pt);
                    Vec3 lookTarget = r.target(pt);
                    Vec3 toTarget = lookTarget.subtract(eye);
                    Vec3 aimDir = toTarget.lengthSqr() > 1.0E-4 ? toTarget.normalize() : r.flatForward(pt);
                    Vec3 right = aimDir.cross(new Vec3(0.0, 1.0, 0.0));
                    right = right.lengthSqr() < 0.01 ? r.flatRight(pt) : right.normalize();
                    Vec3 up = right.cross(aimDir).normalize();
                    double back = Mth.lerp(e, -2.45, -2.72);
                    Vec3 camPos = eye.add(aimDir.scale(back)).add(right.scale(0.96)).add(up.scale(0.42));
                    return CameraTransform.aimAt(camPos, lookTarget, 0.0f, Mth.lerp(e, -0.85f, 0.0f));
                })
                .build();
    }

    /** Builds and submits the 4-phase Great Zoltraak camera sequence to {@link CinematicRigController}. */
    public static void playGreatZoltraak(LivingEntity caster, ZoltraakCinematicBeamEntity beam) {
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> caster != null ? caster.getEyePosition(pt) : beam.visualOrigin(pt).add(0.0, 1.62, 0.0),
                pt -> caster != null ? caster.getPosition(pt) : beam.visualOrigin(pt),
                pt -> {
                    Vec3 dir = beam.visualDirection(pt);
                    Vec3 flat = new Vec3(dir.x, 0.0, dir.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> {
                    double reach = beam.impact() ? (double) beam.getImpactDist() : beam.length();
                    return beam.visualOrigin(pt).add(beam.visualDirection(pt).scale(reach));
                }
        );
        CinematicRigController.submit(greatZoltraakTrack(rig));
    }

    public static CameraTrack greatZoltraakTrack(CameraRigFrame rig) {
        return CameraTrack.builder(rig, 15)
                .fadeEnvelope(2, 10)
                // Phase 1 (Ticks 0..20): Incantation Over-The-Shoulder
                .addCutPhase(20, (r, pt, k) -> {
                    Vec3 eye = r.eye(pt);
                    Vec3 camPos = r.offsetLocal(eye, pt, Mth.lerp(k, -1.8, -1.3), 0.35, Mth.lerp(k, 1.1, 0.85));
                    Vec3 lookTarget = r.target(pt).add(0.0, 1.2, 0.0);
                    return CameraTransform.aimAt(camPos, lookTarget, Mth.lerp(k, 70.0f, 56.0f), Mth.lerp(k, 0.0f, -1.5f));
                })
                // Phase 2 (Ticks 20..48): Instant-Cut Low-Angle Discharge Tracking
                .addCutPhase(28, (r, pt, k) -> {
                    Vec3 feet = r.feet(pt);
                    Vec3 camPos = r.offsetLocal(feet, pt, -2.2, -0.4, -1.2);
                    Vec3 toEnd = r.target(pt).subtract(feet);
                    Vec3 aimDir = toEnd.lengthSqr() > 0.001 ? toEnd.normalize() : r.flatForward(pt);
                    Vec3 lookTarget = feet.add(aimDir.scale(48.0));
                    return CameraTransform.aimAt(camPos, lookTarget, Mth.lerp(k, 82.0f, 76.0f), Mth.lerp(k, 2.0f, 0.5f));
                })
                // Phase 3 (Ticks 48..85): Orbital Impact & Plasma Plume Panorama
                .addBlendedPhase(37, 8, (r, pt, k) -> {
                    Vec3 impact = r.target(pt);
                    double angle = (double) k * 0.95 + 0.35;
                    double dist = Mth.lerp(k, 56.0, 72.0);
                    double height = Mth.lerp(k, 18.0, 28.0);
                    Vec3 camPos = impact.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
                    return CameraTransform.aimAt(camPos, impact.add(0.0, 4.5, 0.0), 68.0f, -0.8f);
                })
                // Phase 4 (Ticks 85..105): High-Crane Pullback & Return
                .addBlendedPhase(20, 10, (r, pt, k) -> {
                    Vec3 eye = r.eye(pt);
                    Vec3 camPos = r.offsetLocal(eye, pt, -4.5, Mth.lerp(k, 2.5, 0.6), 0.0);
                    return CameraTransform.aimAt(camPos, r.target(pt), Mth.lerp(k, 68.0f, 70.0f), 0.0f);
                })
                .build();
    }
}
