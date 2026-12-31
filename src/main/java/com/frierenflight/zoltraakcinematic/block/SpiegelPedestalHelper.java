// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.api.event.SpiegelAwakenEvent;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

import java.util.UUID;

/**
 * Shared loader-neutral controller for {@link SpiegelPedestalBlock} and {@link SpiegelPedestalBlockEntity}.
 * Keeps NeoForge 1.21.1 and Forge 1.20.1 overrides thin while preserving identical SMP rules,
 * event firing, ritual timing, and future Ruins of the King's Tomb dungeon hooks.
 */
public final class SpiegelPedestalHelper {

    public static final int STATE_SEALED = 0;
    public static final int STATE_ACTIVE = 1;
    public static final int STATE_DORMANT = 2;
    public static final int TOTAL_AWAKEN_TICKS = 60; // 3.0s water-mirror resonance ritual
    public static final int MISSING_CORE_RESET_TICKS = 100; // 5.0s grace before self-healing active pedestal

    private SpiegelPedestalHelper() {}

    /**
     * Handles player right-click interaction on the Spiegel Pedestal across all 3 states.
     *
     * @return {@code true} if the interaction succeeded; {@code false} if consumed/denied.
     */
    public static boolean handleInteract(Level level, BlockPos pos, Player player, ItemStack heldStack, SpiegelPedestalBlockEntity tile) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        if (!ZoltraakCinematicConfig.isSpiegelEnabled()) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_disabled"), true);
            }
            return false;
        }

        if (tile.isAwakening()) {
            return false;
        }

        int state = tile.getPedestalState();
        if (state == STATE_ACTIVE) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_already_active"), true);
            }
            return false;
        }

        if (state == STATE_DORMANT) {
            int remaining = tile.getDormantCooldownTicks();
            if (remaining > 0) {
                int secs = Math.max(1, (remaining + 19) / 20);
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_dormant_cooldown", secs), true);
                }
                return false;
            }
            // Reactivate a cooled-down SMP pedestal using an Arcane Mana Crystal (or free in Creative)
            boolean isCreative = player != null && player.isCreative();
            boolean hasCrystal = heldStack != null && heldStack.is(ModCinematicItems.ARCANE_MANA_CRYSTAL.get());
            if (!isCreative && !hasCrystal) {
                if (player != null) {
                    player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_needs_crystal"), true);
                }
                return false;
            }
            if (!isCreative && hasCrystal) {
                heldStack.shrink(1);
            }
            tile.resetToSealed();
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4f, 1.25f);
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_pedestal_recharged"), true);
            }
            return true;
        }

        // STATE_SEALED -> Check per-dimension active Spiegel Core cap
        int maxCores = ZoltraakCinematicConfig.getMaxActiveSpiegelCoresPerLevel();
        if (maxCores > 0 && SpiegelEvents.countActiveCores(serverLevel) >= maxCores) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_cap_reached", maxCores), true);
            }
            return false;
        }

        SpiegelAwakenEvent event = new SpiegelAwakenEvent(serverLevel, pos.immutable(), player);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            Component denyMsg = event.getDenyMessage();
            if (denyMsg != null && player != null) {
                player.displayClientMessage(denyMsg, true);
            }
            return false;
        }

        tile.startAwakening();
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_awakening"), true);
        }
        return true;
    }

    /**
     * Advances server-side awakening ritual, active core liveness checks, and SMP dormant cooldowns.
     */
    public static void serverTick(ServerLevel serverLevel, BlockPos pos, BlockState state, SpiegelPedestalBlockEntity tile) {
        // Retry deferred vault unlock/relock once the linked Vault Gate chunk finishes loading
        if (tile.isDungeonBound() && tile.getVaultDoorPos() != null && serverLevel.getGameTime() % 20L == 0L) {
            BlockPos doorPos = tile.getVaultDoorPos();
            if (tile.isPendingVaultUnlock() && serverLevel.isLoaded(doorPos)) {
                KingsVaultDoorHelper.UnlockResult res = KingsVaultDoorHelper.unlockVaultWithResult(serverLevel, doorPos, pos);
                if (res != KingsVaultDoorHelper.UnlockResult.UNLOADED) {
                    tile.clearPendingVaultUnlock();
                }
            } else if (tile.isPendingVaultRelock()) {
                if (!ZoltraakCinematicConfig.isKingsTombRelockVaultOnReset()) {
                    tile.clearPendingVaultRelock();
                } else if (serverLevel.isLoaded(doorPos) && KingsVaultDoorHelper.relockVaultIfLoaded(serverLevel, doorPos)) {
                    tile.clearPendingVaultRelock();
                }
            }
        }

        if (tile.isAwakening()) {
            int ticks = tile.incrementRitualTicks();
            if (ticks == 1) {
                serverLevel.playSound(null, pos, ModCinematicSounds.SPIEGEL_AWAKEN.get(), SoundSource.BLOCKS, 1.8f, 1.0f);
            } else if (ticks == 20 || ticks == 40) {
                serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2f, 0.90f + ticks * 0.01f);
            }
            if (ticks >= TOTAL_AWAKEN_TICKS) {
                completeAwakening(serverLevel, pos, state, tile);
            }
            return;
        }

        int pedState = tile.getPedestalState();
        if (pedState == STATE_ACTIVE) {
            // Self-heal if linked core was cleared via discard/crash or canceled join (never falsely unlocks vault)
            UUID coreId = tile.getActiveCoreUuid();
            if (coreId == null) {
                tile.abortAwakeningToSealed();
            } else {
                Entity e = serverLevel.getEntity(coreId);
                if (e != null && e.isAlive() && !e.isRemoved()) {
                    tile.resetMissingCoreTicks();
                } else if (e != null && (!e.isAlive() || e.isRemoved())) {
                    tile.abortAwakeningToSealed();
                } else if (serverLevel.isLoaded(pos) && tile.addMissingCoreTicks(1) >= MISSING_CORE_RESET_TICKS) {
                    tile.abortAwakeningToSealed();
                }
            }
        } else if (pedState == STATE_DORMANT) {
            tile.decrementDormantCooldown();
        }
    }

    private static void completeAwakening(ServerLevel serverLevel, BlockPos pos, BlockState state, SpiegelPedestalBlockEntity tile) {
        int maxCores = ZoltraakCinematicConfig.getMaxActiveSpiegelCoresPerLevel();
        if (maxCores > 0 && SpiegelEvents.countActiveCores(serverLevel) >= maxCores) {
            tile.abortAwakeningToSealed();
            return;
        }
        SpiegelCoreEntity core = ModCinematicEntities.SPIEGEL_CORE.get().create(serverLevel);
        if (core == null) {
            tile.abortAwakeningToSealed();
            return;
        }
        Vec3 anchor = new Vec3(pos.getX() + 0.5d, pos.getY() + 2.35d, pos.getZ() + 0.5d);
        core.initializeAnchor(anchor, pos);
        if (!serverLevel.addFreshEntity(core)) {
            tile.abortAwakeningToSealed();
            return;
        }

        tile.markActive(core.getUUID());
        syncBlockState(serverLevel, pos, state, STATE_ACTIVE);
        serverLevel.playSound(null, pos, ModCinematicSounds.SPIEGEL_AWAKEN.get(), SoundSource.HOSTILE, 2.0f, 1.15f);
    }

    public static void syncBlockState(ServerLevel serverLevel, BlockPos pos, BlockState current, int newStateValue) {
        if (current.hasProperty(SpiegelPedestalBlock.STATE)
                && current.getValue(SpiegelPedestalBlock.STATE) != newStateValue) {
            serverLevel.setBlock(pos, current.setValue(SpiegelPedestalBlock.STATE, newStateValue), 3);
        } else {
            serverLevel.sendBlockUpdated(pos, current, current, 3);
        }
    }
}
