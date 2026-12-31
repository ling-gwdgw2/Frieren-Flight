// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Pure, loader-neutral math and progression formulas shared by spells, entities,
 * commands, boss AI, and config UI without requiring Minecraft entity/screen classloading.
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
     * Pure-Java beam-vs-AABB hit evaluator combining:
     * <ol>
     *   <li>Main Beam Capsule ({@code [0..beamLength]}, radius {@code hitRadius}) strictly active when the
     *       AABB extends in front of the magic circle plane ({@code proj + boxHalfAlongLook >= 0}) so wide
     *       beams never protrude backward behind the circle, while clamping {@code mainProj} to
     *       {@code [0, beamLength]} so wall-flush bosses/targets whose center sits past {@code beamLength}
     *       still register clean direct hits;</li>
     *   <li>Narrow Point-Blank Throat ({@code [-nearBackReach..0]}, radius {@code min(hitRadius, 0.95m)})
     *       bridging caster eyes to the magic circle plane so melee-range enemies under the crosshair
     *       never fall into a blind spot.</li>
     * </ol>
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
            double mainProj = Mth.clamp(proj, 0.0d, beamLength);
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
            double throatProj = Mth.clamp(proj, -safeBack, 0.0d);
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

    public static final Vec3[] BARRAGE_CIRCLE_OFFSETS = new Vec3[] {
            // Arc 1: Inner Sanctuary Halo (5 circles — staggered foreground/midground depth for cinematic parallax)
            new Vec3( 2.45,  0.45,  0.75), // 0: Inner Right Shoulder (hero)
            new Vec3(-2.45,  0.45,  0.75), // 1: Inner Left Shoulder (hero)
            new Vec3( 1.85,  2.15,  0.35), // 2: Inner Upper Right (accent deep)
            new Vec3(-1.85,  2.15,  0.35), // 3: Inner Upper Left (accent deep)
            new Vec3( 0.00,  2.75,  0.60), // 4: Inner Center Crown (hero)

            // Arc 2: Mid Celestial Wing Arch (9 circles — sweeping mid halo with varied Z parallax)
            new Vec3( 4.70, -0.20,  1.45), // 5: Mid Lower Right (accent forward)
            new Vec3(-4.70, -0.20,  1.45), // 6: Mid Lower Left (accent forward)
            new Vec3( 4.45,  1.65,  0.95), // 7: Mid Wing Right (hero)
            new Vec3(-4.45,  1.65,  0.95), // 8: Mid Wing Left (hero)
            new Vec3( 3.55,  3.25,  1.25), // 9: Mid Upper Right
            new Vec3(-3.55,  3.25,  1.25), // 10: Mid Upper Left
            new Vec3( 2.00,  4.25,  0.65), // 11: Mid High Right (hero)
            new Vec3(-2.00,  4.25,  0.65), // 12: Mid High Left (hero)
            new Vec3( 0.00,  4.70,  0.95), // 13: Mid Apex Crown (grand hero)

            // Arc 3: Outer Grand Wing Array (10 circles — monumental 14.1m anime wingspan)
            new Vec3( 7.05, -0.15,  1.95), // 14: Outer Lower Wingtip Right (accent)
            new Vec3(-7.05, -0.15,  1.95), // 15: Outer Lower Wingtip Left (accent)
            new Vec3( 6.80,  1.80,  1.40), // 16: Outer Mid Wing Right (hero)
            new Vec3(-6.80,  1.80,  1.40), // 17: Outer Mid Wing Left (hero)
            new Vec3( 5.85,  3.65,  1.75), // 18: Outer Upper Wing Right
            new Vec3(-5.85,  3.65,  1.75), // 19: Outer Upper Wing Left
            new Vec3( 4.25,  5.15,  1.15), // 20: Outer High Arch Right (hero)
            new Vec3(-4.25,  5.15,  1.15), // 21: Outer High Arch Left (hero)
            new Vec3( 2.15,  6.15,  1.50), // 22: Outer Twin Crown Right
            new Vec3(-2.15,  6.15,  1.50)  // 23: Outer Twin Crown Left
    };

    // Organic FRICKE-style scale variety (0.46m accent -> 0.70m hero crown, min 2D rim gap >= 0.57m)
    public static final float[] BARRAGE_CIRCLE_SCALES = new float[] {
            // Arc 1 (5 circles)
            0.64f, 0.64f, 0.48f, 0.48f, 0.68f,
            // Arc 2 (9 circles)
            0.48f, 0.48f, 0.62f, 0.62f, 0.52f, 0.52f, 0.62f, 0.62f, 0.70f,
            // Arc 3 (10 circles)
            0.46f, 0.46f, 0.60f, 0.60f, 0.50f, 0.50f, 0.64f, 0.64f, 0.58f, 0.58f
    };

    // Outward cascading bloom start tick per circle (each circle finishes opening ~1-2 ticks before its Wave 0 shot)
    public static final float[] BARRAGE_BLOOM_START_TICKS = new float[] {
            0.0f, 0.0f, 0.8f, 0.8f, 1.6f,
            2.4f, 2.4f, 3.3f, 3.3f, 4.2f, 4.2f, 5.1f, 5.1f, 6.0f,
            6.9f, 6.9f, 7.9f, 7.9f, 8.9f, 8.9f, 9.9f, 9.9f, 10.9f, 10.9f
    };

    // Alternating Right <-> Left cross-tier firing permutation for sustained waves (cycle >= 1)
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
        return Mth.clamp((introTime - start) / BARRAGE_CIRCLE_BLOOM_DURATION, 0.0f, 1.0f);
    }

    /** Smooth radial outward fan-out multiplier (0.72 -> 1.00) as each circle unfurls into position. */
    public static float barrageCircleFanScale(float circleBloom) {
        float t = Mth.clamp(circleBloom, 0.0f, 1.0f);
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
            // Opening wave chases the outward-blooming circles from Inner Halo -> Mid Arch -> Outer Wings
            return posInCycle;
        }
        // Sustained waves alternate across opposite wings and tiers for cinematic rapid-fire cadence
        int rotated = (posInCycle + ((cycle - 1) * 5)) % BARRAGE_CIRCLE_COUNT;
        return BARRAGE_SUSTAINED_FIRE_ORDER[rotated];
    }

    /**
     * Computes a smooth pitch tilt for the 24-circle barrage halo.
     * Airborne casters follow 60% of look pitch for aerial dives/climbs; grounded casters cap downward
     * pitch at +16 deg so lower wing circles never dip into the floor.
     */
    public static float computeBarragePitchDegrees(float xRot, boolean airborne) {
        if (airborne) {
            return Mth.clamp(xRot * 0.60f, -48.0f, 52.0f);
        }
        if (xRot < 0.0f) {
            return Mth.clamp(xRot * 0.55f, -45.0f, 0.0f);
        }
        return Mth.clamp(xRot * 0.22f, 0.0f, 16.0f);
    }

    /** Computes the 3D world position of barrage circle {@code circleIndex} in a pitch-aware caster frame. */
    public static Vec3 computeBarrageCircleWorldPos(Vec3 eyePos, float yRot, float xRot, boolean airborne,
                                                    int circleIndex, float fanScale, float formationScale) {
        int safeIdx = Mth.clamp(circleIndex, 0, BARRAGE_CIRCLE_COUNT - 1);
        Vec3 local = BARRAGE_CIRCLE_OFFSETS[safeIdx];
        float arrayPitch = computeBarragePitchDegrees(xRot, airborne);
        Vec3 forward = Vec3.directionFromRotation(arrayPitch, yRot).normalize();
        Vec3 right = Vec3.directionFromRotation(0.0f, yRot + 90.0f).normalize();
        Vec3 localUpRaw = right.cross(forward);
        Vec3 localUp = localUpRaw.lengthSqr() > 1.0e-5 ? localUpRaw.normalize() : new Vec3(0.0, 1.0, 0.0);
        double scale = Mth.clamp(fanScale, 0.0f, 1.25f) * Math.max(0.25f, formationScale);
        return eyePos
                .add(right.scale(local.x * scale))
                .add(localUp.scale(local.y * scale))
                .add(forward.scale(local.z * scale));
    }

    /** Computes the 3D world position of barrage circle {@code circleIndex} in flat horizontal caster frame. */
    public static Vec3 computeBarrageCircleWorldPos(Vec3 eyePos, float yRot, int circleIndex, float fanScale) {
        return computeBarrageCircleWorldPos(eyePos, yRot, 0.0f, false, circleIndex, fanScale, 1.0f);
    }

    /**
     * Computes a consistent horizon-level 3D world-space Kerr spin axis tilted by a fixed 8.0 degrees
     * from vertical (aligned to the caster's horizontal azimuth only, 100% independent of look pitch),
     * safely handling degenerate vertical/zero vectors.
     */
    public static Vec3 computeGargantuaSpinAxis(Vec3 eyePos, Vec3 lookVec, Vec3 targetPos) {
        Vec3 worldUp = new Vec3(0.0d, 1.0d, 0.0d);
        Vec3 toHole = targetPos.subtract(eyePos);
        Vec3 flatForward = new Vec3(toHole.x, 0.0d, toHole.z);
        if (flatForward.lengthSqr() < 1.0e-5d) {
            flatForward = new Vec3(lookVec.x, 0.0d, lookVec.z);
        }
        flatForward = flatForward.lengthSqr() > 1.0e-5d
                ? flatForward.normalize()
                : new Vec3(0.0d, 0.0d, 1.0d);
        Vec3 flatRight = flatForward.cross(worldUp).normalize();

        double tiltRad = Math.toRadians(8.0d);
        double rollAzimRad = Math.toRadians(34.0d);
        Vec3 tiltDir = flatRight.scale(Math.sin(rollAzimRad)).subtract(flatForward.scale(Math.cos(rollAzimRad)));
        Vec3 axisRaw = worldUp.scale(Math.cos(tiltRad)).add(tiltDir.scale(Math.sin(tiltRad)));
        return axisRaw.lengthSqr() > 1.0e-5d ? axisRaw.normalize() : worldUp;
    }

    public static double computeGargantuaPullProximity(double distance, double pullRadius) {
        return Mth.clamp((pullRadius - distance) / Math.max(1.0e-6d, pullRadius), 0.0d, 1.0d);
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
        double norm = Mth.clamp(dist / reach, 0.0, 1.0);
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
                return Mth.clamp(rawAge * 14.0F / 20.0F, 0.0F, 14.0F);
            }
            return rawAge < 100.0F
                    ? 14.0F + (rawAge - 20.0F) * 9.0F / 80.0F
                    : Mth.clamp(23.0F + (rawAge - 100.0F) * 23.0F / 26.0F, 23.0F, 46.0F);
        }
        float safeCharge = Math.max(1.0F, (float) chargeTicks);
        return Mth.clamp(
                rawAge < safeCharge
                        ? rawAge * 14.0F / safeCharge
                        : 14.0F + (rawAge - safeCharge) * 9.0F / (float) mode.pulse,
                0.0F, 46.0F);
    }

    private static float smooth01(float x) {
        float t = Mth.clamp(x, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /**
     * Studio MADHOUSE Instant Spawn-to-Fire scale curve for Pop-In-On-Fire Mini Sigils:
     * 0.0..1.0t snaps 0% -> 112% overshoot, 1.0..1.6t settles cleanly to 100%,
     * 1.6..5.0t holds crisp through launch, 5.0..8.0t gently tightens 100% -> 84% while dissolving.
     */
    public static float barrageMiniSigilScale(float ageTicks) {
        if (ageTicks <= 0.0F || ageTicks >= BARRAGE_MINI_SIGIL_LIFE_TICKS) {
            return 0.0F;
        }
        if (ageTicks < 1.0F) {
            float inv = 1.0F - Mth.clamp(ageTicks, 0.0F, 1.0F);
            return 1.12F * (1.0F - inv * inv * inv);
        }
        if (ageTicks < 1.6F) {
            float p = smooth01((ageTicks - 1.0F) / 0.6F);
            return Mth.lerp(p, 1.12F, 1.00F);
        }
        if (ageTicks < 5.0F) {
            return 1.00F;
        }
        float out = smooth01((ageTicks - 5.0F) / Math.max(0.5F, BARRAGE_MINI_SIGIL_LIFE_TICKS - 5.0F));
        return Mth.lerp(out, 1.00F, 0.84F);
    }

    /**
     * Studio MADHOUSE alpha envelope for Pop-In-On-Fire Mini Sigils:
     * 0.0..0.75t instant flash-in -> 0.75..4.2t crisp sustain -> 4.2..8.0t brisk dissolve.
     */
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

    /**
     * Fast 0.20s (4.0-tick) post-impact visual fade for rapid barrage lances so overlapping trails
     * clear immediately without whiteout overexposure while leaving server entity lifetime untouched.
     */
    public static float computeBarrageVisualFade(boolean impacted, float impactDt, float entityGuidedFade) {
        if (!impacted) {
            return Mth.clamp(entityGuidedFade, 0.0F, 1.0F);
        }
        if (impactDt < 0.0F) {
            return Mth.clamp(entityGuidedFade, 0.0F, 1.0F);
        }
        if (impactDt >= BARRAGE_IMPACT_VISUAL_TICKS) {
            return 0.0F;
        }
        float t = Mth.clamp(impactDt / BARRAGE_IMPACT_VISUAL_TICKS, 0.0F, 1.0F);
        float fastFade = 1.0F - smooth01(t);
        return Mth.clamp(Math.min(entityGuidedFade, fastFade), 0.0F, 1.0F);
    }

    /**
     * Studio MADHOUSE 24fps Magic Circle Scale Curve using real-time ticks:
     * - Phase 1 Snap-In (always fixed 0.20s = 4.0 real ticks regardless of chargeTicks!):
     *     0.0..2.3t -> 0% to 110% overshoot; 2.3..4.0t -> elastic bounce back to 100%
     * - Phase 2 Anticipation & Hold (4.0..chargeTicks, e.g. 0.70s at default 18t):
     *     Holds full 100% visibility, then compresses 100% -> 95% across the final 7 ticks (0.35s)
     * - Phase 3 Release Recoil (rawAge >= chargeTicks):
     *     Snappy rebound kick 95% -> 106% then settles at 100%
     */
    public static float animeCircleSnapScale(float rawAge, float chargeTicks) {
        if (rawAge <= 0.0F) {
            return 0.0F;
        }
        float safeCharge = Math.max(6.0F, chargeTicks);
        if (rawAge < 2.3F) {
            float inv = 1.0F - Mth.clamp(rawAge / 2.3F, 0.0F, 1.0F);
            return 1.10F * (1.0F - inv * inv * inv);
        }
        if (rawAge < 4.0F) {
            float p = smooth01((rawAge - 2.3F) / 1.7F);
            return Mth.lerp(p, 1.10F, 1.00F);
        }
        if (rawAge < safeCharge) {
            float squeezeStart = Math.max(4.0F, safeCharge - 7.0F);
            if (rawAge <= squeezeStart) {
                return 1.00F;
            }
            float p = Mth.clamp((rawAge - squeezeStart) / Math.max(1.0F, safeCharge - squeezeStart), 0.0F, 1.0F);
            return 1.00F - 0.05F * (p * p);
        }
        float shot = rawAge - safeCharge;
        float recover = smooth01(shot / 1.2F);
        float kick = (float) Math.sin(Mth.clamp(shot / 2.2F, 0.0F, 1.0F) * Math.PI);
        return Mth.lerp(recover, 0.95F, 1.00F) + 0.06F * kick;
    }

    /**
     * Studio MADHOUSE Fast-to-Brake Counter-Rotation Angle (radians) on real-time ticks:
     * High-velocity rotational whip during the first ~4 frames (0..3.3 real ticks), braking abruptly
     * into calm stillness across the Anticipation Hold and gentle drift during Residual Glow.
     */
    public static float animeCircleSnapRotation(float rawAge) {
        float t = Math.max(0.0F, rawAge);
        float fastBurst = 1.0F - (float) Math.exp(-t * 0.65F);
        return 1.55F * fastBurst + t * 0.020F;
    }

    /**
     * Phase 2 Anticipation micro-tremor envelope [0..1] escalating across the final 7 ticks (0.35s)
     * right before discharge, dropping immediately to 0 upon firing.
     */
    public static float animeAnticipationTremor(float rawAge, float chargeTicks) {
        float safeCharge = Math.max(6.0F, chargeTicks);
        float tremorStart = Math.max(4.0F, safeCharge - 7.0F);
        if (rawAge <= tremorStart || rawAge >= safeCharge) {
            return 0.0F;
        }
        float p = Mth.clamp((rawAge - tremorStart) / Math.max(1.0F, safeCharge - tremorStart), 0.0F, 1.0F);
        return p * p;
    }

    /**
     * Phase 3 & 4 Beam Thickness Curve (shot = visualAge - 14.0):
     * - Smear Launch (0.0..2.5t = 0.125s): erupts at 150% peak thickness, snapping cleanly to 100%
     * - Majestic Full-Power Hold (2.5..10.0t = 0.375s): holds full 100% presence (0.50s total full beam!)
     * - Exponential Ease-Out Pinch (10.0..20.3t = 0.515s): drops sharply at first, then tapers into a razor thread
     */
    public static float animeBeamWidthScale(float shot) {
        if (shot < 0.0F || shot >= 20.3F) {
            return 0.0F;
        }
        if (shot < 2.5F) {
            float p = smooth01(shot / 2.5F);
            return Mth.lerp(p, 1.50F, 1.00F);
        }
        if (shot < 10.0F) {
            return 1.00F;
        }
        float decayT = shot - 10.0F;
        float expPinch = (float) Math.exp(-decayT * 0.32F);
        float cutoff = 1.0F - smooth01((shot - 18.0F) / 2.3F);
        return expPinch * cutoff;
    }

    /**
     * Phase 3 & 4 Beam Energy / Opacity Curve paired with {@link #animeBeamWidthScale}:
     * Full blazing brilliance across Smear + Hold (0..10.0t = 0.50s), then Exponential Ease-Out decay vanishing at shot = 20.3t.
     */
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
        return Mth.clamp(expCurve * tailCut, 0.0F, 1.0F);
    }

    /**
     * Phase 4 Residual Circle Glow Alpha:
     * Snaps in crisply on Summon (real-time rawAge), holds while firing, and lingers softly for +6.5 ticks
     * (~8 anime frames) AFTER the beam has completely vanished at shot = 20.3t (fading over shot 19.0..26.8t).
     */
    public static float animeResidualCircleAlpha(float rawAge, float shot) {
        float fadeIn = Mth.clamp(rawAge / 1.5F, 0.0F, 1.0F);
        float fadeOut = 1.0F - smooth01((shot - 19.0F) / 7.8F);
        return Mth.clamp(fadeIn * fadeOut, 0.0F, 1.0F);
    }

    /**
     * Fern Barrage compressed 2-3 frame pop-in scale: snaps 0% -> 112% -> 100% on open, smooth shrink on close.
     */
    public static float barrageCircleSnapScale(float circleBloom, boolean closing) {
        float b = Mth.clamp(circleBloom, 0.0F, 1.0F);
        if (closing) {
            return b * (2.0F - b);
        }
        if (b < 0.55F) {
            float inv = 1.0F - (b / 0.55F);
            return 1.12F * (1.0F - inv * inv * inv);
        }
        float p = smooth01((b - 0.55F) / 0.45F);
        return Mth.lerp(p, 1.12F, 1.00F);
    }

    public static int computeQualPhase(float hpPercent) {
        if (hpPercent > 0.75f) {
            return 1; // Probing Stance
        } else if (hpPercent > 0.40f) {
            return 2; // Demonic Barrage Matrix
        } else if (hpPercent > 0.20f) {
            return 3; // Tactical Adaptation
        }
        return 4; // Cataclysmic Overdrive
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

    /**
     * Pass 1 HDR resolution scale for Gargantua across {@code blackHoleQuality} presets.
     * Always stays at 1.00x Native Full-Res on all tiers (LOW/MEDIUM/HIGH/ULTRA) so spatial raymarch dithering
     * never suffers fractional-upscale Moire / CRT scanline artifacts; quality tiers trade step count only.
     */
    public static float computeGargantuaHdrScale(int holeSteps) {
        return 1.00f;
    }

    /** Computes a scaled FBO dimension clamped to {@code [64, nativeDim]} (or {@code nativeDim} if smaller than 64). */
    public static int computeScaledDimension(int nativeDim, float scale) {
        if (nativeDim <= 0) {
            return 1;
        }
        if (nativeDim < 64) {
            return nativeDim;
        }
        float safeScale = Mth.clamp(scale, 0.25f, 1.0f);
        return Mth.clamp(Math.round(nativeDim * safeScale), 64, nativeDim);
    }

    /**
     * Partitions an inclusive column range {@code [minX, maxX]} into {@code totalSlices} disjoint contiguous slices
     * covering every X column exactly once. Returns {@code [startX, endX]} (empty when {@code startX > endX}).
     */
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

    /**
     * Returns max solid blocks a Zoltraak beam can penetrate when {@code beamBreakBlocks} is enabled:
     * Standard/Corrupted ({@link ZoltraakMode#SINGLE}) uses {@code baseDepth} (default 2),
     * Great Zoltraak ({@link ZoltraakMode#LARGE}) uses {@code 2x} (default 4).
     */
    public static int computeBeamMaxPenetrationBlocks(ZoltraakMode mode, int baseDepth) {
        int safeBase = Mth.clamp(baseDepth, 1, 8);
        return (mode == ZoltraakMode.LARGE) ? (safeBase * 2) : safeBase;
    }

    public static float easeOutCubic(float t) {
        float c = Mth.clamp(t, 0.0f, 1.0f);
        float inv = 1.0f - c;
        return 1.0f - inv * inv * inv;
    }

    public static float easeInOutSine(float t) {
        float c = Mth.clamp(t, 0.0f, 1.0f);
        return 0.5f - 0.5f * (float) Math.cos(Math.PI * c);
    }

    /**
     * Act 1 Spacetime Rupture radius curve:
     * Pinpoint compression (0..0.18) -> Explosive ease-out overshoot (108% at 0.68) -> Elastic settle (100% at 1.0).
     */
    public static float computeGargantuaOpeningRadius(float progress, float targetRg) {
        float p = Mth.clamp(progress, 0.0f, 1.0f);
        float safeTarget = Math.max(0.15f, targetRg);
        if (p <= 0.0f) {
            return 0.15f;
        }
        if (p < 0.18f) {
            float u = p / 0.18f;
            return Mth.lerp(u * u, 0.15f, safeTarget * 0.14f);
        }
        if (p < 0.68f) {
            float u = (p - 0.18f) / 0.50f;
            return Mth.lerp(easeOutCubic(u), safeTarget * 0.14f, safeTarget * 1.08f);
        }
        float u = (p - 0.68f) / 0.32f;
        return Mth.lerp(easeInOutSine(u), safeTarget * 1.08f, safeTarget);
    }

    /**
     * Computes the XZ orbit starting angle (radians) pointing from {@code center} toward {@code casterEye}
     * so Act 1 seamlessly continues the caster's live viewpoint instead of snapping to a hardcoded world azimuth.
     */
    public static double computeGargantuaCutsceneStartAngle(Vec3 casterEye, Vec3 center) {
        if (casterEye == null || center == null) {
            return 0.549d;
        }
        double dx = casterEye.x - center.x;
        double dz = casterEye.z - center.z;
        if (dx * dx + dz * dz < 1.0e-4d) {
            return 0.549d;
        }
        return Math.atan2(dz, dx);
    }

    /**
     * Staggered hexagonal ripple deployment scale for Defense Barrier cells:
     * center cells (ringNorm = 0) snap open first with a crisp 108% MADHOUSE overshoot before settling to 100%.
     */
    public static float computeBarrierCellDeploy(float age, float ringNorm, boolean isDome) {
        float rn = Mth.clamp(ringNorm, 0.0f, 1.0f);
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
        return Mth.lerp(easeInOutSine((localT - 0.68f) / 0.32f), 1.08f, 1.0f);
    }

    /**
     * Crisp cyan-white assembly seam flash peaking right as each staggered hex ring locks into the crystal lattice.
     */
    public static float computeBarrierCellDeployFlash(float age, float ringNorm, boolean isDome) {
        float rn = Mth.clamp(ringNorm, 0.0f, 1.0f);
        float delay = rn * (isDome ? 4.2f : 2.6f);
        float cellDur = isDome ? 3.2f : 2.6f;
        float localT = (age - delay) / (cellDur * 1.35f);
        if (localT <= 0.0f || localT >= 1.0f) {
            return 0.0f;
        }
        float rise = Mth.clamp(localT / 0.25f, 0.0f, 1.0f);
        float fall = 1.0f - Mth.clamp((localT - 0.25f) / 0.75f, 0.0f, 1.0f);
        return rise * fall * fall;
    }

    /**
     * Reverse outer-to-inner hexagonal dematerialization scale for peaceful barrier timeout/dismiss.
     * Outer perimeter cells (ringNorm = 1) fold back into light first; center cells vanish last.
     */
    public static float computeBarrierCellDissolve(float fade, float ringNorm) {
        float f = Mth.clamp(fade, 0.0f, 1.0f);
        if (f >= 0.999f) {
            return 1.0f;
        }
        if (f <= 0.0f) {
            return 0.0f;
        }
        float rn = Mth.clamp(ringNorm, 0.0f, 1.0f);
        // Outer ring (rn = 1) completes shrinking by f = 0.42; center (rn = 0) shrinks cleanly down to f = 0.0
        float vanishEnd = rn * 0.42f;
        float vanishStart = Math.min(1.0f, vanishEnd + 0.58f);
        float localF = Mth.clamp((f - vanishEnd) / Math.max(0.05f, vanishStart - vanishEnd), 0.0f, 1.0f);
        return easeOutCubic(localF);
    }

    /**
     * Elastic surface-propagating normal recoil displacement (in blocks, negative = pushed inward)
     * as an impact wave ripples outward across Defense Barrier hex tiles.
     */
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

    /**
     * Allocation-free Rodrigues' 3D vector rotation around a unit axis {@code (ax, ay, az)} by {@code angleRad}.
     * Writes the rotated vector into {@code out[0..2]}.
     */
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

    /**
     * Maps each of the 8 stacked Explosion sky vortex rings to one of 4 clean archetype seed bands
     * (centered inside 8-bit RGBA quantization buckets so VertexConsumer color packing never drifts):
     * <ul>
     *   <li>Ring 7 (Apex Crown): {@code 0.08f} (Archetype 0 — 12-Point Astrolabe Crown)</li>
     *   <li>Rings 3, 5: {@code 0.33f} (Archetype 1 — Double-Stroke Hexagram Seal)</li>
     *   <li>Rings 2, 4, 6: {@code 0.58f} (Archetype 2 — Sacred Octagram Vernier Gear)</li>
     *   <li>Rings 0, 1 (Lower Aperture): {@code 0.83f} (Archetype 3 — Triple Focus Aperture)</li>
     * </ul>
     */
    public static float computeExplosionRingArchetypeSeed(int ringIndex) {
        int idx = Math.floorMod(ringIndex, 8);
        return switch (idx) {
            case 7 -> 0.08f;
            case 3, 5 -> 0.33f;
            case 2, 4, 6 -> 0.58f;
            default -> 0.83f;
        };
    }

    /**
     * Governs the pre-detonation "Ma" Vacuum Implosion singularity radius fraction ({@code radius * scale})
     * across {@code t in [18.8, 28.4]}: briefly flares wide on vertical pillar strike ({@code 18.8..21.2}),
     * then violently pinches inward to a scorching white-gold pinpoint ({@code 0.54 -> 0.11}) right before detonation.
     */
    public static float computeExplosionImplosionCoreScale(float t) {
        if (t < 18.8f || t >= 28.4f) {
            return 0.0f;
        }
        if (t < 21.2f) {
            float p = Mth.clamp((t - 18.8f) / 2.4f, 0.0f, 1.0f);
            return Mth.lerp(easeOutCubic(p), 0.16f, 0.54f);
        }
        if (t < 27.6f) {
            float p = Mth.clamp((t - 21.2f) / 6.4f, 0.0f, 1.0f);
            float squeeze = p * p * (0.45f + 0.55f * p);
            return Mth.lerp(squeeze, 0.54f, 0.11f);
        }
        float holdP = Mth.clamp((t - 27.6f) / 0.8f, 0.0f, 1.0f);
        return Mth.lerp(holdP, 0.11f, 0.08f);
    }

    /**
     * Evaluates the sculpted 3D Wilson Mach Condensation Cloud Toroid profile for Stage 4 Explosion detonation.
     * Writes {@code [centerY, majorRadius, tubeRadius, alpha]} into {@code out[0..3]}.
     */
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
        float p = Mth.clamp((dt - startDt) / duration, 0.0f, 1.0f);
        float fadeInEnd = isCrown ? 0.08f : 0.07f;
        float fadeOutStart = isCrown ? 0.42f : 0.48f;
        float fadeIn = Mth.clamp(p / fadeInEnd, 0.0f, 1.0f);
        fadeIn = fadeIn * fadeIn * (3.0f - 2.0f * fadeIn);
        float fadeOutT = Mth.clamp((p - fadeOutStart) / (1.0f - fadeOutStart), 0.0f, 1.0f);
        float fadeOut = 1.0f - (fadeOutT * fadeOutT * (3.0f - 2.0f * fadeOutT));
        float alpha = fadeIn * fadeOut;

        double grow = Math.pow(p, isCrown ? 0.48d : 0.52d);
        float riseEase = easeOutCubic(p);
        float tubeGrowT = Mth.clamp(p / (isCrown ? 0.42f : 0.45f), 0.0f, 1.0f);
        float tubeGrow = tubeGrowT * tubeGrowT * (3.0f - 2.0f * tubeGrowT);
        float tubeThinT = Mth.clamp((p - (isCrown ? 0.58f : 0.62f)) / (isCrown ? 0.42f : 0.38f), 0.0f, 1.0f);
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

    /**
     * Pure validation rule for Barrage auto-target caching: requires same dimension, valid 4-tick TTL window
     * (rejecting time rollbacks), live target within max range, and forward aim cone alignment (>= 0.20 dot).
     */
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

    /**
     * Scales spell damage when damaging another player in PvP.
     * Guards against NaN/Infinity/negative multipliers and never scales non-PvP targets.
     */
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

    /**
     * Checks whether a normalized dimension ID appears in a configured blacklist set.
     */
    public static boolean isDimensionBlocked(String dimensionId, java.util.Set<String> disabledSet) {
        if (dimensionId == null || dimensionId.isEmpty() || disabledSet == null || disabledSet.isEmpty()) {
            return false;
        }
        return disabledSet.contains(dimensionId.trim().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Pure refresh rule for the 1Hz (20-tick) FlightManaDrainEvent cache: refreshes immediately
     * on dimension change, tick rollback, or when 20 ticks have elapsed since the last sample.
     */
    public static boolean shouldRefreshFlightDrainEvent(boolean sameDimension, long nowTick, long lastSampleTick) {
        return !sameDimension || nowTick < lastSampleTick || (nowTick - lastSampleTick) >= 20L;
    }

    /**
     * Determines whether a defense barrier should stop a Zoltraak beam trajectory and protect behind-barrier
     * splash targets. Honors {@code DefenseBarrierAbsorbEvent} cancellation / zero-absorb overrides:
     * a damaging beam passes completely through whenever {@code absorbedEquivalent <= 0.0f}.
     */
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

    /**
     * Computes the parabolic Explosion crater radius without forcing small radii (< 5.55) up to 4 blocks.
     */
    public static double computeExplosionCraterRadius(double resolvedRadius) {
        if (!Double.isFinite(resolvedRadius) || resolvedRadius <= 0.01d) {
            return 0.0d;
        }
        return Math.min(resolvedRadius, Math.max(1.0d, resolvedRadius * 0.72d));
    }

    /**
     * Returns the visual impact VFX duration in ticks for Zoltraak impacts:
     * {@code 96.0f} for Great Zoltraak (matching its sustained beam and Phase 3 Orbital Panorama cutscene)
     * and {@code 26.0f} for Standard / Corrupted Zoltraak.
     */
    public static float computeZoltraakImpactDuration(boolean isLarge) {
        return isLarge ? 96.0f : 26.0f;
    }

    /**
     * Computes Great Zoltraak visual beam-head speed (blocks/tick) scaled so close targets slam in ~4-6 ticks
     * while 120-256m long-range shots arrive by {@code rawAge = 42t} — 6 ticks BEFORE Great Cutscene Phase 3
     * (Orbital Impact Panorama) cuts to the impact site at {@code t = 48t} and well before fade-out.
     */
    public static double computeGreatZoltraakBeamSpeed(double beamLength) {
        double safeLen = (Double.isFinite(beamLength) && beamLength > 0.0d) ? beamLength : 0.0d;
        return Math.max(5.5d, safeLen / 22.0d);
    }

    /**
     * Clamps Great Zoltraak visual impact VFX duration to the exact remaining lifetime before entity discard
     * at {@link #LARGE_BEAM_LIFETIME} ({@code 126t}) so pyroclast, Fresnel domes, and Mach collar always finish
     * fading cleanly to {@code 0.0} alpha instead of popping out mid-explosion on long-range shots.
     */
    public static float computeGreatZoltraakImpactDuration(float impactTimeTicks) {
        float defaultDur = computeZoltraakImpactDuration(true);
        if (!Float.isFinite(impactTimeTicks)) {
            return defaultDur;
        }
        float remaining = (float) LARGE_BEAM_LIFETIME - Math.max(20.0f, impactTimeTicks);
        return Mth.clamp(remaining, 12.0f, defaultDur);
    }

    /**
     * Studio MADHOUSE 24fps Great Zoltraak Beam Width Curve ({@code release = rawAge - 20.0}):
     * - Smear Launch ({@code 0..4t}): erupts at 135% monumental thickness, snapping cleanly to 100%
     * - Full-Power Sustain ({@code 4..80t}): rock-steady 100% architectural pillar
     * - Exponential Ease-Out Pinch-Off ({@code 80..94t}): collapses sharply into a razor thread, vanishing
     *   12 ticks before entity discard ({@code t = 126t}) so the colossal magic circle lingers in Residual Glow
     */
    public static float animeGreatBeamWidthScale(float release) {
        if (!Float.isFinite(release) || release < 0.0F || release >= 94.0F) {
            return 0.0F;
        }
        if (release < 4.0F) {
            float p = smooth01(release / 4.0F);
            return Mth.lerp(p, 1.35F, 1.00F);
        }
        if (release < 80.0F) {
            return 1.00F;
        }
        float decayT = release - 80.0F;
        float expPinch = (float) Math.exp(-decayT * 0.24F);
        float cutoff = 1.0F - smooth01((release - 90.0F) / 4.0F);
        return expPinch * cutoff;
    }

    /**
     * Great Zoltraak Beam Energy / Opacity Curve paired with {@link #animeGreatBeamWidthScale}:
     * Full brilliance across {@code 0..80t}, then smooth exponential decay vanishing cleanly at {@code release = 94t}.
     */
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
        return Mth.clamp(expCurve * tailCut, 0.0F, 1.0F);
    }

    /**
     * Computes the Great Zoltraak pre-release focal mana compression envelope across {@code rawAge in [0, 20]}:
     * smoothly swells from {@code 0.0 -> 1.0} over {@code 0..13} ticks, then sharply pinches down to
     * {@code 0.28} over {@code 13..20} ticks right before the monumental pillar discharges.
     * Returns {@code 0.0f} outside {@code [0, 20]}.
     */
    public static float computeGreatZoltraakChargePinch(float rawAge) {
        if (!Float.isFinite(rawAge) || rawAge <= 0.0f || rawAge >= 20.0f) {
            return 0.0f;
        }
        if (rawAge < 13.0f) {
            return easeOutCubic(rawAge / 13.0f);
        }
        float squeezeP = Mth.clamp((rawAge - 13.0f) / 7.0f, 0.0f, 1.0f);
        float pinchCurve = squeezeP * squeezeP * (0.40f + 0.60f * squeezeP);
        return Mth.lerp(pinchCurve, 1.0f, 0.28f);
    }

    /**
     * Evaluates the ground-hugging Mach vapor/condensation collar ({@code shellKind = 1.0}) metrics for
     * {@code ZoltraakImpactFx} without heap allocations. Writes {@code [radius, height, alpha]} into {@code out[0..2]}.
     */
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
        float p = Mth.clamp(progress / 0.88f, 0.0f, 1.0f);
        float fadeIn = smooth01(p / 0.09f);
        float fadeOut = 1.0f - smooth01((p - 0.34f) / 0.66f);
        double expand = Math.pow(p, 0.50d);
        double safeScale = Math.max(0.25d, sizeScale);

        out[0] = (2.6d + 9.4d * expand) * safeScale;
        out[1] = (1.15d + 1.85d * Math.pow(p, 0.42d)) * (1.0d - 0.28d * p) * safeScale;
        out[2] = fadeIn * fadeOut * 0.88d;
    }

    /**
     * Smoothly scales the first-person right-hand Staff-to-Crosshair visual perspective offset
     * down to {@code 0.0} at point-blank ranges ({@code <= 1.2m}) and up to {@code 1.0} beyond {@code 4.2m}
     * so close-up wall shots never visually skew off the crosshair.
     */
    public static double computeFirstPersonStaffOffsetScale(double beamReach) {
        if (!Double.isFinite(beamReach) || beamReach <= 1.2d) {
            return 0.0d;
        }
        float t = Mth.clamp((float) ((beamReach - 1.2d) / 3.0d), 0.0f, 1.0f);
        return (double) smooth01(t);
    }

    // =========================================================================
    // 16-Bit Pixel-Art HUD Helpers (Qual Boss Bar, Unified Spiegel Bar & Flight HUD)
    // =========================================================================

    /** Compact 0.80x boss bar GUI scale (228px * 0.80 = 182.4px, matching Vanilla's 182px boss bar & hotbar column). */
    public static final float BOSS_HUD_SCALE = 0.80f;

    /** Vertical BossHealthOverlay increment for compact 0.80x boss bars (fits 2+ stacked bosses inside guiHeight / 3). */
    public static final int COMPACT_BOSS_STACK_INCREMENT = 38;

    private static final float BOSS_TRAIL_DECAY_PER_SEC = 0.36f;

    /**
     * Computes the flush-top vertical anchor for a compact boss bar from Vanilla's {@code event.getY()} (starts at 12).
     */
    public static int computeCompactBossTopY(int eventY) {
        return Math.max(2, eventY - 10);
    }

    /**
     * Decides whether the unified single Spiegel encounter bar should spotlight {@code SpiegelCoreEntity}
     * as the primary gauge instead of {@code FrierenEchoEntity}:
     * <ul>
     *   <li>{@code true} when Core is {@code EXPOSED}, when no Echo is currently active, or briefly right after
     *       a stealth Blindspot Strike damages the Core;</li>
     *   <li>{@code false} while Echo is active and Core is merely shielded or waiting in an untouched Blindspot window.</li>
     * </ul>
     */
    public static boolean shouldFocusSpiegelCoreInUnifiedBar(
            boolean coreExposed,
            boolean echoActive,
            boolean coreBlindspotHitFocus
    ) {
        return coreExposed || !echoActive || coreBlindspotHitFocus;
    }

    /**
     * Formats the inline secondary HP readout paired with the 5x7 pixel-art crystal gem on the right wing
     * of the unified Spiegel boss bar (e.g. {@code "30/30"}, {@code "30"} when horizontal space is tight,
     * or {@code "100%"} when only progress percentage is available).
     */
    public static String formatUnifiedSpiegelSecondaryHp(
            int curHp,
            int maxHp,
            int fallbackPct,
            boolean compactTight
    ) {
        if (curHp < 0 || maxHp <= 0) {
            return Mth.clamp(fallbackPct, 0, 100) + "%";
        }
        int safeCur = Math.max(0, curHp);
        int safeMax = Math.max(1, maxHp);
        return compactTight ? Integer.toString(safeCur) : (safeCur + "/" + safeMax);
    }

    /**
     * Advances a boss bar delayed damage trail cleanly toward {@code currentProgress}
     * (NaN-safe, instant catch-up on heal, clamped delta time up to 0.5s).
     */
    public static float advanceBossDamageTrail(float prevTrail, float currentProgress, float dtSeconds, boolean holdActive) {
        float clampedTarget = Float.isFinite(currentProgress) ? Mth.clamp(currentProgress, 0.0f, 1.0f) : 0.0f;
        float clampedPrev = Float.isFinite(prevTrail) ? Mth.clamp(prevTrail, 0.0f, 1.0f) : clampedTarget;
        if (clampedTarget >= clampedPrev) {
            return clampedTarget;
        }
        if (holdActive || !Float.isFinite(dtSeconds) || dtSeconds <= 0.0f) {
            return clampedPrev;
        }
        return Math.max(clampedTarget, clampedPrev - BOSS_TRAIL_DECAY_PER_SEC * Math.min(dtSeconds, 0.5f));
    }

    /**
     * Resolves the Qual Boss Bar phase label for the obsidian Phase Pill badge.
     */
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

    /**
     * Resolves the Frieren Echo Boss Bar status label for the Spiegel crystal Phase Pill badge.
     */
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

    /**
     * Resolves the Spiegel Core Crystal Boss Bar status label for the crystal integrity Pill badge.
     */
    public static String resolveSpiegelCoreStatusLabel(boolean exposed, int exposedSeconds, boolean blindspot) {
        if (exposed) {
            return "EXPOSED " + Math.max(1, exposedSeconds) + "s";
        }
        if (blindspot) {
            return "BLINDSPOT!";
        }
        return "SHIELDED";
    }

    /**
     * Selects the Flight HUD mana state tier: 0 = healthy cyan, 1 = warning amber, 2 = critical crimson.
     */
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

    /**
     * Computes the vertical screen anchor for the Flight Magic Status HUD so it never collides
     * with Vanilla Hotbar/Hearts/Armor/Hunger/Air or Iron's Spellbooks Mana Bar.
     */
    public static int computeFlightHudY(int guiHeight, boolean creativeOrSpectator, boolean extraStatusRows) {
        if (creativeOrSpectator) {
            return Math.max(8, guiHeight - 52);
        }
        int baseOffset = extraStatusRows ? 102 : 92;
        return Math.max(8, guiHeight - baseOffset);
    }

    /**
     * Resolves the 16-bit custom tooltip frame theme band index for an item or spell scroll:
     * {@code 0 = FRIEREN}, {@code 1 = QUAL}, {@code 2 = GARGANTUA}, {@code 3 = EXPLOSION},
     * {@code 4 = SPIEGEL}, or {@code -1} for non-mod items (which must retain default tooltips untouched).
     */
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
