// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.cinematic;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.logic.MathUtil;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * MC 26.4 client cutscene launcher feeding the pure-Java {@link CinematicRigController}:
 * <ul>
 *   <li>Five-act Gargantua black hole camera choreography (Incantation Dolly Pull-Back,
 *       Spacetime Rupture, 288-Degree Eased Accretion Orbit, High-Altitude Vortex Ascent,
 *       and Smooth Handoff Back to Caster).</li>
 *   <li>MC entity adapters launching pure-Java {@link ZoltraakCutscenes} tracks
 *       (Great Zoltraak 4-phase, Single Over-Shoulder, Barrage sustained Over-Shoulder,
 *       and Convergent Zoltraak dynamic Over-Shoulder).</li>
 * </ul>
 */
public final class GargantuaCutscenes {

    private GargantuaCutscenes() {}

    public static Vec3d toVec3d(@Nullable Vec3 v) {
        return v == null ? Vec3d.ZERO : new Vec3d(v.x, v.y, v.z);
    }

    public static CameraRigFrame tracking(@Nullable LivingEntity caster, Function<Float, Vec3> targetSampler) {
        return CameraRigFrame.custom(
                pt -> caster != null && caster.isAlive() ? toVec3d(caster.getEyePosition(pt)) : Vec3d.ZERO,
                pt -> caster != null && caster.isAlive() ? toVec3d(caster.getPosition(pt)) : Vec3d.ZERO,
                pt -> {
                    if (caster == null || !caster.isAlive()) {
                        return new Vec3d(0.0, 0.0, 1.0);
                    }
                    Vec3 look = caster.getViewVector(pt);
                    Vec3d flat = new Vec3d(look.x, 0.0, look.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3d(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> toVec3d(targetSampler.apply(pt))
        );
    }

    /** Plays Act 0 incantation dolly pullback while channeling Gargantua. */
    public static void playIncantation(LivingEntity caster, int castTicks) {
        if (caster == null || !caster.isAlive()) {
            return;
        }
        Vec3 initialTarget = caster.getEyePosition().add(caster.getViewVector(1.0f).scale(64.0));
        CameraRigFrame rig = tracking(caster, pt -> initialTarget);
        CinematicRigController.submit(incantationTrack(rig, castTicks));
    }

    /** Plays Acts 1 through 4 over the spawned Gargantua singularity lifetime (280 ticks). */
    public static void playSingularity(LivingEntity caster, GargantuaEntity singularity) {
        if (caster == null || singularity == null) {
            return;
        }
        CameraRigFrame rig = tracking(caster, singularity::centre);
        CinematicRigController.submit(singularityTrack(rig, singularity));
    }

    public static CameraTrack incantationTrack(CameraRigFrame rig, int castTicks) {
        return CameraTrack.builder(rig, 10)
                .fadeEnvelope(2, 10)
                .addCutPhase(Math.max(1, castTicks), (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3d eye = r.eye(pt);
                    Vec3d forward = r.flatForward(pt);
                    Vec3d right = r.flatRight(pt);

                    double distance = MathUtil.lerp(ek, 2.4, 5.2);
                    double heightOffset = MathUtil.lerp(ek, 0.45, 0.95);
                    double sideOffset = MathUtil.lerp(ek, 1.25, 1.65);

                    Vec3d camPos = eye.subtract(forward.scale(distance))
                            .add(right.scale(sideOffset))
                            .add(0.0, heightOffset, 0.0);
                    Vec3d focalPoint = eye.add(forward.scale(64.0)).add(0.0, 1.2, 0.0);
                    return CameraTransform.aimAt(camPos, focalPoint, MathUtil.lerp(ek, 70.0f, 58.0f), MathUtil.lerp(ek, 0.0f, -2.0f));
                })
                .build();
    }

    public static CameraTrack singularityTrack(CameraRigFrame rig, GargantuaEntity gargantua) {
        final double startAngle = SpellMath.computeGargantuaCutsceneStartAngle(
                rig.eye(0.0f), toVec3d(gargantua.centre(0.0f))
        );
        final double orbitTotalAngle = Math.PI * 1.6;
        final double act2EndAngle = startAngle + orbitTotalAngle;
        final double act3OrbitAngle = 0.38;
        final double act3EndAngle = act2EndAngle + act3OrbitAngle;

        return CameraTrack.builder(rig, 20)
                .fadeEnvelope(2, 10)
                // Act 1 (0..60): Spacetime Rupture & Explosive Ease-Out Dolly Zoom
                .addCutPhase(60, (r, pt, k) -> {
                    float ek = SpellMath.easeOutCubic(k);
                    Vec3d center = toVec3d(gargantua.centre(pt));
                    double dist = MathUtil.lerp(ek, 72.0, 104.0);
                    double height = MathUtil.lerp(ek, 10.0, 22.0);
                    Vec3d camPos = center.add(Math.cos(startAngle) * dist, height, Math.sin(startAngle) * dist);
                    float fov = MathUtil.lerp(ek, 78.0f, 62.0f);
                    float roll = (float) Math.sin(k * Math.PI) * -3.5f;
                    return CameraTransform.aimAt(camPos, center, fov, roll);
                })
                // Act 2 (60..180): Grand Eased Accretion Orbit
                .addBlendedPhase(120, 12, (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3d center = toVec3d(gargantua.centre(pt));
                    double angle = startAngle + (double) ek * orbitTotalAngle;
                    double dist = 104.0 + Math.sin(ek * Math.PI * 2.0) * 8.0;
                    double height = 22.0 + Math.cos(ek * Math.PI * 2.5) * 6.0;
                    Vec3d camPos = center.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
                    float roll = (float) Math.sin(ek * Math.PI * 2.0) * 1.6f;
                    return CameraTransform.aimAt(camPos, center, MathUtil.lerp(ek, 62.0f, 66.0f), roll);
                })
                // Act 3 (180..240): High-Altitude Vortex Ascent
                .addBlendedPhase(60, 8, (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3d center = toVec3d(gargantua.centre(pt));
                    double dist = MathUtil.lerp(ek, 104.0, 130.0);
                    double height = MathUtil.lerp(ek, 22.0, 36.0);
                    double angle = act2EndAngle + (double) ek * act3OrbitAngle;
                    Vec3d camPos = center.add(Math.cos(angle) * dist, height, Math.sin(angle) * dist);
                    return CameraTransform.aimAt(camPos, center, MathUtil.lerp(ek, 66.0f, 72.0f), MathUtil.lerp(ek, 1.2f, -1.0f));
                })
                // Act 4 (240..280): Seamless Release & Handoff Back to Caster
                .addBlendedPhase(40, 10, (r, pt, k) -> {
                    float ek = SpellMath.easeInOutSine(k);
                    Vec3d center = toVec3d(gargantua.centre(pt));
                    Vec3d playerEye = r.eye(pt);
                    Vec3d cinematicPos = center.add(Math.cos(act3EndAngle) * 130.0, 36.0, Math.sin(act3EndAngle) * 130.0);
                    Vec3d camPos = cinematicPos.lerp(playerEye, (double) ek * 0.78);
                    return CameraTransform.aimAt(camPos, center, MathUtil.lerp(ek, 72.0f, 70.0f), 0.0f);
                })
                .build();
    }

    /** Builds and submits the 4-phase Great Zoltraak camera sequence via pure-Java {@link ZoltraakCutscenes}. */
    public static void playGreatZoltraak(@Nullable LivingEntity caster, ZoltraakCinematicBeamEntity beam) {
        if (beam == null) {
            return;
        }
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> caster != null ? toVec3d(caster.getEyePosition(pt)) : toVec3d(beam.visualOrigin(pt)).add(0.0, 1.62, 0.0),
                pt -> caster != null ? toVec3d(caster.getPosition(pt)) : toVec3d(beam.visualOrigin(pt)),
                pt -> {
                    Vec3 dir = beam.visualDirection(pt);
                    Vec3d flat = new Vec3d(dir.x, 0.0, dir.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3d(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> {
                    double reach = beam.impact() ? (double) beam.getImpactDist() : beam.length();
                    return toVec3d(beam.visualOrigin(pt).add(beam.visualDirection(pt).scale(reach)));
                }
        );
        CinematicRigController.submit(ZoltraakCutscenes.greatZoltraakTrack(rig));
    }

    /** Builds and submits the over-shoulder pullback for Standard/Corrupted Zoltraak when OVER_SHOULDER mode is chosen. */
    public static void playSingleOverShoulder(@Nullable LivingEntity caster, ZoltraakCinematicBeamEntity beam) {
        if (beam == null) {
            return;
        }
        CameraRigFrame rig = CameraRigFrame.custom(
                pt -> caster != null && caster.isAlive() ? toVec3d(caster.getEyePosition(pt)) : toVec3d(beam.visualOrigin(pt)),
                pt -> caster != null && caster.isAlive() ? toVec3d(caster.getPosition(pt)) : toVec3d(beam.visualOrigin(pt)).subtract(0.0, 1.62, 0.0),
                pt -> {
                    Vec3 dir = beam.visualDirection(pt);
                    Vec3d flat = new Vec3d(dir.x, 0.0, dir.z);
                    return flat.lengthSqr() < 1.0E-4 ? new Vec3d(0.0, 0.0, 1.0) : flat.normalize();
                },
                pt -> {
                    Vec3 eye = caster != null && caster.isAlive() ? caster.getEyePosition(pt) : beam.visualOrigin(pt);
                    Vec3 dir = beam.visualDirection(pt);
                    Vec3 safeDir = dir.lengthSqr() > 1.0E-4 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
                    return toVec3d(eye.add(safeDir.scale(42.0)));
                }
        );
        CinematicRigController.submitOrReplaceSamePriority(
                ZoltraakCutscenes.overShoulderZoltraakTrack(rig, beam.chargeTicks())
        );
    }

    /** Drives smooth continuous-channel OVER_SHOULDER glide during Rapid/Corrupted Barrage. */
    public static void updateBarrageOverShoulder(@Nullable LivingEntity caster, boolean casting) {
        if (!casting || caster == null || !caster.isAlive()) {
            CinematicRigController.releaseSustained(ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY);
            return;
        }
        if (CinematicRigController.resumeSustainedIfActive(ZoltraakCutscenes.BARRAGE_OVER_SHOULDER_PRIORITY)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.options != null && !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        CameraRigFrame rig = tracking(caster, pt -> {
            Vec3 eye = caster.getEyePosition(pt);
            Vec3 look = caster.getViewVector(pt);
            Vec3 safeDir = look.lengthSqr() > 1.0E-4 ? look.normalize() : new Vec3(0.0, 0.0, 1.0);
            return eye.add(safeDir.scale(42.0));
        });
        CinematicRigController.submitOrReplaceSamePriority(ZoltraakCutscenes.barrageOverShoulderTrack(rig));
    }

    /** Drives dynamic sustained OVER_SHOULDER pullback while holding RMB on Convergent Zoltraak. */
    public static void updateConvergentOverShoulder(@Nullable LivingEntity caster, boolean active, float chargeRatio) {
        ZoltraakCutscenes.setConvergentChargeRatio(Math.clamp(chargeRatio, 0.0f, 1.0f));
        boolean useOverShoulder = "OVER_SHOULDER".equals(ZoltraakCinematicClientConfig.getFirstPersonBeamStyle());
        if (!active || !useOverShoulder || caster == null || !caster.isAlive()) {
            CinematicRigController.releaseSustained(ZoltraakCutscenes.CONVERGENT_OVER_SHOULDER_PRIORITY);
            return;
        }
        if (CinematicRigController.resumeSustainedIfActive(ZoltraakCutscenes.CONVERGENT_OVER_SHOULDER_PRIORITY)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.options != null && !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        CameraRigFrame rig = tracking(caster, pt -> {
            Vec3 eye = caster.getEyePosition(pt);
            Vec3 look = caster.getViewVector(pt);
            Vec3 safeDir = look.lengthSqr() > 1.0E-4 ? look.normalize() : new Vec3(0.0, 0.0, 1.0);
            return eye.add(safeDir.scale(48.0));
        });
        CinematicRigController.submitOrReplaceSamePriority(ZoltraakCutscenes.convergentOverShoulderTrack(rig));
    }
}
