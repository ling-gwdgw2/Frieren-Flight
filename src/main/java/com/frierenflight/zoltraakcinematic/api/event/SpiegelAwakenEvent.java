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
 * Fired on the server before a Spiegel Mirror Pedestal initiates the awakening ritual.
 * Canceling prevents the ritual from starting and optionally displays {@code denyMessage} on the player's action bar.
 */
public final class SpiegelAwakenEvent extends Event implements ICancellableEvent {
    @Nullable
    private final ServerLevel level;
    @Nullable
    private final BlockPos pos;
    @Nullable
    private final Player player;
    @Nullable
    private Component denyMessage;

    public SpiegelAwakenEvent(@Nullable ServerLevel level, @Nullable BlockPos pos, @Nullable Player player) {
        this.level = level;
        this.pos = pos;
        this.player = player;
    }

    @Nullable
    public ServerLevel getLevel() {
        return this.level;
    }

    @Nullable
    public BlockPos getPos() {
        return this.pos;
    }

    @Nullable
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
