// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.forge.network;

import com.frierenflight.zoltraakcinematic.network.ZoltraakChargeActionPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ForgeZoltraakChargeActionPacket {
    private final int action;

    public ForgeZoltraakChargeActionPacket(int action) {
        this.action = action;
    }

    public static void encode(ForgeZoltraakChargeActionPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
    }

    public static ForgeZoltraakChargeActionPacket decode(FriendlyByteBuf buf) {
        return new ForgeZoltraakChargeActionPacket(buf.readVarInt());
    }

    public static void handle(ForgeZoltraakChargeActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                ZoltraakChargeActionPayload.handleServer(player, msg.action);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
