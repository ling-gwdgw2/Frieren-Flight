// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Five-act keyframe camera timeline choreography for the Gargantua black hole spell:
 * Act 0: Incantation Dolly Pull-Back
 * Act 1: Spacetime Rupture (Caster-Relative Angle + Dolly Zoom)
 * Act 2: 288-Degree Eased Accretion Orbit
 * Act 3: High-Altitude Vortex Ascent
 * Act 4: Smooth Handoff Back to Caster
 */
public final class GargantuaCutscenes {

    private GargantuaCutscenes() {}

    /** Plays Act 0 incantation dolly pullback while channeling Gargantua. */
    public static void playIncantation(LivingEntity caster, int castTicks) {
        Vec3 initialTarget = caster.getEyePosition().add(caster.getViewVector(1.0f).scale(64.0));
        CameraRigFrame rig = CameraRigFrame.tracking(caster, pt -> initialTarget);
        CinematicRigController.submit(incantationTrack(rig, castTicks));
    }

    /** Plays Acts 1 through 4 over the spawned Gargantua singularity lifetime (280 ticks). */
    public static void playSingularity(LivingEntity caster, GargantuaEntity singularity) {
        CameraRigFrame rig = CameraRigFrame.tracking(caster, singularity::centre);
        CinematicRigController.submit(singularityTrack(rig, singularity));
    }

    public static CameraTrack incantationTrack(CameraRigFrame rig, int castTicks) {
        return CameraTrack.builder(rig, 10)
                .fadeEnvelope(2, 10)
                .addCutPhase(Math.max(1, castTicks), (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3 eye = r.eye(pt);
                    Vec3 forward = r.flatForward(pt);
                    Vec3 right = r.flatRight(pt);

                    double distance = Mth.lerp((double) ek, 2.4, 5.2);
                    double heightOffset = Mth.lerp((double) ek, 0.45, 0.95);
                    double sideOffset = Mth.lerp((double) ek, 1.25, 1.65);

                    Vec3 camPos = eye.subtract(forward.scale(distance))
                            .add(right.scale(sideOffset))
                            .add(0.0, heightOffset, 0.0);
                    Vec3 focalPoint = eye.add(forward.scale(64.0)).add(0.0, 1.2, 0.0);
                    return CameraTransform.aimAt(camPos, focalPoint, Mth.lerp(ek, 70.0f, 58.0f), Mth.lerp(ek, 0.0f, -2.0f));
                })
                .build();
    }

    public static CameraTrack singularityTrack(CameraRigFrame rig, GargantuaEntity gargantua) {
        // Align Act 1 smoothly with the caster's live viewing azimuth relative to the black hole
        final double startAngle = SpellMath.computeGargantuaCutsceneStartAngle(rig.eye(0.0f), gargantua.centre(0.0f));
        final double orbitTotalAngle = Math.PI * 1.6;
        final double act2EndAngle = startAngle + orbitTotalAngle;
        final double act3OrbitAngle = 0.38;
        final double act3EndAngle = act2EndAngle + act3OrbitAngle;

        return CameraTrack.builder(rig, 20)
                .fadeEnvelope(2, 10)
                // Act 1 (0..60): Spacetime Rupture & Explosive Ease-Out Dolly Zoom
                .addCutPhase(60, (r, pt, k) -> {
                    float ek = SpellMath.easeOutCubic(k);
                    Vec3 center = gargantua.centre(pt);
                    double dist = Mth.lerp((double) ek, 72.0, 104.0);
                    double height = Mth.lerp((double) ek, 10.0, 22.0);
                    Vec3 camPos = center.add(Math.cos(startAngle) * dist, height, Math.sin(startAngle) * dist);
                    float fov = Mth.lerp(ek, 78.0f, 62.0f);
                    float roll = (float) Math.sin(k * Math.PI) * -3.5f;
                    return CameraTransform.aimAt(camPos, center, fov, roll);
                })
                // Act 2 (60..180): Grand Eased Accretion Orbit
                .addBlendedPhase(120, 12, (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3 center = gargantua.centre(pt);
                    double angle = startAngle + (double) ek * orbitTotalAngle;
                    double dist = 104.0 + Math.sin(ek * Math.PI * 2.0) * 8.0;
                    double height = 22.0 + Math.cos(ek * Math.PI * 2.5) * 6.0;
                    Vec3 camPos = center.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
                    float roll = (float) Math.sin(ek * Math.PI * 2.0) * 1.6f;
                    return CameraTransform.aimAt(camPos, center, Mth.lerp(ek, 62.0f, 66.0f), roll);
                })
                // Act 3 (180..240): High-Altitude Vortex Ascent
                .addBlendedPhase(60, 8, (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3 center = gargantua.centre(pt);
                    double dist = Mth.lerp((double) ek, 104.0, 130.0);
                    double height = Mth.lerp((double) ek, 22.0, 36.0);
                    double angle = act2EndAngle + (double) ek * act3OrbitAngle;
                    Vec3 camPos = center.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
                    return CameraTransform.aimAt(camPos, center, Mth.lerp(ek, 66.0f, 72.0f), Mth.lerp(ek, 1.2f, -1.0f));
                })
                // Act 4 (240..280): Seamless Release & Handoff Back to Caster
                .addBlendedPhase(40, 10, (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3 center = gargantua.centre(pt);
                    Vec3 playerEye = r.eye(pt);
                    Vec3 cinematicPos = center.add(Math.cos(act3EndAngle) * 130.0, 36.0, Math.sin(act3EndAngle) * 130.0);
                    Vec3 camPos = cinematicPos.lerp(playerEye, (double) ek * 0.78);
                    return CameraTransform.aimAt(camPos, center, Mth.lerp(ek, 72.0f, 70.0f), 0.0f);
                })
                .build();
    }
}
