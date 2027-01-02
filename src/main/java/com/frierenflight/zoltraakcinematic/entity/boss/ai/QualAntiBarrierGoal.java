// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * QualAntiBarrierGoal — Anti-Barrier Intelligence &amp; Tactical Adaptation.
 * Flanks directional barriers via Shadow Blink and applies focused pressure against 360-degree domes.
 */
public class QualAntiBarrierGoal extends Goal {
    private final QualBossEntity qual;
    private int blinkCooldown = 60;
    private int pressureTimer = 40;

    public QualAntiBarrierGoal(QualBossEntity qual) {
        this.qual = qual;
        this.setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public boolean canUse() {
        if (this.qual.isCataclysmicCharging()) {
            return false;
        }
        LivingEntity target = this.qual.getTarget();
        if (target == null || !target.isAlive() || this.qual.getPhase() < 2) {
            return false;
        }

        DefenseBarrierEntity barrier = DefenseBarrierEntity.find(target);
        return barrier != null && barrier.active();
    }

    @Override
    public boolean canContinueToUse() {
        return !this.qual.isCataclysmicCharging() && canUse();
    }

    @Override
    public void tick() {
        if (this.qual.isCataclysmicCharging()) return;
        LivingEntity target = this.qual.getTarget();
        if (target == null || !target.isAlive()) return;

        DefenseBarrierEntity barrier = DefenseBarrierEntity.find(target);
        if (barrier == null || !barrier.active()) return;

        this.qual.getLookControl().setLookAt(target, 40.0f, 40.0f);

        if (barrier.mode() == DefenseBarrierEntity.MODE_DIRECTIONAL) {
            handleDirectionalShieldTactics(target, barrier);
        } else if (barrier.mode() == DefenseBarrierEntity.MODE_DOME) {
            handleDomeTactics(target, barrier);
        }
    }

    private void handleDirectionalShieldTactics(LivingEntity target, DefenseBarrierEntity barrier) {
        if (this.blinkCooldown > 0) {
            if (!this.qual.shouldSkipActionTick()) {
                this.blinkCooldown--;
            }
            return;
        }

        Vec3 barrierNorm = barrier.normal();
        Vec3 qualToTarget = target.position().subtract(this.qual.position()).normalize();

        boolean facingShieldFront = qualToTarget.dot(barrierNorm) < 0.2;

        if (facingShieldFront && !this.qual.isCasting()) {
            executeShadowBlink(target);
            this.blinkCooldown = 90 + this.qual.getRandom().nextInt(40);
        }
    }

    private void executeShadowBlink(LivingEntity target) {
        if (!(this.qual.level() instanceof ServerLevel serverLevel)) return;

        Vec3 horizLook = Vec3.directionFromRotation(0.0F, target.getYRot()).normalize();
        Vec3 flankRight = new Vec3(-horizLook.z, 0.0, horizLook.x);
        double blinkDistance = 7.5 + this.qual.getRandom().nextDouble() * 2.5;
        double flankDist = blinkDistance * 0.78;

        Vec3[] candidates = new Vec3[] {
                target.position().subtract(horizLook.scale(blinkDistance)).add(0, 1.5, 0),
                target.position().subtract(horizLook.scale(blinkDistance)).add(0, 2.5, 0),
                target.position().subtract(horizLook.scale(blinkDistance)).add(0, 0.5, 0),
                target.position().add(flankRight.scale(flankDist)).add(0, 1.5, 0),
                target.position().subtract(flankRight.scale(flankDist)).add(0, 1.5, 0),
                target.position().add(0, 3.5, 0),
                target.position().add(0, 2.5, 0)
        };

        Vec3 destination = null;
        for (Vec3 candidate : candidates) {
            BlockPos base = BlockPos.containing(candidate);
            if (hasVerticalClearance(serverLevel, base)) {
                destination = candidate;
                break;
            }
        }
        if (destination == null) {
            return;
        }

        serverLevel.playSound(null, this.qual.blockPosition(), ModCinematicSounds.QUAL_TELEPORT.get(), SoundSource.HOSTILE, 1.5f, 0.95f);

        this.qual.teleportTo(destination.x, destination.y, destination.z);
        this.qual.triggerTeleportFlash();

        serverLevel.playSound(null, this.qual.blockPosition(), ModCinematicSounds.QUAL_TELEPORT.get(), SoundSource.HOSTILE, 1.5f, 1.05f);

        this.qual.getLookControl().setLookAt(target, 180.0f, 180.0f);

        int beamLevel = phaseBeamLevel();
        if (this.qual.getRandom().nextFloat() < 0.7f) {
            this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), beamLevel);
            this.qual.setCombatRecovery(50);
        } else {
            this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
            this.qual.setCombatRecovery(120);
        }
    }

    private int phaseBeamLevel() {
        int phase = this.qual.getPhase();
        if (phase >= 4) return 10;
        if (phase == 3) return 8;
        return 6;
    }

    private static boolean hasVerticalClearance(ServerLevel level, BlockPos base) {
        if (!level.isLoaded(base) || base.getY() <= level.getMinY() + 1 || base.getY() >= level.getMaxY() - 3) {
            return false;
        }
        for (int dy = 0; dy < 3; dy++) {
            BlockPos p = base.above(dy);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void handleDomeTactics(LivingEntity target, DefenseBarrierEntity barrier) {
        if (this.qual.getRandom().nextFloat() < 0.70f) {
            List<Player> allies = this.qual.level().getEntitiesOfClass(
                    Player.class,
                    this.qual.getBoundingBox().inflate(36.0),
                    p -> p != target && !p.isSpectator() && !p.isCreative() && p.isAlive()
            );

            for (Player ally : allies) {
                DefenseBarrierEntity allyBarrier = DefenseBarrierEntity.find(ally);
                boolean isProtected = allyBarrier != null && allyBarrier.active();
                if (!isProtected) {
                    this.qual.setTarget(ally);
                    this.qual.faceTargetDirectly(ally);
                    if (!this.qual.isCasting()) {
                        if (this.qual.getRandom().nextFloat() < 0.6f) {
                            this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), phaseBeamLevel());
                            this.qual.setCombatRecovery(50);
                        } else {
                            this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                            this.qual.setCombatRecovery(120);
                        }
                    }
                    this.pressureTimer = 65 + this.qual.getRandom().nextInt(25);
                    return;
                }
            }
        }

        if (this.pressureTimer > 0) {
            if (!this.qual.shouldSkipActionTick()) {
                this.pressureTimer--;
            }
            return;
        }

        if (!this.qual.isCasting()) {
            if (this.qual.getRandom().nextFloat() < 0.60f) {
                this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                this.qual.setCombatRecovery(120);
                this.pressureTimer = 95 + this.qual.getRandom().nextInt(25);
            } else {
                this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), phaseBeamLevel());
                this.qual.setCombatRecovery(55);
                this.pressureTimer = 65 + this.qual.getRandom().nextInt(20);
            }
        }
    }
}
