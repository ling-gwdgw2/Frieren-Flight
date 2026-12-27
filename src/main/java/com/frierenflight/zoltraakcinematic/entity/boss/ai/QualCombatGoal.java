// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.List;

/**
 * 📜 QualCombatGoal — 4-Phase Combat Progression Spellcasting AI.
 *
 * Implements Qual's canonical attack cadence:
 * - Phase 1 (Probing Stance): Precise single Corrupted Zoltraak beams
 * - Phase 2 (Demonic Barrage): 24-circle Corrupted Phalanx Barrage
 * - Phase 3 (Tactical Adaptation): High-tempo alternating barrages and beams
 * - Phase 4 (Overdrive): Relentless pressure between Cataclysmic cooldowns
 * - Multi-Player Awareness: Alternates attention among multiple active challengers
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
        if (qual.isCataclysmicCharging()) return false;
        LivingEntity target = qual.getTarget();
        return target != null && target.isAlive();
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

        qual.getLookControl().setLookAt(target, 35.0f, 35.0f);

        int externalDelay = qual.consumeCombatRecovery();
        if (externalDelay > 0) {
            attackTimer = Math.max(attackTimer, externalDelay);
        }

        if (!qual.isCasting()) {
            if (attackTimer > 0) {
                if (!qual.shouldSkipActionTick()) {
                    attackTimer--;
                }
            } else {
                executeAttack(target);
            }
        }
    }

    private void executeAttack(LivingEntity target) {
        int phase = qual.getPhase();

        switch (phase) {
            case 1 -> {
                // Phase 1: Probing Stance — Single Corrupted Zoltraak (Lv 4 -> 24 base)
                qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 4);
                attackTimer = 75 + qual.getRandom().nextInt(30); // ~3.75 - 5.25s
            }
            case 2 -> {
                // Phase 2: Demonic Barrage Matrix (Lv 6 -> 28 base)
                if (qual.getRandom().nextFloat() < 0.60f) {
                    qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                    attackTimer = calculateRecoveryWindow();
                } else {
                    qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 6);
                    attackTimer = 70 + qual.getRandom().nextInt(30); // ~3.5 - 5.0s
                }
            }
            case 3 -> {
                // Phase 3: Tactical Adaptation (Lv 8 -> 32 base)
                if (qual.getRandom().nextFloat() < 0.55f) {
                    qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                    attackTimer = calculateRecoveryWindow();
                } else {
                    qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 8);
                    attackTimer = 65 + qual.getRandom().nextInt(30); // ~3.25 - 4.75s
                }
            }
            case 4 -> {
                // Phase 4: Overdrive Sustained Fire (Lv 10 -> 36 base; 30% Large 48.6)
                if (qual.getRandom().nextFloat() < 0.50f) {
                    qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
                    attackTimer = calculateRecoveryWindow();
                } else {
                    qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), 10);
                    attackTimer = 60 + qual.getRandom().nextInt(30); // ~3.0 - 4.5s
                }
            }
        }

        // Multiplayer Tactical Cycling: evaluate switching target between spell volleys
        considerTargetSwitch(target);
    }

    private int calculateRecoveryWindow() {
        int min = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualRestMinTicks();
        int max = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualRestMaxTicks();
        int delta = Math.max(1, max - min);
        return min + qual.getRandom().nextInt(delta);
    }

    /**
     * In multiplayer encounters, periodically alternates attention between active challengers.
     * Prevents tunnel vision and ensures all players in the raid remain engaged.
     */
    private void considerTargetSwitch(LivingEntity currentTarget) {
        if (qual.getRandom().nextFloat() > 0.45f) {
            return;
        }

        List<Player> challengers = qual.level().getEntitiesOfClass(
                Player.class,
                qual.getBoundingBox().inflate(48.0),
                p -> p != currentTarget && !p.isSpectator() && !p.isCreative() && p.isAlive()
        );

        if (challengers.isEmpty()) {
            return;
        }

        Player newTarget;
        if (qual.getRandom().nextBoolean()) {
            // Find closest challenger
            challengers.sort((a, b) -> Double.compare(qual.distanceToSqr(a), qual.distanceToSqr(b)));
            newTarget = challengers.get(0);
        } else {
            // Pick a random challenger
            newTarget = challengers.get(qual.getRandom().nextInt(challengers.size()));
        }

        if (newTarget != null && newTarget.isAlive()) {
            qual.setTarget(newTarget);
            qual.faceTargetDirectly(newTarget);
        }
    }
}
