// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block.entity;

import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.function.Consumer;

/**
 * QualSealingStoneBlockEntity — Orchestrates the 5.0-Second Ancient Unsealing Ritual (MC 26.4 ValueIO).
 *
 * <p>Sequence Progression:</p>
 * <ul>
 *   <li>0.0s – 1.5s (Ticks 0..30): Sealing runes shift and crack with ancient resonance</li>
 *   <li>1.5s – 3.25s (Ticks 30..65): Harmonic mana surge</li>
 *   <li>3.25s – 5.0s (Ticks 65..99): Spacetime rupture resonance</li>
 *   <li>5.0s (Tick 100): Monolith shatters and Qual manifests in midair</li>
 * </ul>
 */
public class QualSealingStoneBlockEntity extends BlockEntity {

    private boolean unsealing = false;
    private int unsealTicks = 0;
    private static final int TOTAL_UNSEAL_TICKS = 100; // 5.0 seconds

    /** Dedicated-Server-safe client listener notified each unsealing tick regardless of camera frustum. */
    private static volatile Consumer<QualSealingStoneBlockEntity> clientUnsealTickHook;

    public static void setClientUnsealTickHook(Consumer<QualSealingStoneBlockEntity> hook) {
        clientUnsealTickHook = hook;
    }

    public QualSealingStoneBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModCinematicBlocks.QUAL_SEALING_STONE_BE.get(), pos, blockState);
    }

    public boolean isUnsealing() {
        return unsealing;
    }

    public void startUnsealing() {
        if (!this.unsealing && this.level != null && !this.level.isClientSide()) {
            this.unsealing = true;
            this.unsealTicks = 0;
            this.setChanged();

            if (this.level instanceof ServerLevel sl) {
                sl.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
                sl.playSound(null, this.worldPosition, ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.BLOCKS, 1.8f, 0.75f);
            }
        }
    }

    public void clientTick() {
        if (!this.unsealing) {
            return;
        }
        this.unsealTicks++;
        Consumer<QualSealingStoneBlockEntity> hook = clientUnsealTickHook;
        if (hook != null) {
            hook.accept(this);
        }
    }

    public void tick() {
        if (!this.unsealing || this.level == null || this.level.isClientSide()) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) this.level;
        unsealTicks++;
        this.setChanged();

        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 0.5;
        double cz = worldPosition.getZ() + 0.5;

        // Periodic sync with clients
        if (unsealTicks % 10 == 0) {
            serverLevel.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }

        if (unsealTicks <= 30) {
            if (unsealTicks % 10 == 0) {
                serverLevel.playSound(null, worldPosition, ModCinematicSounds.SINGULARITY_CHARGE.get(), SoundSource.BLOCKS, 1.5f, 0.9f);
            }
        } else if (unsealTicks <= 65) {
            if (unsealTicks % 12 == 0) {
                serverLevel.playSound(null, worldPosition, ModCinematicSounds.SINGULARITY_ACTIVE.get(), SoundSource.BLOCKS, 1.4f, 1.1f);
            }
        } else if (unsealTicks < TOTAL_UNSEAL_TICKS) {
            if (unsealTicks % 10 == 0) {
                serverLevel.playSound(null, worldPosition, ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 1.8f, 1.25f);
            }
        } else {
            serverLevel.playSound(null, worldPosition, ModCinematicSounds.SINGULARITY_EXPLODE.get(), SoundSource.HOSTILE, 3.5f, 0.85f);
            serverLevel.playSound(null, worldPosition, ModCinematicSounds.QUAL_SPAWN.get(), SoundSource.HOSTILE, 3.0f, 1.0f);

            QualBossEntity qual = ModCinematicEntities.QUAL_BOSS.get().create(serverLevel, EntitySpawnReason.TRIGGERED);
            if (qual != null) {
                qual.snapTo(cx, cy + 3.0, cz, 0.0f, 0.0f);
                qual.initializeHealthScaling();
                serverLevel.addFreshEntity(qual);
            }

            serverLevel.setBlock(worldPosition, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 3);
        }
    }

    public float getUnsealProgress(float partialTick) {
        if (!unsealing) {
            return 0.0f;
        }
        return Math.clamp((this.unsealTicks + partialTick) / (float) TOTAL_UNSEAL_TICKS, 0.0f, 1.0f);
    }

    public int getUnsealTicks() {
        return unsealTicks;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("Unsealing", this.unsealing);
        output.putInt("UnsealTicks", this.unsealTicks);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.unsealing = input.getBooleanOr("Unsealing", false);
        this.unsealTicks = Math.max(0, input.getIntOr("UnsealTicks", 0));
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
