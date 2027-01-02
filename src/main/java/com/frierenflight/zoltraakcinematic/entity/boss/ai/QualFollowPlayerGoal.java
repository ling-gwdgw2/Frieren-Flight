// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * QualFollowPlayerGoal — 3D Aerial Flight, Pursuit &amp; Player Following AI.
 */
public class QualFollowPlayerGoal extends Goal {
    private final QualBossEntity qual;
    private double currentOrbitAngle;
    private int orbitDirection = 1;
    private int directionChangeTimer = 120;
    private int altitudeWobbleTimer = 0;
    private double altitudeOffset = 0.0;

    public QualFollowPlayerGoal(QualBossEntity qual) {
        this.qual = qual;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        this.currentOrbitAngle = qual.getRandom().nextDouble() * Math.PI * 2.0;
    }

    @Override
    public boolean canUse() {
        return this.qual.isAlive() && !this.qual.isCataclysmicCharging();
    }

    @Override
    public boolean canContinueToUse() {
        return this.qual.isAlive() && !this.qual.isCataclysmicCharging();
    }

    @Override
    public void tick() {
        LivingEntity combatTarget = this.qual.getTarget();

        if (combatTarget != null && combatTarget.isAlive()) {
            tickCombatFlight(combatTarget);
        } else {
            tickNonCombatFlight();
        }
    }

    private void tickCombatFlight(LivingEntity target) {
        this.qual.getLookControl().setLookAt(target, 35.0f, 35.0f);
        this.qual.faceTargetDirectly(target);

        double dist = this.qual.distanceTo(target);
        int phase = this.qual.getPhase();

        if (--this.altitudeWobbleTimer <= 0) {
            this.altitudeOffset = (this.qual.getRandom().nextDouble() - 0.5) * 2.0;
            this.altitudeWobbleTimer = 40 + this.qual.getRandom().nextInt(40);
        }

        double baseAltitude = (phase == 2) ? 8.5 : 5.0;
        double desiredAltitude = target.getY() + baseAltitude + this.altitudeOffset;

        if (dist > 20.0) {
            double pursuitX = target.getX();
            double pursuitZ = target.getZ();
            double pursuitY = adjustAltitudeForTerrain(pursuitX, desiredAltitude, pursuitZ);

            this.qual.getMoveControl().setWantedPosition(pursuitX, pursuitY, pursuitZ, 1.4);
        } else if (dist < 7.5) {
            Vec3 retreatDir = this.qual.position().subtract(target.position()).normalize();
            if (retreatDir.lengthSqr() < 0.01) {
                retreatDir = new Vec3(1, 0, 0);
            }
            double kiteX = target.getX() + retreatDir.x * 14.0;
            double kiteZ = target.getZ() + retreatDir.z * 14.0;
            double kiteY = adjustAltitudeForTerrain(kiteX, target.getY() + 6.0, kiteZ);

            this.qual.getMoveControl().setWantedPosition(kiteX, kiteY, kiteZ, 1.25);
        } else {
            if (--this.directionChangeTimer <= 0) {
                this.orbitDirection = (this.qual.getRandom().nextBoolean()) ? 1 : -1;
                this.directionChangeTimer = 100 + this.qual.getRandom().nextInt(80);
            }

            double desiredDistance = (phase == 2) ? 19.0 : 15.5;
            this.currentOrbitAngle += this.orbitDirection * 0.025;

            double targetX = target.getX() + Math.cos(this.currentOrbitAngle) * desiredDistance;
            double targetZ = target.getZ() + Math.sin(this.currentOrbitAngle) * desiredDistance;
            double targetY = adjustAltitudeForTerrain(targetX, desiredAltitude, targetZ);

            this.qual.getMoveControl().setWantedPosition(targetX, targetY, targetZ, 1.0);
        }
    }

    private void tickNonCombatFlight() {
        Player nearestPlayer = this.qual.level().getNearestPlayer(this.qual, 48.0);

        if (nearestPlayer != null && nearestPlayer.isAlive()) {
            this.qual.getLookControl().setLookAt(nearestPlayer, 30.0f, 30.0f);
            this.qual.faceTargetDirectly(nearestPlayer);

            double dist = this.qual.distanceTo(nearestPlayer);
            double targetY = nearestPlayer.getY() + 2.5;

            if (dist > 30.0) {
                double tx = nearestPlayer.getX();
                double tz = nearestPlayer.getZ();
                double ty = adjustAltitudeForTerrain(tx, targetY + 1.5, tz);
                this.qual.getMoveControl().setWantedPosition(tx, ty, tz, 1.35);
            } else if (dist > 6.0) {
                double followAngle = this.currentOrbitAngle;
                double tx = nearestPlayer.getX() + Math.cos(followAngle) * 4.5;
                double tz = nearestPlayer.getZ() + Math.sin(followAngle) * 4.5;
                double ty = adjustAltitudeForTerrain(tx, targetY, tz);
                this.qual.getMoveControl().setWantedPosition(tx, ty, tz, 1.05);
            } else {
                this.currentOrbitAngle += 0.015;
                double tx = nearestPlayer.getX() + Math.cos(this.currentOrbitAngle) * 4.5;
                double tz = nearestPlayer.getZ() + Math.sin(this.currentOrbitAngle) * 4.5;
                double ty = adjustAltitudeForTerrain(tx, targetY, tz);
                this.qual.getMoveControl().setWantedPosition(tx, ty, tz, 0.7);
            }
        } else {
            if (this.qual.tickCount % 50 == 0) {
                double wanderAngle = this.qual.getRandom().nextDouble() * Math.PI * 2.0;
                double wanderDist = 4.0 + this.qual.getRandom().nextDouble() * 5.0;
                double wx = this.qual.getX() + Math.cos(wanderAngle) * wanderDist;
                double wz = this.qual.getZ() + Math.sin(wanderAngle) * wanderDist;
                double wy = adjustAltitudeForTerrain(wx, this.qual.getY(), wz);

                this.qual.getMoveControl().setWantedPosition(wx, wy, wz, 0.6);
            }
        }
    }

    private double adjustAltitudeForTerrain(double x, double preferredY, double z) {
        int minY = this.qual.level().getMinY() + 1;
        int maxY = this.qual.level().getMaxY() - 4;
        LivingEntity refTarget = this.qual.getTarget();
        double anchorY = (refTarget != null && refTarget.isAlive()) ? refTarget.getY() + 1.0 : this.qual.getY();
        int scanStartY = Math.max(minY, Math.min(maxY, (int) Math.floor(Math.min(preferredY, anchorY + 1.0))));

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos(Math.floor(x), scanStartY, Math.floor(z));
        if (!this.qual.level().isLoaded(mpos)) {
            return preferredY;
        }

        boolean hasCeiling = false;
        double ceilingY = maxY;
        for (int up = 1; up <= 16 && scanStartY + up <= maxY; up++) {
            mpos.setY(scanStartY + up);
            if (!this.qual.level().isEmptyBlock(mpos)) {
                hasCeiling = true;
                ceilingY = scanStartY + up;
                break;
            }
        }

        if (hasCeiling) {
            double maxSafeY = ceilingY - 3.2;
            int floorScanStart = Math.max(minY, Math.min(maxY, (int) Math.floor(Math.min(preferredY, maxSafeY))));
            double groundY = floorScanStart - 20.0;
            for (int down = 0; down < 20 && floorScanStart - down >= minY; down++) {
                mpos.setY(floorScanStart - down);
                if (!this.qual.level().isEmptyBlock(mpos)) {
                    groundY = (floorScanStart - down) + 1.0;
                    break;
                }
            }
            double minSafeY = Math.min(maxSafeY, groundY + 1.5);
            return Math.max(minSafeY, Math.min(maxSafeY, preferredY));
        }

        int prefYInt = Math.max(minY, Math.min(maxY, (int) Math.floor(preferredY)));
        mpos.setY(prefYInt);
        int liftSteps = 0;
        while (liftSteps < 16 && mpos.getY() < maxY && !this.qual.level().isEmptyBlock(mpos)) {
            mpos.move(0, 1, 0);
            liftSteps++;
        }
        double clearY = mpos.getY();

        int steps = 0;
        while (steps < 20 && mpos.getY() > minY && this.qual.level().isEmptyBlock(mpos)) {
            mpos.move(0, -1, 0);
            steps++;
        }

        if (steps < 20) {
            double groundY = mpos.getY() + 1.0;
            return Math.max(clearY, groundY + 3.5);
        }
        return Math.max(preferredY, clearY);
    }
}
