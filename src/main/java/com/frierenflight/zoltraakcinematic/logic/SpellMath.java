// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;

import java.util.Locale;
import java.util.Set;

/**
 * Pure, loader-neutral math and progression formulas shared by spells, entities,
 * commands, boss AI, and config UI with zero Minecraft/NeoForge/LWJGL dependencies.
 */
public final class SpellMath {

    public static final int DEFAULT_BEAM_LIFETIME = 46;
    public static final int LARGE_BEAM_LIFETIME = 126;

    /** Exact solid 3D pillar radius of Great Zoltraak ({@code 22.5 * 0.295 = 6.6375m -> 6.65m}). */
    public static final double GREAT_BEAM_PILLAR_HITBOX_RADIUS = 6.65d;

    /** Maximum radius of the narrow point-blank throat between caster eyes and the magic circle plane. */
    public static final double POINT_BLANK_THROAT_MAX_RADIUS = 0.95d;

    /**
     * Immutable result of testing a target AABB against a Zoltraak beam's main capsule and point-blank throat.
     */
    public record BeamAabbHit(
            boolean hit,
            double proj,
            double clampedProj,
            double closestX,
            double closestY,
            double closestZ
    ) {
        public static final BeamAabbHit MISS = new BeamAabbHit(false, 0.0d, 0.0d, 0.0d, 0.0d, 0.0d);
    }

    /**
     * Computes visual-synced piercing beam hitbox radius for non-Convergent modes:
     * {@code LARGE = 6.65m} (solid 3D pillar), {@code SINGLE = 1.41m} ({@code 0.94 * 1.5}),
     * {@code RAPID = 0.94m} ({@code 0.94 * 1.0}).
     */
    public static double computeStandardBeamHitboxRadius(ZoltraakMode mode) {
        if (mode == ZoltraakMode.LARGE) {
            return GREAT_BEAM_PILLAR_HITBOX_RADIUS;
        }
        double scale = mode != null ? (double) mode.scale : 1.5d;
        return ZoltraakChargeMath.BEAM_SHOULDER_RADIUS_PER_SCALE * scale;
    }

    /**
     * Computes how far backward from the magic circle plane ({@code start}) the narrow point-blank throat
     * reaches toward the caster's eyes, keeping a {@code 0.35m} forward margin in front of the eyes and
     * clamping safely to {@code [0.0, 2.25]}.
     */
    public static double computeBeamNearBackReach(double eyeToStartDot) {
        if (!Double.isFinite(eyeToStartDot) || eyeToStartDot <= 0.35d) {
            return 0.0d;
        }
        return Math.min(2.25d, eyeToStartDot - 0.35d);
    }

    /**
     * Pure-Java beam-vs-AABB hit evaluator combining the main beam capsule and narrow point-blank throat.
     */
    public static BeamAabbHit evaluateBeamAabbHit(
            double startX, double startY, double startZ,
            double lookX, double lookY, double lookZ,
            double beamLength,
            double nearBackReach,
            double hitRadius,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ
    ) {
        if (!Double.isFinite(beamLength) || beamLength < 0.0d
                || !Double.isFinite(hitRadius) || hitRadius <= 0.0d) {
            return BeamAabbHit.MISS;
        }
        double cx = 0.5d * (minX + maxX);
        double cy = 0.5d * (minY + maxY);
        double cz = 0.5d * (minZ + maxZ);
        double hx = Math.max(0.0d, 0.5d * (maxX - minX));
        double hy = Math.max(0.0d, 0.5d * (maxY - minY));
        double hz = Math.max(0.0d, 0.5d * (maxZ - minZ));

        double proj = (cx - startX) * lookX + (cy - startY) * lookY + (cz - startZ) * lookZ;
        double boxHalfAlongLook = hx * Math.abs(lookX) + hy * Math.abs(lookY) + hz * Math.abs(lookZ);

        // 1. Main Beam Capsule [0..beamLength] strictly in front of the magic circle plane (z >= 0)
        if (proj + boxHalfAlongLook >= 0.0d && proj - boxHalfAlongLook <= beamLength + hitRadius) {
            double mainProj = MathUtil.clamp(proj, 0.0d, beamLength);
            double ax = startX + lookX * mainProj;
            double ay = startY + lookY * mainProj;
            double az = startZ + lookZ * mainProj;
            if (pointToAabbDistSq(ax, ay, az, minX, minY, minZ, maxX, maxY, maxZ) <= hitRadius * hitRadius) {
                return new BeamAabbHit(true, proj, mainProj, ax, ay, az);
            }
        }

        // 2. Narrow Point-Blank Throat [-nearBackReach..0] bridging caster eyes to the magic circle plane
        double safeBack = Double.isFinite(nearBackReach) ? Math.max(0.0d, nearBackReach) : 0.0d;
        if (safeBack > 0.0d
                && proj + boxHalfAlongLook >= -safeBack
                && proj - boxHalfAlongLook <= 0.0d) {
            double throatRadius = Math.min(hitRadius, POINT_BLANK_THROAT_MAX_RADIUS);
            double throatProj = MathUtil.clamp(proj, -safeBack, 0.0d);
            double ax = startX + lookX * throatProj;
            double ay = startY + lookY * throatProj;
            double az = startZ + lookZ * throatProj;
            if (pointToAabbDistSq(ax, ay, az, minX, minY, minZ, maxX, maxY, maxZ) <= throatRadius * throatRadius) {
                return new BeamAabbHit(true, proj, throatProj, ax, ay, az);
            }
        }

        return BeamAabbHit.MISS;
    }

    private static double pointToAabbDistSq(
            double px, double py, double pz,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ
    ) {
        double dx = px < minX ? (minX - px) : (px > maxX ? (px - maxX) : 0.0d);
        double dy = py < minY ? (minY - py) : (py > maxY ? (py - maxY) : 0.0d);
        double dz = pz < minZ ? (minZ - pz) : (pz > maxZ ? (pz - maxZ) : 0.0d);
        return dx * dx + dy * dy + dz * dz;
    }

    // 24-Circle Wide Celestial Wing Array (3 Concentric Sweeping Arcs: 5 Inner + 9 Mid + 10 Outer)
    // Spans 14.10m wide x 6.30m tall, concave forward sweep Z=+0.45..+1.75m, min 2D rim-to-rim gap >= 0.59m.
    public static final int BARRAGE_CIRCLE_COUNT = 24;
    public static final int BARRAGE_BLOOM_TICKS = 16;
    public static final float BARRAGE_CIRCLE_BLOOM_DURATION = 5.0f;
    public static final int BARRAGE_INITIAL_DELAY = 5;
    public static final float BARRAGE_MINI_SIGIL_LIFE_TICKS = 8.0f;
    public static final float BARRAGE_MINI_SIGIL_SCALE_MULT = 1.0f;
    public static final float BARRAGE_LANCE_LENGTH = 8.5f;
    public static final float BARRAGE_IMPACT_VISUAL_TICKS = 4.0f;
    public static final float BARRAGE_MICRO_IMPACT_DURATION = 4.5f;
    public static final long BARRAGE_AUTO_TARGET_CACHE_TTL_TICKS = 4L;
    public static final double BARRAGE_AUTO_TARGET_CONE_DOT = 0.20d;

    public static final Vec3d[] BARRAGE_CIRCLE_OFFSETS = new Vec3d[] {
            // Arc 1: Inner Sanctuary Halo (5 circles)
            new Vec3d( 2.45,  0.45,  0.75),
            new Vec3d(-2.45,  0.45,  0.75),
            new Vec3d( 1.85,  2.15,  0.35),
            new Vec3d(-1.85,  2.15,  0.35),
            new Vec3d( 0.00,  2.75,  0.60),

            // Arc 2: Mid Celestial Wing Arch (9 circles)
            new Vec3d( 4.70, -0.20,  1.45),
            new Vec3d(-4.70, -0.20,  1.45),
            new Vec3d( 4.45,  1.65,  0.95),
            new Vec3d(-4.45,  1.65,  0.95),
            new Vec3d( 3.55,  3.25,  1.25),
            new Vec3d(-3.55,  3.25,  1.25),
            new Vec3d( 2.00,  4.25,  0.65),
            new Vec3d(-2.00,  4.25,  0.65),
            new Vec3d( 0.00,  4.70,  0.95),

            // Arc 3: Outer Grand Wing Array (10 circles)
            new Vec3d( 7.05, -0.15,  1.95),
            new Vec3d(-7.05, -0.15,  1.95),
            new Vec3d( 6.80,  1.80,  1.40),
            new Vec3d(-6.80,  1.80,  1.40),
            new Vec3d( 5.85,  3.65,  1.75),
            new Vec3d(-5.85,  3.65,  1.75),
            new Vec3d( 4.25,  5.15,  1.15),
            new Vec3d(-4.25,  5.15,  1.15),
            new Vec3d( 2.15,  6.15,  1.50),
            new Vec3d(-2.15,  6.15,  1.50)
    };

    public static final float[] BARRAGE_CIRCLE_SCALES = new float[] {
            0.64f, 0.64f, 0.48f, 0.48f, 0.68f,
            0.48f, 0.48f, 0.62f, 0.62f, 0.52f, 0.52f, 0.62f, 0.62f, 0.70f,
            0.46f, 0.46f, 0.60f, 0.60f, 0.50f, 0.50f, 0.64f, 0.64f, 0.58f, 0.58f
    };

    public static final float[] BARRAGE_BLOOM_START_TICKS = new float[] {
            0.0f, 0.0f, 0.8f, 0.8f, 1.6f,
            2.4f, 2.4f, 3.3f, 3.3f, 4.2f, 4.2f, 5.1f, 5.1f, 6.0f,
            6.9f, 6.9f, 7.9f, 7.9f, 8.9f, 8.9f, 9.9f, 9.9f, 10.9f, 10.9f
    };

    private static final int[] BARRAGE_SUSTAINED_FIRE_ORDER = new int[] {
            14, 1, 7, 23, 2, 17, 11, 6, 20, 3, 4, 15,
            9, 21, 0, 19, 13, 8, 22, 10, 16, 12, 5, 18
    };

    private SpellMath() {}

    /** Returns [0..1] bloom progress for an individual barrage circle at {@code introTime} ticks. */
    public static float barrageCircleBloomProgress(float introTime, int circleIndex) {
        if (circleIndex < 0 || circleIndex >= BARRAGE_CIRCLE_COUNT) {
            return 0.0f;
        }
        float start = BARRAGE_BLOOM_START_TICKS[circleIndex];
        return MathUtil.clamp((introTime - start) / BARRAGE_CIRCLE_BLOOM_DURATION, 0.0f, 1.0f);
    }

    /** Smooth radial outward fan-out multiplier (0.72 -> 1.00) as each circle unfurls into position. */
    public static float barrageCircleFanScale(float circleBloom) {
        float t = MathUtil.clamp(circleBloom, 0.0f, 1.0f);
        float inv = 1.0f - t;
        float easeOutCubic = 1.0f - (inv * inv * inv);
        return 0.72f + 0.28f * easeOutCubic;
    }

    /** Cumulative sequential bolts scheduled strictly before tick {@code step} (>= 0) for a 24-circle cycle. */
    public static int barrageScheduledShotsBefore(int step, int cycleTicks) {
        if (step <= 0) {
            return 0;
        }
        int safeCycle = Math.max(2, cycleTicks);
        return (int) (((long) step * (long) BARRAGE_CIRCLE_COUNT) / (long) safeCycle);
    }

    /** Number of sequential barrage bolts launched on tick {@code step} (>= 0) for a 24-circle cycle. */
    public static int barrageShotCountForStep(int step, int cycleTicks) {
        if (step < 0) {
            return 0;
        }
        return barrageScheduledShotsBefore(step + 1, cycleTicks) - barrageScheduledShotsBefore(step, cycleTicks);
    }

    /** Maps a global sequential shot number (0, 1, 2, ...) to its firing circle index in [0..23]. */
    public static int barrageCircleIndexForShot(int shotNumber) {
        int safeShot = Math.max(0, shotNumber);
        int cycle = safeShot / BARRAGE_CIRCLE_COUNT;
        int posInCycle = safeShot % BARRAGE_CIRCLE_COUNT;
        if (cycle == 0) {
            return posInCycle;
        }
        int rotated = (posInCycle + ((cycle - 1) * 5)) % BARRAGE_CIRCLE_COUNT;
        return BARRAGE_SUSTAINED_FIRE_ORDER[rotated];
    }

    /** Computes a smooth pitch tilt for the 24-circle barrage halo. */
    public static float computeBarragePitchDegrees(float xRot, boolean airborne) {
        if (airborne) {
            return MathUtil.clamp(xRot * 0.60f, -48.0f, 52.0f);
        }
        if (xRot < 0.0f) {
            return MathUtil.clamp(xRot * 0.55f, -45.0f, 0.0f);
        }
        return MathUtil.clamp(xRot * 0.22f, 0.0f, 16.0f);
    }

    /** Computes the 3D world position of barrage circle {@code circleIndex} in a pitch-aware caster frame. */
    public static Vec3d computeBarrageCircleWorldPos(Vec3d eyePos, float yRot, float xRot, boolean airborne,
                                                     int circleIndex, float fanScale, float formationScale) {
        int safeIdx = MathUtil.clamp(circleIndex, 0, BARRAGE_CIRCLE_COUNT - 1);
        Vec3d local = BARRAGE_CIRCLE_OFFSETS[safeIdx];
        float arrayPitch = computeBarragePitchDegrees(xRot, airborne);
        Vec3d forward = Vec3d.directionFromRotation(arrayPitch, yRot).normalize();
        Vec3d right = Vec3d.directionFromRotation(0.0f, yRot + 90.0f).normalize();
        Vec3d localUpRaw = right.cross(forward);
        Vec3d localUp = localUpRaw.lengthSqr() > 1.0e-5 ? localUpRaw.normalize() : new Vec3d(0.0, 1.0, 0.0);
        double scale = MathUtil.clamp(fanScale, 0.0f, 1.25f) * Math.max(0.25f, formationScale);
        return eyePos
                .add(right.scale(local.x() * scale))
                .add(localUp.scale(local.y() * scale))
                .add(forward.scale(local.z() * scale));
    }

    /** Computes the 3D world position of barrage circle {@code circleIndex} in flat horizontal caster frame. */
    public static Vec3d computeBarrageCircleWorldPos(Vec3d eyePos, float yRot, int circleIndex, float fanScale) {
        return computeBarrageCircleWorldPos(eyePos, yRot, 0.0f, false, circleIndex, fanScale, 1.0f);
    }

    /**
     * Computes a consistent horizon-level 3D world-space Kerr spin axis tilted by a fixed 8.0 degrees
     * from vertical, safely handling degenerate vertical/zero vectors.
     */
    public static Vec3d computeGargantuaSpinAxis(Vec3d eyePos, Vec3d lookVec, Vec3d targetPos) {
        Vec3d worldUp = new Vec3d(0.0d, 1.0d, 0.0d);
        Vec3d toHole = targetPos.subtract(eyePos);
        Vec3d flatForward = new Vec3d(toHole.x(), 0.0d, toHole.z());
        if (flatForward.lengthSqr() < 1.0e-5d) {
            flatForward = new Vec3d(lookVec.x(), 0.0d, lookVec.z());
        }
        flatForward = flatForward.lengthSqr() > 1.0e-5d
                ? flatForward.normalize()
                : new Vec3d(0.0d, 0.0d, 1.0d);
        Vec3d flatRight = flatForward.cross(worldUp).normalize();

        double tiltRad = Math.toRadians(8.0d);
        double rollAzimRad = Math.toRadians(34.0d);
        Vec3d tiltDir = flatRight.scale(Math.sin(rollAzimRad)).subtract(flatForward.scale(Math.cos(rollAzimRad)));
        Vec3d axisRaw = worldUp.scale(Math.cos(tiltRad)).add(tiltDir.scale(Math.sin(tiltRad)));
        return axisRaw.lengthSqr() > 1.0e-5d ? axisRaw.normalize() : worldUp;
    }

    public static double computeGargantuaPullProximity(double distance, double pullRadius) {
        return MathUtil.clamp((pullRadius - distance) / Math.max(1.0e-6d, pullRadius), 0.0d, 1.0d);
    }

    public static float computeGargantuaBlastFalloff(double distance, double blastRadius) {
        if (blastRadius <= 0.0d || distance > blastRadius) {
            return 0.0f;
        }
        return (float) Math.max(0.25d, 1.0d - distance / blastRadius);
    }

    public static float resolveGargantuaVisualAge(long levelGameTime, long startGameTick,
                                                  int tickCount, int maxLifetimeTicks, float partialTicks) {
        if (startGameTick <= 0L) {
            return (float) tickCount + partialTicks;
        }
        float age = (float) (levelGameTime - startGameTick) + partialTicks;
        if (age < 0.0f || age > (float) (maxLifetimeTicks + 100)) {
            return (float) tickCount + partialTicks;
        }
        return Math.max(0.0f, age);
    }

    public static float computeExplosionBlastDamage(float power, double damageScale) {
        return (float) ((120.0 + power * 1.80) * damageScale);
    }

    public static float computeExplosionRadialDamage(float baseDamage, double dist, double reach) {
        if (baseDamage <= 0.0f || reach <= 0.0 || dist > reach) {
            return 0.0f;
        }
        double norm = MathUtil.clamp(dist / reach, 0.0, 1.0);
        return (float) (baseDamage * (1.0 - 0.68 * Math.pow(norm, 1.3)));
    }

    public static int beamMaxLifetimeForMode(ZoltraakMode mode) {
        return beamMaxLifetimeForMode(mode, mode.charge);
    }

    public static int beamMaxLifetimeForMode(ZoltraakMode mode, int chargeTicks) {
        if (mode == ZoltraakMode.LARGE) {
            return LARGE_BEAM_LIFETIME;
        }
        return Math.max(DEFAULT_BEAM_LIFETIME, Math.max(8, chargeTicks) + 28);
    }

    public static float computeBeamVisualAge(ZoltraakMode mode, float rawAge) {
        return computeBeamVisualAge(mode, rawAge, mode.charge);
    }

    public static float computeBeamVisualAge(ZoltraakMode mode, float rawAge, int chargeTicks) {
        if (mode == ZoltraakMode.LARGE) {
            if (rawAge < 20.0F) {
                return MathUtil.clamp(rawAge * 14.0F / 20.0F, 0.0F, 14.0F);
            }
            return rawAge < 100.0F
                    ? 14.0F + (rawAge - 20.0F) * 9.0F / 80.0F
                    : MathUtil.clamp(23.0F + (rawAge - 100.0F) * 23.0F / 26.0F, 23.0F, 46.0F);
        }
        float safeCharge = Math.max(1.0F, (float) chargeTicks);
        return MathUtil.clamp(
                rawAge < safeCharge
                        ? rawAge * 14.0F / safeCharge
                        : 14.0F + (rawAge - safeCharge) * 9.0F / (float) mode.pulse,
                0.0F, 46.0F);
    }

    private static float smooth01(float x) {
        float t = MathUtil.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    public static float barrageMiniSigilScale(float ageTicks) {
        if (ageTicks <= 0.0F || ageTicks >= BARRAGE_MINI_SIGIL_LIFE_TICKS) {
            return 0.0F;
        }
        if (ageTicks < 1.0F) {
            float inv = 1.0F - MathUtil.clamp(ageTicks, 0.0F, 1.0F);
            return 1.12F * (1.0F - inv * inv * inv);
        }
        if (ageTicks < 1.6F) {
            float p = smooth01((ageTicks - 1.0F) / 0.6F);
            return MathUtil.lerp(p, 1.12F, 1.00F);
        }
        if (ageTicks < 5.0F) {
            return 1.00F;
        }
        float out = smooth01((ageTicks - 5.0F) / Math.max(0.5F, BARRAGE_MINI_SIGIL_LIFE_TICKS - 5.0F));
        return MathUtil.lerp(out, 1.00F, 0.84F);
    }

    public static float barrageMiniSigilAlpha(float ageTicks) {
        if (ageTicks <= 0.0F || ageTicks >= BARRAGE_MINI_SIGIL_LIFE_TICKS) {
            return 0.0F;
        }
        float in = smooth01(ageTicks / 0.75F);
        if (ageTicks <= 4.2F) {
            return in;
        }
        float out = 1.0F - smooth01((ageTicks - 4.2F) / Math.max(0.5F, BARRAGE_MINI_SIGIL_LIFE_TICKS - 4.2F));
        return in * out;
    }

    public static float computeBarrageVisualFade(boolean impacted, float impactDt, float entityGuidedFade) {
        if (!impacted) {
            return MathUtil.clamp(entityGuidedFade, 0.0F, 1.0F);
        }
        if (impactDt < 0.0F) {
            return MathUtil.clamp(entityGuidedFade, 0.0F, 1.0F);
        }
        if (impactDt >= BARRAGE_IMPACT_VISUAL_TICKS) {
            return 0.0F;
        }
        float t = MathUtil.clamp(impactDt / BARRAGE_IMPACT_VISUAL_TICKS, 0.0F, 1.0F);
        float fastFade = 1.0F - smooth01(t);
        return MathUtil.clamp(Math.min(entityGuidedFade, fastFade), 0.0F, 1.0F);
    }

    public static float animeCircleSnapScale(float rawAge, float chargeTicks) {
        if (rawAge <= 0.0F) {
            return 0.0F;
        }
        float safeCharge = Math.max(6.0F, chargeTicks);
        if (rawAge < 2.3F) {
            float inv = 1.0F - MathUtil.clamp(rawAge / 2.3F, 0.0F, 1.0F);
            return 1.10F * (1.0F - inv * inv * inv);
        }
        if (rawAge < 4.0F) {
            float p = smooth01((rawAge - 2.3F) / 1.7F);
            return MathUtil.lerp(p, 1.10F, 1.00F);
        }
        if (rawAge < safeCharge) {
            float squeezeStart = Math.max(4.0F, safeCharge - 7.0F);
            if (rawAge <= squeezeStart) {
                return 1.00F;
            }
            float p = MathUtil.clamp((rawAge - squeezeStart) / Math.max(1.0F, safeCharge - squeezeStart), 0.0F, 1.0F);
            return 1.00F - 0.05F * (p * p);
        }
        float shot = rawAge - safeCharge;
        float recover = smooth01(shot / 1.2F);
        float kick = (float) Math.sin(MathUtil.clamp(shot / 2.2F, 0.0F, 1.0F) * Math.PI);
        return MathUtil.lerp(recover, 0.95F, 1.00F) + 0.06F * kick;
    }

    public static float animeCircleSnapRotation(float rawAge) {
        float t = Math.max(0.0F, rawAge);
        float fastBurst = 1.0F - (float) Math.exp(-t * 0.65F);
        return 1.55F * fastBurst + t * 0.020F;
    }

    public static float animeAnticipationTremor(float rawAge, float chargeTicks) {
        float safeCharge = Math.max(6.0F, chargeTicks);
        float tremorStart = Math.max(4.0F, safeCharge - 7.0F);
        if (rawAge <= tremorStart || rawAge >= safeCharge) {
            return 0.0F;
        }
        float p = MathUtil.clamp((rawAge - tremorStart) / Math.max(1.0F, safeCharge - tremorStart), 0.0F, 1.0F);
        return p * p;
    }

    public static float animeBeamWidthScale(float shot) {
        if (shot < 0.0F || shot >= 20.3F) {
            return 0.0F;
        }
        if (shot < 2.5F) {
            float p = smooth01(shot / 2.5F);
            return MathUtil.lerp(p, 1.50F, 1.00F);
        }
        if (shot < 10.0F) {
            return 1.00F;
        }
        float decayT = shot - 10.0F;
        float expPinch = (float) Math.exp(-decayT * 0.32F);
        float cutoff = 1.0F - smooth01((shot - 18.0F) / 2.3F);
        return expPinch * cutoff;
    }

    public static float animeBeamEnergy(float shot) {
        if (shot < 0.0F || shot >= 20.3F) {
            return 0.0F;
        }
        if (shot < 10.0F) {
            return 1.0F;
        }
        float decayT = shot - 10.0F;
        float expCurve = (float) Math.exp(-decayT * 0.22F);
        float tailCut = 1.0F - smooth01((shot - 17.8F) / 2.5F);
        return MathUtil.clamp(expCurve * tailCut, 0.0F, 1.0F);
    }

    public static float animeResidualCircleAlpha(float rawAge, float shot) {
        float fadeIn = MathUtil.clamp(rawAge / 1.5F, 0.0F, 1.0F);
        float fadeOut = 1.0F - smooth01((shot - 19.0F) / 7.8F);
        return MathUtil.clamp(fadeIn * fadeOut, 0.0F, 1.0F);
    }

    public static float barrageCircleSnapScale(float circleBloom, boolean closing) {
        float b = MathUtil.clamp(circleBloom, 0.0F, 1.0F);
        if (closing) {
            return b * (2.0F - b);
        }
        if (b < 0.55F) {
            float inv = 1.0F - (b / 0.55F);
            return 1.12F * (1.0F - inv * inv * inv);
        }
        float p = smooth01((b - 0.55F) / 0.45F);
        return MathUtil.lerp(p, 1.12F, 1.00F);
    }

    public static int computeQualPhase(float hpPercent) {
        if (hpPercent > 0.75f) {
            return 1;
        } else if (hpPercent > 0.40f) {
            return 2;
        } else if (hpPercent > 0.20f) {
            return 3;
        }
        return 4;
    }

    public static double computeQualScaledMaxHealth(int playerCount, double baseHealth, double healthPerPlayer) {
        return baseHealth + Math.max(0, playerCount - 1) * healthPerPlayer;
    }

    public static int computeConfigFooterY(int screenHeight) {
        int ideal = Math.max(202, screenHeight - 26);
        int clampedBottom = Math.max(80, screenHeight - 22);
        return Math.min(ideal, clampedBottom);
    }

    public static int[] computeExplosionTabMetrics(int contentY, int footerY, int defaultBtnH) {
        int rowY = contentY - 2;
        int availH = Math.max(96, (footerY - 8) - rowY);
        int rowStep = Math.min(22, Math.max(16, availH / 6));
        int rowH = Math.min(defaultBtnH, Math.max(14, Math.min(19, rowStep - 2)));
        return new int[]{rowY, rowStep, rowH};
    }

    public static float computeGargantuaHdrScale(int holeSteps) {
        return 1.00f;
    }

    public static int computeScaledDimension(int nativeDim, float scale) {
        if (nativeDim <= 0) {
            return 1;
        }
        if (nativeDim < 64) {
            return nativeDim;
        }
        float safeScale = MathUtil.clamp(scale, 0.25f, 1.0f);
        return MathUtil.clamp(Math.round(nativeDim * safeScale), 64, nativeDim);
    }

    public static int[] computeCraterSliceBounds(int minX, int maxX, int sliceIndex, int totalSlices) {
        if (maxX < minX || totalSlices <= 0 || sliceIndex < 0 || sliceIndex >= totalSlices) {
            return new int[]{1, 0};
        }
        int totalCols = maxX - minX + 1;
        int startOffset = (int) (((long) sliceIndex * (long) totalCols) / (long) totalSlices);
        int endOffsetExcl = (int) (((long) (sliceIndex + 1) * (long) totalCols) / (long) totalSlices);
        if (endOffsetExcl <= startOffset) {
            return new int[]{1, 0};
        }
        return new int[]{minX + startOffset, minX + endOffsetExcl - 1};
    }

    public static int computeBeamMaxPenetrationBlocks(ZoltraakMode mode, int baseDepth) {
        int safeBase = MathUtil.clamp(baseDepth, 1, 8);
        return (mode == ZoltraakMode.LARGE) ? (safeBase * 2) : safeBase;
    }

    public static float easeOutCubic(float t) {
        float c = MathUtil.clamp(t, 0.0f, 1.0f);
        float inv = 1.0f - c;
        return 1.0f - inv * inv * inv;
    }

    public static float easeInOutSine(float t) {
        float c = MathUtil.clamp(t, 0.0f, 1.0f);
        return 0.5f - 0.5f * (float) Math.cos(Math.PI * c);
    }

    public static float computeGargantuaOpeningRadius(float progress, float targetRg) {
        float p = MathUtil.clamp(progress, 0.0f, 1.0f);
        float safeTarget = Math.max(0.15f, targetRg);
        if (p <= 0.0f) {
            return 0.15f;
        }
        if (p < 0.18f) {
            float u = p / 0.18f;
            return MathUtil.lerp(u * u, 0.15f, safeTarget * 0.14f);
        }
        if (p < 0.68f) {
            float u = (p - 0.18f) / 0.50f;
            return MathUtil.lerp(easeOutCubic(u), safeTarget * 0.14f, safeTarget * 1.08f);
        }
        float u = (p - 0.68f) / 0.32f;
        return MathUtil.lerp(easeInOutSine(u), safeTarget * 1.08f, safeTarget);
    }

    public static double computeGargantuaCutsceneStartAngle(Vec3d casterEye, Vec3d center) {
        if (casterEye == null || center == null) {
            return 0.549d;
        }
        double dx = casterEye.x() - center.x();
        double dz = casterEye.z() - center.z();
        if (dx * dx + dz * dz < 1.0e-4d) {
            return 0.549d;
        }
        return Math.atan2(dz, dx);
    }

    public static float computeBarrierCellDeploy(float age, float ringNorm, boolean isDome) {
        float rn = MathUtil.clamp(ringNorm, 0.0f, 1.0f);
        float delay = rn * (isDome ? 4.2f : 2.6f);
        float cellDur = isDome ? 3.2f : 2.6f;
        float localT = (age - delay) / cellDur;
        if (localT <= 0.0f) {
            return 0.0f;
        }
        if (localT >= 1.0f) {
            return 1.0f;
        }
        if (localT < 0.68f) {
            return easeOutCubic(localT / 0.68f) * 1.08f;
        }
        return MathUtil.lerp(easeInOutSine((localT - 0.68f) / 0.32f), 1.08f, 1.0f);
    }

    public static float computeBarrierCellDeployFlash(float age, float ringNorm, boolean isDome) {
        float rn = MathUtil.clamp(ringNorm, 0.0f, 1.0f);
        float delay = rn * (isDome ? 4.2f : 2.6f);
        float cellDur = isDome ? 3.2f : 2.6f;
        float localT = (age - delay) / (cellDur * 1.35f);
        if (localT <= 0.0f || localT >= 1.0f) {
            return 0.0f;
        }
        float rise = MathUtil.clamp(localT / 0.25f, 0.0f, 1.0f);
        float fall = 1.0f - MathUtil.clamp((localT - 0.25f) / 0.75f, 0.0f, 1.0f);
        return rise * fall * fall;
    }

    public static float computeBarrierCellDissolve(float fade, float ringNorm) {
        float f = MathUtil.clamp(fade, 0.0f, 1.0f);
        if (f >= 0.999f) {
            return 1.0f;
        }
        if (f <= 0.0f) {
            return 0.0f;
        }
        float rn = MathUtil.clamp(ringNorm, 0.0f, 1.0f);
        float vanishEnd = rn * 0.42f;
        float vanishStart = Math.min(1.0f, vanishEnd + 0.58f);
        float localF = MathUtil.clamp((f - vanishEnd) / Math.max(0.05f, vanishStart - vanishEnd), 0.0f, 1.0f);
        return easeOutCubic(localF);
    }

    public static float computeBarrierImpactRecoil(float hitAge, double distToHit) {
        if (hitAge < 0.0f || hitAge > 14.0f) {
            return 0.0f;
        }
        double waveFront = hitAge * 0.38d;
        double delta = distToHit - waveFront;
        double envelope = Math.exp(-(delta * delta) * 2.1d) * Math.exp(-hitAge * 0.28d);
        double oscillation = -Math.cos(delta * 4.2d);
        return (float) (envelope * oscillation * 0.065d);
    }

    public static void rotateAroundAxis(double vx, double vy, double vz,
                                        double ax, double ay, double az,
                                        double angleRad, double[] out) {
        double cosA = Math.cos(angleRad);
        double sinA = Math.sin(angleRad);
        double oneMinusCos = 1.0d - cosA;
        double dot = vx * ax + vy * ay + vz * az;
        double cx = ay * vz - az * vy;
        double cy = az * vx - ax * vz;
        double cz = ax * vy - ay * vx;
        out[0] = vx * cosA + cx * sinA + ax * dot * oneMinusCos;
        out[1] = vy * cosA + cy * sinA + ay * dot * oneMinusCos;
        out[2] = vz * cosA + cz * sinA + az * dot * oneMinusCos;
    }

    public static float computeExplosionRingArchetypeSeed(int ringIndex) {
        int idx = Math.floorMod(ringIndex, 8);
        return switch (idx) {
            case 7 -> 0.08f;
            case 3, 5 -> 0.33f;
            case 2, 4, 6 -> 0.58f;
            default -> 0.83f;
        };
    }

    public static float computeExplosionImplosionCoreScale(float t) {
        if (t < 18.8f || t >= 28.4f) {
            return 0.0f;
        }
        if (t < 21.2f) {
            float p = MathUtil.clamp((t - 18.8f) / 2.4f, 0.0f, 1.0f);
            return MathUtil.lerp(easeOutCubic(p), 0.16f, 0.54f);
        }
        if (t < 27.6f) {
            float p = MathUtil.clamp((t - 21.2f) / 6.4f, 0.0f, 1.0f);
            float squeeze = p * p * (0.45f + 0.55f * p);
            return MathUtil.lerp(squeeze, 0.54f, 0.11f);
        }
        float holdP = MathUtil.clamp((t - 27.6f) / 0.8f, 0.0f, 1.0f);
        return MathUtil.lerp(holdP, 0.11f, 0.08f);
    }

    public static void computeExplosionWilsonTorus(float dt, boolean isCrown, double visualR, double[] out) {
        double safeR = Math.max(2.0d, visualR);
        float startDt = isCrown ? 5.0f : 3.0f;
        float duration = isCrown ? 133.0f : 152.0f;
        if (dt <= startDt || dt >= startDt + duration) {
            out[0] = 0.0d;
            out[1] = 0.0d;
            out[2] = 0.0d;
            out[3] = 0.0d;
            return;
        }
        float p = MathUtil.clamp((dt - startDt) / duration, 0.0f, 1.0f);
        float fadeInEnd = isCrown ? 0.08f : 0.07f;
        float fadeOutStart = isCrown ? 0.42f : 0.48f;
        float fadeIn = MathUtil.clamp(p / fadeInEnd, 0.0f, 1.0f);
        fadeIn = fadeIn * fadeIn * (3.0f - 2.0f * fadeIn);
        float fadeOutT = MathUtil.clamp((p - fadeOutStart) / (1.0f - fadeOutStart), 0.0f, 1.0f);
        float fadeOut = 1.0f - (fadeOutT * fadeOutT * (3.0f - 2.0f * fadeOutT));
        float alpha = fadeIn * fadeOut;

        double grow = Math.pow(p, isCrown ? 0.48d : 0.52d);
        float riseEase = easeOutCubic(p);
        float tubeGrowT = MathUtil.clamp(p / (isCrown ? 0.42f : 0.45f), 0.0f, 1.0f);
        float tubeGrow = tubeGrowT * tubeGrowT * (3.0f - 2.0f * tubeGrowT);
        float tubeThinT = MathUtil.clamp((p - (isCrown ? 0.58f : 0.62f)) / (isCrown ? 0.42f : 0.38f), 0.0f, 1.0f);
        float tubeThin = 1.0f - (isCrown ? 0.34f : 0.30f) * (tubeThinT * tubeThinT * (3.0f - 2.0f * tubeThinT));

        if (isCrown) {
            out[0] = safeR * (0.62d + 0.58d * riseEase);
            out[1] = safeR * (0.44d + 0.52d * grow);
            out[2] = safeR * (0.064d + 0.062d * tubeGrow) * tubeThin;
        } else {
            out[0] = safeR * (0.30d + 0.28d * riseEase);
            out[1] = safeR * (0.56d + 0.64d * grow);
            out[2] = safeR * (0.074d + 0.072d * tubeGrow) * tubeThin;
        }
        out[3] = alpha;
    }

    public static boolean isBarrageAutoTargetCacheValid(boolean sameDimension, long nowTick, long cachedTick,
                                                        boolean targetAlive, double distSq, double maxRangeSq,
                                                        double lookDot) {
        if (!sameDimension || !targetAlive || nowTick < cachedTick || (nowTick - cachedTick) >= BARRAGE_AUTO_TARGET_CACHE_TTL_TICKS) {
            return false;
        }
        if (distSq > maxRangeSq || distSq < 0.25d) {
            return false;
        }
        return lookDot >= BARRAGE_AUTO_TARGET_CONE_DOT;
    }

    public static float applyPvpDamageScale(float amount, boolean isPvP, double pvpMultiplier) {
        if (!Float.isFinite(amount) || amount <= 0.0f) {
            return 0.0f;
        }
        if (!isPvP) {
            return amount;
        }
        if (!Double.isFinite(pvpMultiplier) || pvpMultiplier <= 0.0d) {
            return 0.0f;
        }
        return (float) (amount * Math.min(5.0d, pvpMultiplier));
    }

    public static boolean isDimensionBlocked(String dimensionId, Set<String> disabledSet) {
        if (dimensionId == null || dimensionId.isEmpty() || disabledSet == null || disabledSet.isEmpty()) {
            return false;
        }
        return disabledSet.contains(dimensionId.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean shouldRefreshFlightDrainEvent(boolean sameDimension, long nowTick, long lastSampleTick) {
        return !sameDimension || nowTick < lastSampleTick || (nowTick - lastSampleTick) >= 20L;
    }

    public static boolean shouldBarrierStopBeam(boolean isCorrupted, boolean barrierStillActive,
                                                float beamDamage, float absorbedEquivalent) {
        if (!Float.isFinite(beamDamage) || beamDamage <= 0.001f) {
            return true;
        }
        if (!Float.isFinite(absorbedEquivalent) || absorbedEquivalent <= 0.0f) {
            return false;
        }
        return !isCorrupted || barrierStillActive || absorbedEquivalent >= beamDamage;
    }

    public static double computeExplosionCraterRadius(double resolvedRadius) {
        if (!Double.isFinite(resolvedRadius) || resolvedRadius <= 0.01d) {
            return 0.0d;
        }
        return Math.min(resolvedRadius, Math.max(1.0d, resolvedRadius * 0.72d));
    }

    public static float computeZoltraakImpactDuration(boolean isLarge) {
        return isLarge ? 96.0f : 26.0f;
    }

    public static double computeGreatZoltraakBeamSpeed(double beamLength) {
        double safeLen = (Double.isFinite(beamLength) && beamLength > 0.0d) ? beamLength : 0.0d;
        return Math.max(5.5d, safeLen / 22.0d);
    }

    public static float computeGreatZoltraakImpactDuration(float impactTimeTicks) {
        float defaultDur = computeZoltraakImpactDuration(true);
        if (!Float.isFinite(impactTimeTicks)) {
            return defaultDur;
        }
        float remaining = (float) LARGE_BEAM_LIFETIME - Math.max(20.0f, impactTimeTicks);
        return MathUtil.clamp(remaining, 12.0f, defaultDur);
    }

    public static float animeGreatBeamWidthScale(float release) {
        if (!Float.isFinite(release) || release < 0.0F || release >= 94.0F) {
            return 0.0F;
        }
        if (release < 4.0F) {
            float p = smooth01(release / 4.0F);
            return MathUtil.lerp(p, 1.35F, 1.00F);
        }
        if (release < 80.0F) {
            return 1.00F;
        }
        float decayT = release - 80.0F;
        float expPinch = (float) Math.exp(-decayT * 0.24F);
        float cutoff = 1.0F - smooth01((release - 90.0F) / 4.0F);
        return expPinch * cutoff;
    }

    public static float animeGreatBeamEnergy(float release) {
        if (!Float.isFinite(release) || release < 0.0F || release >= 94.0F) {
            return 0.0F;
        }
        if (release < 80.0F) {
            return 1.0F;
        }
        float decayT = release - 80.0F;
        float expCurve = (float) Math.exp(-decayT * 0.18F);
        float tailCut = 1.0F - smooth01((release - 89.5F) / 4.5F);
        return MathUtil.clamp(expCurve * tailCut, 0.0F, 1.0F);
    }

    public static float computeGreatZoltraakChargePinch(float rawAge) {
        if (!Float.isFinite(rawAge) || rawAge <= 0.0f || rawAge >= 20.0f) {
            return 0.0f;
        }
        if (rawAge < 13.0f) {
            return easeOutCubic(rawAge / 13.0f);
        }
        float squeezeP = MathUtil.clamp((rawAge - 13.0f) / 7.0f, 0.0f, 1.0f);
        float pinchCurve = squeezeP * squeezeP * (0.40f + 0.60f * squeezeP);
        return MathUtil.lerp(pinchCurve, 1.0f, 0.28f);
    }

    public static void computeZoltraakMachCollar(float progress, double sizeScale, double[] out) {
        if (out == null || out.length < 3) {
            return;
        }
        if (!Float.isFinite(progress) || !Double.isFinite(sizeScale) || sizeScale <= 0.0d
                || progress <= 0.0f || progress >= 0.88f) {
            out[0] = 0.0d;
            out[1] = 0.0d;
            out[2] = 0.0d;
            return;
        }
        float p = MathUtil.clamp(progress / 0.88f, 0.0f, 1.0f);
        float fadeIn = smooth01(p / 0.09f);
        float fadeOut = 1.0f - smooth01((p - 0.34f) / 0.66f);
        double expand = Math.pow(p, 0.50d);
        double safeScale = Math.max(0.25d, sizeScale);

        out[0] = (2.6d + 9.4d * expand) * safeScale;
        out[1] = (1.15d + 1.85d * Math.pow(p, 0.42d)) * (1.0d - 0.28d * p) * safeScale;
        out[2] = fadeIn * fadeOut * 0.88d;
    }

    public static double computeFirstPersonStaffOffsetScale(double beamReach) {
        if (!Double.isFinite(beamReach) || beamReach <= 1.2d) {
            return 0.0d;
        }
        float t = MathUtil.clamp((float) ((beamReach - 1.2d) / 3.0d), 0.0f, 1.0f);
        return (double) smooth01(t);
    }

    // =========================================================================
    // 16-Bit Pixel-Art HUD Helpers (Qual Boss Bar, Unified Spiegel Bar & Flight HUD)
    // =========================================================================

    public static final float BOSS_HUD_SCALE = 0.80f;
    public static final int COMPACT_BOSS_STACK_INCREMENT = 38;
    private static final float BOSS_TRAIL_DECAY_PER_SEC = 0.36f;

    public static int computeCompactBossTopY(int eventY) {
        return Math.max(2, eventY - 10);
    }

    public static boolean shouldFocusSpiegelCoreInUnifiedBar(
            boolean coreExposed,
            boolean echoActive,
            boolean coreBlindspotHitFocus
    ) {
        return coreExposed || !echoActive || coreBlindspotHitFocus;
    }

    public static String formatUnifiedSpiegelSecondaryHp(
            int curHp,
            int maxHp,
            int fallbackPct,
            boolean compactTight
    ) {
        if (curHp < 0 || maxHp <= 0) {
            return MathUtil.clamp(fallbackPct, 0, 100) + "%";
        }
        int safeCur = Math.max(0, curHp);
        int safeMax = Math.max(1, maxHp);
        return compactTight ? Integer.toString(safeCur) : (safeCur + "/" + safeMax);
    }

    public static float advanceBossDamageTrail(float prevTrail, float currentProgress, float dtSeconds, boolean holdActive) {
        float clampedTarget = Float.isFinite(currentProgress) ? MathUtil.clamp(currentProgress, 0.0f, 1.0f) : 0.0f;
        float clampedPrev = Float.isFinite(prevTrail) ? MathUtil.clamp(prevTrail, 0.0f, 1.0f) : clampedTarget;
        if (clampedTarget >= clampedPrev) {
            return clampedTarget;
        }
        if (holdActive || !Float.isFinite(dtSeconds) || dtSeconds <= 0.0f) {
            return clampedPrev;
        }
        return Math.max(clampedTarget, clampedPrev - BOSS_TRAIL_DECAY_PER_SEC * Math.min(dtSeconds, 0.5f));
    }

    public static String resolveQualPhaseLabel(int phase, boolean cataclysmicCharging) {
        if (cataclysmicCharging) {
            return "CATACLYSM";
        }
        if (phase <= 1) {
            return "PHASE I";
        }
        if (phase == 2) {
            return "PHASE II";
        }
        if (phase == 3) {
            return "PHASE III";
        }
        return "OVERDRIVE";
    }

    public static String resolveFrierenEchoPhaseLabel(int phase, boolean blindspot, boolean heightOfMagic) {
        if (blindspot) {
            return "BLINDSPOT";
        }
        if (heightOfMagic) {
            return "HEIGHT OF MAGIC";
        }
        if (phase <= 1) {
            return "PHASE I";
        }
        if (phase == 2) {
            return "PHASE II";
        }
        return "PHASE III";
    }

    public static String resolveSpiegelCoreStatusLabel(boolean exposed, int exposedSeconds, boolean blindspot) {
        if (exposed) {
            return "EXPOSED " + Math.max(1, exposedSeconds) + "s";
        }
        if (blindspot) {
            return "BLINDSPOT!";
        }
        return "SHIELDED";
    }

    public static int resolveFlightManaTier(float manaRatio, boolean creative) {
        if (creative) {
            return 0;
        }
        if (!Float.isFinite(manaRatio) || manaRatio < 0.16f) {
            return 2;
        }
        if (manaRatio < 0.36f) {
            return 1;
        }
        return 0;
    }

    public static int computeFlightHudY(int guiHeight, boolean creativeOrSpectator, boolean extraStatusRows) {
        if (creativeOrSpectator) {
            return Math.max(8, guiHeight - 52);
        }
        int baseOffset = extraStatusRows ? 102 : 92;
        return Math.max(8, guiHeight - baseOffset);
    }

    public static int resolveTooltipThemeBand(
            String modId,
            String itemNamespace,
            String itemPath,
            boolean isScrollItem,
            String boundSpellId
    ) {
        if (modId == null || modId.isEmpty()) {
            return -1;
        }
        if (modId.equals(itemNamespace)) {
            if (itemPath == null) {
                return 0;
            }
            if ("spiegel_pedestal".equals(itemPath)
                    || "spiegel_shard".equals(itemPath)
                    || "spiegel_spawn_egg".equals(itemPath)
                    || "first_class_privilege".equals(itemPath)
                    || "tomb_warded_stone".equals(itemPath)
                    || "kings_vault_door".equals(itemPath)
                    || "kings_tomb_locator".equals(itemPath)) {
                return 4;
            }
            if ("explosion_scroll".equals(itemPath)) {
                return 3;
            }
            if ("gargantua_scroll".equals(itemPath)
                    || "chronos_dilatation_watch".equals(itemPath)
                    || "singularity_shard".equals(itemPath)
                    || "affinity_ring_black_hole".equals(itemPath)) {
                return 2;
            }
            if ("elder_sage_grimoire".equals(itemPath)
                    || "horn_of_corruption".equals(itemPath)
                    || "corruption_core".equals(itemPath)
                    || "qual_sealing_stone".equals(itemPath)
                    || "qual_spawn_egg".equals(itemPath)
                    || "corrupted_zoltraak_scroll".equals(itemPath)
                    || "corrupted_barrage_scroll".equals(itemPath)) {
                return 1;
            }
            return 0;
        }
        String prefix = modId + ":";
        if (isScrollItem && boundSpellId != null && boundSpellId.startsWith(prefix)) {
            String spellPath = boundSpellId.substring(prefix.length());
            if ("mirror_refraction".equals(spellPath) || "mirror_clone".equals(spellPath)) {
                return 4;
            }
            if ("explosion".equals(spellPath)) {
                return 3;
            }
            if ("gargantua".equals(spellPath)) {
                return 2;
            }
            if ("corrupted_zoltraak".equals(spellPath)
                    || "corrupted_barrage".equals(spellPath)
                    || "corrupted_convergent_zoltraak".equals(spellPath)) {
                return 1;
            }
            return 0;
        }
        return -1;
    }
}
