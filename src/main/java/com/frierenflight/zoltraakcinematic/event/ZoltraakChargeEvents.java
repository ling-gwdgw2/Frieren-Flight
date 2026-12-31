// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.frierenflight.zoltraakcinematic.network.ZoltraakChargeActionPayload;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.spell.ConvergentZoltraakSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import io.redspace.ironsspellbooks.api.item.ISpellbook;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative lifecycle & Right-Click stance controller for {@link ConvergentZoltraakSpell}
 * and {@link com.frierenflight.zoltraakcinematic.spell.CorruptedConvergentZoltraakSpell}.
 *
 * <p>Supports holding Right-Click with EITHER a Staff/Casting Implement OR a held {@link ISpellbook},
 * while strictly blocking non-RMB triggers (such as Iron's Spells' {@code R} Cast Key / QuickCast).</p>
 */
public final class ZoltraakChargeEvents {

    private static final Map<UUID, Integer> ACTIVE_STANCE_IDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SHOT_GAME_TICKS = new ConcurrentHashMap<>();

    private ZoltraakChargeEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ZoltraakChargeEvents::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(ZoltraakChargeEvents::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(ZoltraakChargeEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(ZoltraakChargeEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(ZoltraakChargeEvents::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ZoltraakChargeEvents::onServerStopping);
    }

    /**
     * Returns {@code true} if {@code stack} is a valid hand-held casting focus for Hold-RMB Convergent Zoltraak:
     * any Staff / Casting Implement OR any {@link ISpellbook}.
     */
    public static boolean isValidCastingHoldItem(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return Services.PLATFORM.isCastingImplement(stack) || stack.getItem() instanceof ISpellbook;
    }

    /**
     * Returns {@code true} if the player is currently holding a valid Staff/Casting Implement or Spellbook
     * in either Mainhand or Offhand.
     */
    public static boolean isPlayerHoldingValidFocus(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        return isValidCastingHoldItem(player.getMainHandItem())
                || isValidCastingHoldItem(player.getOffhandItem());
    }

    /**
     * Intercepts Right-Click while holding an {@link ISpellbook} directly in hand when a Convergent Zoltraak
     * spell is currently selected (since vanilla ISS SpellBook right-click otherwise tries to equip into Curios),
     * and suppresses duplicate right-click interactions while an active charging circle is already open.
     */
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.isCanceled()) {
            return;
        }
        Player player = event.getEntity();
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }

        if (player.level().isClientSide) {
            if (Services.PLATFORM.isClient() && ClientHandler.shouldCancelRightClick(player, event.getItemStack())) {
                event.setCancellationResult(InteractionResult.CONSUME);
                event.setCanceled(true);
            }
            return;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        // If the player already has an active stance circle, consume repeated RMB hold ticks quietly
        ZoltraakChargeCircleEntity existing = findActiveStance(serverPlayer);
        if (existing != null && existing.isCharging()) {
            existing.refreshHeartbeat();
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
            return;
        }

        // Support holding a Spellbook directly in Mainhand/Offhand + holding RMB when Convergent Zoltraak is selected
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof ISpellbook) {
            SpellSelectionManager ssm = new SpellSelectionManager(serverPlayer);
            SpellSelectionManager.SelectionOption option = ssm.getSelection();
            if (option != null && option.spellData != null && !option.spellData.equals(SpellData.EMPTY)) {
                AbstractSpell selected = option.spellData.getSpell();
                if (selected instanceof ConvergentZoltraakSpell convergent) {
                    int spellLevel = convergent.getLevelFor(option.spellData.getLevel(), serverPlayer);
                    if (beginStance(serverPlayer, convergent, spellLevel, option.getCastSource())) {
                        event.setCancellationResult(InteractionResult.CONSUME);
                        event.setCanceled(true);
                    }
                }
            }
        }
    }

    /**
     * Opens (or refreshes) the player's server-authoritative Hold-RMB charging magic circle.
     * Costs zero mana until Left-Click fires, but requires at least one minimum {@code 1.2x} shot of mana to open.
     */
    public static boolean beginStance(
            ServerPlayer player,
            ConvergentZoltraakSpell spell,
            int spellLevel,
            CastSource castSource
    ) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (!SpellRuleChecks.canCastGeneralSpell(level, player)) {
            return false;
        }
        if (castSource == CastSource.SCROLL) {
            player.displayClientMessage(
                    Component.translatable("ui.zoltraak_cinematic.convergent_inscribe_first").withStyle(ChatFormatting.GOLD),
                    true
            );
            return false;
        }
        if (!isPlayerHoldingValidFocus(player)) {
            player.displayClientMessage(
                    Component.translatable("ui.zoltraak_cinematic.convergent_rmb_only").withStyle(ChatFormatting.GOLD),
                    true
            );
            return false;
        }

        ZoltraakChargeCircleEntity existing = findActiveStance(player);
        if (existing != null && existing.isCharging() && existing.isCorrupted() == spell.isCorrupted()) {
            existing.refreshHeartbeat();
            return true;
        }
        if (existing != null) {
            existing.beginDisperse();
        }

        int safeLevel = Math.max(1, spellLevel);
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, spell.isCorrupted());
        int minMana = ZoltraakChargeMath.computeBaseShotManaCost(
                stdMana, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier());
        MagicData magicData = MagicData.getPlayerMagicData(player);
        if (!player.isCreative() && magicData.getMana() < (float) minMana - 1.0e-4f) {
            player.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.not_enough_mana").withStyle(ChatFormatting.RED),
                    true
            );
            return false;
        }

        // Fire SpellPreCastEvent for modpack/addon compatibility
        io.redspace.ironsspellbooks.api.events.SpellPreCastEvent preCast =
                new io.redspace.ironsspellbooks.api.events.SpellPreCastEvent(
                        player, spell.getSpellId(), safeLevel, spell.getSchoolType(), castSource);
        NeoForge.EVENT_BUS.post(preCast);
        if (preCast.isCanceled()) {
            return false;
        }

        ZoltraakChargeCircleEntity circle = new ZoltraakChargeCircleEntity(
                level, player, safeLevel, spell.isCorrupted() ? 1 : 0);
        level.addFreshEntity(circle);
        ACTIVE_STANCE_IDS.put(player.getUUID(), circle.getId());

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.70f, spell.isCorrupted() ? 0.65f : 0.92f);
        return true;
    }

    public static void handleClientAction(ServerPlayer player, int action) {
        if (player == null) {
            return;
        }
        ZoltraakChargeCircleEntity stance = findActiveStance(player);
        if (stance == null || !stance.isCharging()) {
            return;
        }
        if (action == ZoltraakChargeActionPayload.ACTION_FIRE) {
            stance.tryFireBeam(player);
        } else if (action == ZoltraakChargeActionPayload.ACTION_RELEASE) {
            stance.beginDisperse();
        } else if (action == ZoltraakChargeActionPayload.ACTION_HEARTBEAT) {
            stance.refreshHeartbeat();
        }
    }

    @Nullable
    public static ZoltraakChargeCircleEntity findActiveStance(ServerPlayer player) {
        Integer entityId = ACTIVE_STANCE_IDS.get(player.getUUID());
        if (entityId == null) {
            return null;
        }
        Entity entity = player.serverLevel().getEntity(entityId);
        if (entity instanceof ZoltraakChargeCircleEntity circle && !circle.isRemoved()) {
            return circle;
        }
        ACTIVE_STANCE_IDS.remove(player.getUUID(), entityId);
        return null;
    }

    public static void unregisterStance(UUID playerUuid, int entityId) {
        if (playerUuid != null) {
            ACTIVE_STANCE_IDS.remove(playerUuid, entityId);
        }
    }

    /**
     * Returns remaining per-player shot cooldown ticks (default 10 ticks = 0.50s) across both
     * sustained LMB firing and RMB release/re-open cycles.
     */
    public static int getRemainingShotCooldownTicks(@Nullable ServerPlayer player) {
        if (player == null) {
            return 0;
        }
        Long lastTick = LAST_SHOT_GAME_TICKS.get(player.getUUID());
        if (lastTick == null) {
            return 0;
        }
        return ZoltraakChargeMath.computeRemainingFireCooldownTicks(
                player.serverLevel().getGameTime(),
                lastTick,
                ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks()
        );
    }

    /**
     * Records a successful Convergent Zoltraak shot timestamp for per-player rapid-fire cooldown enforcement.
     */
    public static void recordShotFired(@Nullable ServerPlayer player) {
        if (player != null) {
            LAST_SHOT_GAME_TICKS.put(player.getUUID(), player.serverLevel().getGameTime());
        }
    }

    /**
     * Clears any recorded per-player rapid-fire shot cooldown (used on logout or automated QA cleanup).
     */
    public static void clearShotCooldown(@Nullable UUID playerUuid) {
        if (playerUuid != null) {
            LAST_SHOT_GAME_TICKS.remove(playerUuid);
        }
    }

    private static void disperseForPlayer(@Nullable Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        Integer entityId = ACTIVE_STANCE_IDS.remove(serverPlayer.getUUID());
        if (entityId == null) {
            return;
        }
        Entity entity = serverPlayer.serverLevel().getEntity(entityId);
        if (entity instanceof ZoltraakChargeCircleEntity circle && !circle.isRemoved()) {
            circle.beginDisperse();
        }
    }

    private static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || !(event.getEntity() instanceof ZoltraakChargeCircleEntity circle)) {
            return;
        }
        int id = circle.getId();
        ACTIVE_STANCE_IDS.values().removeIf(v -> v != null && v == id);
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Player p = event.getEntity();
        if (p != null) {
            LAST_SHOT_GAME_TICKS.remove(p.getUUID());
        }
        disperseForPlayer(p);
    }

    private static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        disperseForPlayer(event.getEntity());
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel) {
            ACTIVE_STANCE_IDS.clear();
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE_STANCE_IDS.clear();
        LAST_SHOT_GAME_TICKS.clear();
    }

    private static final class ClientHandler {
        private static boolean shouldCancelRightClick(Player player, ItemStack stack) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc == null || mc.player != player || mc.level == null) {
                return false;
            }
            if (com.frierenflight.zoltraakcinematic.client.ZoltraakCinematicClientEvents.findLocalActiveChargeCircle(mc) != null) {
                return true;
            }
            if (stack != null && stack.getItem() instanceof ISpellbook) {
                SpellSelectionManager ssm = io.redspace.ironsspellbooks.player.ClientMagicData.getSpellSelectionManager();
                if (ssm != null) {
                    SpellData selected = ssm.getSelectedSpellData();
                    return selected != null
                            && !selected.equals(SpellData.EMPTY)
                            && selected.getSpell() instanceof ConvergentZoltraakSpell;
                }
            }
            return false;
        }
    }
}
