// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * 📜 QualCataclysmicGoal — Phase 4 Ultimate: Cataclysmic Corrupted Barrage.
 *
 * Triggered when Qual is at critical health (HP < 20%):
 * 1. CHARGING STANCE (50 ticks / 2.5 seconds):
 *    - Qual hovers motionless with dark overdrive charge aura & warning resonance
 *    - Chronos Time Watch (DIG_SLOWDOWN) noticeably slows the charge countdown
 *
 * 2. OVERDRIVE BARRAGE RELEASE:
 *    - Unleashes an empowered 24-circle Corrupted Zoltraak Barrage (1.35x bolt power)
 *    - Fair, readable counterplay via Defense Barrier, dodging, or terrain cover
 *    - Cooldown: 20 seconds (400 ticks)
 */
public class QualCataclysmicGoal extends Goal {
    public static final int COOLDOWN_TICKS = 400;     // 20.0 seconds cooldown
    public static final float BARRAGE_DAMAGE_MULT = 1.35f; // Phase 4 empowered overdrive barrage multiplier
    private static final int CHARGE_DURATION = 50;    // 2.5 seconds telegraph

    private final QualBossEntity qual;
    private int cooldown = 120; // Initial delay upon entering Phase 4 (6.0s buffer)
    private int chargeTimer = 0;

    public QualCataclysmicGoal(QualBossEntity qual) {
        this.qual = qual;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public int getCooldown() {
        return this.cooldown;
    }

    public void setCooldown(int ticks) {
        int maxCooldown = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualCataclysmicCooldownTicks();
        this.cooldown = Math.min(maxCooldown, Math.max(0, ticks));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = qual.getTarget();
        if (target == null || !target.isAlive() || qual.getPhase() != 4) {
            return false;
        }

        if (cooldown > 0) {
            if (!qual.shouldSkipActionTick()) {
                cooldown--;
            }
            return false;
        }

        return !qual.isCasting();
    }

    @Override
    public void start() {
        this.chargeTimer = CHARGE_DURATION;
        qual.setCataclysmicCharging(true);
        if (qual.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, qual.blockPosition(), ModCinematicSounds.QUAL_CATACLYSMIC_CHARGE.get(), SoundSource.HOSTILE, 2.6f, 0.95f);
        }
    }

    @Override
    public void stop() {
        qual.setCataclysmicCharging(false);
    }

    @Override
    public boolean canContinueToUse() {
        if (chargeTimer <= 0) return false;
        LivingEntity target = qual.getTarget();
        if (target == null || !target.isAlive()) {
            Player nextPlayer = qual.level().getNearestPlayer(qual, 48.0);
            if (nextPlayer != null && nextPlayer.isAlive() && !nextPlayer.isCreative() && !nextPlayer.isSpectator()) {
                qual.setTarget(nextPlayer);
                qual.faceTargetDirectly(nextPlayer);
                return true;
            }
            return false;
        }
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = qual.getTarget();
        if (target == null) return;

        // Lock onto target during ultimate telegraph
        qual.getLookControl().setLookAt(target, 28.0f, 28.0f);
        qual.faceTargetDirectly(target);
        qual.setDeltaMovement(Vec3.ZERO);

        if (!qual.shouldSkipActionTick()) {
            chargeTimer--;
        }

        if (chargeTimer <= 0) {
            unleashCataclysmicBarrage(target);
            qual.setCataclysmicCharging(false);
            cooldown = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualCataclysmicCooldownTicks();
        }
    }

    private void unleashCataclysmicBarrage(LivingEntity target) {
        if (!(qual.level() instanceof ServerLevel serverLevel)) return;

        qual.faceTargetDirectly(target);
        qual.triggerTeleportFlash();
        serverLevel.playSound(null, qual.blockPosition(), ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 2.0f, 1.15f);

        qual.setCataclysmicBarrageEmpowered(true);
        qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
        qual.setCombatRecovery(Math.max(80, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualRestMinTicks()));
    }
}
