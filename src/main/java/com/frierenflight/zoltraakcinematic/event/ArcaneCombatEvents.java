// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.arcane.ServerCastManager;
import com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem;
import com.frierenflight.zoltraakcinematic.item.ZoltraakCurioItem;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Standalone Arcane Core server combat &amp; player lifecycle event bridge.
 * Drives {@link ServerCastManager#tickPlayer}, periodic built-in relic attribute syncing,
 * S2C balance/state synchronization on login/respawn/dimension-change, and clean shutdown teardown.
 */
public final class ArcaneCombatEvents {

    private ArcaneCombatEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ArcaneCombatEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ArcaneCombatEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(ArcaneCombatEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(ArcaneCombatEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(ArcaneCombatEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(ArcaneCombatEvents::onServerStopping);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ServerCastManager.tickPlayer(serverPlayer);
            if ((serverPlayer.tickCount % 10) == 0) {
                ZoltraakCurioItem.syncAllRelicsForEntity(serverPlayer, ModCinematicItems.allRelics());
            }
        }
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            Services.PLATFORM.syncServerConfig(serverPlayer);
            ZoltraakCurioItem.syncAllRelicsForEntity(serverPlayer, ModCinematicItems.allRelics());
            ServerCastManager.syncToClient(serverPlayer);
        }
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ServerCastManager.onPlayerLogout(serverPlayer);
            FirstClassPrivilegeItem.clearThrottle(serverPlayer.getUUID());
            FernBarrageSpell.clearAutoTarget(serverPlayer.getUUID());
        }
    }

    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ZoltraakCurioItem.syncAllRelicsForEntity(serverPlayer, ModCinematicItems.allRelics());
            ServerCastManager.syncToClient(serverPlayer);
        }
    }

    private static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ServerCastManager.cancelCast(serverPlayer);
            ServerCastManager.syncToClient(serverPlayer);
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        ServerCastManager.clearAllRuntimeState();
        FirstClassPrivilegeItem.clearAllThrottles();
        FernBarrageSpell.clearAutoTargetCache();
    }
}
