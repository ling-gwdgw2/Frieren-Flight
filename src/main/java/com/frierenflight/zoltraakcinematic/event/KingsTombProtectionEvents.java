// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorPartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Anti-cheese server protections for sealed 7x9 King's Vault Gates and their Warded Royal Treasury:
 * <ul>
 *   <li>Blocks Chorus Fruit teleports landing inside a sealed Treasury</li>
 *   <li>Blocks non-Creative/Spectator container interactions inside a sealed Treasury</li>
 *   <li>Exposes {@link #isInsideLockedTreasury(ServerLevel, BlockPos)} for Mirror Clone swap guards</li>
 *   <li>Clears loaded-door &amp; sound-throttle registries cleanly on level unload / server stop</li>
 * </ul>
 * Registered statically on the game event bus ({@code NeoForge.EVENT_BUS} / {@code MinecraftForge.EVENT_BUS}).
 */
public final class KingsTombProtectionEvents {

    private KingsTombProtectionEvents() {}

    public static boolean isInsideLockedTreasury(@Nullable ServerLevel level, @Nullable BlockPos pos) {
        return KingsVaultDoorHelper.isInsideAnyLockedTreasury(level, pos);
    }

    @SubscribeEvent
    public static void onChorusFruitTeleport(EntityTeleportEvent.ChorusFruit event) {
        LivingEntity living = event.getEntityLiving();
        if (living == null || !(living.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (living instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return;
        }
        BlockPos dest = BlockPos.containing(event.getTargetX(), event.getTargetY(), event.getTargetZ());
        if (isInsideLockedTreasury(serverLevel, dest)) {
            event.setCanceled(true);
            if (living instanceof Player p) {
                p.displayClientMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_locked"), true);
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        Player player = event.getEntity();
        if (player == null || player.isCreative() || player.isSpectator()) {
            return;
        }
        BlockPos pos = event.getPos();
        if (pos == null || !isInsideLockedTreasury(serverLevel, pos)) {
            return;
        }
        BlockEntity be = serverLevel.getBlockEntity(pos);
        if (be instanceof Container) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_locked"), true);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            KingsVaultDoorHelper.clearDimension(serverLevel.dimension());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        KingsVaultDoorHelper.clearAll();
        KingsVaultDoorPartBlock.clearSoundThrottles();
    }
}
