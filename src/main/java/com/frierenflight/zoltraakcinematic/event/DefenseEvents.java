// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Registers server-side Defense Barrier / Gargantua / Explosion active-entity tracking and
 * incoming-damage interception on NeoForge 26.4.
 */
public final class DefenseEvents {
    private DefenseEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DefenseEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DefenseEvents::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(DefenseEvents::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(DefenseEvents::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(DefenseEvents::onServerStopping);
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

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (ZoltraakDamage.isBypassingBarriers() || event.getEntity().level().isClientSide() || event.getAmount() <= 0.0F) {
            return;
        }
        float remaining = DefenseBarrierInterceptor.intercept(event.getEntity(), event.getSource(), event.getAmount());
        event.setAmount(remaining);
        if (remaining <= 0.0F) {
            event.setCanceled(true);
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            DefenseBarrierEntity.clearLevel(serverLevel);
            GargantuaEntity.clearLevel(serverLevel);
            ExplosionMagicEntity.clearLevel(serverLevel);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        DefenseBarrierEntity.clearAll();
        GargantuaEntity.clearAll();
        ExplosionMagicEntity.clearAll();
        FernBarrageSpell.clearAutoTargetCache();
    }
}
