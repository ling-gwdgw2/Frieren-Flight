// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ServerBalanceSnapshot;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * S2C payload synchronizing the 31-field authoritative {@link ServerBalanceSnapshot} from server to clients.
 *
 * <p>Registered via 2-arg {@code PayloadRegistrar#playToClient(Type, StreamCodec)} so dedicated servers
 * have zero references to {@code net.minecraft.client.*}.</p>
 */
public record ServerConfigSyncPayload(ServerBalanceSnapshot snapshot) implements CustomPacketPayload {

    public static final Type<ServerConfigSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "server_config_sync")
    );

    public static final StreamCodec<FriendlyByteBuf, ServerConfigSyncPayload> STREAM_CODEC = StreamCodec.of(
            ServerConfigSyncPayload::write,
            ServerConfigSyncPayload::read
    );

    private static void write(FriendlyByteBuf buf, ServerConfigSyncPayload payload) {
        ServerBalanceSnapshot s = payload.snapshot() != null ? payload.snapshot() : ServerBalanceSnapshot.defaults();
        // Beams (5)
        buf.writeDouble(s.beamRange());
        buf.writeDouble(s.greatBeamRange());
        buf.writeDouble(s.beamDamageScale());
        buf.writeDouble(s.beamSplashRadius());
        buf.writeDouble(s.greatBeamSplashRadius());
        // Barrage (5)
        buf.writeDouble(s.barrageDamageScale());
        buf.writeVarInt(s.barrageFireInterval());
        buf.writeVarInt(s.barrageLifeTicks());
        buf.writeDouble(s.barrageMaxRange());
        buf.writeDouble(s.barrageHoming());
        // Defense Barrier (2)
        buf.writeDouble(s.barrierHpScale());
        buf.writeVarInt(s.barrierDurationTicks());
        // Flight (3)
        buf.writeDouble(s.baseManaPerSec());
        buf.writeDouble(s.manaSavePerLevel());
        buf.writeBoolean(s.autoFlyInAir());
        // Gargantua (3)
        buf.writeDouble(s.pullRadius());
        buf.writeDouble(s.blastDamage());
        buf.writeDouble(s.gargantuaCastRange());
        // Explosion (4)
        buf.writeDouble(s.explosionDamageScale());
        buf.writeDouble(s.explosionRadius());
        buf.writeVarInt(s.explosionCastTimeTicks());
        buf.writeDouble(s.explosionCastRange());
        // Staff (2)
        buf.writeDouble(s.staffCastSpeedBonus());
        buf.writeDouble(s.staffManaRegenBonus());
        // Spiegel / Mirror (1)
        buf.writeDouble(s.mirrorRefractionReflectMultiplier());
        // Convergent Zoltraak (6)
        buf.writeVarInt(s.convergentMaxChargeTicks());
        buf.writeVarInt(s.convergentMinFireIntervalTicks());
        buf.writeDouble(s.convergentBaseManaMultiplier());
        buf.writeDouble(s.convergentFullChargeManaMultiplier());
        buf.writeDouble(s.convergentMaxDamageMultiplier());
        buf.writeDouble(s.convergentMaxSplashMultiplier());
    }

    private static ServerConfigSyncPayload read(FriendlyByteBuf buf) {
        ServerBalanceSnapshot snapshot = ServerBalanceSnapshot.sanitized(
                buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readBoolean(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(),
                buf.readDouble(),
                buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble()
        );
        return new ServerConfigSyncPayload(snapshot);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
