// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.api.event.KingsVaultUnlockEvent;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout.TombBlock;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Ruins of the King's Tomb (Colossal 1-Per-World Rework v2):
 * unique ring placement distance bounds (incl. narrow/inverted bands), B1 13x13 maze connectivity,
 * 7x9 (63-block) Vault Gate, 6-face anti-cheese Warded Treasury shell, full voxel-simulated
 * 2-block-tall 3D BFS across all 4 rotations (Front Ravine + East Cliff Rim -> B1 -> B2 Upper
 * Catwalk -> B2 Main Walkway -> Hollow Pier Spiral -> Twin Cloisters -> South Narthex -> B3-A
 * Basilica -> B3-B Rotunda -> B3-C Gold Mountain), 100-block axial sightline, chunk-culled
 * LocalBounds emission parity, physical block support/attachment invariants, compass/distance
 * helpers, tooltip theme, and public event #13.
 */
public class KingsTombTest {

    private record VoxelKey(int x, int y, int z) {}

    private record PlacedVoxel(TombBlock block, int dir2D, int flags) {}

    private static boolean isStair(TombBlock b) {
        if (b == null) {
            return false;
        }
        return switch (b) {
            case TREASURY_THRESHOLD_STAIR, SANDSTONE_STAIRS, SMOOTH_SANDSTONE_STAIRS,
                 STONE_BRICK_STAIRS, MOSSY_STONE_BRICK_STAIRS, DEEPSLATE_BRICK_STAIRS,
                 POLISHED_DEEPSLATE_STAIRS, MUD_BRICK_STAIRS, WAXED_WEATHERED_COPPER_STAIRS -> true;
            default -> false;
        };
    }

    private static boolean isPassable(TombBlock b, boolean gateOpen) {
        if (b == null) {
            return false; // solid terrain
        }
        return switch (b) {
            case AIR, WATER, LANTERN_FLOOR, LANTERN_HANG, SOUL_LANTERN_FLOOR, SOUL_LANTERN_HANG,
                 LADDER_NEG_X, LADDER_POS_X, TREASURY_THRESHOLD_STAIR, PEDESTAL,
                 MOSS_CARPET, GOLD_COIN_PILE, VINE, GLOW_LICHEN, HANGING_ROOTS,
                 YELLOW_CANDLE, ORANGE_CANDLE -> true;
            case VAULT_CTRL, VAULT_PART -> gateOpen;
            default -> false;
        };
    }

    private static boolean isSolidFloor(TombBlock b) {
        if (b == null) {
            return true;
        }
        return !isPassable(b, true) || b == TombBlock.LADDER_NEG_X || b == TombBlock.LADDER_POS_X
                || b == TombBlock.TREASURY_THRESHOLD_STAIR;
    }

    private static boolean canStandAt(Map<VoxelKey, TombBlock> world, int x, int y, int z, boolean gateOpen) {
        TombBlock feet = world.get(new VoxelKey(x, y, z));
        TombBlock head = world.get(new VoxelKey(x, y + 1, z));
        if (!isPassable(feet, gateOpen) || !isPassable(head, gateOpen)) {
            return false;
        }
        if (feet == TombBlock.LADDER_NEG_X || feet == TombBlock.LADDER_POS_X) {
            return true;
        }
        TombBlock below = world.get(new VoxelKey(x, y - 1, z));
        return isSolidFloor(below);
    }

    private static boolean canReach3D(Map<VoxelKey, TombBlock> world, int[] start, int[] goal, boolean gateOpen) {
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
        Set<VoxelKey> visited = new HashSet<>();
        Queue<VoxelKey> queue = new ArrayDeque<>();
        VoxelKey s = new VoxelKey(start[0], start[1], start[2]);
        VoxelKey g = new VoxelKey(goal[0], goal[1], goal[2]);
        assertTrue(canStandAt(world, s.x, s.y, s.z, gateOpen), "Start position must be standable: " + s);
        visited.add(s);
        queue.add(s);

        while (!queue.isEmpty()) {
            VoxelKey cur = queue.poll();
            if (cur.equals(g)) {
                return true;
            }
            TombBlock curBlock = world.get(cur);
            if (curBlock == TombBlock.LADDER_NEG_X || curBlock == TombBlock.LADDER_POS_X) {
                for (int dy : new int[]{-1, 1}) {
                    VoxelKey next = new VoxelKey(cur.x, cur.y + dy, cur.z);
                    if (!visited.contains(next) && canStandAt(world, next.x, next.y, next.z, gateOpen)) {
                        visited.add(next);
                        queue.add(next);
                    }
                }
            }
            for (int[] d : dirs) {
                for (int dy : new int[]{0, 1, -1}) {
                    VoxelKey next = new VoxelKey(cur.x + d[0], cur.y + dy, cur.z + d[2]);
                    if (visited.contains(next)) {
                        continue;
                    }
                    if (dy == 1 && !isPassable(world.get(new VoxelKey(cur.x, cur.y + 2, cur.z)), gateOpen)) {
                        continue;
                    }
                    if (dy == -1 && !isPassable(world.get(new VoxelKey(next.x, cur.y, next.z)), gateOpen)) {
                        continue;
                    }
                    if (canStandAt(world, next.x, next.y, next.z, gateOpen)) {
                        visited.add(next);
                        queue.add(next);
                    }
                }
            }
        }
        return false;
    }

    @UnitTest
    public void testUniqueTombPlacementDistanceAndDeterminism() {
        int min = KingsTombLayout.DEFAULT_MIN_SPAWN_DISTANCE;
        int max = KingsTombLayout.DEFAULT_MAX_SPAWN_DISTANCE;
        int salt = KingsTombLayout.DEFAULT_PLACEMENT_SALT;

        for (long seed = -250L; seed < 250L; seed++) {
            KingsTombLayout.ChunkCoord c1 = KingsTombLayout.computeUniqueTombChunk(seed, min, max, salt);
            KingsTombLayout.ChunkCoord c2 = KingsTombLayout.computeUniqueTombChunk(seed, min, max, salt);
            assertEquals(c1.chunkX(), c2.chunkX(), "Deterministic chunkX for seed " + seed);
            assertEquals(c1.chunkZ(), c2.chunkZ(), "Deterministic chunkZ for seed " + seed);

            double dist = Math.hypot(c1.chunkX() * 16 + 8, c1.chunkZ() * 16 + 8);
            assertTrue(dist >= min && dist <= max,
                    "Tomb chunk center must be strictly inside [1500, 1700], got " + dist + " for seed " + seed);
        }

        // Narrow & inverted bands (M11): min==max==1500, min==max==256, and min>max across 5,000 seeds
        int[][] edgeBands = {{1500, 1500}, {256, 256}, {1800, 1500}};
        for (int[] band : edgeBands) {
            int lo = Math.max(128, Math.min(band[0], band[1]));
            int hi = Math.max(lo + 16, Math.max(band[0], band[1]));
            for (long seed = 0L; seed < 5000L; seed++) {
                KingsTombLayout.ChunkCoord c = KingsTombLayout.computeUniqueTombChunk(seed, band[0], band[1], salt);
                double dist = Math.hypot(c.chunkX() * 16 + 8, c.chunkZ() * 16 + 8);
                assertTrue(dist >= lo && dist <= hi,
                        "Edge band [" + band[0] + "," + band[1] + "] seed " + seed + " out of [" + lo + "," + hi + "]: " + dist);
            }
        }

        Set<String> uniqueCoords = new HashSet<>();
        for (long seed = 1L; seed <= 50L; seed++) {
            KingsTombLayout.ChunkCoord c = KingsTombLayout.computeUniqueTombChunk(seed * 9973L, min, max, salt);
            uniqueCoords.add(c.chunkX() + "," + c.chunkZ());
        }
        assertTrue(uniqueCoords.size() >= 45, "50 distinct seeds should spread around the 1500-1700 ring");
    }

    @UnitTest
    public void testB1MazeFullConnectivityAndDeadEnds() {
        KingsTombLayout.MazeData maze = KingsTombLayout.generateB1Maze(123456789L);
        int n = maze.cells();
        assertEquals(KingsTombLayout.B1_MAZE_CELLS, n, "B1 maze must be 13x13");

        boolean[][] visited = new boolean[n][n];
        Queue<int[]> queue = new ArrayDeque<>();
        int startC = n / 2;
        visited[0][startC] = true;
        queue.add(new int[]{0, startC});
        int count = 0;

        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int r = cur[0];
            int c = cur[1];
            count++;
            if (c < n - 1 && maze.openRight()[r][c] && !visited[r][c + 1]) {
                visited[r][c + 1] = true;
                queue.add(new int[]{r, c + 1});
            }
            if (c > 0 && maze.openRight()[r][c - 1] && !visited[r][c - 1]) {
                visited[r][c - 1] = true;
                queue.add(new int[]{r, c - 1});
            }
            if (r < n - 1 && maze.openDown()[r][c] && !visited[r + 1][c]) {
                visited[r + 1][c] = true;
                queue.add(new int[]{r + 1, c});
            }
            if (r > 0 && maze.openDown()[r - 1][c] && !visited[r - 1][c]) {
                visited[r - 1][c] = true;
                queue.add(new int[]{r - 1, c});
            }
        }

        assertEquals(n * n, count, "All 169 maze cells must be reachable from the entrance");
        assertTrue(maze.deadEnds().size() >= 6, "B1 maze must include dead-end alcoves for Mimics/Gargoyles");
    }

    @UnitTest
    public void testRotateDirParityAcrossAll16Pairs() {
        // MC 2D data values: 0=SOUTH(0,1), 1=WEST(-1,0), 2=NORTH(0,-1), 3=EAST(1,0)
        int[][] dirVec = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        for (int pieceFacing = 0; pieceFacing < 4; pieceFacing++) {
            for (int localDir = 0; localDir < 4; localDir++) {
                int[] worldStep = KingsTombLayout.toWorldOffsetXZ(pieceFacing, dirVec[localDir][0], dirVec[localDir][1]);
                int rotated = KingsTombLayout.rotateHorizontalDir2D(pieceFacing, localDir);
                assertEquals(dirVec[rotated][0], worldStep[0],
                        "X mismatch for pieceFacing=" + pieceFacing + " localDir=" + localDir);
                assertEquals(dirVec[rotated][1], worldStep[1],
                        "Z mismatch for pieceFacing=" + pieceFacing + " localDir=" + localDir);

                // Verify inverse toLocalOffsetXZ round-trip
                int[] back = KingsTombLayout.toLocalOffsetXZ(pieceFacing, worldStep[0], worldStep[1]);
                assertEquals(dirVec[localDir][0], back[0], "Inverse X mismatch");
                assertEquals(dirVec[localDir][1], back[1], "Inverse Z mismatch");
            }
        }
    }

    @UnitTest
    public void testVoxelSimulationAllRotationsConnectivityAndAntiCheese() {
        long[] seeds = {123456L, 987654321L};
        for (long mazeSeed : seeds) {
            for (int pieceFacing = 0; pieceFacing < 4; pieceFacing++) {
                Map<VoxelKey, TombBlock> world = new HashMap<>();
                final int pf = pieceFacing;
                int[] minW = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
                int[] maxW = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};

                KingsTombLayout.buildTombVoxels(mazeSeed, (lx, ly, lz, block) -> {
                    int[] xz = KingsTombLayout.toWorldOffsetXZ(pf, lx, lz);
                    int wx = xz[0];
                    int wz = xz[1];
                    world.put(new VoxelKey(wx, ly, wz), block);
                    if (wx < minW[0]) minW[0] = wx;
                    if (ly < minW[1]) minW[1] = ly;
                    if (wz < minW[2]) minW[2] = wz;
                    if (wx > maxW[0]) maxW[0] = wx;
                    if (ly > maxW[1]) maxW[1] = ly;
                    if (wz > maxW[2]) maxW[2] = wz;
                });

                // Bounds fit strictly within MAX_HORIZONTAL_RADIUS=72 across all 4 rotations
                assertTrue(Math.max(Math.abs(minW[0]), Math.abs(maxW[0])) <= KingsTombLayout.MAX_HORIZONTAL_RADIUS,
                        "World X exceeds MAX_HORIZONTAL_RADIUS for facing " + pf + ": [" + minW[0] + "," + maxW[0] + "]");
                assertTrue(Math.max(Math.abs(minW[2]), Math.abs(maxW[2])) <= KingsTombLayout.MAX_HORIZONTAL_RADIUS,
                        "World Z exceeds MAX_HORIZONTAL_RADIUS for facing " + pf + ": [" + minW[2] + "," + maxW[2] + "]");

                // Check 0 Warded Treasury shell breaches after full buildTombVoxels
                for (int lx = -KingsTombLayout.TREASURY_HALF_W; lx <= KingsTombLayout.TREASURY_HALF_W; lx++) {
                    int ceilY = KingsTombLayout.treasuryCeilingY(lx);
                    for (int lz = KingsTombLayout.TREASURY_Z_MIN; lz <= KingsTombLayout.TREASURY_Z_MAX; lz++) {
                        for (int ly = KingsTombLayout.B3_FLOOR_Y; ly <= ceilY; ly++) {
                            if (KingsTombLayout.isTreasuryWardedShell(lx, ly, lz)) {
                                int[] xz = KingsTombLayout.toWorldOffsetXZ(pf, lx, lz);
                                TombBlock actual = world.get(new VoxelKey(xz[0], ly, xz[1]));
                                assertEquals(TombBlock.WARDED, actual,
                                        "Warded shell breached at local (" + lx + "," + ly + "," + lz + ") facing=" + pf + ": " + actual);
                            }
                        }
                    }
                }

                // Check all 63 Vault Gate blocks are intact
                for (KingsTombLayout.LocalPos gp : KingsTombLayout.getVaultGateBlocks()) {
                    int[] xz = KingsTombLayout.toWorldOffsetXZ(pf, gp.x(), gp.z());
                    TombBlock actual = world.get(new VoxelKey(xz[0], gp.y(), xz[1]));
                    TombBlock expected = gp.equals(KingsTombLayout.VAULT_CONTROLLER_LOCAL)
                            ? TombBlock.VAULT_CTRL : TombBlock.VAULT_PART;
                    assertEquals(expected, actual, "Vault gate block missing/overwritten at " + gp);
                }

                // Check DRY anime B3-B Rotunda & B3-C Treasury (0 WATER), 7 accessible Treasury chests,
                // zero floating lanterns/chains, and solid structural sub-floor at y = -1!
                int treasuryChestCount = 0;
                for (Map.Entry<VoxelKey, TombBlock> e : world.entrySet()) {
                    VoxelKey k = e.getKey();
                    TombBlock b = e.getValue();
                    assertFalse(b == TombBlock.WATER,
                            "Anime-faithful tomb must have DRY B3-B Rotunda & B3-C Treasury (found WATER at " + k + ")");
                    if (b == TombBlock.CHEST_TREASURY) {
                        treasuryChestCount++;
                        TombBlock aboveChest = world.get(new VoxelKey(k.x, k.y + 1, k.z));
                        assertTrue(isPassable(aboveChest, true),
                                "Treasury chest at " + k + " blocked above by " + aboveChest);
                    }
                    if (b == TombBlock.LANTERN_FLOOR || b == TombBlock.SOUL_LANTERN_FLOOR) {
                        TombBlock below = world.get(new VoxelKey(k.x, k.y - 1, k.z));
                        assertTrue(isSolidFloor(below),
                                "Floor lantern floating at " + k + " facing=" + pf + " below=" + below);
                    }
                    if (b == TombBlock.LANTERN_HANG || b == TombBlock.SOUL_LANTERN_HANG) {
                        TombBlock above = world.get(new VoxelKey(k.x, k.y + 1, k.z));
                        assertTrue(above == TombBlock.CHAIN || isSolidFloor(above),
                                "Hanging lantern unsupported at " + k + " facing=" + pf + " above=" + above);
                    }
                }
                assertEquals(7, treasuryChestCount, "Expected exactly 7 accessible Royal Treasury chests");

                // Solid structural sub-floor at y = -1 under Rotunda, Basilica & South Narthex
                for (int[] probe : new int[][]{{0, 0}, {15, 0}, {0, 15}, {0, -50}, {0, -69}}) {
                    int[] xz = KingsTombLayout.toWorldOffsetXZ(pf, probe[0], probe[1]);
                    TombBlock sub = world.get(new VoxelKey(xz[0], KingsTombLayout.B3_FLOOR_Y - 1, xz[1]));
                    assertTrue(sub != null && !isPassable(sub, true),
                            "Missing solid y=-1 sub-floor at local " + probe[0] + "," + probe[1]);
                }

                // 100-block straight axial Sightline at eye height (x=0, y=2, z=-69..+29)
                for (int lz = -69; lz <= 29; lz++) {
                    int[] xz = KingsTombLayout.toWorldOffsetXZ(pf, 0, lz);
                    TombBlock eyeBlock = world.get(new VoxelKey(xz[0], KingsTombLayout.B3_FLOOR_Y + 2, xz[1]));
                    assertEquals(TombBlock.AIR, eyeBlock,
                            "100-block axial sightline obstructed at local (0, 2, " + lz + ") facing=" + pf);
                }

                // Sequential 3D 2-block-tall reachability across EVERY zone & dual entry path!
                int[] frontRavine = toW(pf, 0, KingsTombLayout.SURFACE_BASE_Y + 3, -70);
                int[] cliffRimTop = toW(pf, 21, KingsTombLayout.SURFACE_BASE_Y + 19, -47);
                int[] surfaceTerrace = toW(pf, 0, KingsTombLayout.SURFACE_BASE_Y + 3, -55);
                int[] b1Entry = toW(pf, 0, KingsTombLayout.B1_FLOOR_Y + 1, -30);
                int[] b1CenterHub = toW(pf, 0, KingsTombLayout.B1_FLOOR_Y + 1, 0);
                int[] b1Exit = toW(pf, 0, KingsTombLayout.B1_FLOOR_Y + 1, 30);
                int[] b2UpperCatwalkEast = toW(pf, 14, KingsTombLayout.B2_UPPER_CATWALK_Y + 1, 32);
                int[] b2UpperCatwalkWest = toW(pf, -14, KingsTombLayout.B2_UPPER_CATWALK_Y + 1, 32);
                int[] b2MainWalkway = toW(pf, 26, KingsTombLayout.B2_WALKWAY_Y + 1, 32);
                int[] b2Center = toW(pf, 0, KingsTombLayout.B2_WALKWAY_Y + 1, 0);
                int[] subTunnel = toW(pf, 0, KingsTombLayout.SUB_TUNNEL_FLOOR_Y + 1, -20);
                int[] b3Narthex = toW(pf, 0, KingsTombLayout.B3_FLOOR_Y + 1, -69);
                int[] b3Basilica = toW(pf, 0, KingsTombLayout.B3_FLOOR_Y + 1, -50);
                int[] b3Rotunda = toW(pf, 0, KingsTombLayout.B3_FLOOR_Y + 1, 25);
                int[] b3Treasury = toW(pf, 0, KingsTombLayout.B3_FLOOR_Y + 2, 35);
                int[] b3CenterHoardFront = toW(pf, 0, KingsTombLayout.B3_FLOOR_Y + 2, 41);

                assertTrue(canReach3D(world, frontRavine, surfaceTerrace, false),
                        "Front ravine -> terrace blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, cliffRimTop, surfaceTerrace, false),
                        "East cliff rim -> winding stairs -> terrace blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, surfaceTerrace, b1Entry, false),
                        "Surface terrace -> 5-pilaster portico -> straight stair -> B1 entry blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b1Entry, b1CenterHub, false),
                        "B1 entry -> Root Crossroads hub blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b1CenterHub, b1Exit, false),
                        "B1 Root Crossroads -> B1 exit blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b1Exit, b2UpperCatwalkEast, false),
                        "B1 exit -> B2 East Upper Catwalk blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b1Exit, b2UpperCatwalkWest, false),
                        "B1 exit -> B2 West Upper Catwalk blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b2UpperCatwalkEast, b2MainWalkway, false),
                        "B2 Upper Catwalk -> Main Walkway stair blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b2MainWalkway, b2Center, false),
                        "B2 Main Walkway -> Central Convergence Pier blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b2Center, subTunnel, false),
                        "B2 Central Pier -> internal spiral stair -> Sub-Abyssal Tunnel blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, subTunnel, b3Narthex, false),
                        "Sub-Abyssal Tunnel -> Twin Cloisters -> South Narthex blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b3Narthex, b3Basilica, false),
                        "South Narthex -> B3-A Basilica axial arch blocked for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b3Basilica, b3Rotunda, false),
                        "B3-A Basilica -> B3-B Rotunda blocked for seed=" + mazeSeed + " facing=" + pf);
                assertFalse(canReach3D(world, b3Rotunda, b3Treasury, false),
                        "Locked Vault Gate MUST block entry to B3-C Treasury for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b3Rotunda, b3Treasury, true),
                        "Open Vault Gate MUST allow entry to B3-C Treasury for seed=" + mazeSeed + " facing=" + pf);
                assertTrue(canReach3D(world, b3Treasury, b3CenterHoardFront, true),
                        "Treasury entrance -> front of Gold Mountain & centerpiece chest blocked for seed=" + mazeSeed + " facing=" + pf);
            }
        }
    }

    @UnitTest
    public void testChunkCulledEmissionParityAcrossAllRotations() {
        long seed = 7788565L;
        for (int pf = 0; pf < 4; pf++) {
            final int facing = pf;
            Map<VoxelKey, PlacedVoxel> full = new HashMap<>();
            KingsTombLayout.buildTombVoxels(seed, KingsTombLayout.LocalBounds.ALL, new KingsTombLayout.TombBlockSink() {
                @Override
                public void put(int lx, int ly, int lz, TombBlock block) {
                    putOriented(lx, ly, lz, block, KingsTombLayout.DIR_SOUTH, 0);
                }

                @Override
                public void putOriented(int lx, int ly, int lz, TombBlock block, int localDir2D, int shapeFlags) {
                    int[] xz = KingsTombLayout.toWorldOffsetXZ(facing, lx, lz);
                    full.put(new VoxelKey(xz[0], ly, xz[1]), new PlacedVoxel(block, localDir2D, shapeFlags));
                }
            });

            // Simulate chunk-by-chunk 16x16 worldgen over [-80..+79] using toLocalBoundsXZ
            Map<VoxelKey, PlacedVoxel> chunked = new HashMap<>();
            for (int cx = -5; cx <= 4; cx++) {
                int wMinX = cx * 16;
                int wMaxX = wMinX + 15;
                for (int cz = -5; cz <= 4; cz++) {
                    int wMinZ = cz * 16;
                    int wMaxZ = wMinZ + 15;
                    KingsTombLayout.LocalBounds lb = KingsTombLayout.toLocalBoundsXZ(facing, wMinX, wMaxX, wMinZ, wMaxZ);
                    KingsTombLayout.buildTombVoxels(seed, lb, new KingsTombLayout.TombBlockSink() {
                        @Override
                        public void put(int lx, int ly, int lz, TombBlock block) {
                            putOriented(lx, ly, lz, block, KingsTombLayout.DIR_SOUTH, 0);
                        }

                        @Override
                        public void putOriented(int lx, int ly, int lz, TombBlock block, int localDir2D, int shapeFlags) {
                            int[] xz = KingsTombLayout.toWorldOffsetXZ(facing, lx, lz);
                            if (xz[0] >= wMinX && xz[0] <= wMaxX && xz[1] >= wMinZ && xz[1] <= wMaxZ) {
                                chunked.put(new VoxelKey(xz[0], ly, xz[1]), new PlacedVoxel(block, localDir2D, shapeFlags));
                            }
                        }
                    });
                }
            }

            assertEquals(full.size(), chunked.size(),
                    "Chunk-culled voxel count must match full emission for facing=" + facing);
            for (Map.Entry<VoxelKey, PlacedVoxel> entry : full.entrySet()) {
                assertEquals(entry.getValue(), chunked.get(entry.getKey()),
                        "Chunk-culled voxel mismatch at " + entry.getKey() + " facing=" + facing);
            }
        }
    }

    @UnitTest
    public void testSupportAttachmentAndArenaCleanlinessInvariants() {
        long seed = 20261231L;
        Map<VoxelKey, PlacedVoxel> local = new HashMap<>();
        KingsTombLayout.buildTombVoxels(seed, KingsTombLayout.LocalBounds.ALL, new KingsTombLayout.TombBlockSink() {
            @Override
            public void put(int lx, int ly, int lz, TombBlock block) {
                putOriented(lx, ly, lz, block, KingsTombLayout.DIR_SOUTH, 0);
            }

            @Override
            public void putOriented(int lx, int ly, int lz, TombBlock block, int localDir2D, int shapeFlags) {
                local.put(new VoxelKey(lx, ly, lz), new PlacedVoxel(block, localDir2D, shapeFlags));
            }
        });

        int dripstoneCount = 0;
        int candleCount = 0;
        int vineCount = 0;
        int hangingRootsCount = 0;
        int stairCount = 0;

        for (Map.Entry<VoxelKey, PlacedVoxel> e : local.entrySet()) {
            VoxelKey k = e.getKey();
            PlacedVoxel pv = e.getValue();
            TombBlock b = pv.block();

            if (isStair(b)) {
                stairCount++;
            }

            // Floor-supported decorative/light blocks (and stairs supporting lanterns must be top-half!)
            if (b == TombBlock.LANTERN_FLOOR || b == TombBlock.SOUL_LANTERN_FLOOR
                    || b == TombBlock.YELLOW_CANDLE || b == TombBlock.ORANGE_CANDLE
                    || b == TombBlock.MOSS_CARPET || b == TombBlock.GOLD_COIN_PILE) {
                if (b == TombBlock.YELLOW_CANDLE || b == TombBlock.ORANGE_CANDLE) {
                    candleCount++;
                }
                PlacedVoxel below = local.get(new VoxelKey(k.x, k.y - 1, k.z));
                assertTrue(below != null && isSolidFloor(below.block()),
                        b + " lacks solid floor support at " + k + " below=" + below);
                if (isStair(below.block())) {
                    assertTrue((below.flags() & KingsTombLayout.FLAG_HALF_TOP) != 0,
                            b + " sitting on bottom-half stair at " + k);
                }
            }

            // Ceiling-supported chains, hanging roots, stalactites
            if (b == TombBlock.CHAIN || b == TombBlock.HANGING_ROOTS) {
                if (b == TombBlock.HANGING_ROOTS) {
                    hangingRootsCount++;
                }
                PlacedVoxel above = local.get(new VoxelKey(k.x, k.y + 1, k.z));
                assertTrue(above != null && (above.block() == TombBlock.CHAIN || isSolidFloor(above.block())),
                        b + " floating without ceiling support at " + k + " above=" + above);
            }

            if (b == TombBlock.POINTED_DRIPSTONE) {
                dripstoneCount++;
                boolean up = (pv.flags() & KingsTombLayout.FLAG_DRIP_UP) != 0;
                PlacedVoxel anchor = local.get(new VoxelKey(k.x, k.y + (up ? -1 : 1), k.z));
                assertTrue(anchor != null && (anchor.block() == TombBlock.POINTED_DRIPSTONE || isSolidFloor(anchor.block())),
                        "POINTED_DRIPSTONE unsupported at " + k + " anchor=" + anchor);
            }

            if (b == TombBlock.VINE) {
                vineCount++;
                int flags = pv.flags();
                boolean supported = false;
                if ((flags & KingsTombLayout.FLAG_CONNECT_S) != 0) {
                    PlacedVoxel adj = local.get(new VoxelKey(k.x, k.y, k.z + 1));
                    supported |= (adj != null && isSolidFloor(adj.block()));
                }
                if ((flags & KingsTombLayout.FLAG_CONNECT_W) != 0) {
                    PlacedVoxel adj = local.get(new VoxelKey(k.x - 1, k.y, k.z));
                    supported |= (adj != null && isSolidFloor(adj.block()));
                }
                if ((flags & KingsTombLayout.FLAG_CONNECT_N) != 0) {
                    PlacedVoxel adj = local.get(new VoxelKey(k.x, k.y, k.z - 1));
                    supported |= (adj != null && isSolidFloor(adj.block()));
                }
                if ((flags & KingsTombLayout.FLAG_CONNECT_E) != 0) {
                    PlacedVoxel adj = local.get(new VoxelKey(k.x + 1, k.y, k.z));
                    supported |= (adj != null && isSolidFloor(adj.block()));
                }
                assertTrue(supported, "VINE has no solid adjacent backing block at " + k + " flags=" + flags);
            }
        }

        // Verify architectural richness actually emitted (non-zero counts)
        assertTrue(stairCount >= 500, "Rework v2 must emit rich stair geometry, got " + stairCount);
        assertTrue(dripstoneCount >= 10, "Cavern dome/treasury must emit stalactites, got " + dripstoneCount);
        assertTrue(candleCount >= 4, "Gold mountain must emit lit candles, got " + candleCount);
        assertTrue(vineCount >= 20, "Organic cliff canyon must emit hanging vines, got " + vineCount);
        assertTrue(hangingRootsCount >= 4, "B1 Root Crossroads must emit hanging roots, got " + hangingRootsCount);

        // Verify Spiegel Boss Rotunda combat arena (r <= 20.0, y in 1..22) is 100% obstacle-free!
        for (int x = -20; x <= 20; x++) {
            for (int z = -20; z <= 20; z++) {
                if (Math.hypot(x, z) > 20.0d) {
                    continue;
                }
                for (int y = KingsTombLayout.B3_FLOOR_Y + 1; y <= KingsTombLayout.B3_FLOOR_Y + 22; y++) {
                    if (x == 0 && y == 1 && z == 0) {
                        assertEquals(TombBlock.PEDESTAL, local.get(new VoxelKey(0, 1, 0)).block(),
                                "Spiegel pedestal must sit at (0, 1, 0)");
                        continue;
                    }
                    PlacedVoxel pv = local.get(new VoxelKey(x, y, z));
                    assertTrue(pv != null && pv.block() == TombBlock.AIR,
                            "Rotunda combat arena obstructed at (" + x + "," + y + "," + z + "): " + pv);
                }
            }
        }
    }

    private static int[] toW(int pf, int lx, int ly, int lz) {
        int[] xz = KingsTombLayout.toWorldOffsetXZ(pf, lx, lz);
        return new int[]{xz[0], ly, xz[1]};
    }

    @UnitTest
    public void testVaultGate63BlocksAndWardedTreasuryShell() {
        List<KingsTombLayout.LocalPos> gate = KingsTombLayout.getVaultGateBlocks();
        assertEquals(63, gate.size(), "7W x 9H Vault Gate must contain exactly 63 blocks");
        Set<String> uniqueGate = new HashSet<>();
        for (KingsTombLayout.LocalPos p : gate) {
            uniqueGate.add(p.x() + "," + p.y() + "," + p.z());
            assertFalse(KingsTombLayout.isTreasuryWardedShell(p.x(), p.y(), p.z()),
                    "Vault Gate opening must NOT be sealed over by Warded Stone at " + p);
            assertFalse(KingsTombLayout.isInsideTreasuryInterior(p.x(), p.y(), p.z()),
                    "Vault Gate must NOT count as interior Treasury space at " + p);
        }
        assertEquals(63, uniqueGate.size(), "All 63 Vault Gate coordinates must be unique");

        int xMin = -KingsTombLayout.TREASURY_HALF_W;
        int xMax = KingsTombLayout.TREASURY_HALF_W;
        int zMin = KingsTombLayout.TREASURY_Z_MIN;
        int zMax = KingsTombLayout.TREASURY_Z_MAX;

        for (int x = xMin; x <= xMax; x++) {
            int ceilY = KingsTombLayout.treasuryCeilingY(x);
            for (int z = zMin; z <= zMax; z++) {
                assertTrue(KingsTombLayout.isTreasuryWardedShell(x, KingsTombLayout.B3_FLOOR_Y, z),
                        "Floor must be warded at " + x + "," + z);
                assertTrue(KingsTombLayout.isTreasuryWardedShell(x, ceilY, z),
                        "Ceiling must be warded at " + x + "," + ceilY + "," + z);
                assertFalse(KingsTombLayout.isInsideTreasuryInterior(x, ceilY, z),
                        "Exterior roof must NOT count as interior Treasury");
            }
        }
        for (int y = KingsTombLayout.B3_FLOOR_Y; y <= KingsTombLayout.treasuryCeilingY(xMin); y++) {
            for (int z = zMin; z <= zMax; z++) {
                assertTrue(KingsTombLayout.isTreasuryWardedShell(xMin, y, z), "West wall warded");
                assertTrue(KingsTombLayout.isTreasuryWardedShell(xMax, y, z), "East wall warded");
            }
        }
        for (int x = xMin; x <= xMax; x++) {
            for (int y = KingsTombLayout.B3_FLOOR_Y; y <= KingsTombLayout.treasuryCeilingY(x); y++) {
                assertTrue(KingsTombLayout.isTreasuryWardedShell(x, y, zMax), "North back wall warded");
            }
        }
        assertTrue(KingsTombLayout.isInsideTreasuryInterior(0, 2, 46), "Royal chest altar must be inside Treasury");
        assertTrue(KingsTombLayout.isInsideTreasuryInterior(-10, 2, 36), "Wing chest must be inside Treasury");
    }

    @UnitTest
    public void testCompassDistanceStarAndTooltipBand() {
        assertEquals("N", KingsTombLayout.compassDirection(0, -100), "North bearing");
        assertEquals("NE", KingsTombLayout.compassDirection(100, -100), "North-East bearing");
        assertEquals("E", KingsTombLayout.compassDirection(100, 0), "East bearing");
        assertEquals("SE", KingsTombLayout.compassDirection(100, 100), "South-East bearing");
        assertEquals("S", KingsTombLayout.compassDirection(0, 100), "South bearing");
        assertEquals("SW", KingsTombLayout.compassDirection(-100, 100), "South-West bearing");
        assertEquals("W", KingsTombLayout.compassDirection(-100, 0), "West bearing");
        assertEquals("NW", KingsTombLayout.compassDirection(-100, -100), "North-West bearing");
        assertEquals("HERE", KingsTombLayout.compassDirection(0, 0), "Origin bearing");
        assertEquals(1600, KingsTombLayout.horizontalDistance(0, 0, 1600, 0), "Distance calculation");

        assertTrue(KingsTombLayout.isInsideRotundaStar(0, 0), "Center medallion is inside 12-point star");
        assertFalse(KingsTombLayout.isInsideRotundaStar(4, 2), "Inner cream ring separates center medallion from rays");
        assertTrue(KingsTombLayout.isInsideRotundaStar(19, 0), "Cardinal tip (0 deg) is inside 12-point star");
        assertTrue(KingsTombLayout.isInsideRotundaStar(0, 19), "Cardinal tip (90 deg) is inside 12-point star");
        assertTrue(KingsTombLayout.isInsideRotundaStar(14, 8), "30-deg secondary tip is inside 12-point star");
        assertFalse(KingsTombLayout.isInsideRotundaStar(14, 4), "15-deg trough between rays is cream field");
        assertFalse(KingsTombLayout.isInsideRotundaStar(25, 25), "Outer corner is outside star");

        assertEquals(4, SpellMath.resolveTooltipThemeBand("zoltraak_cinematic", "zoltraak_cinematic", "kings_tomb_locator", false, null), "Locator tooltip SPIEGEL band");
        assertEquals(4, SpellMath.resolveTooltipThemeBand("zoltraak_cinematic", "zoltraak_cinematic", "kings_vault_door", false, null), "Vault door tooltip SPIEGEL band");
        assertEquals(4, SpellMath.resolveTooltipThemeBand("zoltraak_cinematic", "zoltraak_cinematic", "tomb_warded_stone", false, null), "Warded stone tooltip SPIEGEL band");
    }

    @UnitTest
    public void testKingsVaultUnlockEventExists() {
        assertTrue(KingsVaultUnlockEvent.class.getName().endsWith("KingsVaultUnlockEvent"), "Event class present");
    }

    @UnitTest
    public void testRingCandidatesLandSeekingAndBackwardsCompat() {
        int min = KingsTombLayout.DEFAULT_MIN_SPAWN_DISTANCE;
        int max = KingsTombLayout.DEFAULT_MAX_SPAWN_DISTANCE;
        int salt = KingsTombLayout.DEFAULT_PLACEMENT_SALT;

        // Every seed produces 25 candidates strictly within [min, max], and index 0 == computeUniqueTombChunk!
        for (long seed = -50L; seed <= 50L; seed++) {
            KingsTombLayout.ChunkCoord legacy = KingsTombLayout.computeUniqueTombChunk(seed, min, max, salt);
            List<KingsTombLayout.ChunkCoord> cands = KingsTombLayout.computeRingCandidates(
                    seed, min, max, salt, KingsTombLayout.RING_CANDIDATE_COUNT);
            assertEquals(KingsTombLayout.RING_CANDIDATE_COUNT, cands.size(), "Expected 25 ring candidates");
            assertEquals(legacy, cands.get(0), "Candidate 0 must match computeUniqueTombChunk verbatim for seed=" + seed);
            for (int i = 0; i < cands.size(); i++) {
                double d = Math.hypot(cands.get(i).chunkX() * 16 + 8, cands.get(i).chunkZ() * 16 + 8);
                assertTrue(d >= min && d <= max,
                        "Candidate " + i + " out of [1500, 1700] for seed=" + seed + ": " + d);
            }
        }

        // Verify Vanilla peaksAndValleys transfer curve & climate scoring hierarchy
        assertNear(-1.0f, KingsTombLayout.peaksAndValleys(0.0f), 1.0e-4f, "weirdness=0 is river valley pv=-1");
        assertNear(1.0f, KingsTombLayout.peaksAndValleys(0.6666667f), 1.0e-4f, "weirdness=2/3 is peak pv=+1");
        double inlandPlains = KingsTombLayout.scoreClimatePoint(0.20f, 0.25f, 0.33f);
        double riverValley = KingsTombLayout.scoreClimatePoint(0.20f, 0.25f, 0.0f);
        double coast = KingsTombLayout.scoreClimatePoint(-0.15f, 0.20f, 0.33f);
        double ocean = KingsTombLayout.scoreClimatePoint(-0.35f, 0.20f, 0.33f);
        double deepOcean = KingsTombLayout.scoreClimatePoint(-0.65f, 0.20f, 0.33f);
        double superflat = KingsTombLayout.scoreClimatePoint(0.0f, 0.0f, 0.0f);
        assertTrue(inlandPlains >= KingsTombLayout.TOP_TIER_CLIMATE_SCORE, "Inland plains must be top tier");
        assertTrue(superflat >= KingsTombLayout.TOP_TIER_CLIMATE_SCORE, "Superflat empty climate preserves candidate 0");
        assertTrue(inlandPlains > riverValley && riverValley > coast && coast > ocean && ocean > deepOcean,
                "Climate suitability must strictly prefer inland > river > coast > ocean > deep ocean");

        // Backwards compatibility: dry inland C[0] with no conflict wins immediately even if C[3] scores higher
        double[] scoresKeep0 = {42.0, 58.0, 59.0, 55.0};
        boolean[] noConflict = {false, false, false, false};
        assertEquals(0, KingsTombLayout.selectBestCandidateIndex(scoresKeep0, noConflict, KingsTombLayout.TOP_TIER_CLIMATE_SCORE),
                "Dry-land C[0] with 0 structure conflicts must win immediately for existing-world stability");

        // Ocean C[0] shifts cleanly to first top dry-inland candidate without structure conflict
        double[] scoresOcean0 = {-150.0, 52.0, 55.0, -100.0};
        boolean[] conflict1 = {false, true, false, false};
        assertEquals(2, KingsTombLayout.selectBestCandidateIndex(scoresOcean0, conflict1, KingsTombLayout.TOP_TIER_CLIMATE_SCORE),
                "Ocean C[0] and conflicted C[1] must yield to clean inland C[2]");

        // Dry inland C[0] that collides with a Stronghold/Village shifts to clean C[1]
        double[] scoresConflict0 = {55.0, 50.0, -110.0};
        boolean[] conflict0 = {true, false, false};
        assertEquals(1, KingsTombLayout.selectBestCandidateIndex(scoresConflict0, conflict0, KingsTombLayout.TOP_TIER_CLIMATE_SCORE),
                "Conflicted C[0] must yield to clean inland C[1]");
    }

    @UnitTest
    public void testDownhillFacingSelectionAndFivePointSurfaceAnchor() {
        // Steep Tectonic/Terralith slope rising toward +X (so WEST facing has Front Ravine downhill and Back Ridge uphill!)
        // Heights order: [frontRavine(0,-70), terrace(0,-56), west(-22,-52), east(22,-52), backRidge(0,-38)]
        int[][] slopeRisingNorth = {
                {110, 100, 95, 95, 85},  // facing 0 (SOUTH): front is UPHILL (bad!)
                {95, 95, 105, 85, 95},   // facing 1 (WEST): heavy cross-tilt
                {84, 90, 91, 92, 102},   // facing 2 (NORTH): front is DOWNHILL (84), back is UPHILL (102), minimal cross-tilt!
                {95, 95, 85, 105, 95}    // facing 3 (EAST): heavy cross-tilt
        };
        KingsTombLayout.CanyonPlacement pick = KingsTombLayout.chooseBestFacingAndSurfaceY(
                slopeRisingNorth, KingsTombLayout.DIR_SOUTH, 63, -64, 384);
        assertEquals(KingsTombLayout.DIR_NORTH, pick.facing2D(),
                "Canyon must auto-orient so Front Ravine faces downhill and Facade embeds into hillside");
        assertTrue(pick.surfaceY() >= 86 && pick.surfaceY() <= 94,
                "5-point trimmed surfaceY should anchor near terrace/ravine level (86..94), got " + pick.surfaceY());

        // Flat plains preserves fallback facing variety
        int[][] flatPlains = {
                {70, 70, 70, 70, 70},
                {70, 70, 70, 70, 70},
                {70, 70, 70, 70, 70},
                {70, 70, 70, 70, 70}
        };
        for (int fb = 0; fb < 4; fb++) {
            KingsTombLayout.CanyonPlacement flatPick = KingsTombLayout.chooseBestFacingAndSurfaceY(
                    flatPlains, fb, 63, -64, 320);
            assertEquals(fb, flatPick.facing2D(), "Flat plains must preserve fallback facing " + fb);
            assertEquals(70, flatPick.surfaceY(), "Flat plains surfaceY must match ground y=70");
        }

        // Extreme Tectonic mountain peak (y=370) clamps safely below maxBuildY - 36 (384 - 36 = 348)
        int[][] extremePeak = {
                {365, 370, 368, 369, 375},
                {365, 370, 368, 369, 375},
                {365, 370, 368, 369, 375},
                {365, 370, 368, 369, 375}
        };
        KingsTombLayout.CanyonPlacement highPick = KingsTombLayout.chooseBestFacingAndSurfaceY(
                extremePeak, 0, 63, -64, 384);
        assertEquals(348, highPick.surfaceY(), "Extreme mountain height must clamp to maxBuildY - 36");
    }
}
