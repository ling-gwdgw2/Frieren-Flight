// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.worldgen;

import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicWorldgen;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Colossal 1-Per-World <b>Ruins of the King's Tomb</b> structure (NeoForge 1.21.1 trunk, {@code MapCodec}).
 *
 * <p>Evaluates 5-point Surface Canyon heights across all 4 cardinal orientations so the Front Ravine
 * faces downhill on steep Tectonic/Terralith slopes, and anchors {@link GenerationStub} at
 * {@code surfaceY} so Vanilla's {@code Structure.isValidBiome} validates surface biomes (preventing
 * underground cave-biome mods such as Alex's Caves from rejecting the lone world tomb).</p>
 */
public class KingsTombStructure extends Structure {

    public static final MapCodec<KingsTombStructure> CODEC = simpleCodec(KingsTombStructure::new);

    public KingsTombStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int centerX = context.chunkPos().getMiddleBlockX();
        int centerZ = context.chunkPos().getMiddleBlockZ();
        Direction fallbackFacing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());

        int[][] probes = KingsTombLayout.CANYON_HEIGHT_PROBES;
        int[][] heightsPerFacing = new int[4][probes.length];
        for (int f = 0; f < 4; f++) {
            for (int p = 0; p < probes.length; p++) {
                int[] off = KingsTombLayout.toWorldOffsetXZ(f, probes[p][0], probes[p][1]);
                heightsPerFacing[f][p] = context.chunkGenerator().getFirstOccupiedHeight(
                        centerX + off[0], centerZ + off[1], Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
            }
        }

        KingsTombLayout.CanyonPlacement placement = KingsTombLayout.chooseBestFacingAndSurfaceY(
                heightsPerFacing,
                fallbackFacing.get2DDataValue(),
                context.chunkGenerator().getSeaLevel(),
                context.heightAccessor().getMinBuildHeight(),
                context.heightAccessor().getMaxBuildHeight()
        );

        Direction facing = Direction.from2DDataValue(placement.facing2D());
        int surfaceY = placement.surfaceY();
        int baseB3Y = surfaceY - KingsTombLayout.SURFACE_BASE_Y;
        BlockPos surfaceStubPos = new BlockPos(centerX, surfaceY, centerZ);
        BlockPos pieceOrigin = new BlockPos(centerX, baseB3Y, centerZ);
        long mazeSeed = context.seed() ^ ((long) context.chunkPos().x * 341873128712L) ^ ((long) context.chunkPos().z * 132897987541L);

        return Optional.of(new GenerationStub(surfaceStubPos, builder ->
                builder.addPiece(new KingsTombStructurePiece(pieceOrigin, facing, surfaceY, mazeSeed))));
    }

    @Override
    public StructureType<?> type() {
        return ModCinematicWorldgen.KINGS_TOMB_STRUCTURE.get();
    }
}
