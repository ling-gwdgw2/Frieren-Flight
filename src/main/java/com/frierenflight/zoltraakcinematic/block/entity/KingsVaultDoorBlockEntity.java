// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block.entity;

import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * BlockEntity controller for the monumental 7W x 9H King's Vault Gate (MC 26.4 ValueIO).
 */
public class KingsVaultDoorBlockEntity extends BlockEntity {

    private boolean unlocked = false;
    private boolean opening = false;
    private int openingTicks = 0;
    @Nullable
    private BlockPos pedestalPos;

    public KingsVaultDoorBlockEntity(BlockPos pos, BlockState state) {
        super(ModCinematicBlocks.KINGS_VAULT_DOOR_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        KingsVaultDoorHelper.registerLoadedDoor(this.level, this.worldPosition);
    }

    @Override
    public void setRemoved() {
        KingsVaultDoorHelper.unregisterLoadedDoor(this.level, this.worldPosition);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        KingsVaultDoorHelper.unregisterLoadedDoor(this.level, this.worldPosition);
        super.onChunkUnloaded();
    }

    public boolean isUnlocked() {
        return this.unlocked;
    }

    public boolean isOpening() {
        return this.opening;
    }

    public boolean isDoorSealed() {
        BlockState state = this.getBlockState();
        boolean openProp = state.hasProperty(KingsVaultDoorBlock.OPEN) && state.getValue(KingsVaultDoorBlock.OPEN);
        return !openProp && !this.unlocked;
    }

    public Direction getDoorFacing() {
        BlockState state = this.getBlockState();
        return state.hasProperty(KingsVaultDoorBlock.FACING) ? state.getValue(KingsVaultDoorBlock.FACING) : Direction.SOUTH;
    }

    public AABB getTreasuryBounds() {
        return KingsVaultDoorHelper.computeTreasuryBounds(this.worldPosition, getDoorFacing());
    }

    public boolean isInsideTreasury(BlockPos pos) {
        return KingsVaultDoorHelper.isInsideTreasury(this.worldPosition, getDoorFacing(), pos);
    }

    public int getOpeningTicks() {
        return this.openingTicks;
    }

    @Nullable
    public BlockPos getPedestalPos() {
        return this.pedestalPos;
    }

    public void bindToPedestal(@Nullable BlockPos pedestalPos) {
        this.pedestalPos = pedestalPos != null ? pedestalPos.immutable() : null;
        this.setChanged();
    }

    public void startOpening() {
        this.opening = true;
        this.openingTicks = 0;
        this.unlocked = false;
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public int incrementOpeningTicks() {
        this.openingTicks++;
        if (this.openingTicks % 5 == 0) {
            this.setChanged();
        }
        return this.openingTicks;
    }

    public void finishOpening() {
        this.opening = false;
        this.unlocked = true;
        this.openingTicks = KingsVaultDoorHelper.OPENING_DURATION_TICKS;
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public void markLocked() {
        this.opening = false;
        this.unlocked = false;
        this.openingTicks = 0;
        this.setChanged();
        if (this.level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public void clientTick() {
        if (this.opening && this.openingTicks < KingsVaultDoorHelper.OPENING_DURATION_TICKS) {
            this.openingTicks++;
        }
    }

    public void tick() {
        if (this.level instanceof ServerLevel sl) {
            KingsVaultDoorHelper.serverTick(sl, this.worldPosition, this.getBlockState(), this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("Unlocked", this.unlocked);
        output.putBoolean("Opening", this.opening);
        output.putInt("OpeningTicks", this.openingTicks);
        if (this.pedestalPos != null) {
            output.putLong("PedestalPos", this.pedestalPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.unlocked = input.getBooleanOr("Unlocked", false);
        this.opening = input.getBooleanOr("Opening", false);
        this.openingTicks = Math.max(0, Math.min(KingsVaultDoorHelper.OPENING_DURATION_TICKS, input.getIntOr("OpeningTicks", 0)));
        this.pedestalPos = input.getLong("PedestalPos").map(BlockPos::of).orElse(null);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        return saveCustomOnly(registries);
    }
}
