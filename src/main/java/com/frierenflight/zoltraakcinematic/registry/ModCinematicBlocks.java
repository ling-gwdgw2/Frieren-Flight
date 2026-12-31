// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorPartBlock;
import com.frierenflight.zoltraakcinematic.block.QualSealingStoneBlock;
import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalBlock;
import com.frierenflight.zoltraakcinematic.block.TombWardedStoneBlock;
import com.frierenflight.zoltraakcinematic.block.entity.KingsVaultDoorBlockEntity;
import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCinematicBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(ZoltraakCinematicMod.MODID);

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ZoltraakCinematicMod.MODID);

    public static final DeferredBlock<Block> QUAL_SEALING_STONE =
            BLOCKS.register("qual_sealing_stone", QualSealingStoneBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QualSealingStoneBlockEntity>> QUAL_SEALING_STONE_BE =
            BLOCK_ENTITIES.register("qual_sealing_stone", () ->
                    BlockEntityType.Builder.of(QualSealingStoneBlockEntity::new, QUAL_SEALING_STONE.get()).build(null));

    public static final DeferredBlock<Block> SPIEGEL_PEDESTAL =
            BLOCKS.register("spiegel_pedestal", SpiegelPedestalBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpiegelPedestalBlockEntity>> SPIEGEL_PEDESTAL_BE =
            BLOCK_ENTITIES.register("spiegel_pedestal", () ->
                    BlockEntityType.Builder.of(SpiegelPedestalBlockEntity::new, SPIEGEL_PEDESTAL.get()).build(null));

    public static final DeferredBlock<Block> TOMB_WARDED_STONE =
            BLOCKS.register("tomb_warded_stone", TombWardedStoneBlock::new);

    public static final DeferredBlock<Block> KINGS_VAULT_DOOR =
            BLOCKS.register("kings_vault_door", KingsVaultDoorBlock::new);

    public static final DeferredBlock<Block> KINGS_VAULT_DOOR_PART =
            BLOCKS.register("kings_vault_door_part", KingsVaultDoorPartBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KingsVaultDoorBlockEntity>> KINGS_VAULT_DOOR_BE =
            BLOCK_ENTITIES.register("kings_vault_door", () ->
                    BlockEntityType.Builder.of(KingsVaultDoorBlockEntity::new, KINGS_VAULT_DOOR.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
        BLOCK_ENTITIES.register(eventBus);
    }
}
