// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.worldgen;

import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicWorldgen;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unique 1-Per-World Land-Seeking &amp; Structure-Aware Structure Placement (NeoForge 1.21.1 trunk, {@code MapCodec}).
 *
 * <p>Evaluates 25 deterministic Golden-Angle ring candidates strictly within
 * {@code [min_distance_blocks, max_distance_blocks]} using 100% public Vanilla APIs
 * ({@link Climate.Sampler} 5-point inland scoring + 5-chunk major-structure avoidance via
 * {@link ChunkGeneratorStructureState#hasStructureChunkInRange}) so Ruins of the King's Tomb
 * avoids oceans, rivers, extreme cliffs, villages, strongholds, and large modded dungeons while
 * keeping candidate {@code 0} identical on dry-land seeds and resolving {@code /locate} in O(1).</p>
 */
public class UniqueRingPlacement extends RandomSpreadStructurePlacement {

    private static final int SURFACE_CLIMATE_QUART_Y = QuartPos.fromBlock(64);
    private static final int MAJOR_STRUCTURE_MIN_SPACING = 16;
    private static final int MAX_SEED_CACHE_ENTRIES = 16;

    // Static seed cache cleared on server stop so O(1) getPotentialStructureChunk stays leak-free across worlds
    private static final ConcurrentHashMap<String, ChunkPos> GLOBAL_SEED_CACHE = new ConcurrentHashMap<>();

    public static final MapCodec<UniqueRingPlacement> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Vec3i.offsetCodec(16).optionalFieldOf("locate_offset", Vec3i.ZERO).forGetter(p -> p.locateOffset()),
                    FrequencyReductionMethod.CODEC.optionalFieldOf("frequency_reduction_method", FrequencyReductionMethod.DEFAULT).forGetter(p -> p.frequencyReductionMethod()),
                    Codec.floatRange(0.0f, 1.0f).optionalFieldOf("frequency", 1.0f).forGetter(p -> p.frequency()),
                    ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("salt", KingsTombLayout.DEFAULT_PLACEMENT_SALT).forGetter(p -> p.salt()),
                    ExclusionZone.CODEC.optionalFieldOf("exclusion_zone").forGetter(p -> p.exclusionZone()),
                    Codec.intRange(256, 8000).optionalFieldOf("min_distance_blocks", KingsTombLayout.DEFAULT_MIN_SPAWN_DISTANCE).forGetter(UniqueRingPlacement::minDistanceBlocks),
                    Codec.intRange(512, 12000).optionalFieldOf("max_distance_blocks", KingsTombLayout.DEFAULT_MAX_SPAWN_DISTANCE).forGetter(UniqueRingPlacement::maxDistanceBlocks)
            ).apply(instance, UniqueRingPlacement::new));

    private final int minDistanceBlocks;
    private final int maxDistanceBlocks;
    private final Map<ChunkGeneratorStructureState, ChunkPos> stateCache =
            Collections.synchronizedMap(new WeakHashMap<>());

    public UniqueRingPlacement(
            Vec3i locateOffset,
            FrequencyReductionMethod frequencyReductionMethod,
            float frequency,
            int salt,
            Optional<ExclusionZone> exclusionZone,
            int minDistanceBlocks,
            int maxDistanceBlocks
    ) {
        super(locateOffset, frequencyReductionMethod, frequency, Math.max(0, salt), exclusionZone, 100000, 1000, RandomSpreadType.LINEAR);
        int lo = Math.min(minDistanceBlocks, maxDistanceBlocks);
        int hi = Math.max(minDistanceBlocks, maxDistanceBlocks);
        this.minDistanceBlocks = Math.max(128, lo);
        this.maxDistanceBlocks = Math.max(this.minDistanceBlocks + 16, hi);
    }

    public static void clearAllCaches() {
        GLOBAL_SEED_CACHE.clear();
    }

    public int minDistanceBlocks() {
        return this.minDistanceBlocks;
    }

    public int maxDistanceBlocks() {
        return this.maxDistanceBlocks;
    }

    private String seedCacheKey(long levelSeed) {
        return levelSeed + ":" + this.minDistanceBlocks + ":" + this.maxDistanceBlocks + ":" + this.salt();
    }

    public ChunkPos computeUniqueChunk(long levelSeed) {
        ChunkPos cached = GLOBAL_SEED_CACHE.get(seedCacheKey(levelSeed));
        if (cached != null) {
            return cached;
        }
        KingsTombLayout.ChunkCoord cc = KingsTombLayout.computeUniqueTombChunk(
                levelSeed, this.minDistanceBlocks, this.maxDistanceBlocks, this.salt());
        return new ChunkPos(cc.chunkX(), cc.chunkZ());
    }

    /**
     * Resolves and caches the single unique winner chunk for the given {@link ChunkGeneratorStructureState},
     * scoring 25 deterministic Golden-Angle candidates for dry inland terrain and 5-chunk clearance
     * from major Vanilla &amp; modded structure sets. Thread-safe for multi-threaded worldgen (C2ME).
     */
    public ChunkPos resolveUniqueChunk(ChunkGeneratorStructureState state) {
        if (state == null) {
            return computeUniqueChunk(0L);
        }
        synchronized (this.stateCache) {
            ChunkPos existing = this.stateCache.get(state);
            if (existing != null) {
                return existing;
            }
        }

        long seed = state.getLevelSeed();
        List<KingsTombLayout.ChunkCoord> candidates = KingsTombLayout.computeRingCandidates(
                seed, this.minDistanceBlocks, this.maxDistanceBlocks, this.salt(),
                KingsTombLayout.RING_CANDIDATE_COUNT);
        int n = candidates.size();
        double[] terrainScores = new double[n];
        boolean[] structureConflicts = new boolean[n];

        Climate.Sampler sampler = (state.randomState() != null) ? state.randomState().sampler() : null;
        List<Holder<StructureSet>> allSets = state.possibleStructureSets();

        for (int i = 0; i < n; i++) {
            KingsTombLayout.ChunkCoord cand = candidates.get(i);
            terrainScores[i] = evaluateCandidateClimate(sampler, cand.chunkX(), cand.chunkZ());
            structureConflicts[i] = hasNearbyMajorStructure(state, allSets, cand.chunkX(), cand.chunkZ());

            // Fast-accept backward-compatible candidate 0 if already prime dry inland with zero structure conflicts
            if (i == 0 && terrainScores[0] >= KingsTombLayout.TOP_TIER_CLIMATE_SCORE && !structureConflicts[0]) {
                ChunkPos win0 = new ChunkPos(cand.chunkX(), cand.chunkZ());
                cacheWinner(state, seed, win0);
                return win0;
            }
        }

        int bestIdx = KingsTombLayout.selectBestCandidateIndex(
                terrainScores, structureConflicts, KingsTombLayout.TOP_TIER_CLIMATE_SCORE);
        KingsTombLayout.ChunkCoord best = candidates.get(bestIdx);
        ChunkPos winner = new ChunkPos(best.chunkX(), best.chunkZ());
        cacheWinner(state, seed, winner);
        return winner;
    }

    private void cacheWinner(ChunkGeneratorStructureState state, long seed, ChunkPos winner) {
        synchronized (this.stateCache) {
            this.stateCache.put(state, winner);
        }
        if (GLOBAL_SEED_CACHE.size() >= MAX_SEED_CACHE_ENTRIES) {
            GLOBAL_SEED_CACHE.clear();
        }
        GLOBAL_SEED_CACHE.put(seedCacheKey(seed), winner);
    }

    private static double evaluateCandidateClimate(Climate.Sampler sampler, int chunkX, int chunkZ) {
        if (sampler == null) {
            return 30.0d;
        }
        int centerX = chunkX * 16 + 8;
        int centerZ = chunkZ * 16 + 8;
        double minScore = Double.POSITIVE_INFINITY;
        double sumScore = 0.0d;
        int[][] offsets = KingsTombLayout.CLIMATE_SAMPLE_OFFSETS;
        for (int[] off : offsets) {
            Climate.TargetPoint pt = sampler.sample(
                    QuartPos.fromBlock(centerX + off[0]),
                    SURFACE_CLIMATE_QUART_Y,
                    QuartPos.fromBlock(centerZ + off[1])
            );
            float cont = Climate.unquantizeCoord(pt.continentalness());
            float eros = Climate.unquantizeCoord(pt.erosion());
            float weird = Climate.unquantizeCoord(pt.weirdness());
            double s = KingsTombLayout.scoreClimatePoint(cont, eros, weird);
            if (s < minScore) {
                minScore = s;
            }
            sumScore += s;
        }
        double avgScore = sumScore / offsets.length;
        // Weight minimum point heavily so the full 65x42 canyon footprint stays dry inland (not half in ocean)
        return 0.60d * minScore + 0.40d * avgScore;
    }

    private boolean hasNearbyMajorStructure(ChunkGeneratorStructureState state,
                                            List<Holder<StructureSet>> allSets, int chunkX, int chunkZ) {
        if (allSets == null || allSets.isEmpty()) {
            return false;
        }
        int radius = KingsTombLayout.STRUCTURE_AVOIDANCE_CHUNK_RADIUS;
        for (Holder<StructureSet> holder : allSets) {
            StructureSet set = holder.value();
            StructurePlacement other = set.placement();
            if (other == this || other instanceof UniqueRingPlacement) {
                continue; // Never recurse into self or another UniqueRingPlacement
            }
            boolean isMajor = (other instanceof ConcentricRingsStructurePlacement)
                    || (other instanceof RandomSpreadStructurePlacement rs && rs.spacing() >= MAJOR_STRUCTURE_MIN_SPACING);
            if (!isMajor) {
                continue;
            }
            if (state.hasStructureChunkInRange(holder, chunkX, chunkZ, radius)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int regionX, int regionZ) {
        ChunkPos cached = GLOBAL_SEED_CACHE.get(seedCacheKey(seed));
        if (cached != null) {
            return cached;
        }
        // Uncached fallback: enumerate all 25 ring candidates across a 5x5 residue grid (guaranteed hit by r <= 2)
        int rx = Math.floorDiv(regionX, this.spacing());
        int rz = Math.floorDiv(regionZ, this.spacing());
        int idx = Math.floorMod(rx, 5) + 5 * Math.floorMod(rz, 5);
        List<KingsTombLayout.ChunkCoord> candidates = KingsTombLayout.computeRingCandidates(
                seed, this.minDistanceBlocks, this.maxDistanceBlocks, this.salt(),
                KingsTombLayout.RING_CANDIDATE_COUNT);
        KingsTombLayout.ChunkCoord cc = candidates.get(Math.min(idx, candidates.size() - 1));
        return new ChunkPos(cc.chunkX(), cc.chunkZ());
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState structureState, int chunkX, int chunkZ) {
        ChunkPos unique = resolveUniqueChunk(structureState);
        return chunkX == unique.x && chunkZ == unique.z;
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModCinematicWorldgen.UNIQUE_RING_PLACEMENT.get();
    }
}
