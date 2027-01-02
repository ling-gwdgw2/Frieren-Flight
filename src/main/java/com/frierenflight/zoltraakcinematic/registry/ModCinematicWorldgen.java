// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.worldgen.KingsTombStructure;
import com.frierenflight.zoltraakcinematic.worldgen.KingsTombStructurePiece;
import com.frierenflight.zoltraakcinematic.worldgen.UniqueRingPlacement;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Worldgen registrations for <b>Ruins of the King's Tomb</b> (Colossal 1-Per-World Monument, MC 26.4).
 */
public class ModCinematicWorldgen {

    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, ZoltraakCinematicMod.MODID);

    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, ZoltraakCinematicMod.MODID);

    public static final DeferredRegister<MapCodec<? extends StructurePlacement>> STRUCTURE_PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<KingsTombStructure>> KINGS_TOMB_STRUCTURE =
            STRUCTURE_TYPES.register("ruins_of_the_kings_tomb", () -> () -> KingsTombStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> KINGS_TOMB_PIECE =
            STRUCTURE_PIECES.register("kings_tomb_piece", () -> KingsTombStructurePiece::new);

    public static final DeferredHolder<MapCodec<? extends StructurePlacement>, MapCodec<RandomSpreadStructurePlacement>> UNIQUE_RING_PLACEMENT =
            STRUCTURE_PLACEMENTS.register("unique_ring", () -> UniqueRingPlacement.PLACEMENT_CODEC);

    public static void register(IEventBus eventBus) {
        STRUCTURE_TYPES.register(eventBus);
        STRUCTURE_PIECES.register(eventBus);
        STRUCTURE_PLACEMENTS.register(eventBus);
    }
}
