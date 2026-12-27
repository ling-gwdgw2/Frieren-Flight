// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ServerBalanceSnapshot;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.platform.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * ServerConfigSyncPayload (NeoForge 1.21.1)
 * S2C packet carrying authoritative gameplay balance values to remote multiplayer clients.
 * Local Singleplayer / LAN hosts bypass overlay assignment so shared-JVM SPEC stays authoritative.
 */
public record ServerConfigSyncPayload(ServerBalanceSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<ServerConfigSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "server_config_sync")
    );

    public static final StreamCodec<FriendlyByteBuf, ServerConfigSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> ServerBalanceSnapshot.BufCodec.write(buf, payload.snapshot()),
            buf -> new ServerConfigSyncPayload(ServerBalanceSnapshot.BufCodec.read(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ServerConfigSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (Services.PLATFORM.isClient()) {
                ClientHandler.apply(payload.snapshot());
            }
        });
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
