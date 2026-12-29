// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 3-Phase Combat AI for {@link FrierenEchoEntity}:
 * - Phase 1 (>60% HP): Zoltraak beams, Rapid Barrage, defensive hexagonal barriers, poised aerial strafing.
 * - Phase 2 (25%..60% HP): Higher tempo + water-mirror blink + Mana Detection Blindspot windows after volleys.
 * - Phase 3 (<=25% HP): Adds "Height of Magic" telegraphed telekinetic pressure crush.
 */
public class FrierenEchoCombatGoal extends Goal {

    private final FrierenEchoEntity echo;
    private int attackCooldown = 30;
    private int barrierCooldown = 80;
    private int heightOfMagicCooldown = 120;
    private int blinkCooldown = 100;
    private int castCycleCounter = 0;
    private boolean strafeClockwise = true;
    private int strafeFlipTimer = 60;

    public FrierenEchoCombatGoal(FrierenEchoEntity echo) {
        this.echo = echo;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.echo.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void tick() {
        LivingEntity target = this.echo.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        this.echo.getLookControl().setLookAt(target, 35.0f, 35.0f);

        if (this.echo.isStaggered() || this.echo.isHeightOfMagicCharging()) {
            this.echo.setDeltaMovement(this.echo.getDeltaMovement().scale(0.75d));
            return;
        }

        updateAerialPosition(target);

        if (this.barrierCooldown > 0) this.barrierCooldown--;
        if (this.heightOfMagicCooldown > 0) this.heightOfMagicCooldown--;
        if (this.blinkCooldown > 0) this.blinkCooldown--;

        // Deploy defensive hexagonal barrier proactively if unshielded and threatened
        if (this.barrierCooldown <= 0 && !this.echo.isCasting()
                && this.echo.level() instanceof ServerLevel sl
                && DefenseBarrierEntity.find(this.echo) == null
                && this.echo.distanceToSqr(target) < 22.0d * 22.0d) {
            int mode = this.echo.getPhase() >= 2 ? DefenseBarrierEntity.MODE_DOME : DefenseBarrierEntity.MODE_DIRECTIONAL;
            float hp = mode == DefenseBarrierEntity.MODE_DOME ? 45.0f : 60.0f;
            sl.addFreshEntity(DefenseBarrierEntity.create(sl, this.echo, hp, mode, 160));
            this.barrierCooldown = 220;
        }

        if (this.echo.isCasting()) {
            return;
        }

        if (this.attackCooldown > 0) {
            this.attackCooldown--;
            return;
        }

        int phase = this.echo.getPhase();
        this.echo.faceTargetDirectly(target);

        // Phase 3 signature: "Height of Magic" telekinetic crush
        if (phase >= 3 && this.heightOfMagicCooldown <= 0 && this.echo.distanceToSqr(target) <= 15.5d * 15.5d) {
            this.echo.beginHeightOfMagicTelegraph(target);
            this.heightOfMagicCooldown = 180;
            this.attackCooldown = 65;
            return;
        }

        // Phase 2+ tactical water-mirror short blink to maintain range
        if (phase >= 2 && this.blinkCooldown <= 0 && this.echo.distanceToSqr(target) < 7.0d * 7.0d) {
            performMirrorBlink(target);
            this.blinkCooldown = 140;
            this.attackCooldown = 25;
            return;
        }

        this.castCycleCounter++;
        boolean castBarrage = (phase == 1 && this.castCycleCounter % 3 == 0)
                || (phase >= 2 && this.echo.getRandom().nextFloat() < 0.50f);

        if (castBarrage) {
            this.echo.safeInitiateCastSpell(ModCinematicSpells.ZOLTRAAK_BARRAGE.get(), 1);
            this.attackCooldown = (phase >= 2) ? 75 : 95;
        } else {
            int beamLevel = phase == 1 ? 4 : (phase == 2 ? 6 : 8);
            this.echo.safeInitiateCastSpell(ModCinematicSpells.ZOLTRAAK.get(), beamLevel);
            this.attackCooldown = (phase >= 2) ? 55 : 70;
        }

        // Open anime-faithful Mana Detection Blindspot after major casts in Phase 2+
        if (phase >= 2 && (castBarrage || this.castCycleCounter % 2 == 0)) {
            this.echo.openBlindspotWindow(SpiegelEncounterMath.BLINDSPOT_WINDOW_TICKS);
        }
    }

    private void updateAerialPosition(LivingEntity target) {
        if (--this.strafeFlipTimer <= 0) {
            this.strafeClockwise = !this.strafeClockwise;
            this.strafeFlipTimer = 50 + this.echo.getRandom().nextInt(40);
        }
        Vec3 toTarget = target.position().subtract(this.echo.position());
        double horizDist = Math.sqrt(toTarget.x * toTarget.x + toTarget.z * toTarget.z);
        double desiredDist = 14.0d;
        double desiredY = target.getY() + 2.5d;

        Vec3 dir = horizDist > 0.01d
                ? new Vec3(toTarget.x / horizDist, 0.0d, toTarget.z / horizDist)
                : new Vec3(1.0d, 0.0d, 0.0d);
        Vec3 strafe = this.strafeClockwise
                ? new Vec3(-dir.z, 0.0d, dir.x)
                : new Vec3(dir.z, 0.0d, -dir.x);

        double radialSpeed = 0.0d;
        if (horizDist > desiredDist + 3.0d) {
            radialSpeed = 0.24d;
        } else if (horizDist < desiredDist - 3.0d) {
            radialSpeed = -0.22d;
        }
        double vy = Math.max(-0.18d, Math.min(0.18d, (desiredY - this.echo.getY()) * 0.12d));
        Vec3 vel = dir.scale(radialSpeed).add(strafe.scale(0.18d)).add(0.0d, vy, 0.0d);
        this.echo.setDeltaMovement(this.echo.getDeltaMovement().lerp(vel, 0.25d));
    }

    private void performMirrorBlink(LivingEntity target) {
        if (!(this.echo.level() instanceof ServerLevel sl)) {
            return;
        }
        Vec3 away = this.echo.position().subtract(target.position());
        Vec3 flat = new Vec3(away.x, 0.0d, away.z);
        if (flat.lengthSqr() < 0.01d) {
            flat = new Vec3(1.0d, 0.0d, 0.0d);
        } else {
            flat = flat.normalize();
        }
        Vec3 dest = this.echo.position().add(flat.scale(8.0d)).add(0.0d, 1.5d, 0.0d);
        if (sl.noCollision(this.echo, this.echo.getBoundingBox().move(dest.subtract(this.echo.position())))) {
            sl.playSound(null, this.echo.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.1f, 1.4f);
            this.echo.teleportTo(dest.x, dest.y, dest.z);
            this.echo.faceTargetDirectly(target);
        }
    }
}
