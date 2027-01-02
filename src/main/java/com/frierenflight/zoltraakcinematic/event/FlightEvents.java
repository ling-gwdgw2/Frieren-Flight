// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.qa.ZoltraakServerSelfTest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * FlightEvents (NeoForge 26.4)
 * Delegates flight state, mana drain, fall immunity, and live QA tick hooks to controllers.
 */
public final class FlightEvents {
    private FlightEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(FlightEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onServerTickPre);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, FlightEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(FlightEvents::onServerStopping);
    }

    public static void onServerTickPre(ServerTickEvent.Pre event) {
        ZoltraakServerSelfTest.onServerTickPre(event.getServer());
    }

    public static void onServerTickPost(ServerTickEvent.Post event) {
        ZoltraakServerSelfTest.onServerTickPost(event.getServer());
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        ZoltraakServerSelfTest.abortAndCleanup();
        FlightController.clearAll();
    }

    public static void enableFlight(ServerPlayer player) {
        FlightController.enableFlight(player);
    }

    public static void disableFlight(ServerPlayer player) {
        FlightController.disableFlight(player);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        FlightController.onPlayerLoggedOut(event.getEntity());
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FlightController.onPlayerLoggedIn(player);
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypes.FALL)
                && event.getEntity() instanceof ServerPlayer player
                && FlightController.shouldCancelFallDamage(player)) {
            event.setCanceled(true);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FlightController.onServerPlayerTick(player);
        }
    }
}
