// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server when a player interacts with a Qual Sealing Stone to start the unsealing ritual.
 * Canceling prevents the ritual from starting and optionally displays {@code denyMessage} on the player's action bar.
 */
public final class QualUnsealEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos pos;
    private final Player player;
    @Nullable
    private Component denyMessage;

    public QualUnsealEvent(ServerLevel level, BlockPos pos, Player player) {
        this.level = level;
        this.pos = pos;
        this.player = player;
    }

    public ServerLevel getLevel() {
        return this.level;
    }

    public BlockPos getPos() {
        return this.pos;
    }

    public Player getPlayer() {
        return this.player;
    }

    @Nullable
    public Component getDenyMessage() {
        return this.denyMessage;
    }

    public void setDenyMessage(@Nullable Component denyMessage) {
        this.denyMessage = denyMessage;
    }
}
