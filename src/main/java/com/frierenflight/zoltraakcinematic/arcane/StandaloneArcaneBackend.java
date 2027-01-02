// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Default zero-dependency {@link IArcaneBackend} implementation backed by {@link ServerCastManager}
 * and NeoForge 26.4 {@code AttachmentType<ArcanePlayerData>}.
 */
public final class StandaloneArcaneBackend implements IArcaneBackend {

    public static final StandaloneArcaneBackend INSTANCE = new StandaloneArcaneBackend();

    private StandaloneArcaneBackend() {}

    @Override
    public String getBackendId() {
        return "zoltraak_standalone";
    }

    @Override
    public ArcanePlayerData getPlayerData(Player player) {
        return ServerCastManager.getPlayerData(player);
    }

    @Override
    public float getMana(Player player) {
        return player == null ? 0.0f : getPlayerData(player).getMana();
    }

    @Override
    public float getMaxMana(LivingEntity entity) {
        return ServerCastManager.getMaxMana(entity);
    }

    @Override
    public void setMana(ServerPlayer player, float mana) {
        if (player == null) {
            return;
        }
        ArcanePlayerData data = getPlayerData(player);
        data.setManaClamped(mana, getMaxMana(player));
        ServerCastManager.syncToClient(player);
    }

    @Override
    public boolean consumeMana(ServerPlayer player, float amount) {
        if (player == null) {
            return false;
        }
        if (player.isCreative()) {
            return true;
        }
        ArcanePlayerData data = getPlayerData(player);
        if (!data.consumeMana(amount)) {
            return false;
        }
        ServerCastManager.syncToClient(player);
        return true;
    }

    @Override
    public boolean isOnCooldown(Player player, Identifier spellId) {
        return player != null && spellId != null && getPlayerData(player).isOnCooldown(spellId);
    }

    @Override
    public int getRemainingCooldown(Player player, Identifier spellId) {
        return (player == null || spellId == null) ? 0 : getPlayerData(player).getRemainingCooldown(spellId);
    }

    @Override
    public void addCooldown(ServerPlayer player, ArcaneSpell spell, int baseCooldownTicks) {
        ServerCastManager.addCooldown(player, spell, baseCooldownTicks);
    }

    @Override
    public boolean refundCooldown(ServerPlayer player, Identifier spellId, int refundTicks) {
        if (player == null || spellId == null || refundTicks <= 0) {
            return false;
        }
        ArcanePlayerData data = getPlayerData(player);
        if (data.refundCooldown(spellId, refundTicks)) {
            ServerCastManager.syncToClient(player);
            return true;
        }
        return false;
    }

    @Override
    public boolean tryInitiateCast(
            ServerPlayer player,
            ArcaneSpell spell,
            int spellLevel,
            ArcaneCastSource castSource,
            ItemStack castItem,
            boolean triggerCooldown
    ) {
        return ServerCastManager.tryInitiateCast(player, spell, spellLevel, castSource, castItem, triggerCooldown);
    }

    @Override
    public void cancelCast(ServerPlayer player) {
        ServerCastManager.cancelCast(player);
    }

    @Override
    public void tickPlayer(ServerPlayer player) {
        ServerCastManager.tickPlayer(player);
    }

    @Override
    public void syncToClient(ServerPlayer player) {
        ServerCastManager.syncToClient(player);
    }

    @Override
    public int findBestInscribedSpellLevel(Player player, Identifier spellId, boolean includeInventory) {
        return ServerCastManager.findBestInscribedSpellLevel(player, spellId, includeInventory);
    }

    @Override
    public Optional<SpellSlotEntry> getSelectedSpell(Player player, @Nullable ItemStack stack) {
        return ServerCastManager.getSelectedSpell(player, stack);
    }
}
