// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.forge.network;

import com.frierenflight.zoltraakcinematic.config.ServerBalanceSnapshot;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.platform.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * ForgeServerConfigSyncPacket (Forge 1.20.1)
 * S2C packet carrying authoritative gameplay balance values to remote multiplayer clients.
 * Local Singleplayer / LAN hosts bypass overlay assignment so shared-JVM SPEC stays authoritative.
 */
public class ForgeServerConfigSyncPacket {
    private final ServerBalanceSnapshot snapshot;

    public ForgeServerConfigSyncPacket(ServerBalanceSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    public static void encode(ForgeServerConfigSyncPacket msg, FriendlyByteBuf buf) {
        ServerBalanceSnapshot.BufCodec.write(buf, msg.snapshot);
    }

    public static ForgeServerConfigSyncPacket decode(FriendlyByteBuf buf) {
        return new ForgeServerConfigSyncPacket(ServerBalanceSnapshot.BufCodec.read(buf));
    }

    public static void handle(ForgeServerConfigSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            if (Services.PLATFORM.isClient()) {
                ClientHandler.apply(msg.snapshot);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static final class ClientHandler {
        private static void apply(ServerBalanceSnapshot snapshot) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (!mc.isLocalServer()) {
                ZoltraakCinematicConfig.applySyncedSnapshot(snapshot);
            }
        }
    }
}
