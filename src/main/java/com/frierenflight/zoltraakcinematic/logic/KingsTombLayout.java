// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java, loader-neutral, MC 26.4-ready architectural layout and unique 1-per-world placement
 * mathematics for <b>Ruins of the King's Tomb</b> (Colossal 3-Floor Edition).
 *
 * <p>Vertical Stack (~110 blocks tall, centered at {@code z = 0} horizontally so max radius
 * from structure start stays {@code <= 78} blocks / {@code 4.9} chunks — zero chunk-edge clipping):</p>
 * <ul>
 *   <li><b>0. Surface Cliff Canyon &amp; 5-Pilaster Statue Facade</b>: 55W x 35L x 29H (5 King/Queen/Knight pilasters, 4 shadowed bays, 17b sunburst tympanum, winding east cliffside staircase)</li>
 *   <li><b>B1. Outer Maze</b>: 65x65x10H (13x13 cells, 3b wide 90-degree corridors, Mimic traps &amp; Gargoyle alcoves)</li>
 *   <li><b>B2. Middle Sanctuary</b>: 69x69x30H (18b deep abyss, 12x 4x4 pillars, 2-tier outer walkways, broken 3b bridges)</li>
 *   <li><b>B3-A. 2-Story Pillared Basilica</b>: 33W x 41L x 28H (aged flagstones, 2nd-story arches, coffered vault, 11x11 star-rose medallion)</li>
 *   <li><b>B3-B. Circular Spiegel Rotunda</b>: 61-diameter x 31H cavern dome (dry 12-point lavender &amp; cream mosaic floor, burgundy damask walls, 8 sandstone statue-piers with wheel uplights, 360° chevron gallery)</li>
 *   <li><b>B3-C. Colossal Vault Gate &amp; Warded Royal Treasury</b>: 7W x 9H (63-block) olive-bronze astrolabe gate + 29x27x20 burgundy/cavern treasury with gold mountain, gilded coffer &amp; hidden exterior Warded Shell</li>
 * </ul>
 */
public final class KingsTombLayout {

    public static final int DEFAULT_MIN_SPAWN_DISTANCE = 1500;
    public static final int DEFAULT_MAX_SPAWN_DISTANCE = 1700;
    public static final int DEFAULT_PLACEMENT_SALT = 778856519;

    // Vertical offsets relative to B3 Rotunda floor (y = 0)
    public static final int B3_FLOOR_Y = 0;
    public static final int B3_ROTUNDA_RADIUS = 30;      // 61-block diameter (x in -30..30)
    public static final int B3_ROTUNDA_CENTER_Z = 0;     // Centered at structure origin!
    public static final int B3_ROTUNDA_DOME_MAX_Y = 31;
    public static final int B3_BALCONY_Y = 13;

    // B3-A Basilica (south/front approach: z in -71..-31)
    public static final int B3_BASILICA_HALF_W = 16;     // 33W
    public static final int B3_BASILICA_Z_MIN = -71;     // 41L (-71..-31)
    public static final int B3_BASILICA_Z_MAX = -31;
    public static final int B3_BASILICA_HEIGHT = 28;

    // B3-C Vault Gate & Royal Treasury Basilica (north/back: z in 30..56)
    public static final int VAULT_GATE_Z = 30;
    public static final int VAULT_GATE_HALF_W = 3;       // 7W (x in -3..3)
    public static final int VAULT_GATE_HEIGHT = 9;       // 9H (y in 1..9) -> 63 blocks!
    public static final int VAULT_GATE_BLOCK_COUNT = (VAULT_GATE_HALF_W * 2 + 1) * VAULT_GATE_HEIGHT;
    public static final int TREASURY_HALF_W = 14;        // 29W (x in -14..14)
    public static final int TREASURY_Z_MIN = 30;
    public static final int TREASURY_Z_MAX = 56;         // 27L
    public static final int TREASURY_MAX_Y = 20;

    // B2 Middle Sanctuary (Abyss & Broken Bridges): y = 36..65 (18b abyss drop!)
    public static final int B2_FLOOR_Y = 36;
    public static final int B2_WALKWAY_Y = 54;           // 18b above abyss bottom
    public static final int B2_UPPER_CATWALK_Y = 61;
    public static final int B2_TOP_Y = 66;
    public static final int B2_HALF_SIZE = 34;           // 69x69 (x,z in -34..34)

    // B1 Outer Maze: y = 70..78 (13x13 cells, 3b corridor + 2b wall = 65x65)
    public static final int B1_FLOOR_Y = 70;
    public static final int B1_HEIGHT = 8;               // y in 70..78 (6b interior clearance)
    public static final int B1_MAZE_CELLS = 13;
    public static final int B1_HALF_SIZE = 32;           // 65x65 (x,z in -32..32)

    // Surface Cliff Canyon (relative to B3 floor; actual world Y anchored cleanly to surfaceY)
    public static final int SURFACE_BASE_Y = 82;
    public static final int SURFACE_HALF_W = 27;         // 55W
    public static final int SURFACE_Z_MIN = -44;         // Front canyon cliff faces -Z
    public static final int SURFACE_Z_MAX = -10;         // 35L

    // Exact maximum horizontal radius (blocks) from structure origin (0, 0)
    public static final int MAX_HORIZONTAL_RADIUS = 72;  // 4.5 chunks (< 8-chunk MC hard limit)

    // Key anchor points in local (x, y, z) coordinates
    public static final LocalPos PEDESTAL_LOCAL = new LocalPos(0, B3_FLOOR_Y + 1, B3_ROTUNDA_CENTER_Z);
    public static final LocalPos VAULT_CONTROLLER_LOCAL = new LocalPos(0, B3_FLOOR_Y + 1, VAULT_GATE_Z);

    private KingsTombLayout() {}

    public record LocalPos(int x, int y, int z) {}

    public record ChunkCoord(int chunkX, int chunkZ) {}

    public record MazeData(int cells, boolean[][] openRight, boolean[][] openDown, List<int[]> deadEnds) {}

    /**
     * Block palette emitted by {@link #buildTombVoxels} so {@code KingsTombStructurePiece} and
     * pure-Java unit tests execute the exact same geometry builder with zero drift.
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
        // Anime-faithful cross-version palette (native in both MC 1.20.1 & MC 1.21.1)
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
        DEEPSLATE_RAW
    }

    @FunctionalInterface
    public interface TombBlockSink {
        void put(int lx, int ly, int lz, TombBlock block);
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

            // Search nearest neighborhood ring up to radius 4 so narrow bands (e.g. min==max -> hi=lo+16)
            // always snap to a chunk center strictly inside [lo, hi].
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

    private static void fillBox(TombBlockSink sink, int x0, int y0, int z0, int x1, int y1, int z1, TombBlock block) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    sink.put(x, y, z, block);
                }
            }
        }
    }

    private static TombBlock canyonRock(int x, int y, int z) {
        int h = Math.abs(x * 13 + y * 29 + z * 7);
        int band = (y + ((x + z) / 4)) % 7;
        if (band < 0) band += 7;
        if (h % 9 == 0) return TombBlock.MOSSY;
        if (band == 0 || band == 4) return TombBlock.DRIPSTONE;
        if (band == 1) return TombBlock.PACKED_MUD;
        if (band == 2) return TombBlock.TERRACOTTA;
        if (band == 3) return TombBlock.SANDSTONE;
        if (band == 5) return TombBlock.TUFF;
        return TombBlock.CLIFF;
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
     * Shared verbatim by {@code KingsTombStructurePiece.postProcess} and pure-Java BFS/security tests:
     * <ul>
     *   <li>East Cliff Rim -&gt; Winding Cliffside Staircase -&gt; Terrace -&gt; 5-Pilaster Portico -&gt; B1 Maze Entry {@code (0, 6)}</li>
     *   <li>B1 13x13 Maze -&gt; Exit {@code (12, 6)} -&gt; Enclosed B1-&gt;B2 Ladder Shaft (y=55..70, solid floor y=54)</li>
     *   <li>B2 Middle Sanctuary -&gt; Enclosed Abyss Viaduct -&gt; East Descent Shaft -&gt; B3-A Basilica {@code (x=15, z=-68)}</li>
     *   <li>B3-A Aged 2-Story Basilica -&gt; 7x9 Portal -&gt; B3-B Dry 12-Point Mosaic Rotunda (burgundy walls &amp; cavern dome)</li>
     *   <li>B3-B Rotunda cleared opening ({@code z=28..29}) + Weathered Sandstone/Sage Sunburst Frame at {@code z=29}</li>
     *   <li>B3-C Treasury 6-face hidden exterior {@code TOMB_WARDED_STONE} shell at {@code z=30..56} (0 breaches) + Burgundy/Cavern interior + Gold Mountain + Gilded Coffer + 7x9 Vault Gate</li>
     * </ul>
     */
    public static void buildTombVoxels(long mazeSeed, TombBlockSink sink) {
        // =====================================================================
        // 0. SURFACE CLIFF CANYON, 5 STATUE-PILASTERS & WINDING CLIFFSIDE STAIR
        // =====================================================================
        int sy = SURFACE_BASE_Y;
        int szMin = SURFACE_Z_MIN; // -44
        int szMax = SURFACE_Z_MAX; // -10
        int shw = SURFACE_HALF_W;  // 27
        for (int x = -shw; x <= shw; x++) {
            for (int z = szMin; z <= szMax; z++) {
                boolean inTerrace = (Math.abs(x) <= 19 && z >= szMin + 4 && z <= szMin + 19);
                if (inTerrace) {
                    for (int y = sy - 4; y <= sy + 1; y++) {
                        sink.put(x, y, z, canyonRock(x, y, z));
                    }
                    int fh = Math.abs(x * 11 + z * 19) % 10;
                    TombBlock tile = fh <= 3 ? TombBlock.SMOOTH_SANDSTONE
                            : (fh <= 6 ? TombBlock.CLIFF
                            : (fh == 7 ? TombBlock.CRACKED_STONE_BRICKS
                            : (fh == 8 ? TombBlock.MOSSY : TombBlock.MOSS_TOP)));
                    sink.put(x, sy + 2, z, tile);
                    fillBox(sink, x, sy + 3, z, x, sy + 28, z, TombBlock.AIR);
                    // Overgrown moss tufts along outer terrace rim
                    if ((Math.abs(x) == 19 || z == szMin + 5) && ((Math.abs(x * 7 + z * 13)) % 4 == 0)) {
                        sink.put(x, sy + 3, z, TombBlock.MOSS_CARPET);
                    }
                    continue;
                }
                int h;
                if (z >= szMin + 20) {
                    h = sy + 24 + (int) Math.round(2.0d * Math.sin(x * 0.2d));
                } else if (z <= szMin + 3) {
                    h = sy + 6 + (int) Math.round(1.5d * Math.sin(x * 0.25d));
                } else {
                    h = sy + 19 + (int) Math.round(2.0d * Math.cos(z * 0.3d));
                }
                for (int y = sy - 4; y < h; y++) {
                    sink.put(x, y, z, canyonRock(x, y, z));
                }
                sink.put(x, h, z, ((x + z) & 2) == 0 ? TombBlock.MOSS_TOP : TombBlock.GRASS);
                // Persistent hanging canyon greenery (kept clear of east cliffside stair x=19..24, z=-40..-22)
                boolean inStairCorridor = (x >= 19 && x <= 25 && z >= szMin + 4 && z <= szMin + 23);
                if (!inStairCorridor && ((Math.abs(x * 5 + z * 11)) % 3 == 0)) {
                    TombBlock leaf = ((x + z) & 3) == 0 ? TombBlock.FLOWERING_AZALEA_LEAVES : TombBlock.AZALEA_LEAVES;
                    sink.put(x, h + 1, z, leaf);
                    if ((Math.abs(x) >= 22 || z >= szMin + 24) && ((Math.abs(x * 3 + z * 7)) % 2 == 0)) {
                        sink.put(x, h + 2, z, TombBlock.AZALEA_LEAVES);
                    }
                }
            }
        }

        // Front stone balustrade along south edge of terrace (z = szMin + 4 = -40) + corner spherical finials
        int balZ = szMin + 4;
        for (int x = -19; x <= 19; x++) {
            sink.put(x, sy + 3, balZ, ((x & 1) == 0) ? TombBlock.CUT_SANDSTONE : TombBlock.CLIFF);
        }
        for (int cx : new int[]{-18, 18}) {
            sink.put(cx, sy + 3, balZ, TombBlock.SMOOTH_SANDSTONE);
            sink.put(cx, sy + 4, balZ, TombBlock.CUT_SANDSTONE);
            sink.put(cx, sy + 5, balZ, TombBlock.CHISELED_STONE_BRICKS);
        }

        // Walkable Winding East Cliffside Staircase (Image 3):
        // Upper cliff rim entry landing (x=20..24, z=-24..-22, floor y=sy+18=100) descending 16 steps to terrace (y=84)
        for (int x = 20; x <= 24; x++) {
            for (int z = -24; z <= -22; z++) {
                for (int y = sy - 4; y < sy + 18; y++) {
                    sink.put(x, y, z, canyonRock(x, y, z));
                }
                sink.put(x, sy + 18, z, ((x + z) & 1) == 0 ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF);
                fillBox(sink, x, sy + 19, z, x, sy + 28, z, TombBlock.AIR);
            }
        }
        for (int s = 0; s <= 16; s++) {
            int dy = (sy + 18) - s; // 100..84
            int dz = -23 - s;       // -23..-39
            for (int x = 20; x <= 22; x++) {
                for (int y = sy - 4; y < dy; y++) {
                    sink.put(x, y, dz, canyonRock(x, y, dz));
                }
                sink.put(x, dy, dz, ((x + s) & 1) == 0 ? TombBlock.SMOOTH_SANDSTONE : TombBlock.CLIFF);
                fillBox(sink, x, dy + 1, dz, x, sy + 28, dz, TombBlock.AIR);
            }
            // Low protective parapet on the pit side (x=19) except bottom terrace entry (s=14..16)
            if (s <= 13) {
                for (int y = sy + 2; y <= dy; y++) {
                    sink.put(19, y, dz, canyonRock(19, y, dz));
                }
                sink.put(19, dy + 1, dz, (s % 2 == 0) ? TombBlock.CUT_SANDSTONE : TombBlock.CLIFF);
                fillBox(sink, 19, dy + 2, dz, 19, sy + 28, dz, TombBlock.AIR);
            } else {
                sink.put(19, sy + 2, dz, TombBlock.SMOOTH_SANDSTONE);
                fillBox(sink, 19, sy + 3, dz, 19, sy + 10, dz, TombBlock.AIR);
            }
        }

        // 5 Monumental Statue-Pilasters (King center, 2 Queens, 2 Knights) framing 4 Shadowed Bays (Images 3 & 4)
        int fz = szMin + 20; // -24
        // Shadowed portico backdrop & recessed colonnade hall (x in -15..15, z in fz..fz+4)
        fillBox(sink, -17, sy + 2, fz - 1, 17, sy + 2, fz + 4, TombBlock.SMOOTH_SANDSTONE);
        fillBox(sink, -17, sy + 3, fz + 4, 17, sy + 18, fz + 5, TombBlock.DEEPSLATE);
        fillBox(sink, -16, sy + 3, fz, 16, sy + 17, fz + 3, TombBlock.AIR);
        fillBox(sink, -17, sy + 18, fz - 1, 17, sy + 18, fz + 4, TombBlock.TUFF);
        int[] pilasterXs = {-14, -7, 0, 7, 14};
        for (int px : pilasterXs) {
            // Stepped plinth base + 4-diamond medallion (Image 4)
            fillBox(sink, px - 1, sy + 3, fz - 2, px + 1, sy + 5, fz, TombBlock.SMOOTH_SANDSTONE);
            sink.put(px, sy + 4, fz - 2, TombBlock.CHISELED_STONE_BRICKS);
            fillBox(sink, px - 1, sy + 5, fz - 2, px + 1, sy + 5, fz - 2, TombBlock.CUT_SANDSTONE);
            // Flanking jambs + shadowed statue niche backdrop
            fillBox(sink, px - 1, sy + 6, fz - 1, px - 1, sy + 15, fz, TombBlock.CUT_SANDSTONE);
            fillBox(sink, px + 1, sy + 6, fz - 1, px + 1, sy + 15, fz, TombBlock.CUT_SANDSTONE);
            fillBox(sink, px, sy + 6, fz, px, sy + 15, fz, TombBlock.DEEPSLATE);
            // Sculpted figure relief (King / Queens / Knights)
            TombBlock bodyMat = (Math.abs(px) == 14) ? TombBlock.ANDESITE : TombBlock.SMOOTH_SANDSTONE;
            fillBox(sink, px, sy + 6, fz - 1, px, sy + 13, fz - 1, bodyMat);
            sink.put(px, sy + 14, fz - 1, TombBlock.CHISELED_SANDSTONE);
            if (px == 0) {
                // King's star-topped staff relief
                fillBox(sink, 0, sy + 6, fz - 2, 0, sy + 10, fz - 2, TombBlock.CUT_SANDSTONE);
                sink.put(0, sy + 11, fz - 2, TombBlock.CHISELED_SANDSTONE);
            } else if (Math.abs(px) == 7) {
                // Queen's clasped hands relief
                sink.put(px, sy + 10, fz - 2, TombBlock.SMOOTH_SANDSTONE);
            } else {
                // Knight's vertical sword relief
                fillBox(sink, px, sy + 7, fz - 2, px, sy + 10, fz - 2, TombBlock.ANDESITE);
            }
            // Capital + mini-sunburst lunette atop each pilaster
            fillBox(sink, px - 1, sy + 16, fz - 2, px + 1, sy + 17, fz, TombBlock.CUT_SANDSTONE);
            sink.put(px, sy + 17, fz - 2, TombBlock.CHISELED_SANDSTONE);
        }
        // Projecting classical cornice & 17-block weathered Sunburst Tympanum
        fillBox(sink, -17, sy + 18, fz - 2, 17, sy + 18, fz, TombBlock.CUT_SANDSTONE);
        fillBox(sink, -18, sy + 19, fz - 3, 18, sy + 20, fz, TombBlock.SMOOTH_SANDSTONE);
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = 0; dy <= 8; dy++) {
                double r = Math.hypot(dx, dy);
                if (r <= 8.4d) {
                    TombBlock tm = r >= 7.0d ? TombBlock.SMOOTH_SANDSTONE
                            : (dx == 0 || dy == 0 || Math.abs(Math.abs(dx) - dy) <= 1
                            ? TombBlock.CUT_SANDSTONE : TombBlock.TUFF);
                    sink.put(dx, sy + 21 + dy, fz - 1, tm);
                }
            }
        }
        for (int mx = -16; mx <= 16; mx += 4) {
            if (Math.abs(mx) >= 9) {
                sink.put(mx, sy + 21, fz - 2, TombBlock.MOSS_TOP);
            }
        }

        // =====================================================================
        // B1. COLOSSAL OUTER MAZE (65x65x8H, 13x13 cells, 3b 90-deg corridors)
        // =====================================================================
        int b1y = B1_FLOOR_Y;
        int b1h = B1_HALF_SIZE; // 32
        fillBox(sink, -b1h, b1y, -b1h, b1h, b1y, b1h, TombBlock.MARBLE_BRICK);
        fillBox(sink, -b1h, b1y + 1, -b1h, b1h, b1y + 6, b1h, TombBlock.MARBLE);
        fillBox(sink, -b1h, b1y + 7, -b1h, b1h, b1y + 7, b1h, TombBlock.MARBLE_DARK);

        MazeData maze = generateB1Maze(mazeSeed);
        int n = maze.cells();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int cx = -31 + c * 5;
                int cz = -31 + r * 5;
                fillBox(sink, cx, b1y + 1, cz, cx + 2, b1y + 6, cz + 2, TombBlock.AIR);
                if ((r + c) % 4 == 0) {
                    sink.put(cx + 1, b1y + 1, cz, TombBlock.LANTERN_FLOOR);
                }
                if (maze.openRight()[r][c]) {
                    fillBox(sink, cx + 3, b1y + 1, cz, cx + 4, b1y + 6, cz + 2, TombBlock.AIR);
                }
                if (maze.openDown()[r][c]) {
                    fillBox(sink, cx, b1y + 1, cz + 3, cx + 2, b1y + 6, cz + 4, TombBlock.AIR);
                }
            }
        }
        List<int[]> deadEnds = maze.deadEnds();
        for (int i = 0; i < deadEnds.size(); i++) {
            int[] de = deadEnds.get(i);
            int cx = -31 + de[1] * 5 + 1;
            int cz = -31 + de[0] * 5 + 1;
            if (i % 3 == 0) {
                sink.put(cx, b1y + 1, cz, TombBlock.MIMIC_CHEST);
            } else if (i % 3 == 1) {
                sink.put(cx, b1y + 1, cz, TombBlock.SLATE_MURAL);
                sink.put(cx, b1y + 2, cz, TombBlock.MARBLE_DARK);
                sink.put(cx, b1y + 3, cz, TombBlock.COBBLED_DEEPSLATE_WALL);
            } else {
                sink.put(cx, b1y + 1, cz, TombBlock.CHEST_ANTECHAMBER);
            }
        }

        // ---------------------------------------------------------------------
        // C1 FIX: 5-Pilaster Portico -> Vestibule -> Enclosed Gallery (y=78) -> B1 Maze Entry (0, 6)
        // Carved AFTER B1 so zero maze blocks overwrite the stairwell!
        // Keeps the center King pilaster (x=-1..1, z=-26..-24) 100% intact while
        // all 4 shadowed bays funnel cleanly via the portico corridor (z=-23) into the Vestibule!
        // ---------------------------------------------------------------------
        // Enclosed Weathered Sandstone Vestibule behind Portico (z in -22..-17, x in -5..5, floor y=84)
        fillBox(sink, -6, sy + 1, -23, 6, sy + 8, -16, TombBlock.TUFF);
        fillBox(sink, -5, sy + 2, -22, 5, sy + 2, -17, TombBlock.SMOOTH_SANDSTONE);
        fillBox(sink, -5, sy + 3, -22, 5, sy + 7, -17, TombBlock.AIR);
        // Re-clear west inner bay doorway (x=-5..-2) & outer portico corridor (z=-23) into Vestibule
        fillBox(sink, -12, sy + 2, -23, 12, sy + 2, -23, TombBlock.SMOOTH_SANDSTONE);
        fillBox(sink, -12, sy + 3, -23, 12, sy + 9, -23, TombBlock.AIR);
        fillBox(sink, -5, sy + 2, -23, -2, sy + 2, -21, TombBlock.SMOOTH_SANDSTONE);
        fillBox(sink, -5, sy + 3, -23, -2, sy + 9, -21, TombBlock.AIR);
        // Re-open east inner bay (x=2..5) at z=-24..-23 while walling z=-22 behind Stairwell 1 drop safety
        fillBox(sink, 2, sy + 2, -24, 5, sy + 2, -23, TombBlock.SMOOTH_SANDSTONE);
        fillBox(sink, 2, sy + 3, -24, 5, sy + 9, -23, TombBlock.AIR);
        sink.put(-4, sy + 3, -18, TombBlock.LANTERN_FLOOR);
        sink.put(4, sy + 3, -18, TombBlock.LANTERN_FLOOR);

        // Stairwell 1 (s=0..6): x in 3..5 descends along -Z from (z=-18, y=84) down to (z=-24, y=78)
        fillBox(sink, 2, sy - 5, -25, 6, sy + 3, -17, TombBlock.MARBLE_DARK);
        for (int s = 0; s <= 6; s++) {
            int dy = (sy + 2) - s; // 84..78
            int dz = -18 - s;      // -18..-24
            fillBox(sink, 3, dy, dz, 5, dy, dz, TombBlock.MARBLE_BRICK);
            // Keep ceiling below Surface pit floor (sy+2=84) for z <= -25
            int topAir = Math.min(dy + 4, dz <= -23 ? sy + 1 : sy + 6);
            fillBox(sink, 3, dy + 1, dz, 5, topAir, dz, TombBlock.AIR);
        }
        // Flat gallery at y=78 (air y=79..82, ceiling y=83 below pit marble y=84, floor y=78 above B1 roof y=77)
        fillBox(sink, 2, 78, -41, 6, 83, -24, TombBlock.MARBLE_DARK);
        fillBox(sink, 3, 78, -40, 5, 78, -24, TombBlock.MARBLE_BRICK);
        fillBox(sink, 3, 79, -40, 5, 82, -24, TombBlock.AIR);
        sink.put(4, 79, -30, TombBlock.LANTERN_FLOOR);
        sink.put(4, 79, -36, TombBlock.LANTERN_FLOOR);
        // Cross landing at z in -40..-38 turning West from x=5 to x=-1 (above B1 north rim)
        fillBox(sink, -2, 78, -41, 6, 83, -37, TombBlock.MARBLE_DARK);
        fillBox(sink, -1, 78, -40, 5, 78, -38, TombBlock.MARBLE_BRICK);
        fillBox(sink, -1, 79, -40, 5, 82, -38, TombBlock.AIR);
        // Re-open the north gallery into the cross landing (z=-37 was closed by cross landing's south wall)
        fillBox(sink, 3, 78, -38, 5, 78, -24, TombBlock.MARBLE_BRICK);
        fillBox(sink, 3, 79, -38, 5, 82, -24, TombBlock.AIR);
        sink.put(4, 79, -30, TombBlock.LANTERN_FLOOR);
        sink.put(4, 79, -36, TombBlock.LANTERN_FLOOR);
        // Stairwell 2 (s=0..8): x in -1..1 descends straight SOUTH (+Z) outside B1 (-39 -> -31, y=78 -> 70)
        fillBox(sink, -2, b1y, -40, 2, 83, -32, TombBlock.MARBLE_DARK);
        // Re-open east side of cross landing into Stairwell 2 top step (z in -40..-38, x in 1..2)
        fillBox(sink, -1, 78, -40, 5, 78, -38, TombBlock.MARBLE_BRICK);
        fillBox(sink, -1, 79, -40, 5, 82, -38, TombBlock.AIR);
        for (int s = 0; s <= 8; s++) {
            int dy = 78 - s; // 78..70
            int dz = -39 + s; // -39..-31
            fillBox(sink, -1, dy, dz, 1, dy, dz, TombBlock.MARBLE_BRICK);
            int topAir = Math.min(dy + 4, dz == -31 ? b1y + 6 : 82);
            fillBox(sink, -1, dy + 1, dz, 1, topAir, dz, TombBlock.AIR);
        }
        // Carve north wall doorway directly into B1 Maze entry cell (0, 6) keeping step s=7 at (z=-32, y=71) solid!
        fillBox(sink, -1, b1y + 2, -32, 1, b1y + 5, -32, TombBlock.AIR);
        fillBox(sink, -1, b1y + 1, -31, 1, b1y + 5, -29, TombBlock.AIR);

        // =====================================================================
        // B2. MIDDLE SANCTUARY (69x69x30H, 18b Abyss Drop & Broken Bridges)
        // =====================================================================
        int b2f = B2_FLOOR_Y;
        int b2w = B2_WALKWAY_Y;
        int b2u = B2_UPPER_CATWALK_Y;
        int b2t = B2_TOP_Y;
        int b2h = B2_HALF_SIZE; // 34
        for (int x = -b2h; x <= b2h; x++) {
            for (int z = -b2h; z <= b2h; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                sink.put(x, b2f, z, TombBlock.ABYSS);
                if (ax == b2h || az == b2h) {
                    for (int y = b2f + 1; y <= b2t; y++) {
                        sink.put(x, y, z, (y % 6 == 0) ? TombBlock.MARBLE_DARK : TombBlock.DEEPSLATE);
                    }
                } else {
                    fillBox(sink, x, b2f + 1, z, x, b2t - 1, z, TombBlock.AIR);
                }
                int m = Math.max(ax, az);
                if (m >= 29 && m <= 33) {
                    sink.put(x, b2w, z, ((x + z) & 1) == 0 ? TombBlock.MARBLE_BRICK : TombBlock.MARBLE_SMOOTH);
                    if (m == 29 && ax > 3 && az > 3 && ((x + z) & 1) == 0) {
                        sink.put(x, b2w + 1, z, TombBlock.MARBLE_DARK);
                    }
                }
                if (m >= 31 && m <= 33) {
                    sink.put(x, b2u, z, TombBlock.MARBLE_DARK);
                }
            }
        }
        // 12 Massive 4x4 Stone Columns rising from the Abyss + grounded lantern sconces (L4)
        int[][] b2Cols = {
                {-20, -20}, {20, -20}, {-20, 20}, {20, 20},
                {-20, -7},  {20, -7},  {-20, 7},  {20, 7},
                {-7, -20},  {7, -20},  {-7, 20},  {7, 20}
        };
        for (int[] col : b2Cols) {
            int px = col[0];
            int pz = col[1];
            int colTop = (Math.abs(px) == 20 && Math.abs(pz) == 20) ? b2t - 1 : b2u + 3;
            for (int y = b2f + 1; y <= colTop; y++) {
                TombBlock cs = (y == b2f + 1 || y == b2w || y == colTop) ? TombBlock.MARBLE_BRICK : TombBlock.MARBLE_SMOOTH;
                fillBox(sink, px - 1, y, pz - 1, px + 2, y, pz + 2, cs);
            }
            int lz = pz + (pz > 0 ? -2 : 3);
            sink.put(px, b2w + 2, lz, TombBlock.MARBLE_DARK);
            sink.put(px, b2w + 3, lz, TombBlock.LANTERN_FLOOR);
        }
        // Central 13x13 Convergence Platform suspended 18b over Abyss
        fillBox(sink, -6, b2w - 1, -6, 6, b2w, 6, TombBlock.MARBLE_SMOOTH);
        fillBox(sink, -3, b2f + 1, -3, 3, b2w - 2, 3, TombBlock.MARBLE_DARK);
        sink.put(-5, b2w + 1, -5, TombBlock.SOUL_LANTERN_FLOOR);
        sink.put(5, b2w + 1, -5, TombBlock.SOUL_LANTERN_FLOOR);
        sink.put(-5, b2w + 1, 5, TombBlock.SOUL_LANTERN_FLOOR);
        sink.put(5, b2w + 1, 5, TombBlock.SOUL_LANTERN_FLOOR);
        // 4 Narrow 3b Broken Bridges crossing the Chasm
        for (int d = 7; d <= 28; d++) {
            for (int sgn : new int[]{-1, 1}) {
                int z = sgn * d;
                if ((d == 15 || d == 16 || d == 23) && sgn == -1) {
                    sink.put(0, b2w, z, TombBlock.MARBLE_DARK);
                } else {
                    fillBox(sink, -1, b2w, z, 1, b2w, z, TombBlock.MARBLE_BRICK);
                }
                int x = sgn * d;
                if ((d == 14 || d == 15) && sgn == 1) {
                    sink.put(x, b2w, 0, TombBlock.MARBLE_DARK);
                } else {
                    fillBox(sink, x, b2w, -1, x, b2w, 1, TombBlock.MARBLE_BRICK);
                }
            }
        }

        // ---------------------------------------------------------------------
        // H5 FIX: Enclosed B1 -> B2 Ladder Shaft AFTER B2 generation (y=55..70)
        // Ladders attach cleanly to solid center pillar (0, dy, 30) with rotated FACING!
        // ---------------------------------------------------------------------
        fillBox(sink, -2, b2t, 28, 2, b1y - 1, 31, TombBlock.MARBLE_DARK);
        fillBox(sink, -1, b2w + 1, 29, 1, b1y, 30, TombBlock.AIR);
        // Solid walkway floor at y=54 (no hole down into the abyss!)
        fillBox(sink, -1, b2w, 29, 1, b2w, 30, TombBlock.MARBLE_BRICK);
        // Ensure B1 exit cell floor opening at y=70 keeps surrounding maze cells solid
        fillBox(sink, -1, b1y, 29, 1, b1y, 30, TombBlock.AIR);
        for (int dy = b2w + 1; dy <= b1y; dy++) {
            sink.put(-1, dy, 30, TombBlock.LADDER_NEG_X);
            sink.put(0, dy, 30, TombBlock.MARBLE_SMOOTH);
            sink.put(1, dy, 30, TombBlock.LADDER_POS_X);
        }

        // =====================================================================
        // B3-A. 2-STORY PILLARED BASILICA (33W x 41L x 28H, z in -71..-31, Image 5)
        // Aged stone flagstones, fallen rubble accents, 2nd-story arches & coffered vault
        // =====================================================================
        int b3f = B3_FLOOR_Y;
        fillBox(sink, -B3_BASILICA_HALF_W, b3f - 1, B3_BASILICA_Z_MIN,
                B3_BASILICA_HALF_W, b3f - 1, B3_BASILICA_Z_MAX, TombBlock.TUFF);
        for (int x = -B3_BASILICA_HALF_W; x <= B3_BASILICA_HALF_W; x++) {
            int ceilY = basilicaCeilingY(x);
            for (int z = B3_BASILICA_Z_MIN; z <= B3_BASILICA_Z_MAX; z++) {
                boolean endWall = (z == B3_BASILICA_Z_MIN || z == B3_BASILICA_Z_MAX);
                boolean sideWall = (Math.abs(x) == B3_BASILICA_HALF_W);
                boolean vaultRib = ((z - B3_BASILICA_Z_MIN) % 6 == 0);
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
                            sink.put(x, y, z, ((x + y + z) % 5 == 0) ? TombBlock.CRACKED_STONE_BRICKS : TombBlock.ANDESITE);
                        }
                    } else {
                        sink.put(x, y, z, TombBlock.AIR);
                    }
                }
                // Subtle dropped coffer rib projecting 1 block down from ceiling at each column bay
                if (vaultRib && !sideWall && !endWall && Math.abs(x) <= 9) {
                    sink.put(x, ceilY - 1, z, TombBlock.CLIFF);
                }
            }
        }
        // 6 Pairs of Chamfered 2-Story Columns + 2nd-Story Arches + Brazier Sconces
        for (int pz = -66; pz <= -36; pz += 6) {
            for (int sgn : new int[]{-1, 1}) {
                int px = sgn * 9;
                fillBox(sink, px - 1, b3f + 1, pz - 1, px + 1, b3f + 1, pz + 1, TombBlock.CLIFF);
                fillBox(sink, px - 1, b3f + 2, pz, px + 1, b3f + 11, pz, TombBlock.SMOOTH_SANDSTONE);
                fillBox(sink, px, b3f + 2, pz - 1, px, b3f + 11, pz + 1, TombBlock.SMOOTH_SANDSTONE);
                fillBox(sink, px - 1, b3f + 12, pz - 1, px + 1, b3f + 12, pz + 1, TombBlock.CUT_SANDSTONE);
                // Wall-mounted bowl sconce brazier halfway up each column
                sink.put(px - sgn * 2, b3f + 5, pz, TombBlock.MUD_BRICKS);
                sink.put(px - sgn * 2, b3f + 6, pz, TombBlock.LANTERN_FLOOR);
                // 2nd-story upper pier
                fillBox(sink, px, b3f + 14, pz, px, b3f + 24, pz, TombBlock.SMOOTH_SANDSTONE);
                sink.put(px, b3f + 24, pz, TombBlock.CUT_SANDSTONE);
                // Semicircular 2nd-story colonnade arch spanning to next bay (pz+1..pz+5)
                if (pz < -36) {
                    sink.put(px, b3f + 22, pz + 1, TombBlock.CUT_SANDSTONE);
                    sink.put(px, b3f + 23, pz + 1, TombBlock.SMOOTH_SANDSTONE);
                    sink.put(px, b3f + 24, pz + 1, TombBlock.SMOOTH_SANDSTONE);
                    sink.put(px, b3f + 23, pz + 2, TombBlock.CUT_SANDSTONE);
                    sink.put(px, b3f + 24, pz + 2, TombBlock.SMOOTH_SANDSTONE);
                    sink.put(px, b3f + 24, pz + 3, TombBlock.CUT_SANDSTONE);
                    sink.put(px, b3f + 23, pz + 4, TombBlock.CUT_SANDSTONE);
                    sink.put(px, b3f + 24, pz + 4, TombBlock.SMOOTH_SANDSTONE);
                    sink.put(px, b3f + 22, pz + 5, TombBlock.CUT_SANDSTONE);
                    sink.put(px, b3f + 23, pz + 5, TombBlock.SMOOTH_SANDSTONE);
                    sink.put(px, b3f + 24, pz + 5, TombBlock.SMOOTH_SANDSTONE);
                }
            }
        }
        // Continuous 2nd-story cantilevered cornice & carved balustrade frieze
        for (int z = B3_BASILICA_Z_MIN + 1; z < B3_BASILICA_Z_MAX; z++) {
            for (int sgn : new int[]{-1, 1}) {
                fillBox(sink, sgn * 9, b3f + 13, z, sgn * 15, b3f + 13, z, TombBlock.CUT_SANDSTONE);
                sink.put(sgn * 9, b3f + 14, z, ((z & 1) == 0) ? TombBlock.CHISELED_SANDSTONE : TombBlock.SMOOTH_SANDSTONE);
            }
        }
        // Atmospheric fallen stone rubble along outer side aisles (never blocking center aisle or C2 landing)
        int[][] rubble = {{-13, -58}, {13, -52}, {-12, -41}, {12, -44}};
        for (int[] rb : rubble) {
            sink.put(rb[0], b3f + 1, rb[1], TombBlock.ANDESITE);
            sink.put(rb[0] + (rb[0] < 0 ? 1 : -1), b3f + 1, rb[1] + 1, TombBlock.CRACKED_STONE_BRICKS);
            sink.put(rb[0], b3f + 2, rb[1], TombBlock.TUFF);
        }
        // Recessed stone-bronze entrance portal frame & 11x11 Star-Rose Medallion above archway (z = -31)
        fillBox(sink, -5, b3f + 1, B3_BASILICA_Z_MAX, -4, b3f + 10, B3_BASILICA_Z_MAX, TombBlock.CUT_SANDSTONE);
        fillBox(sink, 4, b3f + 1, B3_BASILICA_Z_MAX, 5, b3f + 10, B3_BASILICA_Z_MAX, TombBlock.CUT_SANDSTONE);
        fillBox(sink, -5, b3f + 10, B3_BASILICA_Z_MAX, 5, b3f + 11, B3_BASILICA_Z_MAX, TombBlock.TUFF);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                double r = Math.hypot(dx, dy);
                if (r <= 5.4d) {
                    TombBlock rm = r >= 4.2d ? TombBlock.SMOOTH_SANDSTONE
                            : (dx == 0 || dy == 0 || Math.abs(dx) == Math.abs(dy) ? TombBlock.CUT_SANDSTONE : TombBlock.TUFF);
                    sink.put(dx, b3f + 19 + dy, B3_BASILICA_Z_MAX, rm);
                }
            }
        }
        fillBox(sink, -3, b3f + 1, -33, 3, b3f + 9, -27, TombBlock.AIR);

        // =====================================================================
        // B3-B. COLOSSAL 61-DIAMETER x 31H CIRCULAR SPIEGEL ROTUNDA (Images 1, 6)
        // Dry 12-point lavender & warm-cream mosaic floor, burgundy damask walls,
        // warm sandstone statue-piers with wheel uplights & natural cavern dome
        // =====================================================================
        double R = B3_ROTUNDA_RADIUS + 0.2d;
        for (int x = -B3_ROTUNDA_RADIUS; x <= B3_ROTUNDA_RADIUS; x++) {
            for (int z = -B3_ROTUNDA_RADIUS; z <= B3_ROTUNDA_RADIUS; z++) {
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
                int cavernDrop = (dist < 22.0d) ? (Math.abs(x * 7 + z * 11) % 3 == 0 ? 2 : (Math.abs(x * 3 + z * 5) % 2)) : 0;
                for (int y = b3f; y <= domeY; y++) {
                    if (y == b3f) {
                        // DRY anime 12-point lavender & cream sandstone floor mosaic (ZERO WATER!)
                        if (dist > 23.5d) {
                            int fh = Math.abs(x * 13 + z * 17) % 6;
                            TombBlock outer = (fh <= 2) ? TombBlock.CLIFF
                                    : (fh == 3 ? TombBlock.CRACKED_STONE_BRICKS
                                    : (fh == 4 ? TombBlock.ANDESITE : TombBlock.TUFF));
                            sink.put(x, y, z, outer);
                        } else if (dist >= 20.8d) {
                            // Outer alternating cream & dusty-lavender segmented mosaic ring (15-deg segments)
                            if (dist >= 22.8d || dist <= 21.4d) {
                                sink.put(x, y, z, TombBlock.TUFF);
                            } else {
                                int seg = ((int) Math.floor((ang + Math.PI) / (Math.PI / 12.0d))) & 1;
                                sink.put(x, y, z, seg == 0 ? TombBlock.PURPLE_TERRACOTTA : TombBlock.SMOOTH_SANDSTONE);
                            }
                        } else if (dist <= 4.0d) {
                            // Central dusty lavender medallion under SpiegelPedestal
                            sink.put(x, y, z, dist >= 3.2d ? TombBlock.LIGHT_GRAY_TERRACOTTA : TombBlock.PURPLE_TERRACOTTA);
                        } else if (dist <= 5.0d) {
                            // Crisp warm cream inner ring framing the central medallion
                            sink.put(x, y, z, TombBlock.SMOOTH_SANDSTONE);
                        } else if (isInsideRotundaStar(x, z)) {
                            // 12-pointed dusty lavender compass star
                            sink.put(x, y, z, ((x + z) & 3) == 0 ? TombBlock.LIGHT_GRAY_TERRACOTTA : TombBlock.PURPLE_TERRACOTTA);
                        } else {
                            // Warm cream-sandstone field between star rays
                            int ch = Math.abs(x * 7 + z * 11) % 7;
                            sink.put(x, y, z, ch == 0 ? TombBlock.END_STONE_BRICKS
                                    : (ch == 1 ? TombBlock.SANDSTONE : TombBlock.SMOOTH_SANDSTONE));
                        }
                    } else if (y >= domeY - cavernDrop) {
                        // Craggy exposed natural cavern rock dome overhead (Images 1, 6, c0de24b1)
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
                            // Upper burgundy frieze strip above balcony
                            sink.put(x, y, z, ((arcCoord + y) & 2) == 0 ? TombBlock.TERRACOTTA : TombBlock.RED_TERRACOTTA);
                        } else if (y <= b3f + 20) {
                            // Weathered sage-green scalloped upper cornice band
                            sink.put(x, y, z, ((arcCoord & 2) == 0) ? TombBlock.MOSSY
                                    : (((arcCoord & 1) == 0) ? TombBlock.WEATHERED_COPPER : TombBlock.TUFF));
                        } else {
                            sink.put(x, y, z, cavernRock(x, y, z));
                        }
                    } else {
                        sink.put(x, y, z, TombBlock.AIR);
                    }
                }
                // 360-degree upper gallery walkway & repeating diamond/chevron stone parapet (Images 1 & 6)
                if (dist >= 23.5d && dist <= 29.2d) {
                    sink.put(x, b3f + B3_BALCONY_Y, z, TombBlock.CLIFF);
                    if (dist <= 24.6d) {
                        sink.put(x, b3f + B3_BALCONY_Y + 1, z,
                                ((arcCoord & 1) == 0) ? TombBlock.CHISELED_STONE_BRICKS : TombBlock.TUFF);
                        sink.put(x, b3f + B3_BALCONY_Y + 2, z, TombBlock.CUT_SANDSTONE);
                    }
                }
            }
        }
        // Re-clear south Basilica doorway into Rotunda
        fillBox(sink, -3, b3f + 1, -31, 3, b3f + 9, -27, TombBlock.AIR);
        // 8 Massive Warm Sandstone Statue-Piers + Spoked-Wheel Plinths with Warm Golden Uplights (Images 1 & 6)
        for (int k = 0; k < 8; k++) {
            double ang = Math.toRadians(k * 45.0d + 22.5d);
            int px = (int) Math.round(Math.cos(ang) * 23.8d);
            int pz = (int) Math.round(Math.sin(ang) * 23.8d);
            for (int y = b3f + 1; y <= b3f + 27; y++) {
                int rp = (y <= b3f + 2 || y == b3f + 12 || y == b3f + 13 || y == b3f + 14 || y >= b3f + 26) ? 2 : 1;
                TombBlock pierMat;
                if (y <= b3f + 2 || y == b3f + 12 || y == b3f + 13 || y >= b3f + 26) {
                    pierMat = (y == b3f + 12 || y == b3f + 13) ? TombBlock.TUFF : TombBlock.CUT_SANDSTONE;
                } else if (y == b3f + 14) {
                    pierMat = TombBlock.MOSSY;
                } else {
                    pierMat = ((y & 1) == 0) ? TombBlock.SMOOTH_SANDSTONE : TombBlock.SANDSTONE;
                }
                fillBox(sink, px - rp, y, pz - rp, px + rp, y, pz + rp, pierMat);
            }
            // Inward-facing circular wheel crest plinth + warm golden uplight illuminating statue relief
            int ix = px - (int) Math.round(Math.cos(ang) * 2.8d);
            int iz = pz - (int) Math.round(Math.sin(ang) * 2.8d);
            sink.put(ix, b3f + 1, iz, TombBlock.CUT_SANDSTONE);
            sink.put(ix, b3f + 2, iz, TombBlock.CHISELED_SANDSTONE);
            sink.put(ix, b3f + 3, iz, TombBlock.MUD_BRICKS);
            sink.put(ix, b3f + 4, iz, TombBlock.LANTERN_FLOOR);
        }

        // ---------------------------------------------------------------------
        // C2 FIX: Enclosed B2 -> B3 Stairwell AFTER B3-A and B3-B generation!
        // Descends from B2 center platform (z=-2, y=54) through an enclosed abyss
        // viaduct to y=32, skirts above the Rotunda/Basilica roofs to (x=18..20, z=-37),
        // then descends outside B3-A east wall down to (x=15..20, z=-68, y=0).
        // ---------------------------------------------------------------------
        // Segment 1: s=0..22 descending -Z from (z=-2, y=54) to (z=-24, y=32)
        for (int s = 0; s <= 22; s++) {
            int dy = b2w - s; // 54..32
            int dz = -2 - s;  // -2..-24
            fillBox(sink, -2, dy, dz, 2, dy + 5, dz, TombBlock.MARBLE_DARK);
            fillBox(sink, -1, dy, dz, 1, dy, dz, TombBlock.MARBLE_BRICK);
            fillBox(sink, -1, dy + 1, dz, 1, dy + 4, dz, TombBlock.AIR);
        }
        // Keep entry arch cleanly open onto the B2 central platform at z=-1..-2, y=55..58
        fillBox(sink, -1, b2w + 1, -2, 1, b2w + 4, -1, TombBlock.AIR);
        // Segment 2: flat enclosed viaduct at y=32 from z=-24 to z=-38 (above Rotunda dome <=26 & Basilica roof <=28)
        fillBox(sink, -2, 32, -39, 2, 37, -24, TombBlock.MARBLE_DARK);
        fillBox(sink, -1, 32, -38, 1, 32, -24, TombBlock.MARBLE_BRICK);
        fillBox(sink, -1, 33, -38, 1, 36, -24, TombBlock.AIR);
        // Segment 3: east turn tunnel outside B2 (z=-39..-35, air z=-38..-36, x=-1..20, y=32)
        fillBox(sink, -2, 32, -39, 21, 37, -35, TombBlock.MARBLE_DARK);
        fillBox(sink, -1, 32, -38, 20, 32, -36, TombBlock.MARBLE_BRICK);
        fillBox(sink, -1, 33, -38, 20, 36, -36, TombBlock.AIR);
        // Re-open Segment 2 south connection into Segment 3 (z=-35 was closed by Segment 3's south wall)
        fillBox(sink, -1, 32, -36, 1, 32, -24, TombBlock.MARBLE_BRICK);
        fillBox(sink, -1, 33, -36, 1, 36, -24, TombBlock.AIR);
        sink.put(0, 33, -30, TombBlock.LANTERN_FLOOR);
        sink.put(10, 33, -37, TombBlock.LANTERN_FLOOR);
        // Segment 4: grand enclosed east descent outside B3-A Basilica (x=18..20, s=0..32 -> z=-37..-69, y=32..0)
        for (int s = 0; s <= 32; s++) {
            int dy = 32 - s;   // 32..0
            int dz = -37 - s;  // -37..-69
            fillBox(sink, 17, dy, dz, 21, dy + 5, dz, TombBlock.MARBLE_DARK);
            fillBox(sink, 18, dy, dz, 20, dy, dz, TombBlock.MARBLE_BRICK);
            fillBox(sink, 18, dy + 1, dz, 20, dy + 4, dz, TombBlock.AIR);
            if (s % 8 == 0 && s > 0 && s < 32) {
                sink.put(18, dy + 1, dz, TombBlock.LANTERN_FLOOR);
            }
        }
        // Re-open Segment 3 east connection into Segment 4 top step (x=17, z=-38..-36 was closed by s=0..1 wall)
        fillBox(sink, 17, 32, -38, 19, 32, -36, TombBlock.MARBLE_BRICK);
        fillBox(sink, 17, 33, -38, 19, 36, -36, TombBlock.AIR);
        // Segment 5: clean arched landing entering B3-A Basilica south end (x=15..20, z=-70..-69, y=1..4)
        // Keeping step s=31 at (18..20, y=1, z=-68) solid for smooth 1:1 stepping both directions!
        fillBox(sink, 16, b3f - 1, -71, 21, b3f + 5, -68, TombBlock.MARBLE_DARK);
        fillBox(sink, 15, b3f, -70, 20, b3f, -69, TombBlock.MARBLE_BRICK);
        fillBox(sink, 15, b3f + 1, -70, 20, b3f + 4, -69, TombBlock.AIR);
        // Re-open step s=31 landing into z=-69
        fillBox(sink, 18, b3f + 1, -68, 20, b3f + 1, -68, TombBlock.MARBLE_BRICK);
        fillBox(sink, 18, b3f + 2, -68, 20, b3f + 4, -68, TombBlock.AIR);
        sink.put(16, b3f + 1, -70, TombBlock.LANTERN_FLOOR);

        // =====================================================================
        // B3-C. WARDED ROYAL TREASURY (29W x 27L x 20H, z in 30..56, Image 7)
        // Exterior 6-face shell stays 100% TOMB_WARDED_STONE (0 anti-cheese breaches);
        // interior lining creates burgundy damask walls, sandstone pilasters, warm amber
        // sconces, natural craggy cavern ceiling, dry stone floor + front medallion,
        // organic gold mountain + coins, monumental gilded coffer & 7 reachable chests!
        // =====================================================================
        for (int x = -TREASURY_HALF_W; x <= TREASURY_HALF_W; x++) {
            int ceilY = treasuryCeilingY(x);
            for (int z = TREASURY_Z_MIN; z <= TREASURY_Z_MAX; z++) {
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
        // 1. Interior Burgundy Damask Walls + Natural Craggy Cavern Ceiling strictly INSIDE warded shell
        for (int x = -13; x <= 13; x++) {
            int ceilY = treasuryCeilingY(x);
            for (int z = 31; z <= 55; z++) {
                boolean sideLin = (Math.abs(x) == 13);
                boolean backLin = (z == 55);
                boolean frontLin = (z == 31 && Math.abs(x) >= 4);
                int cavDrop = 1 + (Math.abs(x * 7 + z * 13) % 3); // 1..3 blocks craggy rock beneath warded roof
                for (int y = b3f + 2; y < ceilY; y++) {
                    if (y >= Math.max(b3f + 13, ceilY - cavDrop)) {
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
            }
        }
        // Projecting warm sandstone pilasters + warm amber wall sconces (Image 7 — zero blue Soul Lanterns!)
        for (int pz : new int[]{34, 40, 46, 52}) {
            for (int sx : new int[]{-12, 12}) {
                fillBox(sink, sx, b3f + 2, pz, sx, b3f + 12, pz, TombBlock.CUT_SANDSTONE);
                sink.put(sx, b3f + 2, pz, TombBlock.MUD_BRICKS);
                sink.put(sx, b3f + 12, pz, TombBlock.CHISELED_SANDSTONE);
            }
        }
        for (int px : new int[]{-12, -6, 0, 6, 12}) {
            fillBox(sink, px, b3f + 2, 54, px, b3f + 12, 54, TombBlock.CUT_SANDSTONE);
            sink.put(px, b3f + 2, 54, TombBlock.MUD_BRICKS);
            sink.put(px, b3f + 12, 54, TombBlock.CHISELED_SANDSTONE);
        }
        for (int sz : new int[]{37, 43, 49}) {
            for (int sx : new int[]{-12, 12}) {
                sink.put(sx, b3f + 4, sz, TombBlock.SMOOTH_SANDSTONE);
                sink.put(sx, b3f + 5, sz, TombBlock.LANTERN_FLOOR);
            }
        }
        for (int sx : new int[]{-9, -3, 3, 9}) {
            sink.put(sx, b3f + 4, 54, TombBlock.SMOOTH_SANDSTONE);
            sink.put(sx, b3f + 5, 54, TombBlock.LANTERN_FLOOR);
        }

        // 2. Dry Aged Flagstone Floor + Front Circular Star Medallion (ZERO water canals!)
        for (int x = -13; x <= 13; x++) {
            for (int z = 31; z <= 55; z++) {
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
        // Smooth auto-step stair at z=31 so exiting the gate at y=1 steps cleanly onto floor y=1
        for (int x = -VAULT_GATE_HALF_W; x <= VAULT_GATE_HALF_W; x++) {
            sink.put(x, b3f + 1, 31, TombBlock.TREASURY_THRESHOLD_STAIR);
        }

        // 3. Organic Mountain of Gold Treasure + Scattered Gold Coins + Monumental Gilded Coffer (Image 7)
        for (int x = -9; x <= 9; x++) {
            for (int z = 41; z <= 53; z++) {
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
                    // Top surface coin glints on lower slopes
                    if (moundH <= 2 && ((Math.abs(x * 5 + z * 11)) % 3 == 0)) {
                        sink.put(x, b3f + 2 + moundH, z, TombBlock.GOLD_COIN_PILE);
                    }
                } else if (moundH == 0 && r <= 8.8d && !(x == 0 && z == 42)
                        && ((Math.abs(x * 5 + z * 9)) % 2 == 0)) {
                    sink.put(x, b3f + 2, z, TombBlock.GOLD_COIN_PILE);
                }
            }
        }
        // Monumental Gilded Royal Coffer rising at the peak of the Gold Mountain (5W x 4H x 4D)
        for (int x = -2; x <= 2; x++) {
            for (int z = 47; z <= 50; z++) {
                for (int y = b3f + 5; y <= b3f + 9; y++) {
                    boolean edge = (Math.abs(x) == 2 || z == 47 || z == 50 || y == b3f + 5 || y == b3f + 9);
                    TombBlock cm;
                    if (y == b3f + 7 && (Math.abs(x) == 2 || z == 47 || z == 50)) {
                        cm = TombBlock.CHISELED_SANDSTONE;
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
        sink.put(0, b3f + 2, 42, TombBlock.CHEST_TREASURY);
        fillBox(sink, 0, b3f + 3, 42, 0, b3f + 5, 42, TombBlock.AIR);
        int[][] wingChests = {{-10, 36}, {10, 36}, {-10, 43}, {10, 43}, {-10, 50}, {10, 50}};
        for (int[] wc : wingChests) {
            sink.put(wc[0], b3f + 2, wc[1], TombBlock.CHEST_TREASURY);
            fillBox(sink, wc[0], b3f + 3, wc[1], wc[0], b3f + 5, wc[1], TombBlock.AIR);
        }

        // ---------------------------------------------------------------------
        // C3 & C4 FIX: Clear Rotunda wall opening at z=28..29 and place the
        // anime weathered sage-and-sandstone Sunburst Portal Frame at z=29
        // (0 breaches on z=30 TOMB_WARDED_STONE shell!).
        // ---------------------------------------------------------------------
        fillBox(sink, -3, b3f + 1, 28, 3, b3f + 9, 29, TombBlock.AIR);
        fillBox(sink, -5, b3f + 1, 29, -4, b3f + 10, 29, TombBlock.SMOOTH_SANDSTONE);
        fillBox(sink, 4, b3f + 1, 29, 5, b3f + 10, 29, TombBlock.SMOOTH_SANDSTONE);
        for (int px : new int[]{-5, -4, 4, 5}) {
            sink.put(px, b3f + 1, 29, TombBlock.TUFF);
            sink.put(px, b3f + 9, 29, TombBlock.CUT_SANDSTONE);
        }
        fillBox(sink, -5, b3f + 10, 29, 5, b3f + 11, 29, TombBlock.TUFF);
        for (int x = -5; x <= 5; x += 2) {
            sink.put(x, b3f + 10, 29, TombBlock.MOSSY);
        }
        // Semicircular sunburst fanlight tympanum (dark recessed wedge + sandstone rays + sage outer arch)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                double tr = Math.hypot(dx, dy);
                if (tr <= 4.35d) {
                    TombBlock tm;
                    if (tr >= 3.35d) {
                        tm = ((dx + dy) & 1) == 0 ? TombBlock.TUFF : TombBlock.MOSSY;
                    } else if (dx == 0 || dy == 0 || Math.abs(Math.abs(dx) - dy) == 0) {
                        tm = TombBlock.SMOOTH_SANDSTONE;
                    } else {
                        tm = TombBlock.DEEPSLATE;
                    }
                    sink.put(dx, b3f + 12 + dy, 29, tm);
                }
            }
        }

        // Place Colossal 7W x 9H (63-block) King's Vault Gate at z=30
        for (LocalPos lp : getVaultGateBlocks()) {
            boolean isCtrl = lp.equals(VAULT_CONTROLLER_LOCAL);
            sink.put(lp.x(), lp.y(), lp.z(), isCtrl ? TombBlock.VAULT_CTRL : TombBlock.VAULT_PART);
        }
        // Place dungeon-bound SpiegelPedestal at exact center of the 8-Point Royal Star
        sink.put(PEDESTAL_LOCAL.x(), PEDESTAL_LOCAL.y(), PEDESTAL_LOCAL.z(), TombBlock.PEDESTAL);
    }
}
