// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.worldgen;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorPartBlock;
import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalBlock;
import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalHelper;
import com.frierenflight.zoltraakcinematic.block.entity.KingsVaultDoorBlockEntity;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SpeleothemBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Programmatic, chunk-culled {@link StructurePiece} generating the Colossal 1-Per-World
 * <b>Ruins of the King's Tomb</b> (Rework v2, MC 26.4) by delegating exact block coordinates and
 * orientation/shape metadata to pure-Java {@link KingsTombLayout#buildTombVoxels}.
 */
public class KingsTombStructurePiece extends StructurePiece {

    public static final Identifier LOOT_ANTECHAMBER =
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "chests/kings_tomb_antechamber");
    public static final Identifier LOOT_TREASURY =
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "chests/kings_tomb_treasury");

    private final BlockPos origin;
    private final Direction facing;
    private final int surfaceY;
    private final long mazeSeed;

    public KingsTombStructurePiece(BlockPos origin, Direction facing, int surfaceY, long mazeSeed) {
        super(ModCinematicWorldgen.KINGS_TOMB_PIECE.get(), 0,
                createWorldBounds(origin, facing, surfaceY));
        this.origin = origin.immutable();
        this.facing = facing.getAxis().isHorizontal() ? facing : Direction.SOUTH;
        this.surfaceY = surfaceY;
        this.mazeSeed = mazeSeed;
        this.setOrientation(this.facing);
    }

    public KingsTombStructurePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModCinematicWorldgen.KINGS_TOMB_PIECE.get(), tag);
        this.origin = BlockPos.of(tag.getLongOr("Origin", 0L));
        int dirIdx = tag.getIntOr("Facing", 0);
        Direction d = Direction.from2DDataValue(Math.abs(dirIdx) & 3);
        this.facing = d.getAxis().isHorizontal() ? d : Direction.SOUTH;
        this.surfaceY = tag.getIntOr("SurfaceY", 64);
        this.mazeSeed = tag.getLongOr("MazeSeed", 0L);
        this.setOrientation(this.facing);
    }

    private static BoundingBox createWorldBounds(BlockPos origin, Direction facing, int surfaceY) {
        int r = KingsTombLayout.MAX_HORIZONTAL_RADIUS;
        int minY = origin.getY() - 2;
        int maxY = Math.max(origin.getY() + KingsTombLayout.SURFACE_BASE_Y + 34, surfaceY + 34);
        return new BoundingBox(origin.getX() - r, minY, origin.getZ() - r, origin.getX() + r, maxY, origin.getZ() + r);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Origin", this.origin.asLong());
        tag.putInt("Facing", this.facing.get2DDataValue());
        tag.putInt("SurfaceY", this.surfaceY);
        tag.putLong("MazeSeed", this.mazeSeed);
    }

    private BlockPos toWorld(int lx, int ly, int lz) {
        int[] off = KingsTombLayout.toWorldOffsetXZ(this.facing.get2DDataValue(), lx, lz);
        return new BlockPos(this.origin.getX() + off[0], this.origin.getY() + ly, this.origin.getZ() + off[1]);
    }

    private Direction rotateDir(Direction localDir) {
        return Direction.from2DDataValue(
                KingsTombLayout.rotateHorizontalDir2D(this.facing.get2DDataValue(), localDir.get2DDataValue()));
    }

    private Direction rotateDir2D(int localDir2D) {
        return Direction.from2DDataValue(
                KingsTombLayout.rotateHorizontalDir2D(this.facing.get2DDataValue(), localDir2D));
    }

    private BlockState buildStairState(Block stairBlock, int localDir2D, int shapeFlags) {
        Half half = (shapeFlags & KingsTombLayout.FLAG_HALF_TOP) != 0 ? Half.TOP : Half.BOTTOM;
        return stairBlock.defaultBlockState()
                .setValue(StairBlock.FACING, rotateDir2D(localDir2D))
                .setValue(StairBlock.HALF, half);
    }

    private BlockState buildSlabState(Block slabBlock, int shapeFlags) {
        SlabType type = (shapeFlags & KingsTombLayout.FLAG_SLAB_DOUBLE) != 0
                ? SlabType.DOUBLE
                : ((shapeFlags & KingsTombLayout.FLAG_HALF_TOP) != 0 ? SlabType.TOP : SlabType.BOTTOM);
        return slabBlock.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private BlockState buildWallState(Block wallBlock, int pieceFacing2D, int shapeFlags) {
        int rotMask = KingsTombLayout.rotateConnectMask(pieceFacing2D, shapeFlags);
        WallSide sideVal = (shapeFlags & KingsTombLayout.FLAG_WALL_TALL) != 0 ? WallSide.TALL : WallSide.LOW;
        boolean hasConn = (rotMask & KingsTombLayout.FLAG_CONNECT_MASK) != 0;
        boolean up = !hasConn || (shapeFlags & KingsTombLayout.FLAG_WALL_UP) != 0;
        return wallBlock.defaultBlockState()
                .setValue(WallBlock.UP, up)
                .setValue(WallBlock.SOUTH, (rotMask & KingsTombLayout.FLAG_CONNECT_S) != 0 ? sideVal : WallSide.NONE)
                .setValue(WallBlock.WEST, (rotMask & KingsTombLayout.FLAG_CONNECT_W) != 0 ? sideVal : WallSide.NONE)
                .setValue(WallBlock.NORTH, (rotMask & KingsTombLayout.FLAG_CONNECT_N) != 0 ? sideVal : WallSide.NONE)
                .setValue(WallBlock.EAST, (rotMask & KingsTombLayout.FLAG_CONNECT_E) != 0 ? sideVal : WallSide.NONE);
    }

    private BlockState buildIronBarsState(int pieceFacing2D, int shapeFlags) {
        int rotMask = KingsTombLayout.rotateConnectMask(pieceFacing2D, shapeFlags);
        return Blocks.IRON_BARS.defaultBlockState()
                .setValue(CrossCollisionBlock.SOUTH, (rotMask & KingsTombLayout.FLAG_CONNECT_S) != 0)
                .setValue(CrossCollisionBlock.WEST, (rotMask & KingsTombLayout.FLAG_CONNECT_W) != 0)
                .setValue(CrossCollisionBlock.NORTH, (rotMask & KingsTombLayout.FLAG_CONNECT_N) != 0)
                .setValue(CrossCollisionBlock.EAST, (rotMask & KingsTombLayout.FLAG_CONNECT_E) != 0);
    }

    private static BlockState buildDripstoneState(int shapeFlags) {
        Direction tipDir = (shapeFlags & KingsTombLayout.FLAG_DRIP_UP) != 0 ? Direction.UP : Direction.DOWN;
        SpeleothemThickness thick = switch (shapeFlags & KingsTombLayout.FLAG_DRIP_MASK) {
            case KingsTombLayout.FLAG_DRIP_FRUSTUM -> SpeleothemThickness.FRUSTUM;
            case KingsTombLayout.FLAG_DRIP_MIDDLE -> SpeleothemThickness.MIDDLE;
            case KingsTombLayout.FLAG_DRIP_BASE -> SpeleothemThickness.BASE;
            default -> SpeleothemThickness.TIP;
        };
        return Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(SpeleothemBlock.TIP_DIRECTION, tipDir)
                .setValue(SpeleothemBlock.THICKNESS, thick);
    }

    private static BlockState buildCandleState(Block candleBlock, int shapeFlags) {
        int raw = (shapeFlags & KingsTombLayout.FLAG_CANDLES_MASK) >>> KingsTombLayout.FLAG_CANDLES_SHIFT;
        int count = (raw >= 1 && raw <= 4) ? raw : 2;
        boolean lit = (shapeFlags & KingsTombLayout.FLAG_CANDLE_LIT) != 0;
        return candleBlock.defaultBlockState()
                .setValue(CandleBlock.CANDLES, count)
                .setValue(CandleBlock.LIT, lit);
    }

    private BlockState buildVineState(int pieceFacing2D, int shapeFlags) {
        int rotMask = KingsTombLayout.rotateConnectMask(pieceFacing2D, shapeFlags);
        return Blocks.VINE.defaultBlockState()
                .setValue(VineBlock.SOUTH, (rotMask & KingsTombLayout.FLAG_CONNECT_S) != 0)
                .setValue(VineBlock.WEST, (rotMask & KingsTombLayout.FLAG_CONNECT_W) != 0)
                .setValue(VineBlock.NORTH, (rotMask & KingsTombLayout.FLAG_CONNECT_N) != 0)
                .setValue(VineBlock.EAST, (rotMask & KingsTombLayout.FLAG_CONNECT_E) != 0)
                .setValue(VineBlock.UP, (shapeFlags & KingsTombLayout.FLAG_FACE_UP) != 0);
    }

    private BlockState buildGlowLichenState(int pieceFacing2D, int shapeFlags) {
        int rotMask = KingsTombLayout.rotateConnectMask(pieceFacing2D, shapeFlags);
        BlockState st = Blocks.GLOW_LICHEN.defaultBlockState();
        if ((rotMask & KingsTombLayout.FLAG_CONNECT_S) != 0) st = st.setValue(MultifaceBlock.getFaceProperty(Direction.SOUTH), true);
        if ((rotMask & KingsTombLayout.FLAG_CONNECT_W) != 0) st = st.setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true);
        if ((rotMask & KingsTombLayout.FLAG_CONNECT_N) != 0) st = st.setValue(MultifaceBlock.getFaceProperty(Direction.NORTH), true);
        if ((rotMask & KingsTombLayout.FLAG_CONNECT_E) != 0) st = st.setValue(MultifaceBlock.getFaceProperty(Direction.EAST), true);
        if ((shapeFlags & KingsTombLayout.FLAG_FACE_UP) != 0) st = st.setValue(MultifaceBlock.getFaceProperty(Direction.UP), true);
        if ((shapeFlags & KingsTombLayout.FLAG_FACE_DOWN) != 0) st = st.setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true);
        return st;
    }

    private void putLootChest(WorldGenLevel level, BlockPos wp, RandomSource random,
                              Identifier lootTable, Direction localFacing, boolean trapped) {
        Direction worldFacing = rotateDir(localFacing);
        BlockState base = (trapped ? Blocks.TRAPPED_CHEST : Blocks.CHEST).defaultBlockState()
                .setValue(ChestBlock.FACING, worldFacing);
        level.setBlock(wp, base, 2);
        Services.PLATFORM.setContainerLootTable(level, random, wp, lootTable);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        final int pieceFacing2D = this.facing.get2DDataValue();
        final KingsTombLayout.LocalBounds localBounds = KingsTombLayout.toLocalBoundsXZ(
                pieceFacing2D,
                chunkBox.minX() - this.origin.getX(),
                chunkBox.maxX() - this.origin.getX(),
                chunkBox.minZ() - this.origin.getZ(),
                chunkBox.maxZ() - this.origin.getZ()
        );

        final BlockState AIR = Blocks.AIR.defaultBlockState();
        final BlockState WATER = Blocks.WATER.defaultBlockState();
        final BlockState MARBLE = Blocks.CALCITE.defaultBlockState();
        final BlockState MARBLE_SMOOTH = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        final BlockState MARBLE_BRICK = Blocks.QUARTZ_BRICKS.defaultBlockState();
        final BlockState MARBLE_DARK = Blocks.POLISHED_ANDESITE.defaultBlockState();
        final BlockState SLATE_MURAL = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        final BlockState DEEPSLATE = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        final BlockState DEEPSLATE_TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
        final BlockState CRACKED_DEEPSLATE_BRICKS = Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
        final BlockState POLISHED_BLACKSTONE_BRICKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        final BlockState ABYSS = Blocks.BLACKSTONE.defaultBlockState();
        final BlockState STAR_INLAY = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
        final BlockState CLIFF = Blocks.STONE_BRICKS.defaultBlockState();
        final BlockState MOSSY = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
        final BlockState MOSS_TOP = Blocks.MOSS_BLOCK.defaultBlockState();
        final BlockState CHAIN = Blocks.IRON_CHAIN.defaultBlockState();
        final BlockState WALL_COBBLED_DEEPSLATE = Blocks.COBBLED_DEEPSLATE_WALL.defaultBlockState();
        final BlockState LANTERN_FLOOR = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
        final BlockState LANTERN_HANG = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        final BlockState SOUL_LANTERN_FLOOR = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
        final BlockState SOUL_LANTERN_HANG = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        final BlockState WARDED = ModCinematicBlocks.TOMB_WARDED_STONE.get().defaultBlockState();
        final BlockState PEDESTAL = ModCinematicBlocks.SPIEGEL_PEDESTAL.get().defaultBlockState()
                .setValue(SpiegelPedestalBlock.STATE, SpiegelPedestalHelper.STATE_SEALED);
        final BlockState SANDSTONE = Blocks.SANDSTONE.defaultBlockState();
        final BlockState SMOOTH_SANDSTONE = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        final BlockState CUT_SANDSTONE = Blocks.CUT_SANDSTONE.defaultBlockState();
        final BlockState CHISELED_SANDSTONE = Blocks.CHISELED_SANDSTONE.defaultBlockState();
        final BlockState END_STONE_BRICKS = Blocks.END_STONE_BRICKS.defaultBlockState();
        final BlockState CRACKED_STONE_BRICKS = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        final BlockState CHISELED_STONE_BRICKS = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        final BlockState MOSSY_COBBLESTONE = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
        final BlockState TUFF = Blocks.TUFF.defaultBlockState();
        final BlockState DRIPSTONE = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
        // Waxed so sage-green cornice never randomly oxidizes into bright cyan
        final BlockState WEATHERED_COPPER = Blocks.CUT_COPPER.waxed().weathered().defaultBlockState();
        final Block WAXED_WEATHERED_COPPER_STAIRS_BLOCK = Blocks.CUT_COPPER_STAIRS.waxed().weathered();
        final Block WAXED_WEATHERED_COPPER_SLAB_BLOCK = Blocks.CUT_COPPER_SLAB.waxed().weathered();
        final BlockState PACKED_MUD = Blocks.PACKED_MUD.defaultBlockState();
        final BlockState MUD_BRICKS = Blocks.MUD_BRICKS.defaultBlockState();
        final BlockState TERRACOTTA = Blocks.TERRACOTTA.defaultBlockState();
        final BlockState RED_TERRACOTTA = Blocks.DYED_TERRACOTTA.red().defaultBlockState();
        final BlockState PURPLE_TERRACOTTA = Blocks.DYED_TERRACOTTA.purple().defaultBlockState();
        final BlockState LIGHT_GRAY_TERRACOTTA = Blocks.DYED_TERRACOTTA.lightGray().defaultBlockState();
        final BlockState MOSS_CARPET = Blocks.MOSS_CARPET.defaultBlockState();
        final BlockState AZALEA_LEAVES = Blocks.AZALEA_LEAVES.defaultBlockState()
                .setValue(LeavesBlock.PERSISTENT, true);
        final BlockState FLOWERING_AZALEA_LEAVES = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()
                .setValue(LeavesBlock.PERSISTENT, true);
        final BlockState RAW_GOLD = Blocks.RAW_GOLD_BLOCK.defaultBlockState();
        final BlockState GILDED_BLACKSTONE = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        final BlockState GOLD_COIN_PILE = Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState();
        final BlockState DEEPSLATE_RAW = Blocks.DEEPSLATE.defaultBlockState();
        final BlockState HANGING_ROOTS = Blocks.HANGING_ROOTS.defaultBlockState();
        final Block YELLOW_CANDLE_BLOCK = Blocks.DYED_CANDLE.yellow();
        final Block ORANGE_CANDLE_BLOCK = Blocks.DYED_CANDLE.orange();

        final Direction gateFacing = rotateDir(Direction.NORTH); // Faces inward toward the Rotunda (-Z local)
        final BlockState doorCtrlState = ModCinematicBlocks.KINGS_VAULT_DOOR.get().defaultBlockState()
                .setValue(KingsVaultDoorBlock.FACING, gateFacing)
                .setValue(KingsVaultDoorBlock.OPEN, false);
        final BlockState doorPartState = ModCinematicBlocks.KINGS_VAULT_DOOR_PART.get().defaultBlockState()
                .setValue(KingsVaultDoorPartBlock.FACING, gateFacing)
                .setValue(KingsVaultDoorPartBlock.OPEN, false);
        final BlockState ladderNegX = Blocks.LADDER.defaultBlockState()
                .setValue(LadderBlock.FACING, rotateDir(Direction.WEST));
        final BlockState ladderPosX = Blocks.LADDER.defaultBlockState()
                .setValue(LadderBlock.FACING, rotateDir(Direction.EAST));
        final BlockState thresholdStair = Blocks.SANDSTONE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, rotateDir(Direction.SOUTH)); // Low edge faces gate (-Z local)

        // Solid organic cliff foundation skirt (chunk-culled, zero checkerboard holes, run BEFORE
        // buildTombVoxels so carved stairwells and subterranean halls are never overwritten)
        if (localBounds.intersects(-KingsTombLayout.SURFACE_HALF_W, KingsTombLayout.SURFACE_Z_MIN,
                KingsTombLayout.SURFACE_HALF_W, KingsTombLayout.SURFACE_Z_MAX)) {
            int sy = KingsTombLayout.SURFACE_BASE_Y;
            int sxMin = Math.max(-KingsTombLayout.SURFACE_HALF_W, localBounds.minX());
            int sxMax = Math.min(KingsTombLayout.SURFACE_HALF_W, localBounds.maxX());
            int szMin = Math.max(KingsTombLayout.SURFACE_Z_MIN, localBounds.minZ());
            int szMax = Math.min(KingsTombLayout.SURFACE_Z_MAX, localBounds.maxZ());
            int worldMinY = level.getMinY() + 1;
            int b1CeilingWorldY = this.origin.getY() + KingsTombLayout.B1_FLOOR_Y + KingsTombLayout.B1_HEIGHT + 1;
            int baseY = this.origin.getY() + sy - 3;

            for (int x = sxMin; x <= sxMax; x++) {
                for (int z = szMin; z <= szMax; z++) {
                    if (KingsTombLayout.surfaceCanyonTopY(x, z) < 0) {
                        continue; // Outside organic amphitheater envelope
                    }
                    BlockPos topProbe = toWorld(x, sy - 3, z);
                    if (!chunkBox.isInside(topProbe)) {
                        continue;
                    }
                    boolean insideB1 = (Math.abs(x) <= KingsTombLayout.B1_HALF_SIZE
                            && z >= -KingsTombLayout.B1_HALF_SIZE && z <= KingsTombLayout.B1_HALF_SIZE);
                    int floorStop = insideB1 ? b1CeilingWorldY : Math.max(worldMinY, baseY - 36);
                    for (int wy = baseY; wy >= floorStop; wy--) {
                        BlockPos wp = new BlockPos(topProbe.getX(), wy, topProbe.getZ());
                        BlockState existing = level.getBlockState(wp);
                        if (!existing.isAir() && existing.getFluidState().isEmpty() && !existing.getCollisionShape(level, wp).isEmpty()) {
                            break;
                        }
                        int sh = Math.abs(x * 5 + wy * 3 + z * 7) % 6;
                        BlockState skirtMat = (sh == 0) ? MOSSY : (sh <= 2 ? DRIPSTONE : (sh == 3 ? TUFF : CLIFF));
                        level.setBlock(wp, skirtMat, 2);
                    }
                }
            }
        }

        KingsTombLayout.buildTombVoxels(this.mazeSeed, localBounds, new KingsTombLayout.TombBlockSink() {
            @Override
            public void put(int lx, int ly, int lz, KingsTombLayout.TombBlock block) {
                putOriented(lx, ly, lz, block, KingsTombLayout.DIR_SOUTH, 0);
            }

            @Override
            public void putOriented(int lx, int ly, int lz, KingsTombLayout.TombBlock block, int localDir2D, int shapeFlags) {
                BlockPos wp = toWorld(lx, ly, lz);
                if (!chunkBox.isInside(wp)) {
                    return;
                }
                switch (block) {
                    case AIR -> level.setBlock(wp, AIR, 2);
                    case WATER -> level.setBlock(wp, WATER, 2);
                    case MARBLE -> level.setBlock(wp, MARBLE, 2);
                    case MARBLE_SMOOTH -> level.setBlock(wp, MARBLE_SMOOTH, 2);
                    case MARBLE_BRICK -> level.setBlock(wp, MARBLE_BRICK, 2);
                    case MARBLE_DARK -> level.setBlock(wp, MARBLE_DARK, 2);
                    case SLATE_MURAL -> level.setBlock(wp, SLATE_MURAL, 2);
                    case DEEPSLATE -> level.setBlock(wp, DEEPSLATE, 2);
                    case DEEPSLATE_TILES -> level.setBlock(wp, DEEPSLATE_TILES, 2);
                    case CRACKED_DEEPSLATE_BRICKS -> level.setBlock(wp, CRACKED_DEEPSLATE_BRICKS, 2);
                    case POLISHED_BLACKSTONE_BRICKS -> level.setBlock(wp, POLISHED_BLACKSTONE_BRICKS, 2);
                    case ABYSS -> level.setBlock(wp, ABYSS, 2);
                    case STAR_INLAY, CHISELED_DEEPSLATE -> level.setBlock(wp, STAR_INLAY, 2);
                    case GOLD -> level.setBlock(wp, GOLD, 2);
                    case CLIFF -> level.setBlock(wp, CLIFF, 2);
                    case MOSSY -> level.setBlock(wp, MOSSY, 2);
                    case GRASS -> level.setBlock(wp, GRASS, 2);
                    case MOSS_TOP -> level.setBlock(wp, MOSS_TOP, 2);
                    case WARDED -> level.setBlock(wp, WARDED, 2);
                    case CHAIN -> level.setBlock(wp, CHAIN, 2);
                    case COBBLED_DEEPSLATE_WALL -> level.setBlock(wp, WALL_COBBLED_DEEPSLATE, 2);
                    case LANTERN_FLOOR -> level.setBlock(wp, LANTERN_FLOOR, 2);
                    case LANTERN_HANG -> level.setBlock(wp, LANTERN_HANG, 2);
                    case SOUL_LANTERN_FLOOR -> level.setBlock(wp, SOUL_LANTERN_FLOOR, 2);
                    case SOUL_LANTERN_HANG -> level.setBlock(wp, SOUL_LANTERN_HANG, 2);
                    case LADDER_NEG_X -> level.setBlock(wp, ladderNegX, 2);
                    case LADDER_POS_X -> level.setBlock(wp, ladderPosX, 2);
                    case TREASURY_THRESHOLD_STAIR -> level.setBlock(wp, thresholdStair, 2);
                    case CHEST_ANTECHAMBER -> putLootChest(level, wp, random, LOOT_ANTECHAMBER, Direction.NORTH, false);
                    case MIMIC_CHEST -> putLootChest(level, wp, random, LOOT_ANTECHAMBER, Direction.NORTH, true);
                    case CHEST_TREASURY -> putLootChest(level, wp, random, LOOT_TREASURY, Direction.NORTH, false);
                    case VAULT_CTRL -> level.setBlock(wp, doorCtrlState, 2);
                    case VAULT_PART -> level.setBlock(wp, doorPartState, 2);
                    case PEDESTAL -> level.setBlock(wp, PEDESTAL, 2);
                    case SANDSTONE -> level.setBlock(wp, SANDSTONE, 2);
                    case SMOOTH_SANDSTONE -> level.setBlock(wp, SMOOTH_SANDSTONE, 2);
                    case CUT_SANDSTONE -> level.setBlock(wp, CUT_SANDSTONE, 2);
                    case CHISELED_SANDSTONE -> level.setBlock(wp, CHISELED_SANDSTONE, 2);
                    case END_STONE_BRICKS -> level.setBlock(wp, END_STONE_BRICKS, 2);
                    case CRACKED_STONE_BRICKS -> level.setBlock(wp, CRACKED_STONE_BRICKS, 2);
                    case CHISELED_STONE_BRICKS -> level.setBlock(wp, CHISELED_STONE_BRICKS, 2);
                    case MOSSY_COBBLESTONE -> level.setBlock(wp, MOSSY_COBBLESTONE, 2);
                    case ANDESITE -> level.setBlock(wp, ANDESITE, 2);
                    case TUFF -> level.setBlock(wp, TUFF, 2);
                    case DRIPSTONE -> level.setBlock(wp, DRIPSTONE, 2);
                    case WEATHERED_COPPER -> level.setBlock(wp, WEATHERED_COPPER, 2);
                    case PACKED_MUD -> level.setBlock(wp, PACKED_MUD, 2);
                    case MUD_BRICKS -> level.setBlock(wp, MUD_BRICKS, 2);
                    case TERRACOTTA -> level.setBlock(wp, TERRACOTTA, 2);
                    case RED_TERRACOTTA -> level.setBlock(wp, RED_TERRACOTTA, 2);
                    case PURPLE_TERRACOTTA -> level.setBlock(wp, PURPLE_TERRACOTTA, 2);
                    case LIGHT_GRAY_TERRACOTTA -> level.setBlock(wp, LIGHT_GRAY_TERRACOTTA, 2);
                    case MOSS_CARPET -> level.setBlock(wp, MOSS_CARPET, 2);
                    case AZALEA_LEAVES -> level.setBlock(wp, AZALEA_LEAVES, 2);
                    case FLOWERING_AZALEA_LEAVES -> level.setBlock(wp, FLOWERING_AZALEA_LEAVES, 2);
                    case RAW_GOLD -> level.setBlock(wp, RAW_GOLD, 2);
                    case GILDED_BLACKSTONE -> level.setBlock(wp, GILDED_BLACKSTONE, 2);
                    case GOLD_COIN_PILE -> level.setBlock(wp, GOLD_COIN_PILE, 2);
                    case DEEPSLATE_RAW -> level.setBlock(wp, DEEPSLATE_RAW, 2);
                    case HANGING_ROOTS -> level.setBlock(wp, HANGING_ROOTS, 2);
                    // Oriented architectural kit
                    case SANDSTONE_STAIRS -> level.setBlock(wp, buildStairState(Blocks.SANDSTONE_STAIRS, localDir2D, shapeFlags), 2);
                    case SMOOTH_SANDSTONE_STAIRS -> level.setBlock(wp, buildStairState(Blocks.SMOOTH_SANDSTONE_STAIRS, localDir2D, shapeFlags), 2);
                    case STONE_BRICK_STAIRS -> level.setBlock(wp, buildStairState(Blocks.STONE_BRICK_STAIRS, localDir2D, shapeFlags), 2);
                    case MOSSY_STONE_BRICK_STAIRS -> level.setBlock(wp, buildStairState(Blocks.MOSSY_STONE_BRICK_STAIRS, localDir2D, shapeFlags), 2);
                    case DEEPSLATE_BRICK_STAIRS -> level.setBlock(wp, buildStairState(Blocks.DEEPSLATE_BRICK_STAIRS, localDir2D, shapeFlags), 2);
                    case POLISHED_DEEPSLATE_STAIRS -> level.setBlock(wp, buildStairState(Blocks.POLISHED_DEEPSLATE_STAIRS, localDir2D, shapeFlags), 2);
                    case MUD_BRICK_STAIRS -> level.setBlock(wp, buildStairState(Blocks.MUD_BRICK_STAIRS, localDir2D, shapeFlags), 2);
                    case WAXED_WEATHERED_COPPER_STAIRS -> level.setBlock(wp, buildStairState(WAXED_WEATHERED_COPPER_STAIRS_BLOCK, localDir2D, shapeFlags), 2);
                    case SANDSTONE_SLAB -> level.setBlock(wp, buildSlabState(Blocks.SANDSTONE_SLAB, shapeFlags), 2);
                    case SMOOTH_SANDSTONE_SLAB -> level.setBlock(wp, buildSlabState(Blocks.SMOOTH_SANDSTONE_SLAB, shapeFlags), 2);
                    case CUT_SANDSTONE_SLAB -> level.setBlock(wp, buildSlabState(Blocks.CUT_SANDSTONE_SLAB, shapeFlags), 2);
                    case STONE_BRICK_SLAB -> level.setBlock(wp, buildSlabState(Blocks.STONE_BRICK_SLAB, shapeFlags), 2);
                    case MOSSY_STONE_BRICK_SLAB -> level.setBlock(wp, buildSlabState(Blocks.MOSSY_STONE_BRICK_SLAB, shapeFlags), 2);
                    case DEEPSLATE_BRICK_SLAB -> level.setBlock(wp, buildSlabState(Blocks.DEEPSLATE_BRICK_SLAB, shapeFlags), 2);
                    case POLISHED_DEEPSLATE_SLAB -> level.setBlock(wp, buildSlabState(Blocks.POLISHED_DEEPSLATE_SLAB, shapeFlags), 2);
                    case MUD_BRICK_SLAB -> level.setBlock(wp, buildSlabState(Blocks.MUD_BRICK_SLAB, shapeFlags), 2);
                    case WAXED_WEATHERED_COPPER_SLAB -> level.setBlock(wp, buildSlabState(WAXED_WEATHERED_COPPER_SLAB_BLOCK, shapeFlags), 2);
                    case SANDSTONE_WALL -> level.setBlock(wp, buildWallState(Blocks.SANDSTONE_WALL, pieceFacing2D, shapeFlags), 2);
                    case STONE_BRICK_WALL -> level.setBlock(wp, buildWallState(Blocks.STONE_BRICK_WALL, pieceFacing2D, shapeFlags), 2);
                    case MOSSY_STONE_BRICK_WALL -> level.setBlock(wp, buildWallState(Blocks.MOSSY_STONE_BRICK_WALL, pieceFacing2D, shapeFlags), 2);
                    case DEEPSLATE_BRICK_WALL -> level.setBlock(wp, buildWallState(Blocks.DEEPSLATE_BRICK_WALL, pieceFacing2D, shapeFlags), 2);
                    case MUD_BRICK_WALL -> level.setBlock(wp, buildWallState(Blocks.MUD_BRICK_WALL, pieceFacing2D, shapeFlags), 2);
                    case IRON_BARS -> level.setBlock(wp, buildIronBarsState(pieceFacing2D, shapeFlags), 2);
                    case POINTED_DRIPSTONE -> level.setBlock(wp, buildDripstoneState(shapeFlags), 2);
                    case YELLOW_CANDLE -> level.setBlock(wp, buildCandleState(YELLOW_CANDLE_BLOCK, shapeFlags), 2);
                    case ORANGE_CANDLE -> level.setBlock(wp, buildCandleState(ORANGE_CANDLE_BLOCK, shapeFlags), 2);
                    case VINE -> level.setBlock(wp, buildVineState(pieceFacing2D, shapeFlags), 2);
                    case GLOW_LICHEN -> level.setBlock(wp, buildGlowLichenState(pieceFacing2D, shapeFlags), 2);
                }
            }
        });

        // Bind Vault Gate controller <-> Spiegel Pedestal when their chunk is being processed
        BlockPos doorControllerWorld = toWorld(
                KingsTombLayout.VAULT_CONTROLLER_LOCAL.x(),
                KingsTombLayout.VAULT_CONTROLLER_LOCAL.y(),
                KingsTombLayout.VAULT_CONTROLLER_LOCAL.z());
        BlockPos pedestalWorld = toWorld(
                KingsTombLayout.PEDESTAL_LOCAL.x(),
                KingsTombLayout.PEDESTAL_LOCAL.y(),
                KingsTombLayout.PEDESTAL_LOCAL.z());
        if (chunkBox.isInside(doorControllerWorld)) {
            BlockEntity doorBe = level.getBlockEntity(doorControllerWorld);
            if (doorBe instanceof KingsVaultDoorBlockEntity doorTile) {
                doorTile.bindToPedestal(pedestalWorld);
            }
        }
        if (chunkBox.isInside(pedestalWorld)) {
            BlockEntity pedBe = level.getBlockEntity(pedestalWorld);
            if (pedBe instanceof SpiegelPedestalBlockEntity pedTile) {
                pedTile.bindToDungeon(doorControllerWorld);
            }
        }
    }
}
