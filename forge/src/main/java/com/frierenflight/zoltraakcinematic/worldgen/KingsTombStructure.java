// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.worldgen;

import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicWorldgen;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Forge 1.20.1 override for {@code KingsTombStructure} ({@code Codec}).
 */
public class KingsTombStructure extends Structure {

    public static final Codec<KingsTombStructure> CODEC = simpleCodec(KingsTombStructure::new);

    public KingsTombStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int centerX = context.chunkPos().getMiddleBlockX();
        int centerZ = context.chunkPos().getMiddleBlockZ();
        int rawSurfaceY = context.chunkGenerator().getFirstOccupiedHeight(
                centerX, centerZ, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        int seaLevel = context.chunkGenerator().getSeaLevel();
        int minSurfaceY = Math.max(seaLevel + 8,
                context.heightAccessor().getMinBuildHeight() + 6 + KingsTombLayout.SURFACE_BASE_Y);
        int maxSurfaceY = Math.max(minSurfaceY, context.heightAccessor().getMaxBuildHeight() - 36);
        int surfaceY = Math.max(minSurfaceY, Math.min(maxSurfaceY, rawSurfaceY));
        int baseB3Y = surfaceY - KingsTombLayout.SURFACE_BASE_Y;
        BlockPos origin = new BlockPos(centerX, baseB3Y, centerZ);
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());
        long mazeSeed = context.seed() ^ ((long) context.chunkPos().x * 341873128712L) ^ ((long) context.chunkPos().z * 132897987541L);

        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new KingsTombStructurePiece(origin, facing, surfaceY, mazeSeed))));
    }

    @Override
    public StructureType<?> type() {
        return ModCinematicWorldgen.KINGS_TOMB_STRUCTURE.get();
    }
}
