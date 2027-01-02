// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * QualSealingStoneBlock — Frieren's Ancient Sealing Monolith.
 *
 * <p>Indestructible runic monolith holding the sealed essence of Qual for 80 years.
 * Right-clicking begins the 5.0-second Unsealing Ritual.</p>
 */
public class QualSealingStoneBlock extends Block implements EntityBlock {

    protected static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 1.4D, 16.0D),
            Block.box(0.2D, 1.4D, 1.4D, 15.8D, 16.0D, 13.7D),
            Block.box(0.4D, 16.0D, 1.8D, 15.6D, 22.6D, 12.7D),
            Block.box(2.1D, 22.6D, 4.0D, 13.9D, 24.0D, 11.8D)
    );

    public QualSealingStoneBlock(BlockBehaviour.Properties properties) {
        super(properties
                .sound(BlockSoundSets.STONE)
                .strength(-1.0f, 3600000.0f) // Indestructible
                .noOcclusion()
                .lightLevel(state -> 6)
        );
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QualSealingStoneBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (blockEntityType != ModCinematicBlocks.QUAL_SEALING_STONE_BE.get()) {
            return null;
        }
        return (lvl, p, st, be) -> {
            if (be instanceof QualSealingStoneBlockEntity tile) {
                if (lvl.isClientSide()) {
                    tile.clientTick();
                } else {
                    tile.tick();
                }
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        return triggerUnseal(level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return triggerUnseal(level, pos, player);
    }

    private InteractionResult triggerUnseal(Level level, BlockPos pos, Player player) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof QualSealingStoneBlockEntity tile) {
            if (tile.isUnsealing()) {
                return InteractionResult.CONSUME;
            }
            if (!QualUnsealHelper.tryStartUnseal(level, pos, player, tile)) {
                return InteractionResult.CONSUME;
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
