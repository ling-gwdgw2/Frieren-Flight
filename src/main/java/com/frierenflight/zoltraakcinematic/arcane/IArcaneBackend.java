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
 * Service Provider Interface (SPI) decoupling all Zoltraak gameplay code from the underlying
 * magic framework. Defaults to {@link StandaloneArcaneBackend} with a clean extension hook
 * for an optional future third-party bridge.
 */
public interface IArcaneBackend {

    String getBackendId();

    ArcanePlayerData getPlayerData(Player player);

    float getMana(Player player);

    float getMaxMana(LivingEntity entity);

    void setMana(ServerPlayer player, float mana);

    boolean consumeMana(ServerPlayer player, float amount);

    boolean isOnCooldown(Player player, Identifier spellId);

    int getRemainingCooldown(Player player, Identifier spellId);

    void addCooldown(ServerPlayer player, ArcaneSpell spell, int baseCooldownTicks);

    boolean refundCooldown(ServerPlayer player, Identifier spellId, int refundTicks);

    boolean tryInitiateCast(
            ServerPlayer player,
            ArcaneSpell spell,
            int spellLevel,
            ArcaneCastSource castSource,
            ItemStack castItem,
            boolean triggerCooldown
    );

    void cancelCast(ServerPlayer player);

    void tickPlayer(ServerPlayer player);

    void syncToClient(ServerPlayer player);

    /**
     * Searches equipped/held Grimoires & Staves (and optionally main inventory, excluding single-use scrolls)
     * for the highest inscribed level of {@code spellId}. Returns {@code 0} if not inscribed.
     */
    int findBestInscribedSpellLevel(Player player, Identifier spellId, boolean includeInventory);

    /**
     * Resolves the currently selected spell slot from {@code stack} (or equipped Grimoire if empty).
     */
    Optional<SpellSlotEntry> getSelectedSpell(Player player, @Nullable ItemStack stack);
}
