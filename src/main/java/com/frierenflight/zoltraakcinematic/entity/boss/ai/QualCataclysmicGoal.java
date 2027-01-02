// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss.ai;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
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
 * QualCataclysmicGoal — Phase 4 Ultimate: Cataclysmic Corrupted Barrage.
 */
public class QualCataclysmicGoal extends Goal {
    public static final int COOLDOWN_TICKS = 400;
    public static final float BARRAGE_DAMAGE_MULT = 1.35f;
    private static final int CHARGE_DURATION = 50;

    private final QualBossEntity qual;
    private int cooldown = 120;
    private int chargeTimer = 0;

    public QualCataclysmicGoal(QualBossEntity qual) {
        this.qual = qual;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public int getCooldown() {
        return this.cooldown;
    }

    public void setCooldown(int ticks) {
        int maxCooldown = ZoltraakCinematicConfig.getQualCataclysmicCooldownTicks();
        this.cooldown = Math.min(maxCooldown, Math.max(0, ticks));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.qual.getTarget();
        if (target == null || !target.isAlive() || this.qual.getPhase() != 4) {
            return false;
        }

        if (this.cooldown > 0) {
            if (!this.qual.shouldSkipActionTick()) {
                this.cooldown--;
            }
            return false;
        }

        return !this.qual.isCasting();
    }

    @Override
    public void start() {
        this.chargeTimer = CHARGE_DURATION;
        this.qual.setCataclysmicCharging(true);
        if (this.qual.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.qual.blockPosition(), ModCinematicSounds.QUAL_CATACLYSMIC_CHARGE.get(), SoundSource.HOSTILE, 2.6f, 0.95f);
        }
    }

    @Override
    public void stop() {
        this.qual.setCataclysmicCharging(false);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.chargeTimer <= 0) return false;
        LivingEntity target = this.qual.getTarget();
        if (target == null || !target.isAlive()) {
            Player nextPlayer = this.qual.level().getNearestPlayer(this.qual, 48.0);
            if (nextPlayer != null && nextPlayer.isAlive() && !nextPlayer.isCreative() && !nextPlayer.isSpectator()) {
                this.qual.setTarget(nextPlayer);
                this.qual.faceTargetDirectly(nextPlayer);
                return true;
            }
            return false;
        }
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.qual.getTarget();
        if (target == null) return;

        this.qual.getLookControl().setLookAt(target, 28.0f, 28.0f);
        this.qual.faceTargetDirectly(target);
        this.qual.setDeltaMovement(Vec3.ZERO);

        if (!this.qual.shouldSkipActionTick()) {
            this.chargeTimer--;
        }

        if (this.chargeTimer <= 0) {
            unleashCataclysmicBarrage(target);
            this.qual.setCataclysmicCharging(false);
            this.cooldown = ZoltraakCinematicConfig.getQualCataclysmicCooldownTicks();
        }
    }

    private void unleashCataclysmicBarrage(LivingEntity target) {
        if (!(this.qual.level() instanceof ServerLevel serverLevel)) return;

        this.qual.faceTargetDirectly(target);
        this.qual.triggerTeleportFlash();
        serverLevel.playSound(null, this.qual.blockPosition(), ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 2.0f, 1.15f);

        this.qual.setCataclysmicBarrageEmpowered(true);
        this.qual.initiateCastSpell(ModCinematicSpells.CORRUPTED_BARRAGE.get(), 1);
        this.qual.setCombatRecovery(Math.max(80, ZoltraakCinematicConfig.getQualRestMinTicks()));
    }
}
