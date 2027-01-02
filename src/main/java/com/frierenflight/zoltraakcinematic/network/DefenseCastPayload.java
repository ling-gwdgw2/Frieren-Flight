// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.network;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.spell.DefensiveMagicSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import io.netty.buffer.ByteBuf;
import io.redspace.ironsspellbooks.api.item.IScroll;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.MagicHelper;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * DefenseCastPayload
 * C2S packet sent when a dedicated Defensive Magic hotkey is pressed.
 * Mode 0 ('Z') = Directional hexagonal shield
 * Mode 1 ('X') = 360-degree geodesic honeycomb dome
 */
public record DefenseCastPayload(int mode) implements CustomPacketPayload {
    public static final Type<DefenseCastPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "defense_cast"));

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
            if (!(context.player() instanceof ServerPlayer player)) return;
            handleServer(player, payload.mode());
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
            // Defensive magic not found in equipped spellbook or non-scroll spell containers
            player.displayClientMessage(
                    Component.translatable("ui.zoltraak_cinematic.defense_not_in_spellbook").withStyle(ChatFormatting.RED),
                    true
            );
            player.level().playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.2F);
            return;
        }

        ServerLevel level = player.serverLevel();
        DefensiveMagicSpell spell = (DefensiveMagicSpell) ModCinematicSpells.DEFENSE_MAGIC.get();
        DefenseBarrierEntity existing = DefenseBarrierEntity.find(player);
        MagicData magicData = MagicData.getPlayerMagicData(player);

        // Seamless directional-to-dome upgrade: pressing Dome ('X') within 1s after Shield ('Z') converts without free heal/duration reset
        boolean isQuickDomeUpgrade = existing != null
                && existing.mode() == DefenseBarrierEntity.MODE_DIRECTIONAL
                && safeMode == DefenseBarrierEntity.MODE_DOME
                && existing.age(0.0F) <= 20; // Within 1.0 second of initial cast

        if (isQuickDomeUpgrade) {
            float domeCapacity = spell.getSpellPower(spellLevel, player) * 0.75F;
            existing.upgradeToDome(domeCapacity);
            return;
        }

        // Check spell cooldown
        if (magicData.getPlayerCooldowns().isOnCooldown(spell)) {
            return;
        }

        // Check mana cost
        int manaCost = spell.getManaCost(spellLevel);
        if (!player.isCreative() && magicData.getMana() < manaCost) {
            player.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.not_enough_mana").withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }

        // Deduct mana
        if (!player.isCreative()) {
            magicData.setMana(Math.max(0.0F, magicData.getMana() - manaCost));
            com.frierenflight.zoltraakcinematic.platform.Services.PLATFORM.syncPlayerMana(player, magicData);
        }

        // Apply cooldown
        MagicHelper.MAGIC_MANAGER.addCooldown(player, spell, CastSource.SPELLBOOK);

        // Deploy or refresh barrier (Dome trades 25% capacity for 360-degree coverage, matching DefensiveMagicSpell)
        float modeScale = (safeMode == DefenseBarrierEntity.MODE_DOME) ? 0.75F : 1.0F;
        float capacity = spell.getSpellPower(spellLevel, player) * modeScale;
        int duration = spell.getDurationTicks(spellLevel, player);

        if (existing == null) {
            level.addFreshEntity(DefenseBarrierEntity.create(level, player, capacity, safeMode, duration));
        } else {
            existing.refresh(capacity, safeMode, duration);
        }
    }

    /**
     * Inspects the player's equipped spellbook (via Curios/hands) and fallback non-scroll spell containers.
     * Single-use scrolls are excluded to prevent infinite unconsumed hotkey casting.
     * Returns the highest inscribed level of Defensive Magic found, or 0 if not present.
     */
    public static int getPlayerDefensiveSpellLevel(ServerPlayer player) {
        DefensiveMagicSpell spell = (DefensiveMagicSpell) ModCinematicSpells.DEFENSE_MAGIC.get();
        int bestLevel = 0;

        // 1. Primary: Curios spellbook, mainhand, and offhand via Iron's SpellSelectionManager (exclude scrolls)
        SpellSelectionManager ssm = new SpellSelectionManager(player);
        for (SpellSelectionManager.SelectionOption option : ssm.getAllSpells()) {
            if (option != null && option.getCastSource() != CastSource.SCROLL
                    && option.spellData != null && option.spellData.getSpell() == spell) {
                bestLevel = Math.max(bestLevel, option.spellData.getLevel());
            }
        }

        // 2. Secondary fallback: non-scroll spell containers in inventory (e.g. carried spellbook)
        if (bestLevel <= 0 && ZoltraakCinematicConfig.isAllowInventorySpellbookHotkeys()) {
            for (ItemStack stack : player.getInventory().items) {
                if (stack.isEmpty() || stack.getItem() instanceof IScroll) {
                    continue;
                }
                if (ISpellContainer.isSpellContainer(stack)) {
                    ISpellContainer container = ISpellContainer.get(stack);
                    if (container != null) {
                        for (SpellSlot slot : container.getAllSpells()) {
                            if (slot != null && slot.getSpell() == spell) {
                                bestLevel = Math.max(bestLevel, slot.getLevel());
                            }
                        }
                    }
                }
            }
        }

        return bestLevel;
    }
}
