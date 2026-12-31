// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fired on the server right before a dungeon-bound 7x9 {@code KingsVaultDoorBlock} unseals
 * after its linked {@code SpiegelCoreEntity} is shattered. Canceling keeps the vault gate sealed.
 */
public final class KingsVaultUnlockEvent extends Event implements ICancellableEvent {
    @Nullable
    private final ServerLevel level;
    @Nullable
    private final BlockPos doorPos;
    @Nullable
    private final BlockPos pedestalPos;

    public KingsVaultUnlockEvent(
            @Nullable ServerLevel level,
            @Nullable BlockPos doorPos,
            @Nullable BlockPos pedestalPos
    ) {
        this.level = level;
        this.doorPos = doorPos;
        this.pedestalPos = pedestalPos;
    }

    @Nullable
    public ServerLevel getLevel() {
        return this.level;
    }

    @Nullable
    public BlockPos getDoorPos() {
        return this.doorPos;
    }

    @Nullable
    public BlockPos getPedestalPos() {
        return this.pedestalPos;
    }
}
