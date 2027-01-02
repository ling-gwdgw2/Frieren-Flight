// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;

/**
 * QualCombatGoal — 4-Phase Combat Progression Spellcasting AI.
 */
public class QualCombatGoal extends Goal {
    private final QualBossEntity qual;
    private int attackTimer = 35;

    public QualCombatGoal(QualBossEntity qual) {
        this.qual = qual;
        this.setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public boolean canUse() {
        if (this.qual.isCataclysmicCharging()) return false;
        LivingEntity target = this.qual.getTarget();
        return target != null && target.isAlive();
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

        this.qual.getLookControl().setLookAt(target, 35.0f, 35.0f);

        int externalDelay = this.qual.consumeCombatRecovery();
        if (externalDelay > 0) {
            this.attackTimer = Math.max(this.attackTimer, externalDelay);
        }

        if (!this.qual.isCasting()) {
            if (this.attackTimer > 0) {
                if (!this.qual.shouldSkipActionTick()) {
                    this.attackTimer--;
                }
            } else {
                executeAttack(target);
            }
        }
    }

    private void executeAttack(LivingEntity target) {
        int phase = this.qual.getPhase();

        switch (phase) {
            case 1 -> {
                this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 4);
                this.attackTimer = 75 + this.qual.getRandom().nextInt(30);
            }
            case 2 -> {
                if (this.qual.getRandom().nextFloat() < 0.60f) {
                    this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                    this.attackTimer = calculateRecoveryWindow();
                } else {
                    this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 6);
                    this.attackTimer = 70 + this.qual.getRandom().nextInt(30);
                }
            }
            case 3 -> {
                if (this.qual.getRandom().nextFloat() < 0.55f) {
                    this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                    this.attackTimer = calculateRecoveryWindow();
                } else {
                    this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 8);
                    this.attackTimer = 65 + this.qual.getRandom().nextInt(30);
                }
            }
            case 4 -> {
                if (this.qual.getRandom().nextFloat() < 0.50f) {
                    this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                    this.attackTimer = calculateRecoveryWindow();
                } else {
                    this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 10);
                    this.attackTimer = 60 + this.qual.getRandom().nextInt(30);
                }
            }
            default -> {
                this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 4);
                this.attackTimer = 75;
            }
        }

        considerTargetSwitch(target);
    }

    private int calculateRecoveryWindow() {
        int min = ZoltraakCinematicConfig.getQualRestMinTicks();
        int max = ZoltraakCinematicConfig.getQualRestMaxTicks();
        int delta = Math.max(1, max - min);
        return min + this.qual.getRandom().nextInt(delta);
    }

    private void considerTargetSwitch(LivingEntity currentTarget) {
        if (this.qual.getRandom().nextFloat() > 0.45f) {
            return;
        }

        List<Player> challengers = this.qual.level().getEntitiesOfClass(
                Player.class,
                this.qual.getBoundingBox().inflate(48.0),
                p -> p != currentTarget && !p.isSpectator() && !p.isCreative() && p.isAlive()
        );

        if (challengers.isEmpty()) {
            return;
        }

        Player newTarget;
        if (this.qual.getRandom().nextBoolean()) {
            challengers.sort((a, b) -> Double.compare(this.qual.distanceToSqr(a), this.qual.distanceToSqr(b)));
            newTarget = challengers.get(0);
        } else {
            newTarget = challengers.get(this.qual.getRandom().nextInt(challengers.size()));
        }

        if (newTarget != null && newTarget.isAlive()) {
            this.qual.setTarget(newTarget);
            this.qual.faceTargetDirectly(newTarget);
        }
    }
}
