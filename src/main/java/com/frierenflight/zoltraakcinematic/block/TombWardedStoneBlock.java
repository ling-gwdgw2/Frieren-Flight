// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/**
 * Tomb Warded Stone ({@code tomb_warded_stone}): ancient indigo-and-gold runic masonry
 * enclosing all 6 sides of the Royal Treasury Basilica inside Ruins of the King's Tomb.
 * Prevents Survival mining, pistons, Wither/Ender Dragon griefing, and explosions unless
 * {@code [kings_tomb].allowBreakVaultWalls} is enabled.
 */
public class TombWardedStoneBlock extends Block {

    public TombWardedStoneBlock(BlockBehaviour.Properties properties) {
        super(properties
                .sound(BlockSoundSets.DEEPSLATE_BRICKS)
                .strength(8.0f, 3600000.0f)
                .requiresCorrectToolForDrops()
                .pushReaction(PushReaction.IMMOVEABLE)
                .lightLevel(state -> 3));
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!ZoltraakCinematicConfig.isKingsTombAllowBreakVaultWalls() && (player == null || !player.isCreative())) {
            return 0.0f;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return ZoltraakCinematicConfig.isKingsTombAllowBreakVaultWalls();
    }
}
