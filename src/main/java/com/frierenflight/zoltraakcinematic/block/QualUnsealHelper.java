// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.api.event.QualUnsealEvent;
import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Shared loader-neutral helper firing {@link QualUnsealEvent} before initiating the Qual unsealing ritual.
 * Called identically by both NeoForge 1.21.1 and Forge 1.20.1 {@link QualSealingStoneBlock}.
 */
public final class QualUnsealHelper {
    private QualUnsealHelper() {}

    /**
     * @return {@code true} if unsealing proceeded (or on client side), {@code false} if canceled by an event listener.
     */
    public static boolean tryStartUnseal(Level level, BlockPos pos, Player player, QualSealingStoneBlockEntity tile) {
        if (level instanceof ServerLevel serverLevel) {
            QualUnsealEvent event = new QualUnsealEvent(serverLevel, pos.immutable(), player);
            NeoForge.EVENT_BUS.post(event);
            if (event.isCanceled()) {
                Component denyMsg = event.getDenyMessage();
                if (denyMsg != null && player != null) {
                    player.displayClientMessage(denyMsg, true);
                }
                return false;
            }
            tile.startUnsealing();
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.unsealing_started"), true);
            }
        }
        return true;
    }
}
