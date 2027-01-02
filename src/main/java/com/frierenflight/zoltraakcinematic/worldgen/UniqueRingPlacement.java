// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.worldgen;

import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

import java.util.Optional;

/**
 * Unique 1-Per-World Structure Placement (MC 26.4, {@link AbstractSpreadingStructurePlacement}).
 *
 * <p>Extends {@link RandomSpreadStructurePlacement} so vanilla {@code /locate structure} and
 * {@code KingsTombLocatorItem} resolve the unique Overworld chunk natively. Uses strictly
 * {@code levelSeed} + JSON placement parameters ({@code min_distance_blocks},
 * {@code max_distance_blocks}, {@code salt}) so live TOML config reloads can never drift
 * {@link #isPlacementChunk} and spawn a second Ruins of the King's Tomb in an existing world.</p>
 */
public class UniqueRingPlacement extends RandomSpreadStructurePlacement {

    public static final MapCodec<UniqueRingPlacement> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Vec3i.offsetCodec(16).optionalFieldOf("locate_offset", Vec3i.ZERO).forGetter(UniqueRingPlacement::locateOffset),
                    AbstractSpreadingStructurePlacement.FrequencyReductionMethod.CODEC
                            .optionalFieldOf("frequency_reduction_method", AbstractSpreadingStructurePlacement.FrequencyReductionMethod.DEFAULT)
                            .forGetter(UniqueRingPlacement::frequencyReductionMethod),
                    Codec.floatRange(0.0f, 1.0f).optionalFieldOf("frequency", 1.0f).forGetter(UniqueRingPlacement::frequency),
                    ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("salt", KingsTombLayout.DEFAULT_PLACEMENT_SALT).forGetter(UniqueRingPlacement::salt),
                    AbstractSpreadingStructurePlacement.ExclusionZone.CODEC.optionalFieldOf("exclusion_zone").forGetter(UniqueRingPlacement::exclusionZone),
                    Codec.intRange(256, 8000).optionalFieldOf("min_distance_blocks", KingsTombLayout.DEFAULT_MIN_SPAWN_DISTANCE).forGetter(UniqueRingPlacement::minDistanceBlocks),
                    Codec.intRange(512, 12000).optionalFieldOf("max_distance_blocks", KingsTombLayout.DEFAULT_MAX_SPAWN_DISTANCE).forGetter(UniqueRingPlacement::maxDistanceBlocks)
            ).apply(instance, UniqueRingPlacement::new));

    /**
     * Registry-typed {@link MapCodec} matching {@link RandomSpreadStructurePlacement#codec()}
     * covariance while preserving identity lookup in {@code BuiltInRegistries.STRUCTURE_PLACEMENT}.
     */
    public static final MapCodec<RandomSpreadStructurePlacement> PLACEMENT_CODEC =
            CODEC.xmap(p -> p, p -> (UniqueRingPlacement) p);

    private final int minDistanceBlocks;
    private final int maxDistanceBlocks;

    public UniqueRingPlacement(
            Vec3i locateOffset,
            AbstractSpreadingStructurePlacement.FrequencyReductionMethod frequencyReductionMethod,
            float frequency,
            int salt,
            Optional<AbstractSpreadingStructurePlacement.ExclusionZone> exclusionZone,
            int minDistanceBlocks,
            int maxDistanceBlocks
    ) {
        // Large dummy spacing (100000) prevents duplicate grid collisions; our overrides pin the single unique chunk
        super(locateOffset, frequencyReductionMethod, frequency, Math.max(0, salt), exclusionZone, 100000, 1000, RandomSpreadType.LINEAR);
        int lo = Math.min(minDistanceBlocks, maxDistanceBlocks);
        int hi = Math.max(minDistanceBlocks, maxDistanceBlocks);
        this.minDistanceBlocks = Math.max(128, lo);
        this.maxDistanceBlocks = Math.max(this.minDistanceBlocks + 16, hi);
    }

    public int minDistanceBlocks() {
        return this.minDistanceBlocks;
    }

    public int maxDistanceBlocks() {
        return this.maxDistanceBlocks;
    }

    public ChunkPos computeUniqueChunk(long levelSeed) {
        KingsTombLayout.ChunkCoord cc = KingsTombLayout.computeUniqueTombChunk(
                levelSeed, this.minDistanceBlocks, this.maxDistanceBlocks, this.salt());
        return new ChunkPos(cc.chunkX(), cc.chunkZ());
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int regionX, int regionZ) {
        return computeUniqueChunk(seed);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState structureState, int chunkX, int chunkZ) {
        ChunkPos unique = computeUniqueChunk(structureState.getLevelSeed());
        return chunkX == unique.x() && chunkZ == unique.z();
    }

    @Override
    public MapCodec<RandomSpreadStructurePlacement> codec() {
        return PLACEMENT_CODEC;
    }
}
