// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block.entity;

import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Forge 1.20.1 override for {@code KingsVaultDoorBlockEntity}.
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeState(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readState(tag);
    }

    private void writeState(CompoundTag tag) {
        tag.putBoolean("Unlocked", this.unlocked);
        tag.putBoolean("Opening", this.opening);
        tag.putInt("OpeningTicks", this.openingTicks);
        if (this.pedestalPos != null) {
            tag.putLong("PedestalPos", this.pedestalPos.asLong());
        }
    }

    private void readState(CompoundTag tag) {
        this.unlocked = tag.getBoolean("Unlocked");
        this.opening = tag.getBoolean("Opening");
        this.openingTicks = Math.max(0, Math.min(KingsVaultDoorHelper.OPENING_DURATION_TICKS, tag.getInt("OpeningTicks")));
        this.pedestalPos = tag.contains("PedestalPos") ? BlockPos.of(tag.getLong("PedestalPos")) : null;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        writeState(tag);
        return tag;
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt) {
        super.onDataPacket(net, pkt);
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            readState(tag);
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        readState(tag);
    }
}
