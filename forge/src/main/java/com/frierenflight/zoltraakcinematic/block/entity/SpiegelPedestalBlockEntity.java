// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block.entity;

import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalHelper;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Forge 1.20.1 BlockEntity wrapper backing {@code spiegel_pedestal}, delegating logic to {@link SpiegelPedestalHelper}.
 */
public class SpiegelPedestalBlockEntity extends BlockEntity {

    private int pedestalState = SpiegelPedestalHelper.STATE_SEALED;
    private boolean awakening = false;
    private int ritualTicks = 0;
    private int dormantCooldownTicks = 0;
    private int missingCoreTicks = 0;
    @Nullable
    private UUID activeCoreUuid;
    private boolean dungeonBound = false;
    @Nullable
    private BlockPos vaultDoorPos;
    private boolean pendingVaultUnlock = false;
    private boolean pendingVaultRelock = false;

    public SpiegelPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(ModCinematicBlocks.SPIEGEL_PEDESTAL_BE.get(), pos, state);
    }

    public int getPedestalState() {
        return this.pedestalState;
    }

    public boolean isAwakening() {
        return this.awakening;
    }

    public int getRitualTicks() {
        return this.ritualTicks;
    }

    public int getDormantCooldownTicks() {
        return this.dormantCooldownTicks;
    }

    @Nullable
    public UUID getActiveCoreUuid() {
        return this.activeCoreUuid;
    }

    public boolean isDungeonBound() {
        return this.dungeonBound;
    }

    @Nullable
    public BlockPos getVaultDoorPos() {
        return this.vaultDoorPos;
    }

    public boolean isPendingVaultUnlock() {
        return this.pendingVaultUnlock;
    }

    public boolean isPendingVaultRelock() {
        return this.pendingVaultRelock;
    }

    public void clearPendingVaultUnlock() {
        if (this.pendingVaultUnlock) {
            this.pendingVaultUnlock = false;
            this.setChanged();
        }
    }

    public void clearPendingVaultRelock() {
        if (this.pendingVaultRelock) {
            this.pendingVaultRelock = false;
            this.setChanged();
        }
    }

    public int getMissingCoreTicks() {
        return this.missingCoreTicks;
    }

    public void resetMissingCoreTicks() {
        this.missingCoreTicks = 0;
    }

    public int addMissingCoreTicks(int delta) {
        this.missingCoreTicks = Math.max(0, this.missingCoreTicks + delta);
        return this.missingCoreTicks;
    }

    public void bindToDungeon(@Nullable BlockPos vaultDoorPos) {
        this.dungeonBound = true;
        this.vaultDoorPos = vaultDoorPos != null ? vaultDoorPos.immutable() : null;
        this.setChanged();
    }

    public void startAwakening() {
        this.awakening = true;
        this.ritualTicks = 0;
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public int incrementRitualTicks() {
        this.ritualTicks++;
        this.setChanged();
        return this.ritualTicks;
    }

    public void markActive(UUID coreUuid) {
        this.awakening = false;
        this.ritualTicks = 0;
        this.missingCoreTicks = 0;
        this.pedestalState = SpiegelPedestalHelper.STATE_ACTIVE;
        this.activeCoreUuid = coreUuid;
        this.setChanged();
    }

    /**
     * Aborts awakening or recovers from a missing/discarded core back to {@code SEALED}
     * without triggering vault unlock or {@code relockVaultOnReset}.
     */
    public void abortAwakeningToSealed() {
        this.awakening = false;
        this.ritualTicks = 0;
        this.missingCoreTicks = 0;
        this.activeCoreUuid = null;
        this.dormantCooldownTicks = 0;
        this.pedestalState = SpiegelPedestalHelper.STATE_SEALED;
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            SpiegelPedestalHelper.syncBlockState(sl, this.worldPosition, this.getBlockState(), SpiegelPedestalHelper.STATE_SEALED);
        }
    }

    public void onCoreShattered() {
        if (this.pedestalState == SpiegelPedestalHelper.STATE_DORMANT) {
            return;
        }
        this.pendingVaultRelock = false;
        enterDormantState(ZoltraakCinematicConfig.getSpiegelPedestalResetSeconds() * 20);
        if (this.dungeonBound && this.vaultDoorPos != null && this.level instanceof ServerLevel sl) {
            com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper.UnlockResult res =
                    com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper.unlockVaultWithResult(
                            sl, this.vaultDoorPos, this.worldPosition);
            if (res == com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper.UnlockResult.UNLOADED) {
                this.pendingVaultUnlock = true;
                this.setChanged();
            } else {
                // On STARTED/ALREADY_OPEN the gate unseals; on CANCELED we stay DORMANT so players can
                // recharge after cooldown and retry without softlocking the pedestal or forcing an illegal unlock.
                this.pendingVaultUnlock = false;
                this.setChanged();
            }
        }
    }

    public void enterDormantState(int cooldownTicks) {
        this.awakening = false;
        this.ritualTicks = 0;
        this.missingCoreTicks = 0;
        this.activeCoreUuid = null;
        this.pedestalState = SpiegelPedestalHelper.STATE_DORMANT;
        this.dormantCooldownTicks = Math.max(0, cooldownTicks);
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            SpiegelPedestalHelper.syncBlockState(sl, this.worldPosition, this.getBlockState(), SpiegelPedestalHelper.STATE_DORMANT);
        }
    }

    public void resetToSealed() {
        this.awakening = false;
        this.ritualTicks = 0;
        this.missingCoreTicks = 0;
        this.activeCoreUuid = null;
        this.dormantCooldownTicks = 0;
        this.pendingVaultUnlock = false;
        this.pedestalState = SpiegelPedestalHelper.STATE_SEALED;
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            SpiegelPedestalHelper.syncBlockState(sl, this.worldPosition, this.getBlockState(), SpiegelPedestalHelper.STATE_SEALED);
            if (this.dungeonBound && this.vaultDoorPos != null && ZoltraakCinematicConfig.isKingsTombRelockVaultOnReset()) {
                boolean relocked = com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper.relockVaultIfLoaded(sl, this.vaultDoorPos);
                this.pendingVaultRelock = !relocked;
                this.setChanged();
            } else {
                this.pendingVaultRelock = false;
            }
        }
    }

    public void decrementDormantCooldown() {
        if (this.dormantCooldownTicks > 0) {
            this.dormantCooldownTicks--;
            if (this.dormantCooldownTicks % 20 == 0) {
                this.setChanged();
            }
        }
    }

    public void clientTick() {
        if (this.awakening) {
            this.ritualTicks++;
        }
    }

    public void tick() {
        if (this.level instanceof ServerLevel sl) {
            SpiegelPedestalHelper.serverTick(sl, this.worldPosition, this.getBlockState(), this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeStateToTag(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readStateFromTag(tag);
    }

    private void writeStateToTag(CompoundTag tag) {
        tag.putInt("PedestalState", this.pedestalState);
        tag.putBoolean("Awakening", this.awakening);
        tag.putInt("RitualTicks", this.ritualTicks);
        tag.putInt("DormantCooldownTicks", this.dormantCooldownTicks);
        tag.putBoolean("DungeonBound", this.dungeonBound);
        tag.putBoolean("PendingVaultUnlock", this.pendingVaultUnlock);
        tag.putBoolean("PendingVaultRelock", this.pendingVaultRelock);
        if (this.activeCoreUuid != null) {
            tag.putUUID("ActiveCoreUuid", this.activeCoreUuid);
        }
        if (this.vaultDoorPos != null) {
            tag.putLong("VaultDoorPos", this.vaultDoorPos.asLong());
        }
    }

    private void readStateFromTag(CompoundTag tag) {
        this.pedestalState = Math.max(0, Math.min(2, tag.getInt("PedestalState")));
        this.awakening = tag.getBoolean("Awakening");
        this.ritualTicks = Math.max(0, tag.getInt("RitualTicks"));
        this.dormantCooldownTicks = Math.max(0, tag.getInt("DormantCooldownTicks"));
        this.missingCoreTicks = 0;
        this.dungeonBound = tag.getBoolean("DungeonBound");
        this.pendingVaultUnlock = tag.getBoolean("PendingVaultUnlock");
        this.pendingVaultRelock = tag.getBoolean("PendingVaultRelock");
        this.activeCoreUuid = tag.hasUUID("ActiveCoreUuid") ? tag.getUUID("ActiveCoreUuid") : null;
        this.vaultDoorPos = tag.contains("VaultDoorPos") ? BlockPos.of(tag.getLong("VaultDoorPos")) : null;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        writeStateToTag(tag);
        return tag;
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        super.onDataPacket(net, pkt);
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            readStateFromTag(tag);
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        readStateFromTag(tag);
    }
}
