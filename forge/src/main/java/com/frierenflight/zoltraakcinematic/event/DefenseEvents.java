// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class DefenseEvents {
    private static final ThreadLocal<DefenseBarrierInterceptor.AttackHandoffStack> PENDING_HANDOFF =
            ThreadLocal.withInitial(DefenseBarrierInterceptor.AttackHandoffStack::new);

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, DefenseEvents::onLivingAttack);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, DefenseEvents::onLivingHurt);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, DefenseEvents::onEntityJoinLevel);
        MinecraftForge.EVENT_BUS.addListener(DefenseEvents::onEntityLeaveLevel);
        MinecraftForge.EVENT_BUS.addListener(DefenseEvents::onLevelUnload);
        MinecraftForge.EVENT_BUS.addListener(DefenseEvents::onServerStopping);
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof DefenseBarrierEntity barrier) {
            barrier.onJoinServerLevel(serverLevel);
        } else if (entity instanceof GargantuaEntity gargantua) {
            gargantua.onJoinServerLevel(serverLevel);
        } else if (entity instanceof ExplosionMagicEntity explosion) {
            explosion.onJoinServerLevel(serverLevel);
        }
    }

    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof DefenseBarrierEntity barrier) {
            barrier.onLeaveServerLevel(serverLevel);
        } else if (entity instanceof GargantuaEntity gargantua) {
            gargantua.onLeaveServerLevel(serverLevel);
        } else if (entity instanceof ExplosionMagicEntity explosion) {
            explosion.onLeaveServerLevel(serverLevel);
        }
    }

    public static void onLivingAttack(LivingAttackEvent event) {
        LivingEntity entity = event.getEntity();
        if (ZoltraakDamage.isBypassingBarriers() || entity.level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }
        DamageSource source = event.getSource();
        // LivingAttackEvent fires at offset 0 of LivingEntity.hurt()/Player.hurt() before vanilla invulnerability,
        // dead, Creative, Fire Resistance, Peaceful, and i-frame guards. Skip here so barriers never lose HP on
        // rejected hits (and let i-frame hits flow into onLivingHurt with the post-lastHurt damage delta).
        if (entity.isDeadOrDying() || entity.isInvulnerableTo(source)) {
            return;
        }
        if (entity instanceof Player player) {
            if (player.getAbilities().invulnerable && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }
            if (entity.level().getDifficulty() == Difficulty.PEACEFUL && source.scalesWithDifficulty()) {
                return;
            }
        }
        if (source.is(DamageTypeTags.IS_FIRE) && entity.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return;
        }
        if (entity.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            return;
        }

        // On Forge 1.20.1, cancel fully-blocked hits at LivingAttackEvent (before hurt sound, red tilt,
        // knockback, and 20-tick i-frames) to match NeoForge 1.21.1 LivingIncomingDamageEvent behavior.
        if (DefenseBarrierInterceptor.peekAbsorbableCapacity(entity, source) >= event.getAmount()) {
            float remaining = DefenseBarrierInterceptor.intercept(entity, source, event.getAmount());
            if (remaining <= 0.0F) {
                event.setCanceled(true);
            } else {
                // DefenseBarrierAbsorbEvent listener canceled or reduced absorbAmount: push onto reentrant-safe
                // handoff stack so onLivingHurt applies the delta without firing intercept() twice on this hit.
                float absorbedDelta = Math.max(0.0F, event.getAmount() - remaining);
                PENDING_HANDOFF.get().push(
                        entity.getId(),
                        source,
                        absorbedDelta,
                        entity.level().getGameTime()
                );
            }
        }
    }

    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide) {
            DefenseBarrierInterceptor.AttackHandoffStack stack = PENDING_HANDOFF.get();
            DefenseBarrierInterceptor.AttackHandoffStack.Entry handoff =
                    stack.consumeMatch(entity.getId(), event.getSource(), entity.level().getGameTime());
            if (stack.size() == 0) {
                PENDING_HANDOFF.remove();
            }
            if (handoff != null) {
                if (handoff.absorbedDelta() > 0.0F) {
                    float remaining = Math.max(0.0F, event.getAmount() - handoff.absorbedDelta());
                    event.setAmount(remaining);
                    if (remaining <= 0.0F) {
                        event.setCanceled(true);
                    }
                }
                return;
            }
        }
        if (ZoltraakDamage.isBypassingBarriers() || entity.level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }
        float remaining = DefenseBarrierInterceptor.intercept(entity, event.getSource(), event.getAmount());
        event.setAmount(remaining);
        if (remaining <= 0.0F) {
            event.setCanceled(true);
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            PENDING_HANDOFF.remove();
            DefenseBarrierEntity.clearLevel(serverLevel);
            GargantuaEntity.clearLevel(serverLevel);
            ExplosionMagicEntity.clearLevel(serverLevel);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        PENDING_HANDOFF.remove();
        DefenseBarrierEntity.clearAll();
        GargantuaEntity.clearAll();
        ExplosionMagicEntity.clearAll();
        FernBarrageSpell.clearAutoTargetCache();
    }
}
