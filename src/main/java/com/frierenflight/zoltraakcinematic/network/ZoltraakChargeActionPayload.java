// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S packet driving the Hold-RMB / Click-LMB Convergent Zoltraak stance:
 * <ul>
 *   <li>{@link #ACTION_FIRE} ({@code 0}): Left-Click trigger — fires a scaled Zoltraak beam at server-authoritative charge.</li>
 *   <li>{@link #ACTION_RELEASE} ({@code 1}): Right-Click released — disperses the held magic circle with zero mana cost.</li>
 *   <li>{@link #ACTION_HEARTBEAT} ({@code 2}): Periodic 1Hz keepalive while Right-Click remains held.</li>
 * </ul>
 */
public record ZoltraakChargeActionPayload(int action) implements CustomPacketPayload {
    public static final int ACTION_FIRE = 0;
    public static final int ACTION_RELEASE = 1;
    public static final int ACTION_HEARTBEAT = 2;

    public static final Type<ZoltraakChargeActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak_charge_action")
    );

    public static final StreamCodec<ByteBuf, ZoltraakChargeActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> ByteBufCodecs.VAR_INT.encode(buf, payload.action()),
            buf -> new ZoltraakChargeActionPayload(ByteBufCodecs.VAR_INT.decode(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ZoltraakChargeActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                handleServer(player, payload.action());
            }
        });
    }

    public static void handleServer(ServerPlayer player, int action) {
        ZoltraakChargeEvents.handleClientAction(player, action);
    }
}
