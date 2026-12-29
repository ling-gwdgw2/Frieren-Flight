// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Spiegel Mirror Pedestal ({@code spiegel_pedestal}): ancient King's Tomb altar housing
 * the dormant Water-Mirror Demon. Supports 3 states ({@code SEALED}, {@code ACTIVE}, {@code DORMANT})
 * for SMP repeatability and plugs directly into future Ruins of the King's Tomb worldgen.
 */
public class SpiegelPedestalBlock extends Block implements EntityBlock {

    public static final IntegerProperty STATE = IntegerProperty.create("state", 0, 2);

    protected static final VoxelShape SHAPE = Shapes.or(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 4.0D, 15.0D),
            Block.box(3.0D, 4.0D, 3.0D, 13.0D, 12.0D, 13.0D),
            Block.box(1.0D, 12.0D, 1.0D, 15.0D, 16.0D, 15.0D)
    );

    public SpiegelPedestalBlock() {
        super(BlockBehaviour.Properties.of()
                .sound(SoundType.AMETHYST)
                .strength(6.0f, 3600000.0f)
                .noOcclusion()
                .lightLevel(st -> {
                    int s = st.getValue(STATE);
                    return s == SpiegelPedestalHelper.STATE_ACTIVE ? 12 : (s == SpiegelPedestalHelper.STATE_SEALED ? 6 : 2);
                })
        );
        this.registerDefaultState(this.stateDefinition.any().setValue(STATE, SpiegelPedestalHelper.STATE_SEALED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STATE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (state.getValue(STATE) == SpiegelPedestalHelper.STATE_ACTIVE) {
            return 0.0f;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SpiegelPedestalBlockEntity tile && (tile.isAwakening() || tile.isDungeonBound())) {
            return 0.0f;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpiegelPedestalBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (blockEntityType != ModCinematicBlocks.SPIEGEL_PEDESTAL_BE.get()) {
            return null;
        }
        return (lvl, p, st, be) -> {
            if (be instanceof SpiegelPedestalBlockEntity tile) {
                if (lvl.isClientSide()) {
                    tile.clientTick();
                } else {
                    tile.tick();
                }
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (hand != InteractionHand.MAIN_HAND) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SpiegelPedestalBlockEntity tile) {
            boolean ok = SpiegelPedestalHelper.handleInteract(level, pos, player, stack, tile);
            return ok ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SpiegelPedestalBlockEntity tile) {
            boolean ok = SpiegelPedestalHelper.handleInteract(level, pos, player, player.getMainHandItem(), tile);
            return ok ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
