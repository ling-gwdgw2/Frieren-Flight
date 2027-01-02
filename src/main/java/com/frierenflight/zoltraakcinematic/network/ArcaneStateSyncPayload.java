// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * S2C payload synchronizing a player's Standalone Arcane Core runtime state (mana, selected slot,
 * active cast bar, spell cooldowns, and active recast windows).
 *
 * <p>Registered via 2-arg {@code PayloadRegistrar#playToClient(Type, StreamCodec)} with zero
 * client imports so dedicated servers remain 100% dist-clean.</p>
 */
public record ArcaneStateSyncPayload(
        float mana,
        int selectedSlot,
        String castingSpellId,
        int castingSpellLevel,
        int castDuration,
        int castRemaining,
        boolean castContinuous,
        Map<String, Integer> cooldowns,
        Map<String, ArcaneRecastTracker.RecastEntry> recasts
) implements CustomPacketPayload {

    public static final Type<ArcaneStateSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "arcane_state_sync")
    );

    public static final StreamCodec<FriendlyByteBuf, ArcaneStateSyncPayload> STREAM_CODEC = StreamCodec.of(
            ArcaneStateSyncPayload::write,
            ArcaneStateSyncPayload::read
    );

    public ArcaneStateSyncPayload {
        castingSpellId = castingSpellId == null ? "" : castingSpellId;
        cooldowns = cooldowns == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(cooldowns));
        recasts = recasts == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(recasts));
    }

    public static ArcaneStateSyncPayload fromPlayerData(ArcanePlayerData data) {
        return new ArcaneStateSyncPayload(
                data.getMana(),
                data.getSelectedSlot(),
                data.getCastingSpellId(),
                data.getCastingSpellLevel(),
                data.getCastDuration(),
                data.getCastDurationRemaining(),
                data.getActiveCast().isContinuous(),
                data.getCooldowns().snapshotRemaining(),
                data.getRecasts().snapshot()
        );
    }

    private static void write(FriendlyByteBuf buf, ArcaneStateSyncPayload payload) {
        buf.writeFloat(payload.mana());
        buf.writeVarInt(payload.selectedSlot());
        buf.writeUtf(payload.castingSpellId(), 128);
        buf.writeVarInt(payload.castingSpellLevel());
        buf.writeVarInt(payload.castDuration());
        buf.writeVarInt(payload.castRemaining());
        buf.writeBoolean(payload.castContinuous());

        Map<String, Integer> cds = payload.cooldowns();
        buf.writeVarInt(cds.size());
        for (Map.Entry<String, Integer> e : cds.entrySet()) {
            buf.writeUtf(e.getKey(), 128);
            buf.writeVarInt(Math.max(0, e.getValue()));
        }

        Map<String, ArcaneRecastTracker.RecastEntry> rcs = payload.recasts();
        buf.writeVarInt(rcs.size());
        for (ArcaneRecastTracker.RecastEntry r : rcs.values()) {
            buf.writeUtf(r.spellId(), 128);
            buf.writeVarInt(r.spellLevel());
            buf.writeVarInt(r.remainingRecasts());
            buf.writeVarInt(r.totalRecasts());
            buf.writeVarInt(r.remainingTicks());
            buf.writeVarInt(r.totalTicks());
        }
    }

    private static ArcaneStateSyncPayload read(FriendlyByteBuf buf) {
        float mana = buf.readFloat();
        int selectedSlot = buf.readVarInt();
        String castId = buf.readUtf(128);
        int castLevel = buf.readVarInt();
        int castDur = buf.readVarInt();
        int castRem = buf.readVarInt();
        boolean castCont = buf.readBoolean();

        int cdCount = Math.max(0, Math.min(64, buf.readVarInt()));
        Map<String, Integer> cds = new LinkedHashMap<>(cdCount);
        for (int i = 0; i < cdCount; i++) {
            String k = buf.readUtf(128);
            int v = buf.readVarInt();
            if (!k.isEmpty() && v > 0) {
                cds.put(k, v);
            }
        }

        int rcCount = Math.max(0, Math.min(32, buf.readVarInt()));
        Map<String, ArcaneRecastTracker.RecastEntry> rcs = new LinkedHashMap<>(rcCount);
        for (int i = 0; i < rcCount; i++) {
            String sid = buf.readUtf(128);
            int lvl = buf.readVarInt();
            int remCharges = buf.readVarInt();
            int totalCharges = buf.readVarInt();
            int remTicks = buf.readVarInt();
            int totalTicks = buf.readVarInt();
            if (!sid.isEmpty() && remCharges > 0 && remTicks > 0) {
                rcs.put(sid, new ArcaneRecastTracker.RecastEntry(sid, lvl, remCharges, totalCharges, remTicks, totalTicks));
            }
        }

        return new ArcaneStateSyncPayload(mana, selectedSlot, castId, castLevel, castDur, castRem, castCont, cds, rcs);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
