// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class DefenseEvents {
    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, DefenseEvents::onLivingHurt);
    }

    public static void onLivingHurt(LivingHurtEvent event) {
        if (ZoltraakDamage.isBypassingBarriers() || event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }
        float remaining = DefenseBarrierInterceptor.intercept(event.getEntity(), event.getSource(), event.getAmount());
        event.setAmount(remaining);
        if (remaining <= 0.0F) {
            event.setCanceled(true);
        }
    }
}

