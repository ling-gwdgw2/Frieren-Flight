// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java, loader-neutral, MC 26.4-ready architectural layout and unique 1-per-world placement
 * mathematics for <b>Ruins of the King's Tomb</b> (Colossal 3-Floor Rework v2).
 *
 * <p>Vertical Stack (117 blocks tall, {@code ly in [-1, 115]}, centered at {@code z = 0} horizontally
 * so max horizontal radius from structure start stays {@code <= 72} blocks / {@code 4.5} chunks —
 * zero chunk-edge clipping across all 4 rotations):</p>
 * <ul>
 *   <li><b>0. Organic Sunken Cliff Canyon &amp; 5-Pilaster Statue Facade</b>: Organic radial-falloff cliff
 *       amphitheater ({@code z in -71..-30}), front ravine approach, winding east cliffside stairs,
 *       3-layer sculpted King/Queens/Knights pilasters, 17b sunburst tympanum, and a straight 5-wide
 *       vaulted ceremonial staircase descending directly into B1</li>
 *   <li><b>B1. Vaulted Catacomb Labyrinth</b>: 65x65x9H weathered sandstone/stone-brick maze (13x13 cells,
 *       3b corridors with arched ribs &amp; hanging chain lanterns, 3 landmark mini-hubs, dead-end shrine alcoves)</li>
 *   <li><b>B2. Great Abyssal Sanctuary</b>: 69x69x30H cavern (18b abyss drop, twin overlook stairs into
 *       walkable Upper Catwalk y=65 &amp; Main Walkway y=58, 12 fluted columns with flying arches,
 *       4 buttressed broken bridges, and a hollow 15x15 Central Convergence Pier housing an internal
 *       24-step square-spiral descent into a hidden Sub-Abyssal Tunnel)</li>
 *   <li><b>B3-A. 2-Story Pillared Basilica &amp; South Axial Narthex</b>: Twin symmetric 34-step cloister
 *       stairs (with iron-bar Basilica peep windows) converging into the South Narthex for a 100-block
 *       straight axial sightline through 5 pairs of 2-story arched columns &amp; coffered vault ribs</li>
 *   <li><b>B3-B. Circular Spiegel Rotunda</b>: 61-diameter x 31H cavern dome (100% dry &amp; flat r&lt;=21
 *       12-point lavender/cream mosaic boss arena, burgundy damask walls, 8 sculpted sandstone statue-piers
 *       with wheel uplights, 360-degree chevron gallery, waxed weathered copper cornice, and stalactite dome)</li>
 *   <li><b>B3-C. Colossal Vault Gate &amp; Warded Royal Treasury</b>: 7W x 9H (63-block) bronze astrolabe gate
 *       + 29x27x20 burgundy/cavern treasury with hidden 6-face exterior Warded Shell, stepped gold mountain,
 *       warm candles, beveled gilded royal coffer &amp; 7 framed accessible loot chests</li>
 * </ul>
 */
public final class KingsTombLayout {

    public static final int DEFAULT_MIN_SPAWN_DISTANCE = 1500;
    public static final int DEFAULT_MAX_SPAWN_DISTANCE = 1700;
    public static final int DEFAULT_PLACEMENT_SALT = 778856519;

    // Worldgen compatibility constants (25-candidate Golden-Angle ring + 5-chunk structure avoidance)
    public static final int RING_CANDIDATE_COUNT = 25;
    public static final int STRUCTURE_AVOIDANCE_CHUNK_RADIUS = 5;
    public static final double TOP_TIER_CLIMATE_SCORE = 25.0d;
    private static final double GOLDEN_ANGLE_RAD = Math.PI * (3.0d - Math.sqrt(5.0d));

    // 5 Surface Canyon probe points in piece-local (lx, lz): Front Ravine, Terrace, West Wing, East Rim, Back Ridge
    public static final int[][] CANYON_HEIGHT_PROBES = {
            {0, -70},
            {0, -56},
            {-22, -52},
            {22, -52},
            {0, -38}
    };

    // 5 climate-sampling offsets (blocks) around candidate chunk center to ensure entire 65x42 canyon sits on land
    public static final int[][] CLIMATE_SAMPLE_OFFSETS = {
            {0, 0},
            {-24, 0},
            {24, 0},
            {0, -24},
            {0, 24}
    };

    // Local 2D horizontal directions matching Minecraft Direction.get2DDataValue()
    public static final int DIR_SOUTH = 0; // +Z local
    public static final int DIR_WEST = 1;  // -X local
    public static final int DIR_NORTH = 2; // -Z local
    public static final int DIR_EAST = 3;  // +X local

    // Bit-packed zero-allocation shape & connectivity flags for putOriented(...)
    public static final int FLAG_HALF_BOTTOM = 0;
    public static final int FLAG_HALF_TOP = 1 << 0;
    public static final int FLAG_SLAB_DOUBLE = 1 << 1;

    public static final int FLAG_CONNECT_S = 1 << 2; // local +Z
    public static final int FLAG_CONNECT_W = 1 << 3; // local -X
    public static final int FLAG_CONNECT_N = 1 << 4; // local -Z
    public static final int FLAG_CONNECT_E = 1 << 5; // local +X
    public static final int FLAG_CONNECT_MASK = FLAG_CONNECT_S | FLAG_CONNECT_W | FLAG_CONNECT_N | FLAG_CONNECT_E;
    public static final int FLAG_WALL_UP = 1 << 6;
    public static final int FLAG_WALL_TALL = 1 << 7;

    public static final int FLAG_RAIL_EW = FLAG_CONNECT_W | FLAG_CONNECT_E;
    public static final int FLAG_RAIL_EW_POST = FLAG_RAIL_EW | FLAG_WALL_UP;
    public static final int FLAG_RAIL_NS = FLAG_CONNECT_N | FLAG_CONNECT_S;
    public static final int FLAG_RAIL_NS_POST = FLAG_RAIL_NS | FLAG_WALL_UP;

    public static final int FLAG_DRIP_TIP = 0;
    public static final int FLAG_DRIP_FRUSTUM = 1 << 8;
    public static final int FLAG_DRIP_MIDDLE = 2 << 8;
    public static final int FLAG_DRIP_BASE = 3 << 8;
    public static final int FLAG_DRIP_MASK = 3 << 8;
    public static final int FLAG_DRIP_UP = 1 << 10;

    public static final int FLAG_CANDLES_SHIFT = 11;
    public static final int FLAG_CANDLES_MASK = 7 << FLAG_CANDLES_SHIFT;
    public static final int FLAG_CANDLES_1 = 1 << FLAG_CANDLES_SHIFT;
    public static final int FLAG_CANDLES_2 = 2 << FLAG_CANDLES_SHIFT;
    public static final int FLAG_CANDLES_3 = 3 << FLAG_CANDLES_SHIFT;
    public static final int FLAG_CANDLES_4 = 4 << FLAG_CANDLES_SHIFT;
    public static final int FLAG_CANDLE_LIT = 1 << 14;

    public static final int FLAG_FACE_UP = 1 << 15;
    public static final int FLAG_FACE_DOWN = 1 << 16;

    // Vertical offsets relative to B3 Rotunda floor (y = 0)
    public static final int B3_FLOOR_Y = 0;
    public static final int B3_ROTUNDA_RADIUS = 30;      // 61-block diameter (x in -30..30)
    public static final int B3_ROTUNDA_CENTER_Z = 0;     // Centered at structure origin
    public static final int B3_ROTUNDA_DOME_MAX_Y = 31;
    public static final int B3_BALCONY_Y = 13;

    // B3-A Basilica (south/front approach: z in -66..-31) + South Narthex (z in -71..-67)
    public static final int B3_BASILICA_HALF_W = 16;     // 33W
    public static final int B3_BASILICA_Z_MIN = -66;     // 36L (-66..-31)
    public static final int B3_BASILICA_Z_MAX = -31;
    public static final int B3_BASILICA_HEIGHT = 28;
    public static final int B3_NARTHEX_Z_MIN = -71;

    // B3-C Vault Gate & Royal Treasury Basilica (north/back: z in 30..56)
    public static final int VAULT_GATE_Z = 30;
    public static final int VAULT_GATE_HALF_W = 3;       // 7W (x in -3..3)
    public static final int VAULT_GATE_HEIGHT = 9;       // 9H (y in 1..9) -> 63 blocks
    public static final int VAULT_GATE_BLOCK_COUNT = (VAULT_GATE_HALF_W * 2 + 1) * VAULT_GATE_HEIGHT;
    public static final int TREASURY_HALF_W = 14;        // 29W (x in -14..14)
    public static final int TREASURY_Z_MIN = 30;
    public static final int TREASURY_Z_MAX = 56;         // 27L
    public static final int TREASURY_MAX_Y = 20;

    // Sub-Abyssal Tunnel (hidden cleanly under B2 Abyss floor y=40 and above Rotunda dome y<=31)
    public static final int SUB_TUNNEL_FLOOR_Y = 34;

    // B2 Great Abyssal Sanctuary (Abyss & Broken Bridges): y = 40..70 (18b abyss drop!)
    public static final int B2_FLOOR_Y = 40;
    public static final int B2_WALKWAY_Y = 58;           // 18b above abyss bottom
    public static final int B2_UPPER_CATWALK_Y = 65;     // Walkable upper panorama tier
    public static final int B2_TOP_Y = 70;
    public static final int B2_HALF_SIZE = 34;           // 69x69 (x,z in -34..34)

    // B1 Vaulted Catacomb Labyrinth: y = 74..83 (13x13 cells, 3b corridor + 2b wall = 65x65)
    public static final int B1_FLOOR_Y = 74;
    public static final int B1_HEIGHT = 9;               // y in 74..83 (7-8b vaulted interior clearance)
    public static final int B1_MAZE_CELLS = 13;
    public static final int B1_HALF_SIZE = 32;           // 65x65 (x,z in -32..32)

    // Zone 0 Surface Organic Cliff Canyon (anchored to surfaceY)
    public static final int SURFACE_BASE_Y = 86;         // Terrace floor at y = 88 (4b rock buffer over B1)
    public static final int SURFACE_HALF_W = 32;         // 65W organic canyon amphitheater
    public static final int SURFACE_Z_MIN = -71;         // Front ravine approach faces -Z
    public static final int SURFACE_Z_MAX = -30;         // 42L

    // Exact maximum horizontal radius (blocks) from structure origin (0, 0)
    public static final int MAX_HORIZONTAL_RADIUS = 72;  // 4.5 chunks (< 8-chunk MC hard limit)

    // Key anchor points in local (x, y, z) coordinates
    public static final LocalPos PEDESTAL_LOCAL = new LocalPos(0, B3_FLOOR_Y + 1, B3_ROTUNDA_CENTER_Z);
    public static final LocalPos VAULT_CONTROLLER_LOCAL = new LocalPos(0, B3_FLOOR_Y + 1, VAULT_GATE_Z);

    private KingsTombLayout() {}

    public record LocalPos(int x, int y, int z) {}

    public record ChunkCoord(int chunkX, int chunkZ) {}

    public record CanyonPlacement(int facing2D, int surfaceY) {}

    public record MazeData(int cells, boolean[][] openRight, boolean[][] openDown, List<int[]> deadEnds) {}

    /**
     * Piece-local horizontal XZ bounding box used for chunk-level culling in
     * {@link #buildTombVoxels(long, LocalBounds, TombBlockSink)}.
     */
    public record LocalBounds(int minX, int maxX, int minZ, int maxZ) {
        public static final LocalBounds ALL = new LocalBounds(
                -MAX_HORIZONTAL_RADIUS, MAX_HORIZONTAL_RADIUS,
                -MAX_HORIZONTAL_RADIUS, MAX_HORIZONTAL_RADIUS);

        public boolean intersects(int x0, int z0, int x1, int z1) {
            return x1 >= minX && x0 <= maxX && z1 >= minZ && z0 <= maxZ;
        }

        public boolean containsXZ(int x, int z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }
    }

    /**
     * Cross-version (MC 1.20.1, MC 1.21.1 &amp; MC 26.4 native) block palette emitted by
     * {@link #buildTombVoxels} so {@code KingsTombStructurePiece} and pure-Java unit tests
     * execute the exact same geometry builder with zero drift.
     */
    public enum TombBlock {
        AIR,
        WATER,
        MARBLE,
        MARBLE_SMOOTH,
        MARBLE_BRICK,
        MARBLE_DARK,
        SLATE_MURAL,
        DEEPSLATE,
        ABYSS,
        STAR_INLAY,
        GOLD,
        CLIFF,
        MOSSY,
        GRASS,
        MOSS_TOP,
        WARDED,
        LANTERN_FLOOR,
        LANTERN_HANG,
        SOUL_LANTERN_FLOOR,
        SOUL_LANTERN_HANG,
        CHAIN,
        COBBLED_DEEPSLATE_WALL,
        LADDER_NEG_X,
        LADDER_POS_X,
        TREASURY_THRESHOLD_STAIR,
        CHEST_ANTECHAMBER,
        MIMIC_CHEST,
        CHEST_TREASURY,
        VAULT_CTRL,
        VAULT_PART,
        PEDESTAL,
        // Anime-faithful cross-version full cubes (native in both MC 1.20.1 & MC 1.21.1)
        SANDSTONE,
        SMOOTH_SANDSTONE,
        CUT_SANDSTONE,
        CHISELED_SANDSTONE,
        END_STONE_BRICKS,
        CRACKED_STONE_BRICKS,
        CHISELED_STONE_BRICKS,
        MOSSY_COBBLESTONE,
        ANDESITE,
        TUFF,
        DRIPSTONE,
        WEATHERED_COPPER,
        PACKED_MUD,
        MUD_BRICKS,
        TERRACOTTA,
        RED_TERRACOTTA,
        PURPLE_TERRACOTTA,
        LIGHT_GRAY_TERRACOTTA,
        MOSS_CARPET,
        AZALEA_LEAVES,
        FLOWERING_AZALEA_LEAVES,
        RAW_GOLD,
        GILDED_BLACKSTONE,
        GOLD_COIN_PILE,
        DEEPSLATE_RAW,
        // Rework v2 cross-version architectural kit (100% native in MC 1.20.1 & MC 1.21.1)
        CHISELED_DEEPSLATE,
        DEEPSLATE_TILES,
        CRACKED_DEEPSLATE_BRICKS,
        POLISHED_BLACKSTONE_BRICKS,
        SANDSTONE_STAIRS,
        SMOOTH_SANDSTONE_STAIRS,
        STONE_BRICK_STAIRS,
        MOSSY_STONE_BRICK_STAIRS,
        DEEPSLATE_BRICK_STAIRS,
        POLISHED_DEEPSLATE_STAIRS,
        MUD_BRICK_STAIRS,
        WAXED_WEATHERED_COPPER_STAIRS,
        SANDSTONE_SLAB,
        SMOOTH_SANDSTONE_SLAB,
        CUT_SANDSTONE_SLAB,
        STONE_BRICK_SLAB,
        MOSSY_STONE_BRICK_SLAB,
        DEEPSLATE_BRICK_SLAB,
        POLISHED_DEEPSLATE_SLAB,
        MUD_BRICK_SLAB,
        WAXED_WEATHERED_COPPER_SLAB,
        SANDSTONE_WALL,
        STONE_BRICK_WALL,
        MOSSY_STONE_BRICK_WALL,
        DEEPSLATE_BRICK_WALL,
        MUD_BRICK_WALL,
        IRON_BARS,
        POINTED_DRIPSTONE,
        YELLOW_CANDLE,
        ORANGE_CANDLE,
        VINE,
        GLOW_LICHEN,
        HANGING_ROOTS
    }

    @FunctionalInterface
    public interface TombBlockSink {
        void put(int lx, int ly, int lz, TombBlock block);

        /**
         * Orientation- and shape-aware placement hook for stairs, slabs, connected walls,
         * iron bars, vines, glow lichen, candles, and pointed dripstone. Defaults to
         * {@link #put(int, int, int, TombBlock)} for simple block-only sinks.
         */
        default void putOriented(int lx, int ly, int lz, TombBlock block, int localDir2D, int shapeFlags) {
            put(lx, ly, lz, block);
        }
    }

    /**
     * Transforms piece-local {@code (lx, lz)} into world offset {@code (wx, wz)} using MC's
     * 2D horizontal data values ({@code 0=SOUTH, 1=WEST, 2=NORTH, 3=EAST}).
     */
    public static int[] toWorldOffsetXZ(int pieceFacing2D, int lx, int lz) {
        return switch (pieceFacing2D & 3) {
            case 2 -> new int[]{-lx, -lz}; // NORTH
            case 3 -> new int[]{lz, -lx};  // EAST
            case 1 -> new int[]{-lz, lx};  // WEST
            default -> new int[]{lx, lz};  // SOUTH
        };
    }

    /**
     * Exact inverse of {@link #toWorldOffsetXZ(int, int, int)}: maps world offset {@code (wx, wz)}
     * back to piece-local {@code (lx, lz)}.
     */
    public static int[] toLocalOffsetXZ(int pieceFacing2D, int wx, int wz) {
        return switch (pieceFacing2D & 3) {
            case 2 -> new int[]{-wx, -wz}; // NORTH
            case 3 -> new int[]{-wz, wx};  // EAST
            case 1 -> new int[]{wz, -wx};  // WEST
            default -> new int[]{wx, wz};  // SOUTH
        };
    }

    /**
     * Converts a world-offset XZ bounding box (relative to structure origin) into piece-local
     * {@link LocalBounds} for fast chunk-culled emission.
     */
    public static LocalBounds toLocalBoundsXZ(int pieceFacing2D, int worldMinX, int worldMaxX, int worldMinZ, int worldMaxZ) {
        int[] c0 = toLocalOffsetXZ(pieceFacing2D, worldMinX, worldMinZ);
        int[] c1 = toLocalOffsetXZ(pieceFacing2D, worldMaxX, worldMaxZ);
        return new LocalBounds(
                Math.min(c0[0], c1[0]), Math.max(c0[0], c1[0]),
                Math.min(c0[1], c1[1]), Math.max(c0[1], c1[1])
        );
    }

    /**
     * Rotates a local horizontal direction ({@code 0=SOUTH, 1=WEST, 2=NORTH, 3=EAST}) to match
     * {@link #toWorldOffsetXZ(int, int, int)} chirality identically across all 4 piece facings.
     */
    public static int rotateHorizontalDir2D(int pieceFacing2D, int localDir2D) {
        return switch (pieceFacing2D & 3) {
            case 2 -> (localDir2D + 2) & 3; // NORTH: opposite
            case 3 -> (localDir2D + 3) & 3; // EAST: counter-clockwise (matches (lx,lz)->(lz,-lx))
            case 1 -> (localDir2D + 1) & 3; // WEST: clockwise (matches (lx,lz)->(-lz,lx))
            default -> localDir2D & 3;      // SOUTH: identity
        };
    }

    /**
     * Rotates the 4 horizontal connection/attachment bits ({@link #FLAG_CONNECT_S/W/N/E}) inside
     * {@code shapeFlags} from piece-local space into world horizontal space.
     */
    public static int rotateConnectMask(int pieceFacing2D, int shapeFlags) {
        int rotated = 0;
        if ((shapeFlags & FLAG_CONNECT_S) != 0) rotated |= dirBit(rotateHorizontalDir2D(pieceFacing2D, DIR_SOUTH));
        if ((shapeFlags & FLAG_CONNECT_W) != 0) rotated |= dirBit(rotateHorizontalDir2D(pieceFacing2D, DIR_WEST));
        if ((shapeFlags & FLAG_CONNECT_N) != 0) rotated |= dirBit(rotateHorizontalDir2D(pieceFacing2D, DIR_NORTH));
        if ((shapeFlags & FLAG_CONNECT_E) != 0) rotated |= dirBit(rotateHorizontalDir2D(pieceFacing2D, DIR_EAST));
        return rotated;
    }

    private static int dirBit(int dir2D) {
        return switch (dir2D & 3) {
            case DIR_WEST -> FLAG_CONNECT_W;
            case DIR_NORTH -> FLAG_CONNECT_N;
            case DIR_EAST -> FLAG_CONNECT_E;
            default -> FLAG_CONNECT_S;
        };
    }

    /**
     * Returns {@code true} if piece-local {@code (lx, ly, lz)} lies strictly inside the vaulted
     * B3-C Royal Treasury interior (excluding all 6 exterior shell faces and the 7x9 Vault Gate).
     */
    public static boolean isInsideTreasuryInterior(int lx, int ly, int lz) {
        if (Math.abs(lx) >= TREASURY_HALF_W || lz <= VAULT_GATE_Z || lz >= TREASURY_Z_MAX) {
            return false;
        }
        int ceilY = treasuryCeilingY(lx);
        return ly >= B3_FLOOR_Y + 1 && ly < ceilY;
    }

    /**
     * Computes the single unique chunk coordinate in the entire Overworld for a given world seed,
     * strictly within {@code [minDistBlocks, maxDistBlocks]} blocks from {@code (0, 0)}.
     *
     * <p>Deterministic across NeoForge 1.21.1, Forge 1.20.1, and future MC 26.4 builds.</p>
     */
    public static ChunkCoord computeUniqueTombChunk(long worldSeed, int minDistBlocks, int maxDistBlocks, int salt) {
        int lo = Math.max(128, Math.min(minDistBlocks, maxDistBlocks));
        int hi = Math.max(lo + 16, Math.max(minDistBlocks, maxDistBlocks));

        // SplitMix64 hash of worldSeed + salt for uniform angular & radial distribution
        long h1 = mix64(worldSeed ^ (salt * 0x9E3779B97F4A7C15L));
        long h2 = mix64(h1 + 0xBF58476D1CE4E5B9L);

        double uAngle = ((h1 >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
        double uRad = ((h2 >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);

        double theta = uAngle * Math.PI * 2.0d;
        double radius = lo + uRad * (hi - lo);
        return snapChunkToRing(theta, radius, lo, hi);
    }

    /**
     * Generates a deterministic ordered list of {@code count} candidate chunks distributed around
     * the {@code [minDistBlocks, maxDistBlocks]} ring via Golden-Angle progression.
     * Index {@code 0} is guaranteed identical to {@link #computeUniqueTombChunk} for full
     * backwards compatibility on existing dry-land seeds.
     */
    public static List<ChunkCoord> computeRingCandidates(long worldSeed, int minDistBlocks, int maxDistBlocks,
                                                         int salt, int count) {
        int safeCount = Math.max(1, count);
        int lo = Math.max(128, Math.min(minDistBlocks, maxDistBlocks));
        int hi = Math.max(lo + 16, Math.max(minDistBlocks, maxDistBlocks));

        long h1 = mix64(worldSeed ^ (salt * 0x9E3779B97F4A7C15L));
        long h2 = mix64(h1 + 0xBF58476D1CE4E5B9L);
        double uAngle0 = ((h1 >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
        double uRad0 = ((h2 >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53);
        double theta0 = uAngle0 * Math.PI * 2.0d;

        List<ChunkCoord> out = new ArrayList<>(safeCount);
        for (int i = 0; i < safeCount; i++) {
            double theta = theta0 + i * GOLDEN_ANGLE_RAD;
            double uRad = (i == 0)
                    ? uRad0
                    : (((mix64(h2 + i * 0x9E3779B97F4A7C15L) >>> 11) & ((1L << 53) - 1)) / (double) (1L << 53));
            double radius = lo + uRad * (hi - lo);
            out.add(snapChunkToRing(theta, radius, lo, hi));
        }
        return out;
    }

    private static ChunkCoord snapChunkToRing(double theta, double radius, int lo, int hi) {
        int bx = (int) Math.round(Math.cos(theta) * radius);
        int bz = (int) Math.round(Math.sin(theta) * radius);
        int cx = Math.floorDiv(bx, 16);
        int cz = Math.floorDiv(bz, 16);

        double centerDist = Math.hypot(cx * 16 + 8, cz * 16 + 8);
        if (centerDist < lo || centerDist > hi) {
            double target = (lo + hi) * 0.5d;
            double scale = target / Math.max(1.0d, centerDist);
            int baseX = Math.floorDiv((int) Math.round((cx * 16 + 8) * scale), 16);
            int baseZ = Math.floorDiv((int) Math.round((cz * 16 + 8) * scale), 16);

            int bestX = baseX;
            int bestZ = baseZ;
            double bestErr = Double.MAX_VALUE;
            boolean found = false;
            for (int r = 0; r <= 4 && !found; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        int nx = baseX + dx;
                        int nz = baseZ + dz;
                        double d = Math.hypot(nx * 16 + 8, nz * 16 + 8);
                        if (d >= lo && d <= hi) {
                            double err = Math.abs(d - target);
                            if (err < bestErr) {
                                bestErr = err;
                                bestX = nx;
                                bestZ = nz;
                                found = true;
                            }
                        }
                    }
                }
            }
            cx = bestX;
            cz = bestZ;
        }
        return new ChunkCoord(cx, cz);
    }

    /**
     * Exact Vanilla {@code NoiseRouterData.peaksAndValleys(float)} transfer function mapping
     * unquantized climate weirdness into {@code [-1.0, +1.0]} (rivers sit below {@code -0.78}).
     */
    public static float peaksAndValleys(float weirdness) {
        return -((Math.abs(Math.abs(weirdness) - 0.6666667f) - 0.33333334f) * 3.0f);
    }

    /**
     * Scores a single unquantized Overworld climate sample for King's Tomb surface suitability.
     * Strongly favors dry inland plains/forests/rolling hills across Vanilla, Terralith, Tectonic,
     * Biomes O' Plenty, and Regions Unexplored while penalizing oceans, beaches, river gorges,
     * and extreme shattered cliffs. Empty/Superflat climate ({@code 0, 0, 0}) returns a neutral
     * top-tier score ({@code 30.0}) so candidate {@code 0} wins deterministically.
     */
    public static double scoreClimatePoint(float continentalness, float erosion, float weirdness) {
        if (continentalness == 0.0f && erosion == 0.0f && weirdness == 0.0f) {
            return 30.0d;
        }
        double score;
        if (continentalness < -0.455f) {
            score = -180.0d; // Deep Ocean
        } else if (continentalness < -0.19f) {
            score = -110.0d; // Ocean
        } else if (continentalness < -0.11f) {
            score = -35.0d;  // Coast / Beach
        } else if (continentalness < -0.05f) {
            score = 10.0d;   // Near-Coast
        } else if (continentalness <= 0.55f) {
            score = 45.0d;   // Prime Inland Plains / Forests / Hills
        } else {
            score = 35.0d;   // High Inland Plateau
        }

        float pv = peaksAndValleys(weirdness);
        if (pv < -0.78f) {
            score -= 45.0d;  // River valley / gorge
        } else if (pv > 0.82f) {
            score -= 22.0d;  // Extreme jagged peak
        } else if (pv >= -0.60f && pv <= 0.55f) {
            score += 8.0d;   // Rolling terrain sweet spot
        }

        if (erosion < -0.45f) {
            score -= 25.0d;  // Extreme shattered cliff
        } else if (erosion < -0.22f) {
            score -= 8.0d;   // Steep mountainside
        } else if (erosion <= 0.65f) {
            score += 6.0d;   // Stable buildable topography
        }
        return score;
    }

    /**
     * Deterministically selects the winning ring candidate index. Preserves candidate {@code 0}
     * whenever it already meets the dry-inland threshold without conflicting with nearby major
     * structures; otherwise picks the highest-scoring clean candidate across the ring.
     */
    public static int selectBestCandidateIndex(double[] terrainScores, boolean[] hasStructureConflict,
                                               double topTierThreshold) {
        if (terrainScores == null || terrainScores.length == 0) {
            return 0;
        }
        int n = terrainScores.length;
        boolean conflict0 = (hasStructureConflict != null && hasStructureConflict.length > 0 && hasStructureConflict[0]);
        if (terrainScores[0] >= topTierThreshold && !conflict0) {
            return 0;
        }
        int bestIdx = 0;
        double bestTotal = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            boolean conflict = (hasStructureConflict != null && i < hasStructureConflict.length && hasStructureConflict[i]);
            double total = terrainScores[i] - (conflict ? 65.0d : 0.0d);
            if (total > bestTotal) {
                bestTotal = total;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    /**
     * Chooses the optimal cardinal orientation and grounded {@code surfaceY} from 5-point Surface
     * Canyon terrain samples ({@code [frontRavine, terrace, west, east, backRidge]}) per facing.
     * Automatically aims the Front Ravine downhill and embeds the 5-Pilaster Facade into the rising
     * hillside on Tectonic/Terralith slopes while preserving random variety on flat plains.
     */
    public static CanyonPlacement chooseBestFacingAndSurfaceY(int[][] heightsPerFacing, int fallbackFacing2D,
                                                              int seaLevel, int minBuildY, int maxBuildY) {
        int fb = fallbackFacing2D & 3;
        int minSurfaceY = Math.max(seaLevel + 4, minBuildY + 6 + SURFACE_BASE_Y);
        int maxSurfaceY = Math.max(minSurfaceY, maxBuildY - 36);

        if (heightsPerFacing == null || heightsPerFacing.length < 4) {
            return new CanyonPlacement(fb, minSurfaceY);
        }

        int bestFacing = fb;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int f = 0; f < 4; f++) {
            int[] h = heightsPerFacing[f];
            if (h == null || h.length < 5) {
                continue;
            }
            int front = h[0];
            int west = h[2];
            int east = h[3];
            int back = h[4];

            int slopeBackToFront = back - front;
            int crossTilt = Math.abs(west - east);

            double score;
            if (slopeBackToFront >= 2 && slopeBackToFront <= 22) {
                score = 20.0d + Math.min(12.0d, slopeBackToFront * 0.8d);
            } else if (slopeBackToFront > 22) {
                score = 26.0d - (slopeBackToFront - 22) * 0.6d;
            } else if (slopeBackToFront >= -2) {
                score = 10.0d;
            } else {
                score = slopeBackToFront * 2.5d; // Penalize facing front ravine straight into a cliff wall
            }
            score -= crossTilt * 0.9d;
            if (front < seaLevel) {
                score -= 30.0d;
            }
            if (f == fb) {
                score += 2.0d; // Keep natural 4-way orientation variety on flat plains
            }

            if (score > bestScore) {
                bestScore = score;
                bestFacing = f;
            }
        }

        int[] chosen = heightsPerFacing[bestFacing];
        int[] sorted = new int[]{chosen[0], chosen[1], chosen[2], chosen[3], chosen[4]};
        java.util.Arrays.sort(sorted);
        // Trimmed 5-point average gently biased toward Front Ravine & Terrace walk-in level
        int rawSurfaceY = (int) Math.round((sorted[1] + sorted[2] + sorted[3] + chosen[0] + chosen[1]) / 5.0d);
        int clampedSurfaceY = Math.max(minSurfaceY, Math.min(maxSurfaceY, rawSurfaceY));
        return new CanyonPlacement(bestFacing, clampedSurfaceY);
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * Generates a deterministic 13x13 cell labyrinth for B1 Outer Maze (3b corridors, 2b walls)
     * with strategic cross-loops and recorded dead-ends for Mimic traps, Gargoyle statues, and loot.
     */
    public static MazeData generateB1Maze(long seed) {
        int n = B1_MAZE_CELLS;
        boolean[][] visited = new boolean[n][n];
        boolean[][] openRight = new boolean[n][n];
        boolean[][] openDown = new boolean[n][n];

        int[][] stack = new int[n * n][2];
        int top = 0;
        int mid = n / 2;
        stack[top][0] = 0;
        stack[top][1] = mid;
        top++;
        visited[0][mid] = true;

        long rng = mix64(seed ^ 0x5A01B1C3L);
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        int[] candR = new int[4];
        int[] candC = new int[4];

        while (top > 0) {
            int r = stack[top - 1][0];
            int c = stack[top - 1][1];
            int count = 0;
            for (int[] d : dirs) {
                int nr = r + d[0];
                int nc = c + d[1];
                if (nr >= 0 && nr < n && nc >= 0 && nc < n && !visited[nr][nc]) {
                    candR[count] = nr;
                    candC[count] = nc;
                    count++;
                }
            }
            if (count == 0) {
                top--;
                continue;
            }
            rng = mix64(rng);
            int pick = (int) (Math.abs(rng) % count);
            int nr = candR[pick];
            int nc = candC[pick];
            if (nr == r + 1) {
                openDown[r][c] = true;
            } else if (nr == r - 1) {
                openDown[nr][nc] = true;
            } else if (nc == c + 1) {
                openRight[r][c] = true;
            } else if (nc == c - 1) {
                openRight[nr][nc] = true;
            }
            visited[nr][nc] = true;
            stack[top][0] = nr;
            stack[top][1] = nc;
            top++;
        }

        // Open 6 strategic cross-loops so party groups split & rejoin naturally
        int[][] loops = {{2, 3}, {2, 9}, {6, 2}, {6, 10}, {10, 3}, {10, 9}};
        for (int[] lp : loops) {
            if (lp[0] < n && lp[1] < n - 1) {
                openRight[lp[0]][lp[1]] = true;
            }
        }

        // Collect dead-ends (excluding entry cell (0, mid) and exit cell (n-1, mid))
        List<int[]> deadEnds = new ArrayList<>();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if ((r == 0 && c == mid) || (r == n - 1 && c == mid)) {
                    continue;
                }
                int deg = 0;
                if (c > 0 && openRight[r][c - 1]) deg++;
                if (c < n - 1 && openRight[r][c]) deg++;
                if (r > 0 && openDown[r - 1][c]) deg++;
                if (r < n - 1 && openDown[r][c]) deg++;
                if (deg == 1) {
                    deadEnds.add(new int[]{r, c});
                }
            }
        }
        return new MazeData(n, openRight, openDown, deadEnds);
    }

    /**
     * Returns all 63 local coordinates belonging to the 7W x 9H King's Vault Gate.
     */
    public static List<LocalPos> getVaultGateBlocks() {
        List<LocalPos> out = new ArrayList<>(VAULT_GATE_BLOCK_COUNT);
        for (int x = -VAULT_GATE_HALF_W; x <= VAULT_GATE_HALF_W; x++) {
            for (int y = B3_FLOOR_Y + 1; y <= B3_FLOOR_Y + VAULT_GATE_HEIGHT; y++) {
                out.add(new LocalPos(x, y, VAULT_GATE_Z));
            }
        }
        return out;
    }

    /**
     * Computes the vaulted ceiling height across X for the B3 Royal Treasury Basilica.
     */
    public static int treasuryCeilingY(int localX) {
        return B3_FLOOR_Y + TREASURY_MAX_Y - Math.max(0, (Math.abs(localX) - 4) / 2);
    }

    /**
     * Computes the vaulted ceiling height across X for the B3 2-Story Pillared Basilica.
     */
    public static int basilicaCeilingY(int localX) {
        return B3_FLOOR_Y + B3_BASILICA_HEIGHT - Math.max(0, (Math.abs(localX) - 6) / 2);
    }

    /**
     * Computes the domed ceiling height for the 61-diameter circular Spiegel Rotunda.
     */
    public static int rotundaCeilingY(double distFromCenter) {
        int h = (int) Math.round(B3_ROTUNDA_DOME_MAX_Y - Math.max(0.0d, (distFromCenter - 10.0d) * 0.50d));
        return B3_FLOOR_Y + Math.max(21, Math.min(B3_ROTUNDA_DOME_MAX_Y, h));
    }

    /**
     * Returns {@code true} if {@code (x, y, z)} lies on the anti-cheese Warded Stone shell
     * enclosing all 6 faces of the B3 Royal Treasury Basilica (excluding the 7x9 Vault Gate opening).
     */
    public static boolean isTreasuryWardedShell(int x, int y, int z) {
        if (Math.abs(x) > TREASURY_HALF_W || z < TREASURY_Z_MIN || z > TREASURY_Z_MAX) {
            return false;
        }
        int ceilY = treasuryCeilingY(x);
        if (y < B3_FLOOR_Y || y > ceilY) {
            return false;
        }
        if (z == VAULT_GATE_Z && Math.abs(x) <= VAULT_GATE_HALF_W
                && y >= B3_FLOOR_Y + 1 && y <= B3_FLOOR_Y + VAULT_GATE_HEIGHT) {
            return false; // Occupied by the 7x9 King's Vault Gate
        }
        return y == B3_FLOOR_Y || y == ceilY || Math.abs(x) == TREASURY_HALF_W
                || z == TREASURY_Z_MIN || z == TREASURY_Z_MAX;
    }

    /**
     * Formats a short human-readable compass bearing (N, NE, E, SE, S, SW, W, NW) from delta (dx, dz).
     */
    public static String compassDirection(double dx, double dz) {
        if (Math.abs(dx) < 1.0e-4d && Math.abs(dz) < 1.0e-4d) {
            return "HERE";
        }
        double angle = Math.toDegrees(Math.atan2(dx, -dz)); // 0=North(-Z), 90=East(+X), 180=South(+Z), -90=West(-X)
        if (angle < 0.0d) {
            angle += 360.0d;
        }
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int idx = ((int) Math.floor((angle + 22.5d) / 45.0d)) & 7;
        return names[idx];
    }

    /**
     * Returns horizontal Euclidean distance in whole blocks rounded to nearest integer.
     */
    public static int horizontalDistance(int x0, int z0, int x1, int z1) {
        return (int) Math.round(Math.hypot(x1 - x0, z1 - z0));
    }

    /**
     * Returns {@code true} if local coordinates lie inside the anime-faithful 12-point
     * lavender Royal Compass Star inlaid on the dry circular Spiegel Rotunda floor.
     */
    public static boolean isInsideRotundaStar(int x, int z) {
        double dist = Math.hypot(x, z - B3_ROTUNDA_CENTER_Z);
        if (dist <= 4.0d) {
            return true;
        }
        if (dist <= 5.0d) {
            return false; // Crisp warm-cream ring framing the central medallion
        }
        if (dist > 20.6d) {
            return false;
        }
        double ang = Math.atan2(z - B3_ROTUNDA_CENTER_Z, x);
        double spike12 = Math.pow(Math.abs(Math.cos(ang * 6.0d)), 2.6d);
        double cardinalBoost = 2.2d * Math.pow(Math.abs(Math.cos(ang * 2.0d)), 6.0d);
        double starR = 7.2d + (11.0d + cardinalBoost) * spike12;
        return dist <= starR;
    }

    /**
     * Evaluates the organic cliff canyon roof height at piece-local {@code (x, z)}, returning
     * {@code -1} outside the tapered amphitheater envelope so Overworld terrain blends organically.
     * Shared by Zone 0 cliff building and {@code KingsTombStructurePiece}'s solid foundation skirt.
     */
    public static int surfaceCanyonTopY(int x, int z) {
        int sy = SURFACE_BASE_Y;
        if (Math.abs(x) > SURFACE_HALF_W || z < SURFACE_Z_MIN || z > SURFACE_Z_MAX) {
            return -1;
        }
        // Terrace & Front Ravine are carved flat down to sy + 2
        if (Math.abs(x) <= 19 && z >= -64 && z <= -50) {
            return sy + 2;
        }
        if (Math.abs(x) <= 4 && z >= SURFACE_Z_MIN && z <= -65) {
            return sy + 2;
        }
        // East cliffside landing + stair corridor must stay solidly supported
        if (x >= 19 && x <= 25 && z >= -65 && z <= -45) {
            return sy + 18;
        }
        // Facade & Portico backing block
        if (Math.abs(x) <= 18 && z >= -49 && z <= -42) {
            return sy + 24;
        }

        // Smooth organic horseshoe envelope around the sunken amphitheater
        double nx = Math.abs(x) / 31.5d;
        double nz = (z - (-49.0d)) / 21.5d; // centered on facade z=-49; -70.5.. -27.5
        double radial = Math.pow(Math.pow(nx, 2.4d) + Math.pow(Math.abs(nz), 2.4d), 1.0d / 2.4d);
        if (radial > 1.04d) {
            return -1;
        }
        // Hermite falloff from inner cliff rim (radial <= 0.72) down to tapered Overworld skirt
        double t = Math.max(0.0d, Math.min(1.0d, (radial - 0.68d) / 0.36d));
        double env = 1.0d - t * t * (3.0d - 2.0d * t);

        double baseRise;
        if (z >= -49) {
            baseRise = 23.0d + 2.2d * Math.sin(x * 0.21d) + 1.4d * Math.cos(z * 0.27d);
        } else if (z <= -65) {
            double ravineT = Math.min(1.0d, Math.max(0.0d, (Math.abs(x) - 4.0d) / 14.0d));
            baseRise = 3.0d + 10.0d * ravineT + 1.5d * Math.sin(x * 0.28d);
        } else {
            baseRise = 18.5d + 2.0d * Math.cos(z * 0.29d) + 1.2d * Math.sin(x * 0.24d);
        }
        int h = sy + 2 + (int) Math.round(baseRise * env);
        return h <= sy + 2 && radial > 0.88d ? -1 : h;
    }

    // -------------------------------------------------------------------------
    // Culling-aware micro-emitters (zero object allocation per voxel)
    // -------------------------------------------------------------------------

    private static void put(LocalBounds b, TombBlockSink sink, int x, int y, int z, TombBlock block) {
        if (b.containsXZ(x, z)) {
            sink.put(x, y, z, block);
        }
    }

    private static void putOri(LocalBounds b, TombBlockSink sink, int x, int y, int z,
                               TombBlock block, int dir2D, int flags) {
        if (b.containsXZ(x, z)) {
            sink.putOriented(x, y, z, block, dir2D, flags);
        }
    }

    private static void putStair(LocalBounds b, TombBlockSink sink, int x, int y, int z,
                                 TombBlock block, int facingDir2D, boolean topHalf) {
        if (b.containsXZ(x, z)) {
            sink.putOriented(x, y, z, block, facingDir2D, topHalf ? FLAG_HALF_TOP : FLAG_HALF_BOTTOM);
        }
    }

    private static void putSlab(LocalBounds b, TombBlockSink sink, int x, int y, int z,
                                TombBlock block, boolean topHalf) {
        if (b.containsXZ(x, z)) {
            sink.putOriented(x, y, z, block, DIR_SOUTH, topHalf ? FLAG_HALF_TOP : FLAG_HALF_BOTTOM);
        }
    }

    private static void putWall(LocalBounds b, TombBlockSink sink, int x, int y, int z,
                                TombBlock block, int connectFlags) {
        if (b.containsXZ(x, z)) {
            sink.putOriented(x, y, z, block, DIR_SOUTH, connectFlags);
        }
    }

    private static void fillBox(LocalBounds b, TombBlockSink sink,
                                int x0, int y0, int z0, int x1, int y1, int z1, TombBlock block) {
        int cx0 = Math.max(x0, b.minX());
        int cx1 = Math.min(x1, b.maxX());
        int cz0 = Math.max(z0, b.minZ());
        int cz1 = Math.min(z1, b.maxZ());
        if (cx0 > cx1 || cz0 > cz1 || y0 > y1) {
            return;
        }
        for (int x = cx0; x <= cx1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = cz0; z <= cz1; z++) {
                    sink.put(x, y, z, block);
                }
            }
        }
    }

    private static void emitStalactite(LocalBounds b, TombBlockSink sink, int x, int topY, int z, int len) {
        if (!b.containsXZ(x, z) || len <= 0) {
            return;
        }
        if (len == 1) {
            sink.putOriented(x, topY, z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_TIP);
        } else if (len == 2) {
            sink.putOriented(x, topY, z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_FRUSTUM);
            sink.putOriented(x, topY - 1, z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_TIP);
        } else {
            sink.putOriented(x, topY, z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_BASE);
            for (int i = 1; i < len - 2; i++) {
                sink.putOriented(x, topY - i, z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_MIDDLE);
            }
            sink.putOriented(x, topY - (len - 2), z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_FRUSTUM);
            sink.putOriented(x, topY - (len - 1), z, TombBlock.POINTED_DRIPSTONE, DIR_SOUTH, FLAG_DRIP_TIP);
        }
    }

    // -------------------------------------------------------------------------
    // Deterministic geological & architectural material gradients (Rule 4)
    // -------------------------------------------------------------------------

    private static TombBlock canyonRock(int x, int y, int z) {
        int h = Math.abs(x * 13 + y * 29 + z * 7);
        int band = Math.floorMod(y + ((x + z) >> 2), 7);
        if (h % 9 == 0) return TombBlock.MOSSY;
        if (band == 0 || band == 4) return TombBlock.DRIPSTONE;
        if (band == 1) return TombBlock.PACKED_MUD;
        if (band == 2) return TombBlock.TERRACOTTA;
        if (band == 3) return TombBlock.SANDSTONE;
        if (band == 5) return TombBlock.TUFF;
        return TombBlock.CLIFF;
    }

    private static TombBlock catacombWall(int x, int y, int z, int baseY) {
        int relY = y - baseY;
        int h = Math.abs(x * 11 + y * 19 + z * 13) % 10;
        if (relY <= 1) {
            return (h <= 3) ? TombBlock.TUFF : (h <= 6 ? TombBlock.MOSSY : TombBlock.CLIFF);
        }
        if (relY == 6) {
            return ((x + z) & 1) == 0 ? TombBlock.CUT_SANDSTONE : TombBlock.MUD_BRICKS;
        }
        if (h <= 3) return TombBlock.CLIFF;
        if (h <= 5) return TombBlock.CRACKED_STONE_BRICKS;
        if (h <= 7) return TombBlock.ANDESITE;
        if (h == 8) return TombBlock.SANDSTONE;
        return TombBlock.MOSSY;
    }

    private static TombBlock catacombFloor(int x, int z, boolean centerRunner) {
        int h = Math.abs(x * 13 + z * 17) % 10;
        if (centerRunner) {
            return (h <= 4) ? TombBlock.SMOOTH_SANDSTONE
                    : (h <= 7 ? TombBlock.SANDSTONE : TombBlock.CRACKED_STONE_BRICKS);
        }
        if (h <= 4) return TombBlock.CLIFF;
        if (h <= 6) return TombBlock.CRACKED_STONE_BRICKS;
        if (h <= 8) return TombBlock.ANDESITE;
        return TombBlock.MOSSY;
    }

    private static TombBlock abyssWall(int x, int y, int z) {
        int h = Math.abs(x * 17 + y * 23 + z * 7) % 12;
        if (y == B2_FLOOR_Y + 6 || y == B2_FLOOR_Y + 12 || y == B2_WALKWAY_Y || y == B2_UPPER_CATWALK_Y) {
            return ((x + z) & 3) == 0 ? TombBlock.CUT_SANDSTONE : TombBlock.SLATE_MURAL;
        }
        if (h <= 5) return TombBlock.DEEPSLATE;
        if (h <= 7) return TombBlock.CRACKED_DEEPSLATE_BRICKS;
        if (h <= 9) return TombBlock.DEEPSLATE_TILES;
        return TombBlock.TUFF;
    }

    private static TombBlock cavernRock(int x, int y, int z) {
        int h = Math.abs(x * 17 + y * 31 + z * 11) % 10;
        if (h <= 2) return TombBlock.TUFF;
        if (h <= 4) return TombBlock.DEEPSLATE_RAW;
        if (h <= 6) return TombBlock.ANDESITE;
        if (h == 7) return TombBlock.MOSSY_COBBLESTONE;
        return TombBlock.DRIPSTONE;
    }

    private static TombBlock burgundyDamask(int arcCoord, int y) {
        int p = Math.floorMod(arcCoord, 5);
        int py = Math.floorMod(y - 3, 6);
        // Repeating anime floral-diamond pale relief motif on dusty burgundy plaster
        boolean diamond = (Math.abs(p - 2) + Math.abs(py - 2) == 2)
                || (p == 2 && (py == 0 || py == 4));
        if (diamond) {
            return (py == 2 || py == 4) ? TombBlock.MUD_BRICKS : TombBlock.TERRACOTTA;
        }
        return ((arcCoord + y) & 3) == 0 ? TombBlock.TERRACOTTA : TombBlock.RED_TERRACOTTA;
    }

    /**
     * Emits the complete Ruins of the King's Tomb voxel layout in piece-local coordinates.
     * Delegates to {@link #buildTombVoxels(long, LocalBounds, TombBlockSink)} with
     * {@link LocalBounds#ALL}.
     */
    public static void buildTombVoxels(long mazeSeed, TombBlockSink sink) {
        buildTombVoxels(mazeSeed, LocalBounds.ALL, sink);
    }

    /**
     * Emits the Ruins of the King's Tomb voxel layout clipped strictly to {@code bounds} for fast
     * chunk-by-chunk worldgen with 100% block/orientation parity against full-structure builds.
     */
    public static void buildTombVoxels(long mazeSeed, LocalBounds bounds, TombBlockSink sink) {
        buildZone0SurfaceCanyon(bounds, sink);
        buildZoneB1CatacombMaze(mazeSeed, bounds, sink);
        buildTransitionSurfaceToB1(bounds, sink);
        buildZoneB2AbyssalSanctuary(bounds, sink);
        buildTransitionB1ToB2(bounds, sink);
        buildZoneB3ABasilica(bounds, sink);
        buildZoneB3BRotunda(bounds, sink);
        buildTransitionB2ToB3(bounds, sink);
        buildZoneB3CRoyalTreasury(bounds, sink);
    }

    // =========================================================================
    // 0. ORGANIC SUNKEN CLIFF CANYON, FRONT RAVINE, WINDING STAIR & 5 PILASTERS
    // =========================================================================
    private static void buildZone0SurfaceCanyon(LocalBounds b, TombBlockSink sink) {
        if (!b.intersects(-SURFACE_HALF_W, SURFACE_Z_MIN, SURFACE_HALF_W, SURFACE_Z_MAX)) {
            return;
        }
        int sy = SURFACE_BASE_Y; // 86; terrace floor y = 88
        int xMin = Math.max(-SURFACE_HALF_W, b.minX());
        int xMax = Math.min(SURFACE_HALF_W, b.maxX());
        int zMin = Math.max(SURFACE_Z_MIN, b.minZ());
        int zMax = Math.min(SURFACE_Z_MAX, b.maxZ());

        for (int x = xMin; x <= xMax; x++) {
            for (int z = zMin; z <= zMax; z++) {
                boolean inTerrace = (Math.abs(x) <= 19 && z >= -64 && z <= -50);
                boolean inRavine = (Math.abs(x) <= 4 && z >= SURFACE_Z_MIN && z <= -65);
                if (inTerrace || inRavine) {
                    // Solid 4-block rock base (y = 84..87, safely above B1 ceiling y = 83)
                    for (int y = sy - 2; y <= sy + 1; y++) {
                        sink.put(x, y, z, canyonRock(x, y, z));
                    }
                    int fh = Math.abs(x * 11 + z * 19) % 10;
                    boolean axialPath = Math.abs(x) <= 3;
                    TombBlock tile;
                    if (axialPath) {
                        tile = (fh <= 5) ? TombBlock.SMOOTH_SANDSTONE
                                : (fh <= 7 ? TombBlock.SANDSTONE : TombBlock.CRACKED_STONE_BRICKS);
                    } else if (Math.abs(x) == 4) {
                        tile = ((z & 1) == 0) ? TombBlock.CUT_SANDSTONE : TombBlock.CLIFF;
                    } else {
                        tile = fh <= 3 ? TombBlock.SMOOTH_SANDSTONE
                                : (fh <= 6 ? TombBlock.CLIFF
                                : (fh == 7 ? TombBlock.CRACKED_STONE_BRICKS
                                : (fh == 8 ? TombBlock.MOSSY : TombBlock.MOSS_TOP)));
                    }
                    sink.put(x, sy + 2, z, tile);
                    for (int y = sy + 3; y <= sy + 29; y++) {
                        sink.put(x, y, z, TombBlock.AIR);
                    }
                    // Overgrown moss tufts along outer terrace edges (away from center path)
                    if (inTerrace && (Math.abs(x) == 19 || (z == -63 && Math.abs(x) >= 6))
                            && (Math.abs(x * 7 + z * 13) % 4 == 0)) {
                        sink.put(x, sy + 3, z, TombBlock.MOSS_CARPET);
                    }
                    continue;
                }

                int h = surfaceCanyonTopY(x, z);
                if (h < 0) {
                    continue; // Outside organic canyon envelope -> preserve natural Overworld terrain
                }
                for (int y = sy - 2; y < h; y++) {
                    sink.put(x, y, z, canyonRock(x, y, z));
                }
                sink.put(x, h, z, ((x + z) & 2) == 0 ? TombBlock.MOSS_TOP : TombBlock.GRASS);
                // Clear sky above canyon rim
                for (int y = h + 1; y <= sy + 29; y++) {
                    sink.put(x, y, z, TombBlock.AIR);
                }
                // Persistent hanging greenery (kept clear of east stair corridor x=19..25, z=-65..-45)
                boolean inStairCorridor = (x >= 19 && x <= 25 && z >= -65 && z <= -45);
                boolean inFacadeCrown = (Math.abs(x) <= 18 && z >= -50 && z <= -45);
                if (!inStairCorridor && !inFacadeCrown && (Math.abs(x * 5 + z * 11) % 3 == 0)) {
                    TombBlock leaf = ((x + z) & 3) == 0
                            ? TombBlock.FLOWERING_AZALEA_LEAVES : TombBlock.AZALEA_LEAVES;
                    sink.put(x, h + 1, z, leaf);
                    if ((Math.abs(x) >= 22 || z >= -42) && (Math.abs(x * 3 + z * 7) % 2 == 0)) {
                        sink.put(x, h + 2, z, TombBlock.AZALEA_LEAVES);
                    }
                }
            }
        }

        // Front Stone Balustrade along south-facing rim of terrace (z = -64) with 9-wide central ravine gateway
        int balZ = -64;
        for (int x = -19; x <= 19; x++) {
            if (Math.abs(x) <= 4) {
                continue; // Open 9-wide Ravine Entrance Gateway
            }
            if (Math.abs(x) == 5 || Math.abs(x) == 12 || Math.abs(x) == 18) {
                put(b, sink, x, sy + 3, balZ, TombBlock.CUT_SANDSTONE);
                put(b, sink, x, sy + 4, balZ, TombBlock.SMOOTH_SANDSTONE);
                if (Math.abs(x) == 5) {
                    put(b, sink, x, sy + 5, balZ, TombBlock.CHISELED_SANDSTONE);
                    put(b, sink, x, sy + 6, balZ, TombBlock.LANTERN_FLOOR);
                } else {
                    put(b, sink, x, sy + 5, balZ, TombBlock.CHISELED_STONE_BRICKS);
                    putSlab(b, sink, x, sy + 6, balZ, TombBlock.CUT_SANDSTONE_SLAB, false);
                }
            } else {
                putWall(b, sink, x, sy + 3, balZ,
                        ((x & 1) == 0) ? TombBlock.SANDSTONE_WALL : TombBlock.STONE_BRICK_WALL, FLAG_RAIL_EW);
            }
        }

        // Walkable Winding East Cliffside Staircase (100% real Stairs, zero jumping!):
        // Upper cliff rim landing (x=20..24, z=-48..-46, floor y=104) descending 16 steps (z=-49..-64) to terrace (y=88)
        for (int x = 20; x <= 24; x++) {
            for (int z = -48; z <= -46; z++) {
                fillBox(b, sink, x, sy - 2, z, x, sy + 17, z, canyonRock(x, sy + 10, z));
                put(b, sink, x, sy + 18, z, ((x + z) & 1) == 0 ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF);
                fillBox(b, sink, x, sy + 19, z, x, sy + 29, z, TombBlock.AIR);
            }
        }
        for (int s = 0; s <= 15; s++) {
            int dy = (sy + 18) - s; // 104 down to 89 (step s=15 at y=89 steps 0.5b down onto terrace y=88!)
            int dz = -49 - s;       // -49 down to -64
            for (int x = 20; x <= 22; x++) {
                for (int y = sy - 2; y < dy; y++) {
                    put(b, sink, x, y, dz, canyonRock(x, y, dz));
                }
                putStair(b, sink, x, dy, dz,
                        ((x + s) & 1) == 0 ? TombBlock.SMOOTH_SANDSTONE_STAIRS : TombBlock.STONE_BRICK_STAIRS,
                        DIR_SOUTH, false);
                fillBox(b, sink, x, dy + 1, dz, x, sy + 29, dz, TombBlock.AIR);
            }
            // Protective canyon parapet on pit side (x = 19), opening cleanly onto terrace at bottom (s = 13..15)
            if (s <= 12) {
                for (int y = sy + 2; y <= dy; y++) {
                    put(b, sink, 19, y, dz, canyonRock(19, y, dz));
                }
                putWall(b, sink, 19, dy + 1, dz,
                        (s % 2 == 0) ? TombBlock.SANDSTONE_WALL : TombBlock.STONE_BRICK_WALL,
                        (s % 4 == 0) ? FLAG_RAIL_NS_POST : FLAG_RAIL_NS);
                fillBox(b, sink, 19, dy + 2, dz, 19, sy + 29, dz, TombBlock.AIR);
            } else {
                put(b, sink, 19, sy + 2, dz, TombBlock.SMOOTH_SANDSTONE);
                fillBox(b, sink, 19, sy + 3, dz, 19, sy + 12, dz, TombBlock.AIR);
            }
        }
        // Bottom turning landing at z = -65, x = 19..22 (floor y = 88) connecting into terrace (x = 19, z = -64..-62)
        for (int x = 19; x <= 22; x++) {
            for (int y = sy - 2; y <= sy + 1; y++) {
                put(b, sink, x, y, -65, canyonRock(x, y, -65));
            }
            put(b, sink, x, sy + 2, -65, TombBlock.SMOOTH_SANDSTONE);
            fillBox(b, sink, x, sy + 3, -65, x, sy + 12, -65, TombBlock.AIR);
        }
        // Ensure bottom entry from landing into terrace at (x = 19, z = -64..-62, y = 89..95) is clear of balustrade
        fillBox(b, sink, 18, sy + 3, -64, 19, sy + 8, -62, TombBlock.AIR);
        put(b, sink, 18, sy + 2, -64, TombBlock.SMOOTH_SANDSTONE);
        put(b, sink, 19, sy + 2, -64, TombBlock.SMOOTH_SANDSTONE);

        // Trailing vines draped along West canyon cliff wall (x=-19 -> backing x=-20) and East stair retaining wall (x=18 -> backing x=19)
        for (int z = -62; z <= -50; z += 3) {
            int westTop = surfaceCanyonTopY(-20, z);
            if (westTop >= sy + 12) {
                int vineLen = 4 + (Math.abs(z * 7) % 5);
                for (int dy = 0; dy < vineLen; dy++) {
                    int vy = westTop - 1 - dy;
                    if (vy >= sy + 6) {
                        putOri(b, sink, -19, vy, z, TombBlock.VINE, DIR_SOUTH, FLAG_CONNECT_W);
                    }
                }
            }
            int s = -49 - z; // stair index along east cliffside staircase
            if (s >= 1 && s <= 11) {
                int stairDy = (sy + 18) - s; // solid retaining wall rock exists at (19, sy+2..stairDy, z)
                int vineLen = 3 + (Math.abs(z * 5) % 4);
                for (int dy = 0; dy < vineLen; dy++) {
                    int vy = stairDy - 1 - dy;
                    if (vy >= sy + 5) {
                        putOri(b, sink, 18, vy, z, TombBlock.VINE, DIR_SOUTH, FLAG_CONNECT_E);
                    }
                }
            }
        }

        // 5 Monumental 3-Layer Sculpted Statue-Pilasters (King center, 2 Queens, 2 Knights) at z = -49
        int fz = -49;
        // Shadowed recessed Portico Colonnade Hall behind pilasters (x in -16..16, z in fz+1..fz+4 = -48..-45)
        fillBox(b, sink, -17, sy + 2, fz - 1, 17, sy + 2, fz + 5, TombBlock.SMOOTH_SANDSTONE);
        fillBox(b, sink, -17, sy + 3, fz + 5, 17, sy + 18, fz + 6, TombBlock.DEEPSLATE);
        fillBox(b, sink, -16, sy + 3, fz, 16, sy + 17, fz + 4, TombBlock.AIR);
        fillBox(b, sink, -17, sy + 18, fz - 1, 17, sy + 18, fz + 5, TombBlock.TUFF);

        // Subtle warm brazier lanterns inside Portico Colonnade flanking the 4 shadowed bays
        for (int lx : new int[]{-11, -4, 4, 11}) {
            put(b, sink, lx, sy + 3, fz + 4, TombBlock.CUT_SANDSTONE);
            put(b, sink, lx, sy + 4, fz + 4, TombBlock.LANTERN_FLOOR);
        }

        int[] pilasterXs = {-14, -7, 0, 7, 14};
        for (int px : pilasterXs) {
            // 1. Stepped 3-layer Plinth Base (y = 89..91)
            fillBox(b, sink, px - 1, sy + 3, fz - 1, px + 1, sy + 5, fz, TombBlock.SMOOTH_SANDSTONE);
            putStair(b, sink, px - 1, sy + 3, fz - 2, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, false);
            put(b, sink, px, sy + 3, fz - 2, TombBlock.CUT_SANDSTONE);
            putStair(b, sink, px + 1, sy + 3, fz - 2, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, false);
            put(b, sink, px - 1, sy + 4, fz - 2, TombBlock.SMOOTH_SANDSTONE);
            put(b, sink, px, sy + 4, fz - 2, TombBlock.CHISELED_STONE_BRICKS);
            put(b, sink, px + 1, sy + 4, fz - 2, TombBlock.SMOOTH_SANDSTONE);
            for (int dx = -1; dx <= 1; dx++) {
                putStair(b, sink, px + dx, sy + 5, fz - 2, TombBlock.SANDSTONE_STAIRS, DIR_SOUTH, true);
            }

            // 2. Flanking fluted jambs + deep dark shadow niche backdrop (y = 92..101)
            fillBox(b, sink, px - 1, sy + 6, fz - 1, px - 1, sy + 15, fz, TombBlock.CUT_SANDSTONE);
            fillBox(b, sink, px + 1, sy + 6, fz - 1, px + 1, sy + 15, fz, TombBlock.CUT_SANDSTONE);
            fillBox(b, sink, px, sy + 6, fz, px, sy + 15, fz, TombBlock.DEEPSLATE);

            // 3. Sculpted Figure Relief (King / 2 Queens / 2 Knights)
            TombBlock bodyMat = (Math.abs(px) == 14) ? TombBlock.ANDESITE : TombBlock.SMOOTH_SANDSTONE;
            fillBox(b, sink, px, sy + 6, fz - 1, px, sy + 13, fz - 1, bodyMat);
            put(b, sink, px, sy + 14, fz - 1, TombBlock.CHISELED_SANDSTONE);
            putSlab(b, sink, px, sy + 15, fz - 1, TombBlock.CUT_SANDSTONE_SLAB, false); // Crown/halo cap

            if (px == 0) {
                // King's star-topped ceremonial staff relief
                for (int y = sy + 6; y <= sy + 10; y++) {
                    putWall(b, sink, 0, y, fz - 2, TombBlock.SANDSTONE_WALL, FLAG_WALL_UP);
                }
                put(b, sink, 0, sy + 11, fz - 2, TombBlock.CHISELED_SANDSTONE);
                putSlab(b, sink, 0, sy + 12, fz - 2, TombBlock.SMOOTH_SANDSTONE_SLAB, false);
            } else if (Math.abs(px) == 7) {
                // Queen's draped cloak & clasped hands relief
                putStair(b, sink, px, sy + 9, fz - 2, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
                putSlab(b, sink, px, sy + 10, fz - 2, TombBlock.SMOOTH_SANDSTONE_SLAB, false);
            } else {
                // Knight's grounded greatsword relief
                for (int y = sy + 6; y <= sy + 9; y++) {
                    putWall(b, sink, px, y, fz - 2, TombBlock.STONE_BRICK_WALL, FLAG_WALL_UP);
                }
                put(b, sink, px, sy + 10, fz - 2, TombBlock.CHISELED_STONE_BRICKS);
                putSlab(b, sink, px, sy + 11, fz - 2, TombBlock.POLISHED_DEEPSLATE_SLAB, false);
            }

            // 4. Corbeled Capital + Mini-Sunburst Lunette (y = 102..103)
            fillBox(b, sink, px - 1, sy + 16, fz - 1, px + 1, sy + 17, fz, TombBlock.CUT_SANDSTONE);
            for (int dx = -1; dx <= 1; dx++) {
                putStair(b, sink, px + dx, sy + 16, fz - 2, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
            }
            put(b, sink, px - 1, sy + 17, fz - 2, TombBlock.CUT_SANDSTONE);
            put(b, sink, px, sy + 17, fz - 2, TombBlock.CHISELED_SANDSTONE);
            put(b, sink, px + 1, sy + 17, fz - 2, TombBlock.CUT_SANDSTONE);
        }

        // Arched lintel shoulders spanning each of the 4 shadowed bays (y = 101..103)
        int[] bayCenters = {-10, -3, 4, 11};
        for (int bc : bayCenters) {
            int leftX = (bc < 0) ? (bc == -10 ? -12 : -5) : (bc == 4 ? 2 : 9);
            int rightX = leftX + 3;
            putStair(b, sink, leftX, sy + 15, fz - 1, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
            putStair(b, sink, rightX, sy + 15, fz - 1, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);
            putSlab(b, sink, leftX + 1, sy + 16, fz - 1, TombBlock.CUT_SANDSTONE_SLAB, true);
            putSlab(b, sink, rightX - 1, sy + 16, fz - 1, TombBlock.CUT_SANDSTONE_SLAB, true);
            fillBox(b, sink, leftX, sy + 17, fz - 1, rightX, sy + 17, fz, TombBlock.CUT_SANDSTONE);
        }

        // Projecting 3-Tier Classical Cornice & 17-Block Weathered Sunburst Tympanum (y = 104..115)
        fillBox(b, sink, -17, sy + 18, fz - 2, 17, sy + 18, fz, TombBlock.CUT_SANDSTONE);
        for (int x = -18; x <= 18; x++) {
            putStair(b, sink, x, sy + 19, fz - 3, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
            put(b, sink, x, sy + 20, fz - 3, TombBlock.SMOOTH_SANDSTONE);
        }
        fillBox(b, sink, -18, sy + 19, fz - 2, 18, sy + 20, fz, TombBlock.SMOOTH_SANDSTONE);

        // 17-block Sunburst Tympanum semicircle with proud rays and dark recessed wedges
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = 0; dy <= 8; dy++) {
                double r = Math.hypot(dx, dy);
                if (r <= 8.4d) {
                    boolean outerRing = r >= 7.0d;
                    boolean ray = (dx == 0 || dy == 0 || Math.abs(Math.abs(dx) - dy) <= 1);
                    TombBlock tm = outerRing ? TombBlock.SMOOTH_SANDSTONE
                            : (ray ? TombBlock.CUT_SANDSTONE : TombBlock.TUFF);
                    put(b, sink, dx, sy + 21 + dy, fz - 1, tm);
                    if (outerRing || ray) {
                        put(b, sink, dx, sy + 21 + dy, fz - 2, outerRing ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CUT_SANDSTONE);
                    }
                }
            }
        }
        // Subtle weathered moss & vines atop cornice wings
        for (int mx = -16; mx <= 16; mx += 4) {
            if (Math.abs(mx) >= 9) {
                put(b, sink, mx, sy + 21, fz - 2, TombBlock.MOSS_TOP);
                put(b, sink, mx, sy + 22, fz - 2, TombBlock.MOSS_CARPET);
            }
        }
    }

    // =========================================================================
    // B1. VAULTED CATACOMB LABYRINTH (65x65x9H, 13x13 Cells, 3 Landmark Hubs)
    // =========================================================================
    private static void buildZoneB1CatacombMaze(long mazeSeed, LocalBounds b, TombBlockSink sink) {
        int b1y = B1_FLOOR_Y; // 74
        int b1h = B1_HALF_SIZE; // 32
        if (!b.intersects(-b1h, -b1h, b1h, b1h)) {
            return;
        }

        // Solid weathered stone mass (y = 74..83)
        int xMin = Math.max(-b1h, b.minX());
        int xMax = Math.min(b1h, b.maxX());
        int zMin = Math.max(-b1h, b.minZ());
        int zMax = Math.min(b1h, b.maxZ());
        for (int x = xMin; x <= xMax; x++) {
            for (int z = zMin; z <= zMax; z++) {
                sink.put(x, b1y, z, catacombFloor(x, z, false));
                for (int y = b1y + 1; y <= b1y + 7; y++) {
                    sink.put(x, y, z, catacombWall(x, y, z, b1y));
                }
                sink.put(x, b1y + 8, z, TombBlock.TUFF);
                sink.put(x, b1y + 9, z, TombBlock.DEEPSLATE);
            }
        }

        MazeData maze = generateB1Maze(mazeSeed);
        int n = maze.cells();
        for (int r = 0; r < n; r++) {
            int cz = -31 + r * 5;
            if (cz + 4 < b.minZ() || cz > b.maxZ()) {
                continue;
            }
            for (int c = 0; c < n; c++) {
                int cx = -31 + c * 5;
                if (cx + 4 < b.minX() || cx > b.maxX()) {
                    continue;
                }
                // Carve 3x3 cell interior (y = 75..81) + domed center coffer (y = 82)
                fillBox(b, sink, cx, b1y + 1, cz, cx + 2, b1y + 7, cz + 2, TombBlock.AIR);
                put(b, sink, cx + 1, b1y + 8, cz + 1, TombBlock.AIR);

                // Textured catacomb floor with centered warm sandstone runner
                for (int dx = 0; dx <= 2; dx++) {
                    for (int dz = 0; dz <= 2; dz++) {
                        boolean runner = (dx == 1 || dz == 1);
                        put(b, sink, cx + dx, b1y, cz + dz, catacombFloor(cx + dx, cz + dz, runner));
                    }
                }
                // Subtle corner vault bevels at y = 81 inside every cell
                putStair(b, sink, cx, b1y + 7, cz, TombBlock.STONE_BRICK_STAIRS, DIR_NORTH, true);
                putStair(b, sink, cx + 2, b1y + 7, cz, TombBlock.STONE_BRICK_STAIRS, DIR_EAST, true);
                putStair(b, sink, cx, b1y + 7, cz + 2, TombBlock.STONE_BRICK_STAIRS, DIR_WEST, true);
                putStair(b, sink, cx + 2, b1y + 7, cz + 2, TombBlock.STONE_BRICK_STAIRS, DIR_SOUTH, true);

                // Overhead chain-hung warm lantern (zero floor clutter, grounded solidly to y = 83 roof!)
                if ((r + c) % 3 == 0 && !(r == 6 && c == 6)) {
                    put(b, sink, cx + 1, b1y + 8, cz + 1, TombBlock.CHAIN);
                    put(b, sink, cx + 1, b1y + 7, cz + 1, TombBlock.LANTERN_HANG);
                }

                // East-West connecting archway with transverse Barrel Vault ribs
                if (maze.openRight()[r][c]) {
                    fillBox(b, sink, cx + 3, b1y + 1, cz, cx + 4, b1y + 6, cz + 2, TombBlock.AIR);
                    fillBox(b, sink, cx + 3, b1y + 7, cz + 1, cx + 4, b1y + 7, cz + 1, TombBlock.AIR);
                    for (int px = cx + 3; px <= cx + 4; px++) {
                        put(b, sink, px, b1y, cz + 1, catacombFloor(px, cz + 1, true));
                        putStair(b, sink, px, b1y + 7, cz, TombBlock.STONE_BRICK_STAIRS, DIR_NORTH, true);
                        putStair(b, sink, px, b1y + 7, cz + 2, TombBlock.STONE_BRICK_STAIRS, DIR_SOUTH, true);
                    }
                }
                // North-South connecting archway with transverse Barrel Vault ribs
                if (maze.openDown()[r][c]) {
                    fillBox(b, sink, cx, b1y + 1, cz + 3, cx + 2, b1y + 6, cz + 4, TombBlock.AIR);
                    fillBox(b, sink, cx + 1, b1y + 7, cz + 3, cx + 1, b1y + 7, cz + 4, TombBlock.AIR);
                    for (int pz = cz + 3; pz <= cz + 4; pz++) {
                        put(b, sink, cx + 1, b1y, pz, catacombFloor(cx + 1, pz, true));
                        putStair(b, sink, cx, b1y + 7, pz, TombBlock.STONE_BRICK_STAIRS, DIR_WEST, true);
                        putStair(b, sink, cx + 2, b1y + 7, pz, TombBlock.STONE_BRICK_STAIRS, DIR_EAST, true);
                    }
                }
            }
        }

        // --- Landmark Mini-Hub 1: Entry Antechamber (Row 0, Col 5..7 -> x in -6..6, z in -31..-29) ---
        fillBox(b, sink, -6, b1y + 1, -31, 6, b1y + 7, -29, TombBlock.AIR);
        fillBox(b, sink, -4, b1y + 8, -30, 4, b1y + 8, -30, TombBlock.AIR);
        for (int x = -6; x <= 6; x++) {
            for (int z = -31; z <= -29; z++) {
                put(b, sink, x, b1y, z, (Math.abs(x) <= 2) ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF);
            }
        }
        for (int sx : new int[]{-5, 5}) {
            put(b, sink, sx, b1y + 1, -30, TombBlock.CUT_SANDSTONE);
            put(b, sink, sx, b1y + 2, -30, TombBlock.LANTERN_FLOOR);
        }

        // --- Landmark Mini-Hub 2: Root-Pierced Collapsed Crossroads (Center Cell 6,6 -> x,z in -2..2) ---
        fillBox(b, sink, -2, b1y + 1, -2, 2, b1y + 7, 2, TombBlock.AIR);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean corner = (Math.abs(x) == 2 && Math.abs(z) == 2);
                if (corner) {
                    put(b, sink, x, b1y + 1, z, TombBlock.MOSSY);
                    putWall(b, sink, x, b1y + 2, z, TombBlock.MOSSY_STONE_BRICK_WALL, FLAG_WALL_UP);
                    putWall(b, sink, x, b1y + 3, z, TombBlock.MOSSY_STONE_BRICK_WALL, FLAG_WALL_UP);
                    put(b, sink, x, b1y + 4, z, TombBlock.LANTERN_FLOOR);
                } else {
                    put(b, sink, x, b1y, z, (Math.abs(x) <= 1 && Math.abs(z) <= 1)
                            ? TombBlock.CHISELED_STONE_BRICKS : TombBlock.MOSSY);
                    if (Math.abs(x) + Math.abs(z) == 3 && ((x + z) & 1) == 0) {
                        put(b, sink, x, b1y + 1, z, TombBlock.MOSS_CARPET);
                    }
                }
                // Overgrown moss & hanging roots breaking through ceiling (y = 82..83)
                put(b, sink, x, b1y + 9, z, TombBlock.MOSS_TOP);
                put(b, sink, x, b1y + 8, z, ((x + z) & 1) == 0 ? TombBlock.MOSS_TOP : TombBlock.TUFF);
                if (!corner && Math.abs(x) + Math.abs(z) <= 2 && ((Math.abs(x * 3 + z * 5)) % 2 == 0)) {
                    put(b, sink, x, b1y + 7, z, TombBlock.HANGING_ROOTS);
                }
            }
        }
        // Central hanging root-hub lantern
        put(b, sink, 0, b1y + 7, 0, TombBlock.CHAIN);
        put(b, sink, 0, b1y + 6, 0, TombBlock.LANTERN_HANG);

        // --- Landmark Mini-Hub 3: Gargoyle Threshold Exit Hall (Row 12, Col 5..7 -> x in -6..6, z in 29..31) ---
        fillBox(b, sink, -6, b1y + 1, 29, 6, b1y + 7, 31, TombBlock.AIR);
        for (int x = -6; x <= 6; x++) {
            for (int z = 29; z <= 31; z++) {
                // Foreshadowing B2 Deepslate palette at the threshold!
                put(b, sink, x, b1y, z, (Math.abs(x) <= 2) ? TombBlock.SLATE_MURAL : TombBlock.DEEPSLATE);
            }
        }
        for (int sx : new int[]{-5, 5}) {
            // Sculpted sentinel Gargoyle statues flanking the B2 abyss threshold
            put(b, sink, sx, b1y + 1, 30, TombBlock.SLATE_MURAL);
            putWall(b, sink, sx, b1y + 2, 30, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
            put(b, sink, sx, b1y + 3, 30, TombBlock.CHISELED_DEEPSLATE);
            put(b, sink, sx, b1y + 4, 30, TombBlock.SOUL_LANTERN_FLOOR);
        }

        // --- Dead-End Shrine Alcoves (Mimic Traps, Sculpted Gargoyles & Antechamber Loot) ---
        List<int[]> deadEnds = maze.deadEnds();
        for (int i = 0; i < deadEnds.size(); i++) {
            int[] de = deadEnds.get(i);
            int r = de[0];
            int c = de[1];
            // Skip cells merged into the 3 Landmark Hubs
            if ((r == 0 && Math.abs(c - 6) <= 1) || (r == 6 && c == 6) || (r == 12 && Math.abs(c - 6) <= 1)) {
                continue;
            }
            int cx = -31 + c * 5 + 1;
            int cz = -31 + r * 5 + 1;
            if (!b.intersects(cx - 1, cz - 1, cx + 1, cz + 1)) {
                continue;
            }
            // Shrine floor medallion + overhead focus lantern
            put(b, sink, cx, b1y, cz, TombBlock.CHISELED_STONE_BRICKS);
            put(b, sink, cx, b1y + 8, cz, TombBlock.CHAIN);
            put(b, sink, cx, b1y + 7, cz, TombBlock.LANTERN_HANG);
            if (i % 3 == 0) {
                put(b, sink, cx, b1y + 1, cz, TombBlock.MIMIC_CHEST);
            } else if (i % 3 == 1) {
                // Sculpted Gargoyle statue on slate plinth
                put(b, sink, cx, b1y + 1, cz, TombBlock.SLATE_MURAL);
                putWall(b, sink, cx, b1y + 2, cz, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
                put(b, sink, cx, b1y + 3, cz, TombBlock.CHISELED_DEEPSLATE);
                putSlab(b, sink, cx, b1y + 4, cz, TombBlock.POLISHED_DEEPSLATE_SLAB, false);
            } else {
                put(b, sink, cx, b1y + 1, cz, TombBlock.CHEST_ANTECHAMBER);
            }
        }
    }

    // =========================================================================
    // TRANSITION 0 -> B1: STRAIGHT 5-WIDE VAULTED CEREMONIAL STAIRCASE
    // Directly behind the 5-Pilaster Portico (z = -45, y = 88) straight +Z
    // down 14 real Stairs (z = -44..-31, y = 87..74) into B1 Entry Antechamber!
    // =========================================================================
    private static void buildTransitionSurfaceToB1(LocalBounds b, TombBlockSink sink) {
        if (!b.intersects(-4, -46, 4, -29)) {
            return;
        }
        int sy = SURFACE_BASE_Y; // 86; portico floor y = 88
        // Clear grand 5-wide arched portal in Portico rear wall (z = -45..-44)
        fillBox(b, sink, -2, sy + 3, -45, 2, sy + 8, -44, TombBlock.AIR);
        putStair(b, sink, -2, sy + 8, -45, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
        putStair(b, sink, 2, sy + 8, -45, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);

        // 14 straight ceremonial steps: s=0 at (z=-44, y=88 stair) -> s=13 at (z=-31, y=75 stair)
        //Wait: Portico floor at z=-45 is y=88 (top 89.0).
        // s=0 at z=-44: stair at y=88 (DIR_NORTH -> high back at -Z=89.0, low step at +Z=88.5)!
        // s=13 at z=-31: stair at y=75 (DIR_NORTH -> high 76.0, low 75.5) -> steps 0.5b onto B1 floor y=74 (top 75.0) at z=-30!
        // Every single step is an exact 0.5-block auto-step with ZERO jumping!
        for (int s = 0; s <= 13; s++) {
            int dy = (sy + 2) - s; // 88 down to 75
            int dz = -44 + s;      // -44 up to -31
            // Enclosing masonry casing (x = -4..4)
            int roofY = Math.min(dy + 6, (dz >= -32) ? B1_FLOOR_Y + 9 : dy + 6);
            fillBox(b, sink, -4, dy - 1, dz, 4, roofY, dz, TombBlock.TUFF);
            // Solid supporting step block beneath stairs
            fillBox(b, sink, -2, dy - 1, dz, 2, dy - 1, dz, TombBlock.CLIFF);
            // 5-wide real Sandstone Stairs (DIR_NORTH = back toward Portico -Z)
            for (int x = -2; x <= 2; x++) {
                TombBlock stMat = (Math.abs(x) <= 1)
                        ? TombBlock.SMOOTH_SANDSTONE_STAIRS : TombBlock.STONE_BRICK_STAIRS;
                putStair(b, sink, x, dy, dz, stMat, DIR_NORTH, false);
            }
            // Vaulted headroom (4-5 blocks clear air above every step)
            int topAir = Math.min(dy + 5, (dz >= -32) ? B1_FLOOR_Y + 7 : dy + 5);
            fillBox(b, sink, -2, dy + 1, dz, 2, topAir, dz, TombBlock.AIR);
            // Side arch vaulting shoulders at topAir
            if (topAir >= dy + 4) {
                putStair(b, sink, -2, topAir, dz, TombBlock.SANDSTONE_STAIRS, DIR_WEST, true);
                putStair(b, sink, 2, topAir, dz, TombBlock.SANDSTONE_STAIRS, DIR_EAST, true);
            }
            // Wall-recessed warm lanterns every 4 steps
            if (s == 2 || s == 6 || s == 10) {
                for (int side : new int[]{-3, 3}) {
                    put(b, sink, side, dy + 1, dz, TombBlock.CUT_SANDSTONE);
                    put(b, sink, side, dy + 2, dz, TombBlock.LANTERN_FLOOR);
                    put(b, sink, side, dy + 3, dz, TombBlock.AIR);
                }
            }
        }
        // Guarantee flush B1 landing right beyond bottom step (z = -30..-29, floor y = 74, air y = 75..81)
        fillBox(b, sink, -2, B1_FLOOR_Y, -30, 2, B1_FLOOR_Y, -29, TombBlock.SMOOTH_SANDSTONE);
        fillBox(b, sink, -2, B1_FLOOR_Y + 1, -30, 2, B1_FLOOR_Y + 7, -29, TombBlock.AIR);
    }

    // =========================================================================
    // B2. GREAT ABYSSAL SANCTUARY (69x69x30H, 18b Abyss Drop & Fluted Columns)
    // =========================================================================
    private static void buildZoneB2AbyssalSanctuary(LocalBounds b, TombBlockSink sink) {
        int b2f = B2_FLOOR_Y;          // 40
        int b2w = B2_WALKWAY_Y;        // 58
        int b2u = B2_UPPER_CATWALK_Y;  // 65
        int b2t = B2_TOP_Y;            // 70
        int b2h = B2_HALF_SIZE;        // 34
        if (!b.intersects(-b2h, -b2h, b2h, b2h)) {
            return;
        }

        int xMin = Math.max(-b2h, b.minX());
        int xMax = Math.min(b2h, b.maxX());
        int zMin = Math.max(-b2h, b.minZ());
        int zMax = Math.min(b2h, b.maxZ());

        for (int x = xMin; x <= xMax; x++) {
            for (int z = zMin; z <= zMax; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                int m = Math.max(ax, az);

                // Solid Abyss floor (y = 40) + sub-floor (y = 39)
                sink.put(x, b2f - 1, z, TombBlock.DEEPSLATE_RAW);
                int ah = Math.abs(x * 11 + z * 19) % 8;
                sink.put(x, b2f, z, (ah <= 4) ? TombBlock.ABYSS
                        : (ah <= 6 ? TombBlock.DEEPSLATE_RAW : TombBlock.POLISHED_BLACKSTONE_BRICKS));

                if (ax == b2h || az == b2h) {
                    for (int y = b2f + 1; y <= b2t; y++) {
                        sink.put(x, y, z, abyssWall(x, y, z));
                    }
                    continue;
                }

                // Interior cavern void + vaulted dark roof cap (y = 70)
                for (int y = b2f + 1; y <= b2t - 1; y++) {
                    sink.put(x, y, z, TombBlock.AIR);
                }
                sink.put(x, b2t, z, ((ax % 8 == 0 || az % 8 == 0) ? TombBlock.SLATE_MURAL : TombBlock.DEEPSLATE));

                // Subtle craggy abyssal floor debris & dim soul-fire rifts (away from pier & columns)
                if (m <= 27 && Math.hypot(x, z) > 10.0d) {
                    int dh = Math.abs(x * 23 + z * 37) % 41;
                    if (dh == 0) {
                        sink.put(x, b2f + 1, z, TombBlock.ABYSS);
                        sink.put(x, b2f + 2, z, TombBlock.SOUL_LANTERN_FLOOR);
                    } else if (dh <= 3) {
                        sink.put(x, b2f + 1, z, (dh == 1) ? TombBlock.DEEPSLATE_RAW : TombBlock.ABYSS);
                    }
                }

                // Main Outer Walkway Ring (y = 58, m in 29..33)
                if (m >= 29 && m <= 33) {
                    boolean trim = (m == 29 || m == 33);
                    sink.put(x, b2w, z, trim ? TombBlock.SLATE_MURAL
                            : (((x + z) & 1) == 0 ? TombBlock.CLIFF : TombBlock.CRACKED_STONE_BRICKS));
                    // Structural cantilever corbel under walkway inner edge (y = 57)
                    if (m == 29 && ((x + z) & 1) == 0) {
                        int outDir = (ax == 29) ? (x > 0 ? DIR_EAST : DIR_WEST) : (z > 0 ? DIR_SOUTH : DIR_NORTH);
                        sink.putOriented(x, b2w - 1, z, TombBlock.DEEPSLATE_BRICK_STAIRS, outDir, FLAG_HALF_TOP);
                    }
                    // Continuous inner stone balustrade at m == 29 (keeping 5-wide bridge mouths open!)
                    if (m == 29 && ax > 2 && az > 2) {
                        int railFlags;
                        if (ax == 29 && az == 29) {
                            railFlags = FLAG_WALL_UP
                                    | (x > 0 ? FLAG_CONNECT_W : FLAG_CONNECT_E)
                                    | (z > 0 ? FLAG_CONNECT_N : FLAG_CONNECT_S);
                        } else if (ax == 29) {
                            railFlags = ((z % 6 == 0) ? FLAG_RAIL_NS_POST : FLAG_RAIL_NS);
                        } else {
                            railFlags = ((x % 6 == 0) ? FLAG_RAIL_EW_POST : FLAG_RAIL_EW);
                        }
                        sink.putOriented(x, b2w + 1, z, TombBlock.DEEPSLATE_BRICK_WALL, DIR_SOUTH, railFlags);
                        if ((ax == 29 && az == 29) || (ax == 29 && Math.abs(z) == 14) || (az == 29 && Math.abs(x) == 14)) {
                            sink.put(x, b2w + 1, z, TombBlock.SLATE_MURAL);
                            sink.put(x, b2w + 2, z, TombBlock.LANTERN_FLOOR);
                        }
                    }
                }

                // Walkable Upper Panorama Catwalk Ring (y = 65, m in 31..33)
                if (m >= 31 && m <= 33) {
                    sink.put(x, b2u, z, (m == 31) ? TombBlock.SLATE_MURAL : TombBlock.DEEPSLATE_TILES);
                    if (m == 31) {
                        int outDir = (ax == 31) ? (x > 0 ? DIR_EAST : DIR_WEST) : (z > 0 ? DIR_SOUTH : DIR_NORTH);
                        if (((x + z) & 1) == 0) {
                            sink.putOriented(x, b2u - 1, z, TombBlock.POLISHED_DEEPSLATE_STAIRS, outDir, FLAG_HALF_TOP);
                        }
                        int railFlags;
                        if (ax == 31 && az == 31) {
                            railFlags = FLAG_WALL_UP
                                    | (x > 0 ? FLAG_CONNECT_W : FLAG_CONNECT_E)
                                    | (z > 0 ? FLAG_CONNECT_N : FLAG_CONNECT_S);
                        } else if (ax == 31) {
                            railFlags = ((z % 6 == 0) ? FLAG_RAIL_NS_POST : FLAG_RAIL_NS);
                        } else {
                            railFlags = ((x % 6 == 0) ? FLAG_RAIL_EW_POST : FLAG_RAIL_EW);
                        }
                        sink.putOriented(x, b2u + 1, z, TombBlock.STONE_BRICK_WALL, DIR_SOUTH, railFlags);
                        if (ax == 31 && az == 31) {
                            sink.put(x, b2u + 1, z, TombBlock.CHISELED_DEEPSLATE);
                            sink.put(x, b2u + 2, z, TombBlock.SOUL_LANTERN_FLOOR);
                        }
                    }
                }
            }
        }

        // Twin Symmetric Wall Stairs connecting Upper Catwalk (y = 65) <-> Main Walkway (y = 58)
        // Placed along south wall (z = 32..33) at x = +18..+24 and x = -18..-24 (exact 0.5b stair descent!)
        for (int side : new int[]{-1, 1}) {
            int stairDir = (side > 0) ? DIR_WEST : DIR_EAST; // High back faces inner catwalk (+-17, y=65)
            for (int s = 0; s <= 6; s++) {
                int sx = side * (18 + s); // +-18 .. +-24
                int dy = b2u - s;         // 65 .. 59 (steps 0.5b down onto y = 58 at +-25!)
                // Clear Upper Catwalk slab & railing overhead so headroom is wide open!
                fillBox(b, sink, sx, dy + 1, 31, sx, b2t - 1, 33, TombBlock.AIR);
                for (int sz = 32; sz <= 33; sz++) {
                    // Solid stair support down to Main Walkway (y = 58)
                    fillBox(b, sink, sx, b2w, sz, sx, dy - 1, sz, TombBlock.DEEPSLATE);
                    putStair(b, sink, sx, dy, sz, TombBlock.DEEPSLATE_BRICK_STAIRS, stairDir, false);
                }
                // Inner safety balustrade along z = 31 tracking the stair slope
                if (dy > b2w) {
                    fillBox(b, sink, sx, b2w + 1, 31, sx, dy, 31, TombBlock.DEEPSLATE);
                    putWall(b, sink, sx, dy + 1, 31, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_RAIL_EW);
                }
            }
            // Guarantee flush Main Walkway landing at x = +-25..+-27, z = 31..33
            int lx0 = (side > 0) ? 25 : -27;
            int lx1 = (side > 0) ? 27 : -25;
            fillBox(b, sink, lx0, b2w + 1, 31, lx1, b2u - 1, 33, TombBlock.AIR);
            // Warm lantern marking stair landing on Upper Catwalk (+-17, y = 66, z = 31)
            put(b, sink, side * 17, b2u + 1, 31, TombBlock.SLATE_MURAL);
            put(b, sink, side * 17, b2u + 2, 31, TombBlock.LANTERN_FLOOR);
        }

        // 12 Massive Fluted & Chamfered Columns rising from the Abyss + Flying Overhead Arches
        int[][] b2Cols = {
                {-20, -20}, {20, -20}, {-20, 20}, {20, 20},
                {-20, -7},  {20, -7},  {-20, 7},  {20, 7},
                {-7, -20},  {7, -20},  {-7, 20},  {7, 20}
        };
        for (int[] col : b2Cols) {
            int px = col[0];
            int pz = col[1];
            if (!b.intersects(px - 2, pz - 2, px + 3, pz + 3)) {
                continue;
            }
            int colTop = (Math.abs(px) == 20 && Math.abs(pz) == 20) ? b2t - 1 : b2u + 3;
            for (int y = b2f + 1; y <= colTop; y++) {
                boolean collar = (y <= b2f + 2 || y == b2f + 10 || y == b2w || y == b2u || y >= colTop - 1);
                for (int dx = -1; dx <= 2; dx++) {
                    for (int dz = -1; dz <= 2; dz++) {
                        boolean corner = (dx == -1 || dx == 2) && (dz == -1 || dz == 2);
                        if (corner && !collar) {
                            // Fluted vertical corner recessed with stone wall column
                            putWall(b, sink, px + dx, y, pz + dz, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
                        } else {
                            TombBlock mat = collar
                                    ? ((y == b2w || y == b2u) ? TombBlock.CUT_SANDSTONE : TombBlock.SLATE_MURAL)
                                    : (((dx + dz + y) & 3) == 0 ? TombBlock.CRACKED_STONE_BRICKS : TombBlock.CLIFF);
                            put(b, sink, px + dx, y, pz + dz, mat);
                        }
                    }
                }
            }
            // Grounded warm lantern sconce facing inward at walkway height
            int lz = pz + (pz > 0 ? -2 : 3);
            putStair(b, sink, px, b2w + 2, lz, TombBlock.POLISHED_DEEPSLATE_STAIRS,
                    pz > 0 ? DIR_SOUTH : DIR_NORTH, true);
            put(b, sink, px, b2w + 3, lz, TombBlock.LANTERN_FLOOR);
        }

        // Overhead Flying Stone Arches linking the 12 Columns at y = 65..68
        for (int sgn : new int[]{-1, 1}) {
            // Spans along Z at x = +-20 (center x in 20..21 or -20..-19)
            int ax = (sgn > 0) ? 20 : -20;
            for (int[] span : new int[][]{{-17, -9}, {-4, 5}, {10, 18}}) {
                buildB2FlyingArchZ(b, sink, ax, ax + 1, span[0], span[1], b2u + 1);
            }
            // Spans along X at z = +-20
            int az = (sgn > 0) ? 20 : -20;
            for (int[] span : new int[][]{{-17, -9}, {-4, 5}, {10, 18}}) {
                buildB2FlyingArchX(b, sink, az, az + 1, span[0], span[1], b2u + 1);
            }
        }

        // 4 Buttressed Broken Bridges crossing the Chasm (d = 8..28, width 3, zero floating thin planks!)
        for (int d = 8; d <= 28; d++) {
            for (int sgn : new int[]{-1, 1}) {
                // North/South bridges (along Z)
                int z = sgn * d;
                boolean brokenNS = ((d == 15 || d == 16 || d == 23) && sgn == -1);
                if (brokenNS) {
                    put(b, sink, 0, b2w, z, TombBlock.SLATE_MURAL);
                    putSlab(b, sink, 0, b2w - 1, z, TombBlock.DEEPSLATE_BRICK_SLAB, true);
                } else {
                    for (int bx = -1; bx <= 1; bx++) {
                        put(b, sink, bx, b2w, z, (bx == 0) ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF);
                    }
                    // Structural arch underside
                    if (d == 8 || d == 18 || d == 28) {
                        fillBox(b, sink, -1, b2w - 2, z, 1, b2w - 1, z, TombBlock.DEEPSLATE);
                    } else if (d == 9 || d == 17 || d == 19 || d == 27) {
                        int archDir = (d == 9 || d == 19) ? (sgn > 0 ? DIR_NORTH : DIR_SOUTH)
                                : (sgn > 0 ? DIR_SOUTH : DIR_NORTH);
                        for (int bx = -1; bx <= 1; bx++) {
                            putStair(b, sink, bx, b2w - 1, z, TombBlock.DEEPSLATE_BRICK_STAIRS, archDir, true);
                        }
                    } else if (d % 2 == 0) {
                        putSlab(b, sink, 0, b2w - 1, z, TombBlock.DEEPSLATE_BRICK_SLAB, true);
                    }
                }
                // Mid-span structural pier dropping to Abyss floor at d = 18
                if (d == 18) {
                    fillBox(b, sink, -1, b2f + 1, z, 1, b2w - 3, z, TombBlock.DEEPSLATE);
                }
                // Flanking weathered parapet bollards outside the 3-wide bridge deck at d = 12, 18, 24
                if (d == 12 || d == 18 || d == 24) {
                    for (int side : new int[]{-2, 2}) {
                        putStair(b, sink, side, b2w, z, TombBlock.DEEPSLATE_BRICK_STAIRS,
                                side > 0 ? DIR_WEST : DIR_EAST, true);
                        putWall(b, sink, side, b2w + 1, z, TombBlock.STONE_BRICK_WALL, FLAG_WALL_UP);
                    }
                }

                // East/West bridges (along X)
                int x = sgn * d;
                boolean brokenEW = ((d == 14 || d == 15) && sgn == 1);
                if (brokenEW) {
                    put(b, sink, x, b2w, 0, TombBlock.SLATE_MURAL);
                    putSlab(b, sink, x, b2w - 1, 0, TombBlock.DEEPSLATE_BRICK_SLAB, true);
                } else {
                    for (int bz = -1; bz <= 1; bz++) {
                        put(b, sink, x, b2w, bz, (bz == 0) ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF);
                    }
                    if (d == 8 || d == 18 || d == 28) {
                        fillBox(b, sink, x, b2w - 2, -1, x, b2w - 1, 1, TombBlock.DEEPSLATE);
                    } else if (d == 9 || d == 17 || d == 19 || d == 27) {
                        int archDir = (d == 9 || d == 19) ? (sgn > 0 ? DIR_WEST : DIR_EAST)
                                : (sgn > 0 ? DIR_EAST : DIR_WEST);
                        for (int bz = -1; bz <= 1; bz++) {
                            putStair(b, sink, x, b2w - 1, bz, TombBlock.DEEPSLATE_BRICK_STAIRS, archDir, true);
                        }
                    } else if (d % 2 == 0) {
                        putSlab(b, sink, x, b2w - 1, 0, TombBlock.DEEPSLATE_BRICK_SLAB, true);
                    }
                }
                if (d == 18) {
                    fillBox(b, sink, x, b2f + 1, -1, x, b2w - 3, 1, TombBlock.DEEPSLATE);
                }
                if (d == 12 || d == 18 || d == 24) {
                    for (int side : new int[]{-2, 2}) {
                        putStair(b, sink, x, b2w, side, TombBlock.DEEPSLATE_BRICK_STAIRS,
                                side > 0 ? DIR_NORTH : DIR_SOUTH, true);
                        putWall(b, sink, x, b2w + 1, side, TombBlock.STONE_BRICK_WALL, FLAG_WALL_UP);
                    }
                }
            }
        }

        // Hollow Central Convergence Pier (15x15 octagonal plaza at y = 58 + tower shaft y = 34..58)
        buildB2CentralConvergencePier(b, sink);
    }

    private static void buildB2FlyingArchZ(LocalBounds b, TombBlockSink sink, int x0, int x1, int z0, int z1, int baseY) {
        if (!b.intersects(x0, z0, x1, z1)) {
            return;
        }
        int mid = (z0 + z1) / 2;
        for (int z = z0; z <= z1; z++) {
            int distEnd = Math.min(z - z0, z1 - z);
            int archY = baseY + Math.min(2, distEnd);
            for (int x = x0; x <= x1; x++) {
                put(b, sink, x, archY, z, (z == mid) ? TombBlock.CUT_SANDSTONE : TombBlock.DEEPSLATE);
                if (distEnd == 0) {
                    putStair(b, sink, x, archY - 1, z, TombBlock.DEEPSLATE_BRICK_STAIRS,
                            (z == z0) ? DIR_NORTH : DIR_SOUTH, true);
                }
            }
        }
    }

    private static void buildB2FlyingArchX(LocalBounds b, TombBlockSink sink, int z0, int z1, int x0, int x1, int baseY) {
        if (!b.intersects(x0, z0, x1, z1)) {
            return;
        }
        int mid = (x0 + x1) / 2;
        for (int x = x0; x <= x1; x++) {
            int distEnd = Math.min(x - x0, x1 - x);
            int archY = baseY + Math.min(2, distEnd);
            for (int z = z0; z <= z1; z++) {
                put(b, sink, x, archY, z, (x == mid) ? TombBlock.CUT_SANDSTONE : TombBlock.DEEPSLATE);
                if (distEnd == 0) {
                    putStair(b, sink, x, archY - 1, z, TombBlock.DEEPSLATE_BRICK_STAIRS,
                            (x == x0) ? DIR_WEST : DIR_EAST, true);
                }
            }
        }
    }

    /**
     * Builds the octagonal 15x15 Central Convergence Pier (plaza y=58, tower shaft y=34..58)
     * housing an internal 24-step square-spiral descent (3W stair lanes, 0.5b real Stairs!)
     * down to the Sub-Abyssal Tunnel at y = 34 (zero obstructing viaduct across the B2 Abyss!).
     */
    private static void buildB2CentralConvergencePier(LocalBounds b, TombBlockSink sink) {
        int b2w = B2_WALKWAY_Y; // 58
        if (!b.intersects(-7, -7, 7, 7)) {
            return;
        }
        // 1. Solid octagonal tower shaft (x, z in -6..6, |x|+|z| <= 10, y = 34..58)
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                int man = Math.abs(x) + Math.abs(z);
                if (!b.containsXZ(x, z) || man > 11) {
                    continue;
                }
                // Upper Convergence Plaza deck (y = 58) & corbel under-collar (y = 57)
                if (Math.abs(x) <= 7 && Math.abs(z) <= 7) {
                    boolean border = (Math.abs(x) == 7 || Math.abs(z) == 7 || man == 11);
                    sink.put(x, b2w, z, border ? TombBlock.SLATE_MURAL
                            : ((Math.abs(x) <= 2 && Math.abs(z) <= 2)
                            ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF));
                    sink.put(x, b2w - 1, z, TombBlock.DEEPSLATE);
                }
                // Tower shaft below plaza (|x|, |z| <= 6, chamfered outer corners man <= 11 so all
                // 4 interior landing corners (+-5, +-5) stay 100% enclosed by solid outer walls!)
                if (Math.abs(x) <= 6 && Math.abs(z) <= 6 && man <= 11) {
                    boolean outerWall = (Math.abs(x) == 6 || Math.abs(z) == 6);
                    boolean core = (Math.abs(x) <= 2 && Math.abs(z) <= 2);
                    for (int y = SUB_TUNNEL_FLOOR_Y; y <= b2w - 2; y++) {
                        if (outerWall) {
                            sink.put(x, y, z, (y % 5 == 0) ? TombBlock.SLATE_MURAL : TombBlock.DEEPSLATE);
                        } else if (core) {
                            sink.put(x, y, z, (y % 5 == 0) ? TombBlock.CUT_SANDSTONE : TombBlock.SLATE_MURAL);
                        } else {
                            sink.put(x, y, z, TombBlock.AIR);
                        }
                    }
                }
            }
        }

        // 2. Convergence Plaza Pavilion: 4 Corner Soul Lantern Obelisks + 4 Cardinal Portal Arches (y = 59..64)
        for (int sx : new int[]{-5, 5}) {
            for (int sz : new int[]{-5, 5}) {
                put(b, sink, sx, b2w + 1, sz, TombBlock.SLATE_MURAL);
                put(b, sink, sx, b2w + 2, sz, TombBlock.CHISELED_DEEPSLATE);
                put(b, sink, sx, b2w + 3, sz, TombBlock.SOUL_LANTERN_FLOOR);
            }
        }
        // Subtle plaza railing along diagonal chamfer edges leaving N/S/E/W bridges wide open
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                putWall(b, sink, sx * 7, b2w + 1, sz * 4, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
                putWall(b, sink, sx * 4, b2w + 1, sz * 7, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
                putWall(b, sink, sx * 6, b2w + 1, sz * 5, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
                putWall(b, sink, sx * 5, b2w + 1, sz * 6, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_WALL_UP);
            }
        }

        // 3. Internal 24-Step Square-Spiral Staircase (y = 58 -> 34, 3W lanes around 5x5 core [-2..2]):
        // Carve stairwell deck opening ONLY above Flight 1 (x in -2..2, z in -5..-3) so NW entry landing
        // at (x in -5..-3, z in -5..-3, y=58) walks straight East into Flight 1!
        fillBox(b, sink, -2, b2w - 1, -5, 2, b2w, -3, TombBlock.AIR);
        // Guard south, north & east rims of stairwell opening on plaza deck (leaving NW entry clear!)
        for (int x = -2; x <= 2; x++) {
            putWall(b, sink, x, b2w + 1, -2, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_RAIL_EW);
            putWall(b, sink, x, b2w + 1, -6, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_RAIL_EW);
        }
        for (int z = -5; z <= -3; z++) {
            putWall(b, sink, 3, b2w + 1, z, TombBlock.DEEPSLATE_BRICK_WALL, FLAG_RAIL_NS);
        }
        // Center medallion under b2Center (0, 59, 0)
        put(b, sink, 0, b2w, 0, TombBlock.CHISELED_DEEPSLATE);

        // Flight 1 (North Lane z = -5..-3, East +X): x = -2..+2, y = 58..54 (DIR_WEST) -> NE Landing y = 53
        for (int s = 0; s <= 4; s++) {
            int dx = -2 + s;
            int dy = b2w - s; // 58..54
            for (int z = -5; z <= -3; z++) {
                put(b, sink, dx, dy - 1, z, TombBlock.DEEPSLATE);
                putStair(b, sink, dx, dy, z, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_WEST, false);
                fillBox(b, sink, dx, dy + 1, z, dx, Math.min(b2w + 2, dy + 5), z, TombBlock.AIR);
            }
        }
        // NE Landing (x = 3..5, z = -5..-3, floor y = 53; ceiling y = 57 cleanly beneath plaza floor y = 58!)
        fillBox(b, sink, 3, 52, -5, 5, 53, -3, TombBlock.SLATE_MURAL);
        fillBox(b, sink, 3, 54, -5, 5, 57, -3, TombBlock.AIR);
        put(b, sink, 5, 54, -5, TombBlock.SOUL_LANTERN_FLOOR);

        // Flight 2 (East Lane x = 3..5, South +Z): z = -2..+2, y = 53..49 (DIR_NORTH) -> SE Landing y = 48
        for (int s = 0; s <= 4; s++) {
            int dz = -2 + s;
            int dy = 53 - s; // 53..49
            for (int x = 3; x <= 5; x++) {
                put(b, sink, x, dy - 1, dz, TombBlock.DEEPSLATE);
                putStair(b, sink, x, dy, dz, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_NORTH, false);
                fillBox(b, sink, x, dy + 1, dz, x, dy + 4, dz, TombBlock.AIR);
            }
        }
        // SE Landing (x = 3..5, z = 3..5, floor y = 48)
        fillBox(b, sink, 3, 47, 3, 5, 48, 5, TombBlock.SLATE_MURAL);
        fillBox(b, sink, 3, 49, 3, 5, 52, 5, TombBlock.AIR);
        put(b, sink, 5, 49, 5, TombBlock.SOUL_LANTERN_FLOOR);

        // Flight 3 (South Lane z = 3..5, West -X): x = +2..-2, y = 48..44 (DIR_EAST) -> SW Landing y = 43
        for (int s = 0; s <= 4; s++) {
            int dx = 2 - s;
            int dy = 48 - s; // 48..44
            for (int z = 3; z <= 5; z++) {
                put(b, sink, dx, dy - 1, z, TombBlock.DEEPSLATE);
                putStair(b, sink, dx, dy, z, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_EAST, false);
                fillBox(b, sink, dx, dy + 1, z, dx, dy + 4, z, TombBlock.AIR);
            }
        }
        // SW Landing (x = -5..-3, z = 3..5, floor y = 43)
        fillBox(b, sink, -5, 42, 3, -3, 43, 5, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -5, 44, 3, -3, 47, 5, TombBlock.AIR);
        put(b, sink, -5, 44, 5, TombBlock.SOUL_LANTERN_FLOOR);

        // Flight 4 (West Lane x = -5..-3, North -Z): z = +2..-2, y = 43..39 (DIR_SOUTH) -> Lower NW Landing y = 38
        for (int s = 0; s <= 4; s++) {
            int dz = 2 - s;
            int dy = 43 - s; // 43..39
            for (int x = -5; x <= -3; x++) {
                put(b, sink, x, dy - 1, dz, TombBlock.DEEPSLATE);
                putStair(b, sink, x, dy, dz, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_SOUTH, false);
                fillBox(b, sink, x, dy + 1, dz, x, dy + 4, dz, TombBlock.AIR);
            }
        }
        // Lower NW Landing (x = -5..-3, z = -5..-3, floor y = 38)
        fillBox(b, sink, -5, 37, -5, -3, 38, -3, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -5, 39, -5, -3, 42, -3, TombBlock.AIR);
        put(b, sink, -5, 39, -5, TombBlock.SOUL_LANTERN_FLOOR);

        // Flight 5 (Lower North Lane z = -5..-3, East +X): x = -2..+1, y = 38..35 (DIR_WEST) -> Bottom Chamber y = 34
        for (int s = 0; s <= 3; s++) {
            int dx = -2 + s; // -2, -1, 0, +1
            int dy = 38 - s; // 38, 37, 36, 35
            for (int z = -5; z <= -3; z++) {
                put(b, sink, dx, dy - 1, z, TombBlock.DEEPSLATE);
                putStair(b, sink, dx, dy, z, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_WEST, false);
                fillBox(b, sink, dx, dy + 1, z, dx, dy + 4, z, TombBlock.AIR);
            }
        }
        // Bottom Pier Chamber (x = 2..5, z = -5..-3, floor y = 34, air y = 35..38, solid ceiling y = 39)
        fillBox(b, sink, 2, 33, -5, 5, 34, -3, TombBlock.SLATE_MURAL);
        fillBox(b, sink, 2, 35, -5, 5, 38, -3, TombBlock.AIR);
        fillBox(b, sink, 2, 39, -5, 5, 39, -3, TombBlock.DEEPSLATE);
        put(b, sink, 5, 35, -3, TombBlock.LANTERN_FLOOR);

        // Atmospheric arched viewing slits on the outer tower walls looking out into the Abyss
        for (int sy : new int[]{46, 51}) {
            putWall(b, sink, 6, sy, 0, TombBlock.IRON_BARS, FLAG_RAIL_NS);
            putWall(b, sink, 6, sy + 1, 0, TombBlock.IRON_BARS, FLAG_RAIL_NS);
            putWall(b, sink, -6, sy - 5, 0, TombBlock.IRON_BARS, FLAG_RAIL_NS);
            putWall(b, sink, -6, sy - 4, 0, TombBlock.IRON_BARS, FLAG_RAIL_NS);
            putWall(b, sink, 0, sy - 3, 6, TombBlock.IRON_BARS, FLAG_RAIL_EW);
            putWall(b, sink, 0, sy - 2, 6, TombBlock.IRON_BARS, FLAG_RAIL_EW);
        }
    }

    // =========================================================================
    // TRANSITION B1 -> B2: SOUTH OVERLOOK VESTIBULE & TWIN GRAND STAIRS
    // Descends cleanly from B1 Exit (y = 74, z = 31) outside B1/B2 (z = 35..37)
    // via Twin Stairs (x = +-4..+-12, y = 74 -> 65) onto B2 Upper Catwalk (y = 65)!
    // =========================================================================
    private static void buildTransitionB1ToB2(LocalBounds b, TombBlockSink sink) {
        if (!b.intersects(-17, 31, 17, 39)) {
            return;
        }
        int b1y = B1_FLOOR_Y;         // 74
        int b2u = B2_UPPER_CATWALK_Y; // 65

        // 1. South Threshold Vestibule (x in -3..3, z in 32..37, floor y = 74, air y = 75..78)
        fillBox(b, sink, -4, b1y - 1, 32, 4, b1y + 5, 38, TombBlock.DEEPSLATE);
        fillBox(b, sink, -2, b1y, 32, 2, b1y, 37, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -2, b1y + 1, 32, 2, b1y + 4, 37, TombBlock.AIR);
        // Expand vestibule east-west at z = 35..37 (x = -3..3) for twin stair entry
        fillBox(b, sink, -3, b1y, 35, 3, b1y, 37, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -3, b1y + 1, 35, 3, b1y + 4, 37, TombBlock.AIR);
        put(b, sink, 0, b1y + 1, 37, TombBlock.SOUL_LANTERN_FLOOR);

        // 2. Twin Symmetric East & West Stairways (s = 0..8 -> 9 steps, y = 74..66 -> landing y = 65!)
        for (int side : new int[]{-1, 1}) {
            int stairDir = (side > 0) ? DIR_WEST : DIR_EAST; // High back faces center vestibule (x=+-3, y=74)
            for (int s = 0; s <= 8; s++) {
                int sx = side * (4 + s); // +-4 .. +-12
                int dy = b1y - s;        // 74 .. 66 (steps 0.5b down onto landing y = 65 at x = +-13!)
                fillBox(b, sink, sx, dy - 1, 34, sx, dy + 5, 38, TombBlock.DEEPSLATE);
                for (int sz = 35; sz <= 37; sz++) {
                    put(b, sink, sx, dy - 1, sz, TombBlock.DEEPSLATE);
                    putStair(b, sink, sx, dy, sz, TombBlock.DEEPSLATE_BRICK_STAIRS, stairDir, false);
                }
                fillBox(b, sink, sx, dy + 1, 35, sx, dy + 4, 37, TombBlock.AIR);
                if (s == 4) {
                    put(b, sink, sx, dy + 4, 36, TombBlock.LANTERN_HANG);
                }
            }
            // Twin Panorama Portal Landings (x = +-13..+-15, z = 34..37, floor y = 65) opening into B2 Upper Catwalk!
            int lx0 = (side > 0) ? 13 : -15;
            int lx1 = (side > 0) ? 15 : -13;
            int ox0 = (side > 0) ? 12 : -16;
            int ox1 = (side > 0) ? 16 : -12;
            fillBox(b, sink, ox0, b2u - 1, 34, ox1, b2u + 5, 38, TombBlock.DEEPSLATE);
            // Re-open last stair step (s = 8 at x = +-12, dy = 66) into the landing!
            int lastX = side * 12;
            for (int sz = 35; sz <= 37; sz++) {
                putStair(b, sink, lastX, b2u + 1, sz, TombBlock.DEEPSLATE_BRICK_STAIRS, stairDir, false);
            }
            fillBox(b, sink, lastX, b2u + 2, 35, lastX, b2u + 5, 37, TombBlock.AIR);

            fillBox(b, sink, lx0, b2u, 33, lx1, b2u, 37, TombBlock.SLATE_MURAL);
            fillBox(b, sink, lx0, b2u + 1, 33, lx1, b2u + 4, 37, TombBlock.AIR);
            // Framed portal arch facing North into B2 Abyss (z = 34)
            putStair(b, sink, lx0, b2u + 4, 34, TombBlock.POLISHED_DEEPSLATE_STAIRS, DIR_WEST, true);
            putStair(b, sink, lx1, b2u + 4, 34, TombBlock.POLISHED_DEEPSLATE_STAIRS, DIR_EAST, true);
            put(b, sink, side * 14, b2u + 1, 37, TombBlock.LANTERN_FLOOR);
        }
    }

    // =========================================================================
    // B3-A. GRAND 2-STORY PILLARED BASILICA (33W x 36L x 28H, z in -66..-31)
    // =========================================================================
    private static void buildZoneB3ABasilica(LocalBounds b, TombBlockSink sink) {
        int b3f = B3_FLOOR_Y;
        if (!b.intersects(-B3_BASILICA_HALF_W, B3_BASILICA_Z_MIN, B3_BASILICA_HALF_W, B3_BASILICA_Z_MAX)) {
            return;
        }
        fillBox(b, sink, -B3_BASILICA_HALF_W, b3f - 1, B3_BASILICA_Z_MIN,
                B3_BASILICA_HALF_W, b3f - 1, B3_BASILICA_Z_MAX, TombBlock.TUFF);

        int xMin = Math.max(-B3_BASILICA_HALF_W, b.minX());
        int xMax = Math.min(B3_BASILICA_HALF_W, b.maxX());
        int zMin = Math.max(B3_BASILICA_Z_MIN, b.minZ());
        int zMax = Math.min(B3_BASILICA_Z_MAX, b.maxZ());

        for (int x = xMin; x <= xMax; x++) {
            int ceilY = basilicaCeilingY(x);
            for (int z = zMin; z <= zMax; z++) {
                boolean endWall = (z == B3_BASILICA_Z_MIN || z == B3_BASILICA_Z_MAX);
                boolean sideWall = (Math.abs(x) == B3_BASILICA_HALF_W);
                boolean vaultRib = ((z - (-61)) % 6 == 0 && z >= -61 && z <= -37);

                for (int y = b3f; y <= ceilY; y++) {
                    if (y == b3f) {
                        int fh = Math.abs(x * 13 + z * 7) % 8;
                        TombBlock fl;
                        if (Math.abs(x) <= 3) {
                            fl = (fh <= 3) ? TombBlock.SMOOTH_SANDSTONE
                                    : (fh <= 5 ? TombBlock.CLIFF : TombBlock.CRACKED_STONE_BRICKS);
                        } else if (Math.abs(x) == 4) {
                            fl = ((z & 1) == 0) ? TombBlock.CHISELED_STONE_BRICKS : TombBlock.TUFF;
                        } else {
                            fl = (fh <= 3) ? TombBlock.CLIFF
                                    : (fh <= 5 ? TombBlock.ANDESITE : TombBlock.CRACKED_STONE_BRICKS);
                        }
                        sink.put(x, y, z, fl);
                    } else if (y == ceilY) {
                        sink.put(x, y, z, vaultRib ? TombBlock.CUT_SANDSTONE : TombBlock.DEEPSLATE);
                    } else if (sideWall || endWall) {
                        if (y <= b3f + 2) {
                            sink.put(x, y, z, TombBlock.TUFF);
                        } else if (y == b3f + 13) {
                            sink.put(x, y, z, TombBlock.CUT_SANDSTONE);
                        } else {
                            sink.put(x, y, z, ((x + y + z) % 5 == 0)
                                    ? TombBlock.CRACKED_STONE_BRICKS : TombBlock.ANDESITE);
                        }
                    } else {
                        sink.put(x, y, z, TombBlock.AIR);
                    }
                }
                // Dropped coffered vault rib projecting 1 block down from ceiling at each column bay
                if (vaultRib && !sideWall && !endWall && Math.abs(x) <= 9) {
                    sink.put(x, ceilY - 1, z, (Math.abs(x) <= 2) ? TombBlock.CUT_SANDSTONE : TombBlock.CLIFF);
                }
            }
        }

        // 5 Pairs of Sculpted 2-Story Chamfered Columns + True Semicircular Arches + Hanging Chandeliers
        int[] colZs = {-61, -55, -49, -43, -37};
        for (int idx = 0; idx < colZs.length; idx++) {
            int pz = colZs[idx];
            // Central Nave Hanging Chain Chandelier at every column bay (attached to solid vault rib!)
            int navCeil = basilicaCeilingY(0);
            for (int cy = navCeil - 2; cy >= navCeil - 4; cy--) {
                put(b, sink, 0, cy, pz, TombBlock.CHAIN);
            }
            put(b, sink, 0, navCeil - 5, pz, TombBlock.LANTERN_HANG);

            for (int sgn : new int[]{-1, 1}) {
                int px = sgn * 9;
                // Stepped molded base (y = 1..2)
                fillBox(b, sink, px - 1, b3f + 1, pz - 1, px + 1, b3f + 1, pz + 1, TombBlock.CLIFF);
                putStair(b, sink, px - 1, b3f + 2, pz - 1, TombBlock.STONE_BRICK_STAIRS, DIR_EAST, false);
                putStair(b, sink, px + 1, b3f + 2, pz - 1, TombBlock.STONE_BRICK_STAIRS, DIR_WEST, false);
                putStair(b, sink, px - 1, b3f + 2, pz + 1, TombBlock.STONE_BRICK_STAIRS, DIR_EAST, false);
                putStair(b, sink, px + 1, b3f + 2, pz + 1, TombBlock.STONE_BRICK_STAIRS, DIR_WEST, false);

                // Chamfered sandstone shaft (y = 2..11)
                fillBox(b, sink, px - 1, b3f + 2, pz, px + 1, b3f + 11, pz, TombBlock.SMOOTH_SANDSTONE);
                fillBox(b, sink, px, b3f + 2, pz - 1, px, b3f + 11, pz + 1, TombBlock.SMOOTH_SANDSTONE);

                // Corbeled capital (y = 12)
                fillBox(b, sink, px - 1, b3f + 12, pz - 1, px + 1, b3f + 12, pz + 1, TombBlock.CUT_SANDSTONE);
                putStair(b, sink, px - sgn * 2, b3f + 12, pz, TombBlock.SMOOTH_SANDSTONE_STAIRS,
                        sgn > 0 ? DIR_EAST : DIR_WEST, true);

                // Wall-mounted bowl sconce brazier halfway up each column
                putStair(b, sink, px - sgn * 2, b3f + 5, pz, TombBlock.MUD_BRICK_STAIRS,
                        sgn > 0 ? DIR_EAST : DIR_WEST, true);
                put(b, sink, px - sgn * 2, b3f + 6, pz, TombBlock.LANTERN_FLOOR);

                // 2nd-story upper pier (y = 14..24)
                fillBox(b, sink, px, b3f + 14, pz, px, b3f + 24, pz, TombBlock.SMOOTH_SANDSTONE);
                put(b, sink, px, b3f + 24, pz, TombBlock.CUT_SANDSTONE);

                // Smooth semicircular 2nd-story colonnade arch spanning to next bay (pz+1..pz+5)
                if (idx < colZs.length - 1) {
                    putStair(b, sink, px, b3f + 21, pz + 1, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_NORTH, true);
                    put(b, sink, px, b3f + 22, pz + 1, TombBlock.CUT_SANDSTONE);
                    put(b, sink, px, b3f + 23, pz + 1, TombBlock.SMOOTH_SANDSTONE);
                    put(b, sink, px, b3f + 24, pz + 1, TombBlock.SMOOTH_SANDSTONE);
                    putStair(b, sink, px, b3f + 22, pz + 2, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_NORTH, true);
                    put(b, sink, px, b3f + 23, pz + 2, TombBlock.CUT_SANDSTONE);
                    put(b, sink, px, b3f + 24, pz + 2, TombBlock.SMOOTH_SANDSTONE);
                    putSlab(b, sink, px, b3f + 23, pz + 3, TombBlock.CUT_SANDSTONE_SLAB, true);
                    put(b, sink, px, b3f + 24, pz + 3, TombBlock.CHISELED_SANDSTONE);
                    putStair(b, sink, px, b3f + 22, pz + 4, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
                    put(b, sink, px, b3f + 23, pz + 4, TombBlock.CUT_SANDSTONE);
                    put(b, sink, px, b3f + 24, pz + 4, TombBlock.SMOOTH_SANDSTONE);
                    putStair(b, sink, px, b3f + 21, pz + 5, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
                    put(b, sink, px, b3f + 22, pz + 5, TombBlock.CUT_SANDSTONE);
                    put(b, sink, px, b3f + 23, pz + 5, TombBlock.SMOOTH_SANDSTONE);
                    put(b, sink, px, b3f + 24, pz + 5, TombBlock.SMOOTH_SANDSTONE);
                }

                // Side-aisle buttress pilasters along outer wall (|x| = 15) for 3-layer wall depth
                int wx = sgn * 15;
                fillBox(b, sink, wx, b3f + 1, pz, wx, b3f + 12, pz, TombBlock.CUT_SANDSTONE);
                putStair(b, sink, wx - sgn, b3f + 12, pz, TombBlock.SANDSTONE_STAIRS,
                        sgn > 0 ? DIR_EAST : DIR_WEST, true);
            }
        }

        // Continuous 2nd-story cantilevered gallery cornice & open carved balustrade frieze
        for (int z = B3_BASILICA_Z_MIN + 1; z < B3_BASILICA_Z_MAX; z++) {
            for (int sgn : new int[]{-1, 1}) {
                fillBox(b, sink, sgn * 9, b3f + 13, z, sgn * 15, b3f + 13, z, TombBlock.CUT_SANDSTONE);
                boolean atCol = ((z - (-61)) % 6 == 0 && z >= -61 && z <= -37);
                if (!atCol) {
                    if ((z & 1) == 0) {
                        putWall(b, sink, sgn * 9, b3f + 14, z, TombBlock.SANDSTONE_WALL, FLAG_RAIL_NS);
                    } else {
                        put(b, sink, sgn * 9, b3f + 14, z, TombBlock.CHISELED_SANDSTONE);
                    }
                    putSlab(b, sink, sgn * 9, b3f + 15, z, TombBlock.CUT_SANDSTONE_SLAB, false);
                }
            }
        }

        // Atmospheric fallen stone rubble in outer side aisles (never blocking center nave or Narthex)
        int[][] rubble = {{-13, -58}, {13, -52}, {-12, -41}, {12, -45}};
        for (int[] rb : rubble) {
            put(b, sink, rb[0], b3f + 1, rb[1], TombBlock.ANDESITE);
            putSlab(b, sink, rb[0] + (rb[0] < 0 ? 1 : -1), b3f + 1, rb[1] + 1, TombBlock.STONE_BRICK_SLAB, false);
            putStair(b, sink, rb[0], b3f + 2, rb[1], TombBlock.STONE_BRICK_STAIRS,
                    rb[0] < 0 ? DIR_WEST : DIR_EAST, false);
            put(b, sink, rb[0], b3f + 1, rb[1] - 1, TombBlock.MOSS_CARPET);
        }

        // Recessed stone-bronze entrance portal frame & 11x11 Star-Rose Medallion above north archway (z = -31)
        fillBox(b, sink, -5, b3f + 1, B3_BASILICA_Z_MAX, -4, b3f + 10, B3_BASILICA_Z_MAX, TombBlock.CUT_SANDSTONE);
        fillBox(b, sink, 4, b3f + 1, B3_BASILICA_Z_MAX, 5, b3f + 10, B3_BASILICA_Z_MAX, TombBlock.CUT_SANDSTONE);
        fillBox(b, sink, -5, b3f + 10, B3_BASILICA_Z_MAX, 5, b3f + 11, B3_BASILICA_Z_MAX, TombBlock.TUFF);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                double r = Math.hypot(dx, dy);
                if (r <= 5.4d) {
                    TombBlock rm = r >= 4.2d ? TombBlock.SMOOTH_SANDSTONE
                            : (dx == 0 || dy == 0 || Math.abs(dx) == Math.abs(dy)
                            ? TombBlock.CUT_SANDSTONE : TombBlock.TUFF);
                    put(b, sink, dx, b3f + 19 + dy, B3_BASILICA_Z_MAX, rm);
                }
            }
        }
        // Carve 7x9 arched portal into B3-B Rotunda with curved stair shoulders
        fillBox(b, sink, -3, b3f + 1, -33, 3, b3f + 9, -27, TombBlock.AIR);
        putStair(b, sink, -3, b3f + 9, B3_BASILICA_Z_MAX, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
        putStair(b, sink, 3, b3f + 9, B3_BASILICA_Z_MAX, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);

        // Framed Grand South Axial Entry Portal (z = -66, opening from Narthex straight down the 100b sightline!)
        fillBox(b, sink, -5, b3f + 1, B3_BASILICA_Z_MIN, -4, b3f + 10, B3_BASILICA_Z_MIN, TombBlock.CUT_SANDSTONE);
        fillBox(b, sink, 4, b3f + 1, B3_BASILICA_Z_MIN, 5, b3f + 10, B3_BASILICA_Z_MIN, TombBlock.CUT_SANDSTONE);
        fillBox(b, sink, -5, b3f + 10, B3_BASILICA_Z_MIN, 5, b3f + 11, B3_BASILICA_Z_MIN, TombBlock.TUFF);
        fillBox(b, sink, -3, b3f + 1, B3_BASILICA_Z_MIN, 3, b3f + 9, B3_BASILICA_Z_MIN, TombBlock.AIR);
        putStair(b, sink, -3, b3f + 9, B3_BASILICA_Z_MIN, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
        putStair(b, sink, 3, b3f + 9, B3_BASILICA_Z_MIN, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);
    }

    // =========================================================================
    // B3-B. COLOSSAL 61-DIAMETER x 31H CIRCULAR SPIEGEL ROTUNDA
    // Dry 12-point lavender & cream mosaic floor, burgundy damask walls,
    // 8 sculpted sandstone statue-piers with wheel uplights, 360° chevron
    // gallery, waxed copper cornice & stalactite natural cavern dome
    // =========================================================================
    private static void buildZoneB3BRotunda(LocalBounds b, TombBlockSink sink) {
        int b3f = B3_FLOOR_Y;
        if (!b.intersects(-B3_ROTUNDA_RADIUS, -B3_ROTUNDA_RADIUS, B3_ROTUNDA_RADIUS, B3_ROTUNDA_RADIUS)) {
            return;
        }
        double R = B3_ROTUNDA_RADIUS + 0.2d;
        int xMin = Math.max(-B3_ROTUNDA_RADIUS, b.minX());
        int xMax = Math.min(B3_ROTUNDA_RADIUS, b.maxX());
        int zMin = Math.max(-B3_ROTUNDA_RADIUS, b.minZ());
        int zMax = Math.min(B3_ROTUNDA_RADIUS, b.maxZ());

        for (int x = xMin; x <= xMax; x++) {
            for (int z = zMin; z <= zMax; z++) {
                double dist = Math.hypot(x, z);
                if (dist > R) {
                    continue;
                }
                double ang = Math.atan2(z, x);
                int arcCoord = (int) Math.round(ang * 29.0d);

                // Solid structural sub-floor underneath the entire Rotunda
                sink.put(x, b3f - 1, z, TombBlock.TUFF);
                boolean onWall = dist >= R - 1.35d;
                int domeY = rotundaCeilingY(dist);
                int cavernDrop = (dist < 22.0d)
                        ? (Math.abs(x * 7 + z * 11) % 3 == 0 ? 2 : (Math.abs(x * 3 + z * 5) % 2))
                        : 0;
                int rockBottomY = domeY - cavernDrop;

                for (int y = b3f; y <= domeY; y++) {
                    if (y == b3f) {
                        // DRY anime 12-point lavender & warm-cream sandstone floor mosaic (ZERO WATER!)
                        if (dist > 23.5d) {
                            int fh = Math.abs(x * 13 + z * 17) % 6;
                            TombBlock outer = (fh <= 2) ? TombBlock.CLIFF
                                    : (fh == 3 ? TombBlock.CRACKED_STONE_BRICKS
                                    : (fh == 4 ? TombBlock.ANDESITE : TombBlock.TUFF));
                            sink.put(x, y, z, outer);
                        } else if (dist >= 20.8d) {
                            if (dist >= 22.8d || dist <= 21.4d) {
                                sink.put(x, y, z, TombBlock.TUFF);
                            } else {
                                int seg = ((int) Math.floor((ang + Math.PI) / (Math.PI / 12.0d))) & 1;
                                sink.put(x, y, z, seg == 0 ? TombBlock.PURPLE_TERRACOTTA : TombBlock.SMOOTH_SANDSTONE);
                            }
                        } else if (dist <= 4.0d) {
                            sink.put(x, y, z, dist >= 3.2d
                                    ? TombBlock.LIGHT_GRAY_TERRACOTTA : TombBlock.PURPLE_TERRACOTTA);
                        } else if (dist <= 5.0d) {
                            sink.put(x, y, z, TombBlock.SMOOTH_SANDSTONE);
                        } else if (isInsideRotundaStar(x, z)) {
                            sink.put(x, y, z, ((x + z) & 3) == 0
                                    ? TombBlock.LIGHT_GRAY_TERRACOTTA : TombBlock.PURPLE_TERRACOTTA);
                        } else {
                            int ch = Math.abs(x * 7 + z * 11) % 7;
                            sink.put(x, y, z, ch == 0 ? TombBlock.END_STONE_BRICKS
                                    : (ch == 1 ? TombBlock.SANDSTONE : TombBlock.SMOOTH_SANDSTONE));
                        }
                    } else if (y >= rockBottomY) {
                        sink.put(x, y, z, cavernRock(x, y, z));
                    } else if (onWall) {
                        if (y <= b3f + 2) {
                            sink.put(x, y, z, y == b3f + 1 ? TombBlock.MUD_BRICKS : TombBlock.SMOOTH_SANDSTONE);
                        } else if (y <= b3f + 11) {
                            sink.put(x, y, z, burgundyDamask(arcCoord, y));
                        } else if (y == b3f + 12) {
                            sink.put(x, y, z, ((arcCoord & 1) == 0) ? TombBlock.TUFF : TombBlock.MOSSY);
                        } else if (y <= b3f + 15) {
                            sink.put(x, y, z, TombBlock.CLIFF);
                        } else if (y <= b3f + 18) {
                            sink.put(x, y, z, ((arcCoord + y) & 2) == 0 ? TombBlock.TERRACOTTA : TombBlock.RED_TERRACOTTA);
                        } else if (y <= b3f + 20) {
                            sink.put(x, y, z, ((arcCoord & 2) == 0) ? TombBlock.MOSSY
                                    : (((arcCoord & 1) == 0) ? TombBlock.WEATHERED_COPPER : TombBlock.TUFF));
                        } else {
                            sink.put(x, y, z, cavernRock(x, y, z));
                        }
                    } else {
                        sink.put(x, y, z, TombBlock.AIR);
                    }
                }

                // High subterranean Pointed Dripstone stalactites (strictly y >= 24, zero combat obstruction!)
                if (dist <= 20.5d && rockBottomY >= b3f + 27) {
                    int sh = Math.abs(x * 31 + z * 47) % 37;
                    if (sh == 0) {
                        int sLen = 1 + (Math.abs(x + z) % 3); // 1..3 blocks down -> lowest tip >= y=24
                        emitStalactite(b, sink, x, rockBottomY - 1, z, sLen);
                    }
                }

                // 360-degree upper gallery walkway & open-work diamond/chevron stone parapet (y = 13..15)
                if (dist >= 23.5d && dist <= 29.2d) {
                    sink.put(x, b3f + B3_BALCONY_Y, z, TombBlock.CLIFF);
                    if (dist <= 24.6d) {
                        // Subtle under-balcony bracket slab
                        if ((arcCoord & 1) == 0) {
                            sink.putOriented(x, b3f + B3_BALCONY_Y - 1, z,
                                    TombBlock.STONE_BRICK_SLAB, DIR_SOUTH, FLAG_HALF_TOP);
                        }
                        // Open-work alternating pier / wall baluster topped by smooth sandstone coping slab
                        if ((arcCoord & 1) == 0) {
                            sink.put(x, b3f + B3_BALCONY_Y + 1, z, TombBlock.CHISELED_STONE_BRICKS);
                        } else {
                            sink.putOriented(x, b3f + B3_BALCONY_Y + 1, z,
                                    TombBlock.STONE_BRICK_WALL, DIR_SOUTH, FLAG_WALL_UP);
                        }
                        sink.putOriented(x, b3f + B3_BALCONY_Y + 2, z,
                                TombBlock.CUT_SANDSTONE_SLAB, DIR_SOUTH, FLAG_HALF_BOTTOM);
                    }
                }
            }
        }

        // Re-clear south Basilica doorway into Rotunda (z = -31..-27)
        fillBox(b, sink, -3, b3f + 1, -31, 3, b3f + 9, -27, TombBlock.AIR);
        putStair(b, sink, -3, b3f + 9, -30, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
        putStair(b, sink, 3, b3f + 9, -30, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);

        // 8 Massive Sculpted Warm Sandstone Statue-Piers + Spoked-Wheel Plinths with Warm Golden Uplights
        for (int k = 0; k < 8; k++) {
            double ang = Math.toRadians(k * 45.0d + 22.5d);
            int px = (int) Math.round(Math.cos(ang) * 23.8d);
            int pz = (int) Math.round(Math.sin(ang) * 23.8d);
            if (!b.intersects(px - 4, pz - 4, px + 4, pz + 4)) {
                continue;
            }
            for (int y = b3f + 1; y <= b3f + 27; y++) {
                boolean wideBand = (y <= b3f + 2 || y == b3f + 12 || y == b3f + 13 || y == b3f + 14 || y >= b3f + 26);
                int rp = wideBand ? 2 : 1;
                TombBlock pierMat;
                if (y <= b3f + 2 || y == b3f + 12 || y == b3f + 13 || y >= b3f + 26) {
                    pierMat = (y == b3f + 12 || y == b3f + 13) ? TombBlock.TUFF : TombBlock.CUT_SANDSTONE;
                } else if (y == b3f + 14) {
                    pierMat = TombBlock.WEATHERED_COPPER;
                } else {
                    pierMat = ((y & 1) == 0) ? TombBlock.SMOOTH_SANDSTONE : TombBlock.SANDSTONE;
                }
                for (int dx = -rp; dx <= rp; dx++) {
                    for (int dz = -rp; dz <= rp; dz++) {
                        // Chamfer outer corners on the wide plinth/capital bands for refined octagonal profile
                        if (wideBand && Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                            if (y == b3f + 2) {
                                putSlab(b, sink, px + dx, y, pz + dz, TombBlock.SMOOTH_SANDSTONE_SLAB, false);
                            } else if (y == b3f + 26) {
                                putSlab(b, sink, px + dx, y, pz + dz, TombBlock.CUT_SANDSTONE_SLAB, true);
                            }
                            continue;
                        }
                        put(b, sink, px + dx, y, pz + dz, pierMat);
                    }
                }
            }
            // Inward-facing spoked-wheel crest plinth + warm golden uplight illuminating statue relief
            int ix = px - (int) Math.round(Math.cos(ang) * 2.8d);
            int iz = pz - (int) Math.round(Math.sin(ang) * 2.8d);
            put(b, sink, ix, b3f + 1, iz, TombBlock.CUT_SANDSTONE);
            put(b, sink, ix, b3f + 2, iz, TombBlock.CHISELED_SANDSTONE);
            put(b, sink, ix, b3f + 3, iz, TombBlock.MUD_BRICKS);
            put(b, sink, ix, b3f + 4, iz, TombBlock.LANTERN_FLOOR);
        }
    }

    // =========================================================================
    // TRANSITION B2 -> B3: SUB-ABYSSAL TUNNEL, TWIN SYMMETRIC CLOISTER STAIRS
    // (WITH IRON-BAR BASILICA PEEP WINDOWS) & GRAND SOUTH AXIAL NARTHEX!
    // Carved AFTER B3-A & B3-B so all portal connections stay 100% open & clean!
    // =========================================================================
    private static void buildTransitionB2ToB3(LocalBounds b, TombBlockSink sink) {
        if (!b.intersects(-21, B3_NARTHEX_Z_MIN, 21, -2)) {
            return;
        }
        int ty = SUB_TUNNEL_FLOOR_Y; // 34 (air 35..38, solid ceiling 39 strictly below B2 abyss y=40!)

        // 1. Sub-Abyssal Connector from Pier Bottom Chamber (x=2..5, z=-5..-3) -> Center Axis Tunnel (x=-1..1, z=-33..-6)
        // Jog chamber (z in -9..-6, x in -2..6, floor y=34, ceiling y=39)
        fillBox(b, sink, -2, ty - 1, -9, 6, ty + 5, -5, TombBlock.DEEPSLATE);
        fillBox(b, sink, -1, ty, -8, 5, ty, -6, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -1, ty + 1, -8, 5, ty + 4, -6, TombBlock.AIR);
        // Re-open connection into Pier Bottom Chamber (x = 2..4, z = -5, y = 34..38)
        fillBox(b, sink, 2, ty, -6, 4, ty, -4, TombBlock.SLATE_MURAL);
        fillBox(b, sink, 2, ty + 1, -6, 4, ty + 4, -4, TombBlock.AIR);

        // Straight Sub-Abyssal Axis Tunnel (x in -1..1, z in -33..-8, floor y=34, air 35..38, ceiling y=39)
        fillBox(b, sink, -2, ty - 1, -34, 2, ty + 5, -8, TombBlock.DEEPSLATE);
        fillBox(b, sink, -1, ty, -33, 1, ty, -8, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -1, ty + 1, -33, 1, ty + 4, -8, TombBlock.AIR);
        for (int z = -30; z <= -10; z += 6) {
            // Subtle ceiling arch rib + hanging chain lantern in axis tunnel
            putStair(b, sink, -1, ty + 4, z, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_WEST, true);
            putStair(b, sink, 1, ty + 4, z, TombBlock.DEEPSLATE_BRICK_STAIRS, DIR_EAST, true);
            put(b, sink, 0, ty + 4, z, TombBlock.LANTERN_HANG);
        }

        // 2. Upper Cloister Cross-Gallery (x in -20..20, z in -33..-31, floor y=34, air 35..38, ceiling y=39)
        // Sits 6 blocks above Basilica roof (y <= 28) and outside Rotunda dome (z <= -31)!
        fillBox(b, sink, -21, ty - 1, -34, 21, ty + 5, -30, TombBlock.DEEPSLATE);
        fillBox(b, sink, -20, ty, -33, 20, ty, -31, TombBlock.SMOOTH_SANDSTONE);
        fillBox(b, sink, -20, ty + 1, -33, 20, ty + 4, -31, TombBlock.AIR);
        // Re-open Axis Tunnel mouth into Cross-Gallery (z = -30..-31)
        fillBox(b, sink, -1, ty, -32, 1, ty, -29, TombBlock.SLATE_MURAL);
        fillBox(b, sink, -1, ty + 1, -32, 1, ty + 4, -29, TombBlock.AIR);
        for (int lx : new int[]{-14, -7, 0, 7, 14}) {
            put(b, sink, lx, ty + 4, -32, TombBlock.LANTERN_HANG);
        }

        // 3. Twin Symmetric 34-Step Cloister Descents flanking B3-A Basilica (x = +-18..+-20, z = -34..-67, y = 34 -> 1)
        for (int side : new int[]{-1, 1}) {
            int ix0 = (side > 0) ? 18 : -20;
            int ix1 = (side > 0) ? 20 : -18;
            int ox0 = (side > 0) ? 17 : -21;
            int ox1 = (side > 0) ? 21 : -17;

            for (int s = 0; s <= 33; s++) {
                int dy = ty - s;    // 34 down to 1 (s=33 at y=1 steps 0.5b down onto Narthex y=0 at z=-68!)
                int dz = -34 - s;   // -34 down to -67
                fillBox(b, sink, ox0, dy - 1, dz, ox1, dy + 5, dz, TombBlock.TUFF);
                for (int x = ix0; x <= ix1; x++) {
                    put(b, sink, x, dy - 1, dz, TombBlock.CLIFF);
                    putStair(b, sink, x, dy, dz,
                            (x == side * 19) ? TombBlock.SMOOTH_SANDSTONE_STAIRS : TombBlock.STONE_BRICK_STAIRS,
                            DIR_SOUTH, false);
                }
                fillBox(b, sink, ix0, dy + 1, dz, ix1, dy + 4, dz, TombBlock.AIR);
                // Vaulted stair ceiling corners
                putStair(b, sink, ix0, dy + 4, dz, TombBlock.SANDSTONE_STAIRS, DIR_WEST, true);
                putStair(b, sink, ix1, dy + 4, dz, TombBlock.SANDSTONE_STAIRS, DIR_EAST, true);

                // Hanging stair lanterns every 8 steps (attached cleanly to solid stair ceiling at dy + 5!)
                if (s % 8 == 4 && s < 32) {
                    put(b, sink, side * 19, dy + 4, dz, TombBlock.LANTERN_HANG);
                }

                // Iron-Bar Basilica Peep Windows (at z = -50, -56, -62 where stair is safely below Basilica ceiling!)
                if ((dz == -50 || dz == -56 || dz == -62) && dy >= 2 && dy <= 18) {
                    int wallIn = side * 16;  // Basilica side wall
                    int wallMid = side * 17; // Shared partition wall
                    for (int wy = dy + 1; wy <= dy + 3; wy++) {
                        put(b, sink, wallIn, wy, dz, TombBlock.AIR);
                        putWall(b, sink, wallMid, wy, dz, TombBlock.IRON_BARS, FLAG_RAIL_NS);
                    }
                    put(b, sink, wallMid, dy, dz, TombBlock.CUT_SANDSTONE);
                }
            }
            // Re-open Cross-Gallery south wall into s=0 top step (z = -33..-34, y = 34..38)
            fillBox(b, sink, ix0, ty, -33, ix1, ty, -33, TombBlock.SMOOTH_SANDSTONE);
            fillBox(b, sink, ix0, ty + 1, -33, ix1, ty + 4, -33, TombBlock.AIR);
        }

        // 4. Grand South Axial Narthex (x in -20..20, z in -70..-68, floor y = 0, air y = 1..7, back wall z = -71)
        int b3f = B3_FLOOR_Y;
        fillBox(b, sink, -21, b3f - 1, B3_NARTHEX_Z_MIN, 21, b3f + 8, -67, TombBlock.TUFF);
        fillBox(b, sink, -20, b3f, -70, 20, b3f, -68, TombBlock.SMOOTH_SANDSTONE);
        fillBox(b, sink, -20, b3f + 1, -70, 20, b3f + 6, -68, TombBlock.AIR);
        // Vaulted Narthex ceiling & hanging lanterns leading straight to center axial archway
        for (int x = -18; x <= 18; x += 6) {
            put(b, sink, x, b3f + 6, -69, TombBlock.LANTERN_HANG);
        }
        // Re-open Twin Cloister bottom step s=33 (x = +-18..+-20, z = -67, y = 1 stair + air y = 2..5) into Narthex!
        for (int side : new int[]{-1, 1}) {
            int ix0 = (side > 0) ? 18 : -20;
            int ix1 = (side > 0) ? 20 : -18;
            for (int x = ix0; x <= ix1; x++) {
                put(b, sink, x, b3f, -67, TombBlock.CLIFF);
                putStair(b, sink, x, b3f + 1, -67,
                        (x == side * 19) ? TombBlock.SMOOTH_SANDSTONE_STAIRS : TombBlock.STONE_BRICK_STAIRS,
                        DIR_SOUTH, false);
            }
            fillBox(b, sink, ix0, b3f + 2, -67, ix1, b3f + 5, -67, TombBlock.AIR);
        }
        // Re-open Grand Central Axial Portal through z = -67..-66 into B3-A Basilica Nave!
        fillBox(b, sink, -3, b3f, -68, 3, b3f, -65, TombBlock.SMOOTH_SANDSTONE);
        fillBox(b, sink, -3, b3f + 1, -68, 3, b3f + 6, -65, TombBlock.AIR);
        putStair(b, sink, -3, b3f + 6, -67, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
        putStair(b, sink, 3, b3f + 6, -67, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);
    }

    // =========================================================================
    // B3-C. WARDED ROYAL TREASURY (29W x 27L x 20H, z in 30..56) + 7x9 VAULT GATE
    // Exterior 6-face shell remains 100% TOMB_WARDED_STONE (0 anti-cheese breaches);
    // interior features burgundy damask walls, sandstone pilasters, warm amber
    // sconces & candles, craggy cavern ceiling + stalactites, front star medallion,
    // stepped gold mountain + beveled gilded coffer & 7 framed reachable chests!
    // =========================================================================
    private static void buildZoneB3CRoyalTreasury(LocalBounds b, TombBlockSink sink) {
        int b3f = B3_FLOOR_Y;
        if (!b.intersects(-TREASURY_HALF_W, 28, TREASURY_HALF_W, TREASURY_Z_MAX)
                && !b.containsXZ(PEDESTAL_LOCAL.x(), PEDESTAL_LOCAL.z())) {
            return;
        }

        // 0. Hidden 6-Face Exterior TOMB_WARDED_STONE Shell (0 breaches guaranteed!)
        if (b.intersects(-TREASURY_HALF_W, TREASURY_Z_MIN, TREASURY_HALF_W, TREASURY_Z_MAX)) {
            int txMin = Math.max(-TREASURY_HALF_W, b.minX());
            int txMax = Math.min(TREASURY_HALF_W, b.maxX());
            int tzMin = Math.max(TREASURY_Z_MIN, b.minZ());
            int tzMax = Math.min(TREASURY_Z_MAX, b.maxZ());
            for (int x = txMin; x <= txMax; x++) {
                int ceilY = treasuryCeilingY(x);
                for (int z = tzMin; z <= tzMax; z++) {
                    for (int y = b3f; y <= ceilY; y++) {
                        if (isTreasuryWardedShell(x, y, z)) {
                            sink.put(x, y, z, TombBlock.WARDED);
                        } else if (z > VAULT_GATE_Z && z < TREASURY_Z_MAX
                                && Math.abs(x) < TREASURY_HALF_W && y > b3f && y < ceilY) {
                            sink.put(x, y, z, TombBlock.AIR);
                        }
                    }
                }
            }

            // 1. Interior Burgundy Damask Lining + Natural Craggy Cavern Ceiling strictly INSIDE warded shell
            int ixMin = Math.max(-13, b.minX());
            int ixMax = Math.min(13, b.maxX());
            int izMin = Math.max(31, b.minZ());
            int izMax = Math.min(55, b.maxZ());
            for (int x = ixMin; x <= ixMax; x++) {
                int ceilY = treasuryCeilingY(x);
                for (int z = izMin; z <= izMax; z++) {
                    boolean sideLin = (Math.abs(x) == 13);
                    boolean backLin = (z == 55);
                    boolean frontLin = (z == 31 && Math.abs(x) >= 4);
                    int cavDrop = 1 + (Math.abs(x * 7 + z * 13) % 3);
                    int rockStart = Math.max(b3f + 13, ceilY - cavDrop);
                    for (int y = b3f + 2; y < ceilY; y++) {
                        if (y >= rockStart) {
                            sink.put(x, y, z, cavernRock(x, y, z));
                        } else if (sideLin || backLin || frontLin) {
                            if (y == b3f + 2) {
                                sink.put(x, y, z, TombBlock.SMOOTH_SANDSTONE);
                            } else if (y <= b3f + 10) {
                                int arc = sideLin ? z : x;
                                sink.put(x, y, z, burgundyDamask(arc, y));
                            } else if (y == b3f + 11) {
                                sink.put(x, y, z, TombBlock.CHISELED_SANDSTONE);
                            } else if (y == b3f + 12) {
                                sink.put(x, y, z, TombBlock.CUT_SANDSTONE);
                            } else {
                                sink.put(x, y, z, cavernRock(x, y, z));
                            }
                        }
                    }
                    // Subtle cavern stalactites strictly high overhead (away from chests & walls)
                    if (!sideLin && !backLin && !frontLin && Math.abs(x) <= 8 && z >= 34 && z <= 52
                            && rockStart >= b3f + 14 && (Math.abs(x * 29 + z * 43) % 29 == 0)) {
                        int sLen = 1 + (Math.abs(x + z) % 2);
                        emitStalactite(b, sink, x, rockStart - 1, z, sLen);
                    }
                }
            }

            // Projecting warm sandstone pilasters + sculpted corbel brackets + warm amber sconces (0 blue lights!)
            for (int pz : new int[]{34, 40, 46, 52}) {
                for (int sx : new int[]{-12, 12}) {
                    fillBox(b, sink, sx, b3f + 2, pz, sx, b3f + 12, pz, TombBlock.CUT_SANDSTONE);
                    put(b, sink, sx, b3f + 2, pz, TombBlock.MUD_BRICKS);
                    put(b, sink, sx, b3f + 12, pz, TombBlock.CHISELED_SANDSTONE);
                    putStair(b, sink, sx + (sx < 0 ? 1 : -1), b3f + 12, pz, TombBlock.SMOOTH_SANDSTONE_STAIRS,
                            sx < 0 ? DIR_WEST : DIR_EAST, true);
                }
            }
            for (int px : new int[]{-12, -6, 0, 6, 12}) {
                fillBox(b, sink, px, b3f + 2, 54, px, b3f + 12, 54, TombBlock.CUT_SANDSTONE);
                put(b, sink, px, b3f + 2, 54, TombBlock.MUD_BRICKS);
                put(b, sink, px, b3f + 12, 54, TombBlock.CHISELED_SANDSTONE);
                putStair(b, sink, px, b3f + 12, 53, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
            }
            for (int sz : new int[]{37, 43, 49}) {
                for (int sx : new int[]{-12, 12}) {
                    putStair(b, sink, sx, b3f + 4, sz, TombBlock.SMOOTH_SANDSTONE_STAIRS,
                            sx < 0 ? DIR_WEST : DIR_EAST, true);
                    put(b, sink, sx, b3f + 5, sz, TombBlock.LANTERN_FLOOR);
                }
            }
            for (int sx : new int[]{-9, -3, 3, 9}) {
                putStair(b, sink, sx, b3f + 4, 54, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_SOUTH, true);
                put(b, sink, sx, b3f + 5, 54, TombBlock.LANTERN_FLOOR);
            }

            // 2. Dry Aged Flagstone Floor + Front Circular 8-Ray Star Medallion (ZERO water canals!)
            for (int x = ixMin; x <= ixMax; x++) {
                for (int z = izMin; z <= izMax; z++) {
                    double mr = Math.hypot(x, z - 39.0d);
                    if (mr <= 6.8d && z >= 32) {
                        if (mr >= 5.6d || (mr >= 1.8d && mr <= 2.6d)) {
                            sink.put(x, b3f + 1, z, TombBlock.SMOOTH_SANDSTONE);
                        } else if (mr < 1.8d) {
                            sink.put(x, b3f + 1, z, TombBlock.TERRACOTTA);
                        } else {
                            double mang = Math.atan2(z - 39.0d, x);
                            boolean ray = Math.abs(Math.cos(mang * 4.0d)) > 0.65d;
                            sink.put(x, b3f + 1, z, ray ? TombBlock.MUD_BRICKS : TombBlock.CUT_SANDSTONE);
                        }
                    } else {
                        int fh = Math.abs(x * 11 + z * 17) % 6;
                        sink.put(x, b3f + 1, z, fh <= 2 ? TombBlock.CLIFF
                                : (fh <= 4 ? TombBlock.CRACKED_STONE_BRICKS : TombBlock.MUD_BRICKS));
                    }
                }
            }
            // Smooth auto-step stair at z = 31 so exiting gate at y = 1 steps cleanly onto floor y = 1
            for (int x = -VAULT_GATE_HALF_W; x <= VAULT_GATE_HALF_W; x++) {
                put(b, sink, x, b3f + 1, 31, TombBlock.TREASURY_THRESHOLD_STAIR);
            }

            // 3. Organic Mountain of Gold Treasure + Scattered Gold Coins + Warm Golden Candles
            for (int x = -9; x <= 9; x++) {
                for (int z = 41; z <= 53; z++) {
                    if (!b.containsXZ(x, z)) {
                        continue;
                    }
                    double r = Math.hypot(x * 0.90d, (z - 48.5d) * 1.12d);
                    int bump = ((Math.abs(x * 7 + z * 13) % 3) == 0 && r > 2.2d && r < 6.4d) ? 1 : 0;
                    int moundH = (int) Math.round(5.4d * Math.exp(-(r * r) / 22.0d)) + bump;
                    if (moundH > 0 && Math.abs(x) <= 8 && z >= 43) {
                        for (int dy = 0; dy < moundH; dy++) {
                            int gh = Math.abs(x * 19 + dy * 7 + z * 23) % 7;
                            TombBlock gMat = (gh <= 2) ? TombBlock.RAW_GOLD
                                    : (gh <= 5 ? TombBlock.GOLD : TombBlock.GILDED_BLACKSTONE);
                            sink.put(x, b3f + 2 + dy, z, gMat);
                        }
                        int topY = b3f + 2 + moundH;
                        boolean outsideCoffer = (Math.abs(x) > 2 || z < 47 || z > 50);
                        if (outsideCoffer && moundH <= 3 && (Math.abs(x * 13 + z * 17) % 11 == 0)) {
                            int cFlags = ((Math.abs(x + z) % 3) + 2) << FLAG_CANDLES_SHIFT | FLAG_CANDLE_LIT;
                            sink.putOriented(x, topY, z,
                                    ((x + z) & 1) == 0 ? TombBlock.YELLOW_CANDLE : TombBlock.ORANGE_CANDLE,
                                    DIR_SOUTH, cFlags);
                        } else if (moundH <= 2 && ((Math.abs(x * 5 + z * 11)) % 3 == 0)) {
                            sink.put(x, topY, z, TombBlock.GOLD_COIN_PILE);
                        }
                    } else if (moundH == 0 && r <= 8.8d && !(x == 0 && z == 42)
                            && ((Math.abs(x * 5 + z * 9)) % 2 == 0)) {
                        sink.put(x, b3f + 2, z, TombBlock.GOLD_COIN_PILE);
                    }
                }
            }

            // Monumental Beveled Gilded Royal Coffer rising at peak of Gold Mountain (5W x 5H x 4D)
            for (int x = -2; x <= 2; x++) {
                for (int z = 47; z <= 50; z++) {
                    if (!b.containsXZ(x, z)) {
                        continue;
                    }
                    for (int y = b3f + 5; y <= b3f + 9; y++) {
                        if (y == b3f + 9 && (z == 47 || z == 50)) {
                            // Beveled arched coffer lid along front & back edges
                            putStair(b, sink, x, y, z, TombBlock.SMOOTH_SANDSTONE_STAIRS,
                                    z == 47 ? DIR_SOUTH : DIR_NORTH, false);
                            continue;
                        }
                        boolean ironBand = (Math.abs(x) == 1 && (z == 47 || z == 50 || y == b3f + 9));
                        boolean edge = (Math.abs(x) == 2 || z == 47 || z == 50 || y == b3f + 5 || y == b3f + 9);
                        TombBlock cm;
                        if (y == b3f + 7 && (Math.abs(x) == 2 || z == 47 || z == 50)) {
                            cm = TombBlock.CHISELED_SANDSTONE;
                        } else if (ironBand) {
                            cm = TombBlock.GILDED_BLACKSTONE;
                        } else if (edge) {
                            cm = ((x + y + z) & 1) == 0 ? TombBlock.GOLD : TombBlock.RAW_GOLD;
                        } else {
                            cm = TombBlock.GOLD;
                        }
                        sink.put(x, y, z, cm);
                    }
                }
            }

            // 4. 7 Accessible Royal Treasury Loot Chests (all guaranteed reachable with open air above!)
            put(b, sink, 0, b3f + 2, 42, TombBlock.CHEST_TREASURY);
            fillBox(b, sink, 0, b3f + 3, 42, 0, b3f + 5, 42, TombBlock.AIR);
            int[][] wingChests = {{-10, 36}, {10, 36}, {-10, 43}, {10, 43}, {-10, 50}, {10, 50}};
            for (int[] wc : wingChests) {
                put(b, sink, wc[0], b3f + 2, wc[1], TombBlock.CHEST_TREASURY);
                fillBox(b, sink, wc[0], b3f + 3, wc[1], wc[0], b3f + 5, wc[1], TombBlock.AIR);
            }
        }

        // 5. Clear Rotunda wall opening at z = 28..29 & build 2-layer weathered Sunburst Portal Frame at z = 29
        // (ZERO breaches on z = 30 TOMB_WARDED_STONE shell!)
        fillBox(b, sink, -3, b3f + 1, 28, 3, b3f + 9, 29, TombBlock.AIR);
        fillBox(b, sink, -5, b3f + 1, 29, -4, b3f + 10, 29, TombBlock.SMOOTH_SANDSTONE);
        fillBox(b, sink, 4, b3f + 1, 29, 5, b3f + 10, 29, TombBlock.SMOOTH_SANDSTONE);
        for (int px : new int[]{-5, -4, 4, 5}) {
            put(b, sink, px, b3f + 1, 29, TombBlock.TUFF);
            put(b, sink, px, b3f + 9, 29, TombBlock.CUT_SANDSTONE);
        }
        putStair(b, sink, -3, b3f + 9, 29, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_WEST, true);
        putStair(b, sink, 3, b3f + 9, 29, TombBlock.SMOOTH_SANDSTONE_STAIRS, DIR_EAST, true);
        fillBox(b, sink, -5, b3f + 10, 29, 5, b3f + 11, 29, TombBlock.TUFF);
        for (int x = -5; x <= 5; x += 2) {
            put(b, sink, x, b3f + 10, 29, TombBlock.WEATHERED_COPPER);
        }
        // Semicircular sunburst fanlight tympanum (dark recessed wedge + sandstone rays + waxed sage outer arch)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                double tr = Math.hypot(dx, dy);
                if (tr <= 4.35d) {
                    TombBlock tm;
                    if (tr >= 3.35d) {
                        tm = ((dx + dy) & 1) == 0 ? TombBlock.WEATHERED_COPPER : TombBlock.MOSSY;
                    } else if (dx == 0 || dy == 0 || Math.abs(Math.abs(dx) - dy) == 0) {
                        tm = TombBlock.SMOOTH_SANDSTONE;
                    } else {
                        tm = TombBlock.DEEPSLATE;
                    }
                    put(b, sink, dx, b3f + 12 + dy, 29, tm);
                }
            }
        }

        // 6. Place Colossal 7W x 9H (63-block) King's Vault Gate at z = 30
        for (LocalPos lp : getVaultGateBlocks()) {
            boolean isCtrl = lp.equals(VAULT_CONTROLLER_LOCAL);
            put(b, sink, lp.x(), lp.y(), lp.z(), isCtrl ? TombBlock.VAULT_CTRL : TombBlock.VAULT_PART);
        }
        // 7. Place dungeon-bound SpiegelPedestal at exact center of the 12-Point Royal Star
        put(b, sink, PEDESTAL_LOCAL.x(), PEDESTAL_LOCAL.y(), PEDESTAL_LOCAL.z(), TombBlock.PEDESTAL);
    }
}
