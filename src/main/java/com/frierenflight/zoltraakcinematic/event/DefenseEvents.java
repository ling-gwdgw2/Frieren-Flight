// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

public final class DefenseEvents {
    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DefenseEvents::onLivingIncomingDamage);
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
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
