// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * FlightEvents (NeoForge 1.21.1)
 * Thin event adapter delegating flight state and mana logic to {@link FlightController}.
 */
public final class FlightEvents {
    public static void register() {
        NeoForge.EVENT_BUS.addListener(FlightEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, FlightEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onServerStopping);
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        FlightController.clearAll();
    }

    public static void enableFlight(ServerPlayer player) {
        FlightController.enableFlight(player);
    }

    public static void disableFlight(ServerPlayer player) {
        FlightController.disableFlight(player);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        FlightController.onPlayerLoggedOut(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FlightController.onPlayerLoggedIn(player);
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypes.FALL)
                && event.getEntity() instanceof ServerPlayer player
                && FlightController.shouldCancelFallDamage(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FlightController.onServerPlayerTick(player);
        }
    }
}
