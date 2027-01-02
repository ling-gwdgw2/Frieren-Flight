// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCastState;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import com.frierenflight.zoltraakcinematic.network.ArcaneStateSyncPayload;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tick-driven server cast lifecycle engine for Standalone Arcane Core.
 * Manages mana regeneration, cooldown ticking, recast expiry callbacks,
 * {@code INSTANT} / {@code CONTINUOUS} / {@code LONG} / {@code RECAST} cast execution,
 * interruption, and delta-throttled S2C {@link ArcaneStateSyncPayload} synchronization.
 */
public final class ServerCastManager {

    private static final int CONTINUOUS_MANA_DRAIN_INTERVAL_TICKS = 10;
    private static final int PERIODIC_SYNC_INTERVAL_TICKS = 10;

    private record ActiveCastMeta(ArcaneCastSource source, boolean triggerCooldown, int lastDrainStep) {}
    private static final Map<UUID, ActiveCastMeta> ACTIVE_CAST_META = new ConcurrentHashMap<>();

    private ServerCastManager() {}

    public static ArcanePlayerData getPlayerData(Player player) {
        return player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA);
    }

    public static float getMaxMana(@Nullable LivingEntity entity) {
        if (entity != null && entity.getAttributes().hasAttribute(ModCinematicAttributes.MAX_MANA)) {
            double val = entity.getAttributeValue(ModCinematicAttributes.MAX_MANA);
            if (Double.isFinite(val) && val > 0.0d) {
                return (float) val;
            }
        }
        return (float) ArcaneCoreMath.DEFAULT_MAX_MANA;
    }

    public static double getManaRegenMultiplier(@Nullable LivingEntity entity) {
        if (entity != null && entity.getAttributes().hasAttribute(ModCinematicAttributes.MANA_REGEN)) {
            double val = entity.getAttributeValue(ModCinematicAttributes.MANA_REGEN);
            if (Double.isFinite(val) && val >= 0.0d) {
                return val;
            }
        }
        return 1.0d;
    }

    public static double getCooldownReduction(@Nullable LivingEntity entity) {
        if (entity != null && entity.getAttributes().hasAttribute(ModCinematicAttributes.COOLDOWN_REDUCTION)) {
            double val = entity.getAttributeValue(ModCinematicAttributes.COOLDOWN_REDUCTION);
            if (Double.isFinite(val) && val > 0.0d) {
                return val;
            }
        }
        return 1.0d;
    }

    public static void addCooldown(ServerPlayer player, ArcaneSpell spell, int baseCooldownTicks) {
        if (player == null || spell == null || baseCooldownTicks <= 0) {
            return;
        }
        if (player.isCreative()) {
            return;
        }
        int effective = ArcaneCoreMath.computeEffectiveCooldownTicks(baseCooldownTicks, getCooldownReduction(player));
        if (effective > 0) {
            ArcanePlayerData data = getPlayerData(player);
            data.addCooldown(spell.getSpellId(), effective);
            syncToClient(player);
        }
    }

    public static boolean tryInitiateCast(
            ServerPlayer player,
            ArcaneSpell spell,
            int spellLevel,
            ArcaneCastSource castSource,
            @Nullable ItemStack castItem,
            boolean triggerCooldown
    ) {
        if (player == null || spell == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        int clampedLevel = Math.max(1, Math.min(spell.getMaxLevel(), spellLevel));
        ServerLevel level = player.level();
        ArcanePlayerData data = getPlayerData(player);

        // If already casting, ignore duplicate triggers
        if (data.isCasting()) {
            return false;
        }

        boolean isRecastStage = data.hasRecast(spell.getSpellId());

        if (!spell.canCast(level, clampedLevel, player, castSource, data)) {
            notifyCastFailure(player, spell, clampedLevel, castSource, data, isRecastStage);
            return false;
        }
        if (!spell.checkPreCastConditions(level, clampedLevel, player, data)) {
            return false;
        }

        // Recast stage 2+ executes immediately without double-charging mana
        if (isRecastStage) {
            Optional<ArcaneRecastTracker.RecastEntry> consumed = data.getRecasts().consumeRecast(spell.getSpellIdString());
            if (consumed.isEmpty()) {
                return false;
            }
            ArcaneRecastTracker.RecastEntry entry = consumed.get();
            spell.onRecast(level, entry.spellLevel(), player, entry, data);
            if (entry.remainingRecasts() <= 0) {
                spell.onRecastFinished(player, entry, ArcaneRecastTracker.ExpiryReason.USED_ALL_RECASTS);
                if (triggerCooldown) {
                    addCooldown(player, spell, spell.getCooldownTicks(entry.spellLevel()));
                }
            }
            data.markDirty();
            syncToClient(player);
            return true;
        }

        int manaCost = spell.getManaCost(clampedLevel);
        boolean freeCost = player.isCreative() || castSource == ArcaneCastSource.SCROLL;

        if (!freeCost && data.getMana() + 1.0e-4f < manaCost) {
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.not_enough_mana").withStyle(ChatFormatting.RED)
            );
            return false;
        }

        ArcaneCastType castType = spell.getCastType();
        int effectiveCastTicks = spell.getEffectiveCastTime(clampedLevel, player);

        // Instant cast or zero-duration LONG/RECAST resolves immediately
        if (castType == ArcaneCastType.INSTANT
                || (castType == ArcaneCastType.RECAST && effectiveCastTicks <= 0)
                || (castType == ArcaneCastType.LONG && effectiveCastTicks <= 0)) {
            if (!freeCost && manaCost > 0) {
                data.consumeMana(manaCost);
            }
            playOptionalSound(level, player, spell.getCastStartSound());
            spell.onCast(level, clampedLevel, player, castSource, data);
            playOptionalSound(level, player, spell.getCastFinishSound());

            // Delay cooldown if the spell just opened an active recast window
            if (triggerCooldown && !data.hasRecast(spell.getSpellId())) {
                addCooldown(player, spell, spell.getCooldownTicks(clampedLevel));
            }
            data.markDirty();
            syncToClient(player);
            return true;
        }

        if (castType == ArcaneCastType.CONTINUOUS) {
            int duration = Math.max(1, spell.getCastTime(clampedLevel));
            if (!freeCost && manaCost > 0) {
                data.consumeMana(manaCost);
            }
            data.getActiveCast().startCast(spell.getSpellIdString(), clampedLevel, duration, true);
            ACTIVE_CAST_META.put(player.getUUID(), new ActiveCastMeta(castSource, triggerCooldown, 0));
            playOptionalSound(level, player, spell.getCastStartSound());
            spell.onCast(level, clampedLevel, player, castSource, data);
            data.markDirty();
            syncToClient(player);
            return true;
        }

        // LONG or timed RECAST (e.g. Gargantua, Explosion, Mirror Clone)
        data.getActiveCast().startCast(spell.getSpellIdString(), clampedLevel, Math.max(1, effectiveCastTicks), false);
        ACTIVE_CAST_META.put(player.getUUID(), new ActiveCastMeta(castSource, triggerCooldown, 0));
        playOptionalSound(level, player, spell.getCastStartSound());
        data.markDirty();
        syncToClient(player);
        return true;
    }

    public static void cancelCast(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ArcanePlayerData data = getPlayerData(player);
        if (!data.isCasting()) {
            ACTIVE_CAST_META.remove(player.getUUID());
            return;
        }
        String spellId = data.getCastingSpellId();
        int level = data.getCastingSpellLevel();
        boolean wasContinuous = data.getActiveCast().isContinuous();
        ActiveCastMeta meta = ACTIVE_CAST_META.remove(player.getUUID());

        ArcaneSpell spell = ArcaneRegistries.getSpell(spellId);
        data.getActiveCast().cancel();

        if (spell != null) {
            spell.onCastComplete(player.level(), level, player, data, true);
            if (wasContinuous && meta != null && meta.triggerCooldown()) {
                addCooldown(player, spell, spell.getCooldownTicks(level));
            }
        }
        data.markDirty();
        syncToClient(player);
    }

    public static void tickPlayer(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!player.isAlive() || player.isSpectator()) {
            if (getPlayerData(player).isCasting()) {
                cancelCast(player);
            }
            return;
        }

        ServerLevel level = player.level();
        ArcanePlayerData data = getPlayerData(player);
        boolean shouldSync = false;

        // 1. Tick cooldowns
        if (data.getCooldowns().tick()) {
            shouldSync = true;
        }

        // 2. Tick active recasts & fire expiry callbacks
        List<ArcaneRecastTracker.RecastEntry> expiredRecasts = data.getRecasts().tick();
        if (!expiredRecasts.isEmpty()) {
            for (ArcaneRecastTracker.RecastEntry expired : expiredRecasts) {
                ArcaneSpell spell = ArcaneRegistries.getSpell(expired.spellId());
                if (spell != null) {
                    spell.onRecastFinished(player, expired, ArcaneRecastTracker.ExpiryReason.EXPIRED);
                    addCooldown(player, spell, spell.getCooldownTicks(expired.spellLevel()));
                }
            }
            data.markDirty();
            shouldSync = true;
        }

        // 3. Tick active cast (CHARGING or CHANNELING)
        if (data.isCasting()) {
            ArcaneCastState castState = data.getActiveCast();
            ArcaneSpell spell = ArcaneRegistries.getSpell(castState.getSpellId());
            if (spell == null || !spell.isEnabled()) {
                cancelCast(player);
                return;
            }
            int castLevel = castState.getSpellLevel();
            boolean continuous = castState.isContinuous();
            ActiveCastMeta meta = ACTIVE_CAST_META.getOrDefault(
                    player.getUUID(), new ActiveCastMeta(ArcaneCastSource.SPELLBOOK, true, 0));

            // Per-tick callback while active
            spell.onServerCastTick(level, castLevel, player, data);

            // Periodic mana drain during CONTINUOUS channels
            if (continuous && !player.isCreative() && meta.source() != ArcaneCastSource.SCROLL) {
                int drainStep = castState.getElapsedTicks() / CONTINUOUS_MANA_DRAIN_INTERVAL_TICKS;
                if (drainStep > meta.lastDrainStep()) {
                    int drainCost = spell.getManaCost(castLevel);
                    if (drainCost > 0 && !data.consumeMana(drainCost)) {
                        cancelCast(player);
                        return;
                    }
                    ACTIVE_CAST_META.put(player.getUUID(), new ActiveCastMeta(meta.source(), meta.triggerCooldown(), drainStep));
                    shouldSync = true;
                }
            }

            ArcaneCastState.TickOutcome outcome = castState.tick();
            if (outcome == ArcaneCastState.TickOutcome.COMPLETE) {
                ACTIVE_CAST_META.remove(player.getUUID());
                castState.reset();

                if (!continuous) {
                    int manaCost = spell.getManaCost(castLevel);
                    boolean freeCost = player.isCreative() || meta.source() == ArcaneCastSource.SCROLL;
                    if (!spell.checkPreCastConditions(level, castLevel, player, data)) {
                        spell.onCastComplete(level, castLevel, player, data, true);
                    } else if (!freeCost && manaCost > 0 && !data.consumeMana(manaCost)) {
                        player.sendOverlayMessage(
                                Component.translatable("ui.zoltraak_cinematic.not_enough_mana").withStyle(ChatFormatting.RED)
                        );
                        spell.onCastComplete(level, castLevel, player, data, true);
                    } else {
                        spell.onCast(level, castLevel, player, meta.source(), data);
                        playOptionalSound(level, player, spell.getCastFinishSound());
                        spell.onCastComplete(level, castLevel, player, data, false);
                        if (meta.triggerCooldown() && !data.hasRecast(spell.getSpellId())) {
                            addCooldown(player, spell, spell.getCooldownTicks(castLevel));
                        }
                    }
                } else {
                    spell.onCastComplete(level, castLevel, player, data, false);
                    if (meta.triggerCooldown()) {
                        addCooldown(player, spell, spell.getCooldownTicks(castLevel));
                    }
                }
                data.markDirty();
                shouldSync = true;
            }
        } else {
            // 4. Passive mana regeneration when not actively casting
            float maxMana = getMaxMana(player);
            if (data.getMana() < maxMana) {
                double perTick = ArcaneCoreMath.computeManaRegenPerTick(getManaRegenMultiplier(player));
                float nextMana = (float) ArcaneCoreMath.stepManaRegen(data.getMana(), maxMana, perTick);
                data.setMana(nextMana);
            } else if (data.getMana() > maxMana) {
                data.setMana(maxMana);
            }
        }

        // 5. Delta-throttled S2C sync
        if (shouldSync || (data.isDirty() && (player.tickCount % PERIODIC_SYNC_INTERVAL_TICKS == 0 || data.isCasting()))) {
            syncToClient(player);
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player != null) {
            ACTIVE_CAST_META.remove(player.getUUID());
        }
    }

    public static void clearAllRuntimeState() {
        ACTIVE_CAST_META.clear();
    }

    public static void syncToClient(ServerPlayer player) {
        if (player == null || player.connection == null || Services.PLATFORM.isFakePlayer(player)) {
            return;
        }
        ArcanePlayerData data = getPlayerData(player);
        data.consumeDirty();
        PacketDistributor.sendToPlayer(player, ArcaneStateSyncPayload.fromPlayerData(data));
    }

    public static int findBestInscribedSpellLevel(Player player, Identifier spellId, boolean includeInventory) {
        if (player == null || spellId == null) {
            return 0;
        }
        int best = 0;
        best = Math.max(best, inspectContainerStack(player.getMainHandItem(), spellId));
        best = Math.max(best, inspectContainerStack(player.getOffhandItem(), spellId));

        ArcanePlayerData data = getPlayerData(player);
        for (ItemStack relic : data.getRelicSlots()) {
            best = Math.max(best, inspectContainerStack(relic, spellId));
        }

        if (best <= 0 && includeInventory) {
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                best = Math.max(best, inspectContainerStack(stack, spellId));
            }
        }
        return best;
    }

    public static Optional<SpellSlotEntry> getSelectedSpell(Player player, @Nullable ItemStack preferredStack) {
        if (preferredStack != null && !preferredStack.isEmpty()) {
            SpellContainerData container = preferredStack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
            if (container != null && !container.isEmpty()) {
                return container.getSelectedSpell();
            }
        }
        if (player == null) {
            return Optional.empty();
        }
        for (ItemStack hand : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (hand != null && !hand.isEmpty()) {
                SpellContainerData container = hand.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
                if (container != null && !container.isEmpty()) {
                    return container.getSelectedSpell();
                }
            }
        }
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack != null && !stack.isEmpty()) {
                SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
                if (container != null && !container.isEmpty()) {
                    return container.getSelectedSpell();
                }
            }
        }
        return Optional.empty();
    }

    private static int inspectContainerStack(@Nullable ItemStack stack, Identifier spellId) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        // Exclude single-use spell scrolls so hotkeys cannot cast scrolls infinitely without consuming them
        if (stack.has(ModCinematicDataComponents.SPELL_SCROLL.get())
                && !stack.has(ModCinematicDataComponents.SPELL_CONTAINER.get())) {
            return 0;
        }
        SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        return container != null ? container.getSpellLevel(spellId) : 0;
    }

    private static void notifyCastFailure(
            ServerPlayer player,
            ArcaneSpell spell,
            int spellLevel,
            ArcaneCastSource source,
            ArcanePlayerData data,
            boolean isRecastStage
    ) {
        if (!isRecastStage && source != ArcaneCastSource.SCROLL) {
            if (data.isOnCooldown(spell.getSpellId())) {
                float sec = data.getRemainingCooldown(spell.getSpellId()) / 20.0f;
                player.sendOverlayMessage(
                        Component.translatable("ui.zoltraak_cinematic.spell_on_cooldown",
                                ArcaneCoreMath.formatDecimal(sec, 1)).withStyle(ChatFormatting.YELLOW)
                );
            } else if (data.getMana() + 1.0e-4f < spell.getManaCost(spellLevel)) {
                player.sendOverlayMessage(
                        Component.translatable("ui.zoltraak_cinematic.not_enough_mana").withStyle(ChatFormatting.RED)
                );
            }
        }
    }

    private static void playOptionalSound(ServerLevel level, ServerPlayer player, Optional<SoundEvent> soundOpt) {
        if (soundOpt != null && soundOpt.isPresent()) {
            level.playSound(null, player.blockPosition(), soundOpt.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }
}
