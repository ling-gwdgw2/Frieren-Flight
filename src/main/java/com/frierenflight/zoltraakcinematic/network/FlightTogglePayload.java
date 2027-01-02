// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.event.FlightEvents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.spell.FlightMagicSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S packet sent when the dedicated Flight Magic key ('V') is pressed.
 * Toggles Flight Magic ON/OFF passively if inscribed in a Grimoire or Staff.
 */
public record FlightTogglePayload() implements CustomPacketPayload {

    public static final Type<FlightTogglePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "flight_toggle")
    );

    public static final StreamCodec<ByteBuf, FlightTogglePayload> STREAM_CODEC =
            StreamCodec.unit(new FlightTogglePayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FlightTogglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                handleServer(player);
            }
        });
    }

    public static void handleServer(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        // Always allow toggling Flight OFF even if the grimoire was dropped or in a flight-disabled dimension
        if (player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
            player.removeEffect(ModCinematicMobEffects.FLIGHT);
            FlightEvents.disableFlight(player);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 0.8f);
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.flight_deactivated").withStyle(ChatFormatting.AQUA)
            );
            return;
        }

        if (!SpellRuleChecks.canEnableFlight(player.level(), player)) {
            return;
        }

        int spellLevel = getPlayerFlightSpellLevel(player);
        if (spellLevel <= 0) {
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.flight_not_in_spellbook").withStyle(ChatFormatting.RED)
            );
            player.level().playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.2f);
            return;
        }

        FlightMagicSpell spell = (FlightMagicSpell) ModCinematicSpells.FLIGHT.get();
        ArcanePlayerData arcaneData = ArcaneServices.get().getPlayerData(player);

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

        player.addEffect(new MobEffectInstance(
                ModCinematicMobEffects.FLIGHT,
                MobEffectInstance.INFINITE_DURATION,
                spellLevel - 1,
                false,
                false,
                true
        ));
        FlightEvents.enableFlight(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.7f);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8f, 1.5f);
        player.sendOverlayMessage(
                Component.translatable("ui.zoltraak_cinematic.flight_activated").withStyle(ChatFormatting.AQUA)
        );
    }

    /**
     * Inspects held/equipped Grimoires &amp; Staves (and optional main inventory) for Flight Magic,
     * excluding single-use scrolls.
     */
    public static int getPlayerFlightSpellLevel(ServerPlayer player) {
        FlightMagicSpell spell = (FlightMagicSpell) ModCinematicSpells.FLIGHT.get();
        return ArcaneServices.get().findBestInscribedSpellLevel(
                player,
                spell.getSpellId(),
                ZoltraakCinematicConfig.isAllowInventorySpellbookHotkeys()
        );
    }
}
