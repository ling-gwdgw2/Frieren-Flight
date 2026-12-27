// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * 📜 QualAntiBarrierGoal — Anti-Barrier Intelligence & Tactical Adaptation.
 *
 * Demonstrates Qual's analytical demonic mastery:
 * 1. DIRECTIONAL SHIELD DETECTED:
 *    - Detects when the player raises a front-facing shield
 *    - Calculates the shielded angle: if attacking the front, Qual laughs and triggers "Shadow Blink"
 *    - Teleports 8–10 blocks behind the player's back to bypass the barrier completely!
 *    - Instantly casts Corrupted Zoltraak into the exposed back
 *
 * 2. 360-DEGREE DOME DETECTED:
 *    - Recognizes that there are no angular blind spots
 *    - Switches to "Focused Piercing Pressure" — casts heavy Corrupted Barrage and charged beams
 *      to rapidly exhaust the dome's structural absorption capacity!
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
        if (qual.isCataclysmicCharging()) {
            return false;
        }
        LivingEntity target = qual.getTarget();
        if (target == null || !target.isAlive() || qual.getPhase() < 2) {
            return false;
        }

        DefenseBarrierEntity barrier = DefenseBarrierEntity.find(target);
        return barrier != null && barrier.active();
    }

    @Override
    public boolean canContinueToUse() {
        return !qual.isCataclysmicCharging() && canUse();
    }

    @Override
    public void tick() {
        if (qual.isCataclysmicCharging()) return;
        LivingEntity target = qual.getTarget();
        if (target == null || !target.isAlive()) return;

        DefenseBarrierEntity barrier = DefenseBarrierEntity.find(target);
        if (barrier == null || !barrier.active()) return;

        qual.getLookControl().setLookAt(target, 40.0f, 40.0f);

        if (barrier.mode() == DefenseBarrierEntity.MODE_DIRECTIONAL) {
            handleDirectionalShieldTactics(target, barrier);
        } else if (barrier.mode() == DefenseBarrierEntity.MODE_DOME) {
            handleDomeTactics(target, barrier);
        }
    }

    /**
     * Executes Shadow Blink to flank or get behind a directional shield.
     */
    private void handleDirectionalShieldTactics(LivingEntity target, DefenseBarrierEntity barrier) {
        if (blinkCooldown > 0) {
            if (!qual.shouldSkipActionTick()) {
                blinkCooldown--;
            }
            return;
        }

        Vec3 barrierNorm = barrier.normal();
        Vec3 qualToTarget = target.position().subtract(qual.position()).normalize();

        // Check if Qual is facing into the shielded front arc (dot product < 0)
        boolean facingShieldFront = qualToTarget.dot(barrierNorm) < 0.2;

        if (facingShieldFront && !qual.isCasting()) {
            executeShadowBlink(target);
            blinkCooldown = 90 + qual.getRandom().nextInt(40); // 4.5s - 6.5s cooldown
        }
    }

    /**
     * Teleports behind the player with dark smoke VFX and fires immediately.
     */
    private void executeShadowBlink(LivingEntity target) {
        if (!(qual.level() instanceof ServerLevel serverLevel)) return;

        // Use horizontal yaw (not 3D pitch) so looking upward at flying Qual never aims Shadow Blink underground
        Vec3 horizLook = Vec3.directionFromRotation(0.0F, target.getYRot()).normalize();
        Vec3 flankRight = new Vec3(-horizLook.z, 0.0, horizLook.x);
        double blinkDistance = 7.5 + qual.getRandom().nextDouble() * 2.5;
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
            net.minecraft.core.BlockPos base = net.minecraft.core.BlockPos.containing(candidate);
            if (hasVerticalClearance(serverLevel, base)) {
                destination = candidate;
                break;
            }
        }
        // Abort teleport cleanly if every flank/rear/overhead spot is obstructed by solid terrain/ceilings
        if (destination == null) {
            return;
        }

        // Origin SFX
        serverLevel.playSound(null, qual.blockPosition(), ModCinematicSounds.QUAL_TELEPORT.get(), SoundSource.HOSTILE, 1.5f, 0.95f);

        // Teleport to flank/rear
        qual.teleportTo(destination.x, destination.y, destination.z);
        qual.triggerTeleportFlash();

        // Destination Materialization SFX
        serverLevel.playSound(null, qual.blockPosition(), ModCinematicSounds.QUAL_TELEPORT.get(), SoundSource.HOSTILE, 1.5f, 1.05f);

        // Immediately face player's exposed back
        qual.getLookControl().setLookAt(target, 180.0f, 180.0f);

        // Immediate punitive ambush cast scaled to current phase (with shared combat recovery to avoid double-casts)
        int beamLevel = phaseBeamLevel();
        if (qual.getRandom().nextFloat() < 0.7f) {
            qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), beamLevel);
            qual.setCombatRecovery(50);
        } else {
            qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
            qual.setCombatRecovery(120);
        }
    }

    private int phaseBeamLevel() {
        int phase = qual.getPhase();
        if (phase >= 4) return 10;
        if (phase == 3) return 8;
        return 6;
    }

    /** Verifies 3 full blocks of vertical clearance for Qual's 2.8-block tall bounding box. */
    private static boolean hasVerticalClearance(ServerLevel level, net.minecraft.core.BlockPos base) {
        if (!level.isLoaded(base) || base.getY() <= level.getMinBuildHeight() + 1 || base.getY() >= level.getMaxBuildHeight() - 3) {
            return false;
        }
        for (int dy = 0; dy < 3; dy++) {
            net.minecraft.core.BlockPos p = base.above(dy);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Executes continuous heavy pressure against 360-degree Geodesic Domes.
     * In multiplayer, also scans for exposed allies without active barriers to punish them!
     */
    private void handleDomeTactics(LivingEntity target, DefenseBarrierEntity barrier) {
        // Multi-player Tactical Check: If an ally is completely unprotected nearby, punish them!
        if (qual.getRandom().nextFloat() < 0.70f) {
            List<Player> allies = qual.level().getEntitiesOfClass(
                    Player.class,
                    qual.getBoundingBox().inflate(36.0),
                    p -> p != target && !p.isSpectator() && !p.isCreative() && p.isAlive()
            );

            for (Player ally : allies) {
                DefenseBarrierEntity allyBarrier = DefenseBarrierEntity.find(ally);
                boolean isProtected = allyBarrier != null && allyBarrier.active();
                if (!isProtected) {
                    qual.setTarget(ally);
                    qual.faceTargetDirectly(ally);
                    if (!qual.isCasting()) {
                        if (qual.getRandom().nextFloat() < 0.6f) {
                            qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), phaseBeamLevel());
                            qual.setCombatRecovery(50);
                        } else {
                            qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                            qual.setCombatRecovery(120);
                        }
                    }
                    pressureTimer = 65 + qual.getRandom().nextInt(25);
                    return;
                }
            }
        }

        if (pressureTimer > 0) {
            if (!qual.shouldSkipActionTick()) {
                pressureTimer--;
            }
            return;
        }

        if (!qual.isCasting()) {
            // Sustained barrage or phase-scaled beam to pressure dome capacity
            if (qual.getRandom().nextFloat() < 0.60f) {
                qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                qual.setCombatRecovery(120);
                pressureTimer = 95 + qual.getRandom().nextInt(25);
            } else {
                qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), phaseBeamLevel());
                qual.setCombatRecovery(55);
                pressureTimer = 65 + qual.getRandom().nextInt(20);
            }
        }
    }
}
