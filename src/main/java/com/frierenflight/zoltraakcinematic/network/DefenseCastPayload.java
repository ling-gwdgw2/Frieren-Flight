// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.spell.DefensiveMagicSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S packet sent when the dedicated Defensive Magic key ('X') is pressed.
 * Mode 0 = Directional 19-cell shield; Mode 1 = 360-degree geodesic honeycomb dome.
 */
public record DefenseCastPayload(int mode) implements CustomPacketPayload {

    public static final Type<DefenseCastPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "defense_cast")
    );

    public static final StreamCodec<ByteBuf, DefenseCastPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> ByteBufCodecs.VAR_INT.encode(buf, payload.mode()),
            buf -> new DefenseCastPayload(ByteBufCodecs.VAR_INT.decode(buf))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DefenseCastPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                handleServer(player, payload.mode());
            }
        });
    }

    public static void handleServer(ServerPlayer player, int mode) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!SpellRuleChecks.canCastGeneralSpell(player.level(), player)) {
            return;
        }
        int safeMode = (mode == DefenseBarrierEntity.MODE_DOME)
                ? DefenseBarrierEntity.MODE_DOME
                : DefenseBarrierEntity.MODE_DIRECTIONAL;

        int spellLevel = getPlayerDefensiveSpellLevel(player);
        if (spellLevel <= 0) {
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.defense_not_in_spellbook").withStyle(ChatFormatting.RED)
            );
            player.level().playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.2f);
            return;
        }

        ServerLevel level = player.level();
        DefensiveMagicSpell spell = (DefensiveMagicSpell) ModCinematicSpells.DEFENSE_MAGIC.get();
        DefenseBarrierEntity existing = DefenseBarrierEntity.find(player);
        ArcanePlayerData arcaneData = ArcaneServices.get().getPlayerData(player);

        // Seamless double-tap upgrade: convert active directional barrier into dome without free heal/duration reset
        boolean isDoubleTapUpgrade = existing != null
                && existing.mode() == DefenseBarrierEntity.MODE_DIRECTIONAL
                && safeMode == DefenseBarrierEntity.MODE_DOME
                && existing.age(0.0f) <= 20;

        if (isDoubleTapUpgrade) {
            float domeCapacity = spell.getSpellPower(spellLevel, player) * 0.75f;
            existing.upgradeToDome(domeCapacity);
            return;
        }

        if (arcaneData.isOnCooldown(spell.getSpellId())) {
            return;
        }

        int manaCost = spell.getManaCost(spellLevel);
        if (!player.isCreative() && arcaneData.getMana() + 1.0e-4f < manaCost) {
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.not_enough_mana").withStyle(ChatFormatting.RED)
            );
            return;
        }

        if (!player.isCreative()) {
            ArcaneServices.get().consumeMana(player, manaCost);
        }

        ArcaneServices.get().addCooldown(player, spell, spell.getCooldownTicks(spellLevel));

        float modeScale = (safeMode == DefenseBarrierEntity.MODE_DOME) ? 0.75f : 1.0f;
        float capacity = spell.getSpellPower(spellLevel, player) * modeScale;
        int duration = spell.getDurationTicks(spellLevel, player);

        if (existing == null) {
            level.addFreshEntity(DefenseBarrierEntity.create(level, player, capacity, safeMode, duration));
        } else {
            existing.refresh(capacity, safeMode, duration);
        }
    }

    /**
     * Inspects held/equipped Grimoires &amp; Staves (and optional main inventory) for Defensive Magic,
     * excluding single-use scrolls. Returns highest inscribed level, or 0 if absent.
     */
    public static int getPlayerDefensiveSpellLevel(ServerPlayer player) {
        DefensiveMagicSpell spell = (DefensiveMagicSpell) ModCinematicSpells.DEFENSE_MAGIC.get();
        return ArcaneServices.get().findBestInscribedSpellLevel(
                player,
                spell.getSpellId(),
                ZoltraakCinematicConfig.isAllowInventorySpellbookHotkeys()
        );
    }
}
