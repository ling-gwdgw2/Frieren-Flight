// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.api.event.QualUnsealEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakNeoForgeEvents;
import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Shared helper firing {@link QualUnsealEvent} via {@link ZoltraakNeoForgeEvents#post}
 * before initiating the Qual unsealing ritual.
 */
public final class QualUnsealHelper {
    private QualUnsealHelper() {}

    /**
     * @return {@code true} if unsealing proceeded (or on client side), {@code false} if canceled by an event listener.
     */
    public static boolean tryStartUnseal(Level level, BlockPos pos, Player player, QualSealingStoneBlockEntity tile) {
        if (level instanceof ServerLevel serverLevel) {
            QualUnsealEvent event = ZoltraakNeoForgeEvents.post(new QualUnsealEvent(serverLevel, pos.immutable(), player));
            if (event.isCanceled()) {
                Object rawDeny = event.getDenyMessage();
                if (rawDeny instanceof Component denyMsg && player != null) {
                    player.sendOverlayMessage(denyMsg);
                }
                return false;
            }
            tile.startUnsealing();
            if (player != null) {
                player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.unsealing_started"));
            }
        }
        return true;
    }
}
