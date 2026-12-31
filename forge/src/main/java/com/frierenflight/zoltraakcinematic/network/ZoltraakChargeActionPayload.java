// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Forge 1.20.1 common action constants and server handler shim for Convergent Zoltraak stance actions.
 */
public record ZoltraakChargeActionPayload(int action) {
    public static final int ACTION_FIRE = 0;
    public static final int ACTION_RELEASE = 1;
    public static final int ACTION_HEARTBEAT = 2;

    public static void handleServer(ServerPlayer player, int action) {
        ZoltraakChargeEvents.handleClientAction(player, action);
    }
}
