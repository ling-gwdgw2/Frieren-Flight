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

    private SpellMath() {}

    /**
     * Computes the 3D world-space Kerr spin axis (~5.8 deg Interstellar grazing angle + ~3.8 deg roll)
     * relative to the caster's line of sight toward {@code targetPos}, safely handling degenerate vertical/zero vectors.
     */
    public static Vec3 computeGargantuaSpinAxis(Vec3 eyePos, Vec3 lookVec, Vec3 targetPos) {
        Vec3 toHole = targetPos.subtract(eyePos);
        Vec3 fallbackLook = lookVec.lengthSqr() > 1.0e-5d ? lookVec.normalize() : new Vec3(0.0d, 0.0d, 1.0d);
        Vec3 toHoleDir = toHole.lengthSqr() > 1.0e-4d ? toHole.normalize() : fallbackLook;
        Vec3 worldUp = new Vec3(0.0d, 1.0d, 0.0d);
        Vec3 holeRight = toHoleDir.cross(worldUp);
        if (holeRight.lengthSqr() < 1.0e-5d) {
            holeRight = new Vec3(1.0d, 0.0d, 0.0d);
        } else {
            holeRight = holeRight.normalize();
        }
        Vec3 holeUpRaw = holeRight.cross(toHoleDir);
        Vec3 holeUp = holeUpRaw.lengthSqr() < 1.0e-5d ? worldUp : holeUpRaw.normalize();

        double rollRad = Math.toRadians(3.8d);
        Vec3 tiltedUp = holeUp.scale(Math.cos(rollRad)).add(holeRight.scale(Math.sin(rollRad)));
        double grazingRad = Math.toRadians(5.8d);
        Vec3 axisRaw = tiltedUp.scale(Math.cos(grazingRad)).subtract(toHoleDir.scale(Math.sin(grazingRad)));
        return axisRaw.lengthSqr() < 1.0e-5d ? worldUp : axisRaw.normalize();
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
        return mode == ZoltraakMode.LARGE ? LARGE_BEAM_LIFETIME : DEFAULT_BEAM_LIFETIME;
    }

    public static float computeBeamVisualAge(ZoltraakMode mode, float rawAge) {
        if (mode == ZoltraakMode.LARGE) {
            if (rawAge < 20.0F) {
                return Mth.clamp(rawAge * 14.0F / 20.0F, 0.0F, 14.0F);
            }
            return rawAge < 100.0F
                    ? 14.0F + (rawAge - 20.0F) * 9.0F / 80.0F
                    : Mth.clamp(23.0F + (rawAge - 100.0F) * 23.0F / 26.0F, 23.0F, 46.0F);
        }
        return Mth.clamp(
                rawAge < (float) mode.charge
                        ? rawAge * 14.0F / (float) mode.charge
                        : 14.0F + (rawAge - (float) mode.charge) * 9.0F / (float) mode.pulse,
                0.0F, 46.0F);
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
}
