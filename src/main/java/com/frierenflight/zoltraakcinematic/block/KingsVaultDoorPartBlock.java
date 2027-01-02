// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Structural filler block occupying the 62 non-controller cells of the monumental
 * 7W x 9H (63-block) King's Vault Gate. Zero BlockEntity overhead; switches collision
 * to {@link Shapes#empty()} automatically when its controller opens.
 */
public class KingsVaultDoorPartBlock extends Block {

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    private static final long LOCKED_SOUND_COOLDOWN_TICKS = 20L;
    private static final Map<UUID, Long> LAST_LOCKED_NOTIFY = new ConcurrentHashMap<>();

    public KingsVaultDoorPartBlock(BlockBehaviour.Properties properties) {
        super(properties
                .sound(BlockSoundSets.METAL)
                .strength(-1.0f, 3600000.0f)
                .noOcclusion()
                .noLootTable()
                .lightLevel(state -> state.getValue(OPEN) ? 0 : 7));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return (player != null && player.isCreative()) ? super.getDestroyProgress(state, player, level, pos) : 0.0f;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentBlockState, Direction side) {
        return adjacentBlockState.is(this) || adjacentBlockState.is(ModCinematicBlocks.KINGS_VAULT_DOOR.get());
    }

    public static void clearSoundThrottles() {
        LAST_LOCKED_NOTIFY.clear();
    }

    static void notifyLocked(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) {
            return;
        }
        long now = level.getGameTime();
        if (player != null) {
            UUID pid = player.getUUID();
            Long prev = LAST_LOCKED_NOTIFY.get(pid);
            if (prev != null && now >= prev && (now - prev) < LOCKED_SOUND_COOLDOWN_TICKS) {
                return;
            }
            LAST_LOCKED_NOTIFY.put(pid, now);
            if (LAST_LOCKED_NOTIFY.size() > 256) {
                LAST_LOCKED_NOTIFY.entrySet().removeIf(e -> e.getValue() == null || (now - e.getValue()) > 1200L);
            }
        }
        level.playSound(null, pos, ModCinematicSounds.KINGS_VAULT_LOCKED.get(), SoundSource.BLOCKS, 1.4f, 1.0f);
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_locked"));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!state.getValue(OPEN)) {
            notifyLocked(level, pos, player);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
