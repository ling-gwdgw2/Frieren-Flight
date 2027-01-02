// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

/**
 * C2S payload for Standalone Arcane Core cast actions:
 * <ul>
 *   <li>{@link #ACTION_CAST_SELECTED} ({@code 0}): Cast currently selected spell (or explicit {@code spellId}).</li>
 *   <li>{@link #ACTION_CANCEL_CAST} ({@code 1}): Cancel active cast/channel.</li>
 *   <li>{@link #ACTION_SELECT_SLOT} ({@code 2}): Select slot index {@code slotIndex} on held Grimoire/Staff.</li>
 *   <li>{@link #ACTION_CYCLE_SLOT} ({@code 3}): Cycle active spell slot by {@code slotIndex} delta (+1/-1).</li>
 * </ul>
 */
public record ArcaneCastActionPayload(int action, Identifier spellId, int slotIndex) implements CustomPacketPayload {

    public static final int ACTION_CAST_SELECTED = 0;
    public static final int ACTION_CANCEL_CAST = 1;
    public static final int ACTION_SELECT_SLOT = 2;
    public static final int ACTION_CYCLE_SLOT = 3;

    public static final Identifier EMPTY_ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "none");

    public static final Type<ArcaneCastActionPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "arcane_cast_action")
    );

    public static final StreamCodec<FriendlyByteBuf, ArcaneCastActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.action());
                Identifier.STREAM_CODEC.encode(buf, payload.spellId() != null ? payload.spellId() : EMPTY_ID);
                buf.writeVarInt(payload.slotIndex());
            },
            buf -> new ArcaneCastActionPayload(
                    buf.readVarInt(),
                    Identifier.STREAM_CODEC.decode(buf),
                    buf.readVarInt()
            )
    );

    public ArcaneCastActionPayload {
        spellId = spellId == null ? EMPTY_ID : spellId;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ArcaneCastActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                handleServer(player, payload.action(), payload.spellId(), payload.slotIndex());
            }
        });
    }

    public static void handleServer(ServerPlayer player, int action, Identifier spellId, int slotIndex) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        switch (action) {
            case ACTION_CANCEL_CAST -> ArcaneServices.get().cancelCast(player);
            case ACTION_SELECT_SLOT -> updateHeldContainerSelection(player, slotIndex, false);
            case ACTION_CYCLE_SLOT -> updateHeldContainerSelection(player, slotIndex, true);
            case ACTION_CAST_SELECTED -> handleCastSelected(player, spellId);
            default -> { }
        }
    }

    private static void handleCastSelected(ServerPlayer player, Identifier requestedSpellId) {
        ItemStack castStack = resolveCastingStack(player);
        ArcaneSpell spell = null;
        int spellLevel = 1;

        if (requestedSpellId != null && !EMPTY_ID.equals(requestedSpellId)) {
            int inscribedLevel = ArcaneServices.get().findBestInscribedSpellLevel(player, requestedSpellId, true);
            if (inscribedLevel > 0) {
                spell = ArcaneRegistries.getSpell(requestedSpellId);
                spellLevel = inscribedLevel;
            }
        }
        if (spell == null) {
            Optional<SpellSlotEntry> selected = ArcaneServices.get().getSelectedSpell(player, castStack);
            if (selected.isPresent()) {
                spell = ArcaneRegistries.getSpell(selected.get().spellId());
                spellLevel = selected.get().level();
            }
        }
        if (spell != null) {
            ArcaneCastSource source = castStack.has(ModCinematicDataComponents.CASTING_IMPLEMENT.get())
                    ? ArcaneCastSource.STAFF
                    : ArcaneCastSource.SPELLBOOK;
            spell.attemptInitiateCast(castStack, spellLevel, player.level(), player, source, true);
        }
    }

    private static void updateHeldContainerSelection(ServerPlayer player, int indexOrDelta, boolean relative) {
        ItemStack stack = resolveContainerStack(player);
        if (stack.isEmpty()) {
            return;
        }
        SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container == null || container.isEmpty()) {
            return;
        }
        SpellContainerData updated = relative
                ? container.cycleSelected(indexOrDelta)
                : container.withSelectedIndex(indexOrDelta);
        stack.set(ModCinematicDataComponents.SPELL_CONTAINER.get(), updated);
        ArcaneServices.get().getPlayerData(player).setSelectedSlot(updated.selectedIndex());
        ArcaneServices.get().syncToClient(player);
    }

    private static ItemStack resolveCastingStack(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty() && (main.has(ModCinematicDataComponents.CASTING_IMPLEMENT.get())
                || main.has(ModCinematicDataComponents.SPELL_CONTAINER.get()))) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && (off.has(ModCinematicDataComponents.CASTING_IMPLEMENT.get())
                || off.has(ModCinematicDataComponents.SPELL_CONTAINER.get()))) {
            return off;
        }
        return resolveContainerStack(player);
    }

    private static ItemStack resolveContainerStack(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty() && main.has(ModCinematicDataComponents.SPELL_CONTAINER.get())) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && off.has(ModCinematicDataComponents.SPELL_CONTAINER.get())) {
            return off;
        }
        for (ItemStack invStack : player.getInventory().getNonEquipmentItems()) {
            if (!invStack.isEmpty() && invStack.has(ModCinematicDataComponents.SPELL_CONTAINER.get())) {
                return invStack;
            }
        }
        return ItemStack.EMPTY;
    }
}
