// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.qa.ZoltraakServerSelfTest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/**
 * FlightEvents (Forge 1.20.1)
 * Thin event adapter delegating flight state, mana logic, and live QA tick hooks to shared controllers.
 */
public final class FlightEvents {
    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(FlightEvents::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(FlightEvents::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, FlightEvents::onLivingAttack);
        MinecraftForge.EVENT_BUS.addListener(FlightEvents::onPlayerLoggedOut);
        MinecraftForge.EVENT_BUS.addListener(FlightEvents::onPlayerLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(FlightEvents::onServerStopping);
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            ZoltraakServerSelfTest.onServerTickPre(event.getServer());
        } else if (event.phase == TickEvent.Phase.END) {
            ZoltraakServerSelfTest.onServerTickPost(event.getServer());
        }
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
        if (event.getEntity() != null) {
            FlightController.onPlayerLoggedOut(event.getEntity());
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FlightController.onPlayerLoggedIn(player);
        }
    }

    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getSource().is(DamageTypes.FALL)
                && event.getEntity() instanceof ServerPlayer player
                && FlightController.shouldCancelFallDamage(player)) {
            event.setCanceled(true);
        }
    }

    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.player instanceof ServerPlayer player) {
            FlightController.onServerPlayerTick(player);
        }
    }
}
