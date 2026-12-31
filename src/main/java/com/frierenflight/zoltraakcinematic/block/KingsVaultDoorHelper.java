// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.block;

import com.frierenflight.zoltraakcinematic.api.event.KingsVaultUnlockEvent;
import com.frierenflight.zoltraakcinematic.block.entity.KingsVaultDoorBlockEntity;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared loader-neutral helper managing the monumental 7W x 9H (63-block) King's Vault Gate:
 * multi-block coordinate expansion, loaded-door registry, {@link KingsVaultUnlockEvent} posting,
 * 2.5s unsealing animation, entity ejection on relock, and synchronized collision release.
 */
public final class KingsVaultDoorHelper {

    public static final int OPENING_DURATION_TICKS = 50; // 2.5s monumental bronze door slide

    public enum UnlockResult {
        STARTED,
        UNLOADED,
        ALREADY_OPEN,
        CANCELED
    }

    private static final Map<ResourceKey<Level>, Set<BlockPos>> LOADED_DOORS = new ConcurrentHashMap<>();

    private KingsVaultDoorHelper() {}

    public static void registerLoadedDoor(@Nullable Level level, @Nullable BlockPos pos) {
        if (!(level instanceof ServerLevel sl) || pos == null) {
            return;
        }
        LOADED_DOORS.computeIfAbsent(sl.dimension(), k -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
    }

    public static void unregisterLoadedDoor(@Nullable Level level, @Nullable BlockPos pos) {
        if (!(level instanceof ServerLevel sl) || pos == null) {
            return;
        }
        Set<BlockPos> set = LOADED_DOORS.get(sl.dimension());
        if (set != null) {
            set.remove(pos);
            if (set.isEmpty()) {
                LOADED_DOORS.remove(sl.dimension(), set);
            }
        }
    }

    public static void clearDimension(@Nullable ResourceKey<Level> dimension) {
        if (dimension != null) {
            LOADED_DOORS.remove(dimension);
        }
    }

    public static void clearAll() {
        LOADED_DOORS.clear();
    }

    /**
     * Computes all 63 world coordinates belonging to the 7W x 9H Vault Gate anchored at
     * {@code controllerPos} (bottom-center) facing {@code facing}.
     */
    public static List<BlockPos> getAllGatePositions(BlockPos controllerPos, Direction facing) {
        Direction right = facing.getClockWise();
        List<BlockPos> positions = new ArrayList<>(KingsTombLayout.VAULT_GATE_BLOCK_COUNT);
        for (int w = -KingsTombLayout.VAULT_GATE_HALF_W; w <= KingsTombLayout.VAULT_GATE_HALF_W; w++) {
            for (int h = 0; h < KingsTombLayout.VAULT_GATE_HEIGHT; h++) {
                positions.add(controllerPos.relative(right, w).above(h).immutable());
            }
        }
        return positions;
    }

    public static AABB computeGateBounds(BlockPos controllerPos, Direction facing) {
        Direction right = facing.getClockWise();
        BlockPos a = controllerPos.relative(right, -KingsTombLayout.VAULT_GATE_HALF_W);
        BlockPos b = controllerPos.relative(right, KingsTombLayout.VAULT_GATE_HALF_W)
                .above(KingsTombLayout.VAULT_GATE_HEIGHT - 1);
        return new AABB(
                Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1.0d, Math.max(a.getY(), b.getY()) + 1.0d, Math.max(a.getZ(), b.getZ()) + 1.0d
        );
    }

    public static AABB computeTreasuryBounds(BlockPos controllerPos, Direction gateFacing) {
        Direction inward = gateFacing.getOpposite();
        Direction right = gateFacing.getClockWise();
        int hw = KingsTombLayout.TREASURY_HALF_W - 1;
        int depth = KingsTombLayout.TREASURY_Z_MAX - KingsTombLayout.VAULT_GATE_Z - 1;
        BlockPos c1 = controllerPos.relative(inward, 1).relative(right, -hw);
        BlockPos c2 = controllerPos.relative(inward, depth).relative(right, hw)
                .above(KingsTombLayout.TREASURY_MAX_Y - 2);
        return new AABB(
                Math.min(c1.getX(), c2.getX()), Math.min(c1.getY(), c2.getY()), Math.min(c1.getZ(), c2.getZ()),
                Math.max(c1.getX(), c2.getX()) + 1.0d, Math.max(c1.getY(), c2.getY()) + 1.0d, Math.max(c1.getZ(), c2.getZ()) + 1.0d
        );
    }

    public static boolean isInsideTreasury(BlockPos controllerPos, Direction gateFacing, BlockPos target) {
        Direction inward = gateFacing.getOpposite();
        Direction right = gateFacing.getClockWise();
        int dx = target.getX() - controllerPos.getX();
        int dz = target.getZ() - controllerPos.getZ();
        int localZ = KingsTombLayout.VAULT_GATE_Z + dx * inward.getStepX() + dz * inward.getStepZ();
        int localX = dx * right.getStepX() + dz * right.getStepZ();
        int localY = KingsTombLayout.VAULT_CONTROLLER_LOCAL.y() + (target.getY() - controllerPos.getY());
        return KingsTombLayout.isInsideTreasuryInterior(localX, localY, localZ);
    }

    public static boolean isInsideAnyLockedTreasury(@Nullable ServerLevel level, @Nullable BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        Set<BlockPos> doors = LOADED_DOORS.get(level.dimension());
        if (doors == null || doors.isEmpty()) {
            return false;
        }
        Iterator<BlockPos> it = doors.iterator();
        while (it.hasNext()) {
            BlockPos doorPos = it.next();
            if (!level.isLoaded(doorPos)) {
                it.remove();
                continue;
            }
            BlockEntity be = level.getBlockEntity(doorPos);
            if (!(be instanceof KingsVaultDoorBlockEntity tile)) {
                it.remove();
                continue;
            }
            if (tile.isDoorSealed() && tile.isInsideTreasury(pos)) {
                return true;
            }
        }
        if (doors.isEmpty()) {
            LOADED_DOORS.remove(level.dimension(), doors);
        }
        return false;
    }

    public static Vec3 computeEjectPosition(BlockPos controllerPos, Direction gateFacing) {
        BlockPos safe = controllerPos.relative(gateFacing, 2);
        return new Vec3(safe.getX() + 0.5d, safe.getY(), safe.getZ() + 0.5d);
    }

    public static void ejectEntitiesFromDoorAndTreasury(ServerLevel level, BlockPos controllerPos, Direction gateFacing) {
        Vec3 eject = computeEjectPosition(controllerPos, gateFacing);
        AABB gateBox = computeGateBounds(controllerPos, gateFacing);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, gateBox, e -> e.isAlive() && !e.isSpectator())) {
            if (entity instanceof ServerPlayer sp && sp.isCreative()) {
                continue;
            }
            entity.teleportTo(eject.x, eject.y, eject.z);
            entity.setDeltaMovement(Vec3.ZERO);
        }
        ejectTrappedPlayers(level, controllerPos, gateFacing);
    }

    public static void ejectTrappedPlayers(ServerLevel level, BlockPos controllerPos, Direction gateFacing) {
        Vec3 eject = computeEjectPosition(controllerPos, gateFacing);
        AABB treasuryBox = computeTreasuryBounds(controllerPos, gateFacing);
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, treasuryBox,
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            if (isInsideTreasury(controllerPos, gateFacing, sp.blockPosition())) {
                sp.teleportTo(eject.x, eject.y, eject.z);
                sp.setDeltaMovement(Vec3.ZERO);
                sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_locked"), true);
            }
        }
    }

    /**
     * Places the controller + 62 structural part blocks at {@code controllerPos} in the given state.
     */
    public static void placeGateBlocks(ServerLevel level, BlockPos controllerPos, Direction facing, boolean open) {
        BlockState ctrlState = ModCinematicBlocks.KINGS_VAULT_DOOR.get().defaultBlockState()
                .setValue(KingsVaultDoorBlock.FACING, facing)
                .setValue(KingsVaultDoorBlock.OPEN, open);
        BlockState partState = ModCinematicBlocks.KINGS_VAULT_DOOR_PART.get().defaultBlockState()
                .setValue(KingsVaultDoorPartBlock.FACING, facing)
                .setValue(KingsVaultDoorPartBlock.OPEN, open);
        for (BlockPos pos : getAllGatePositions(controllerPos, facing)) {
            level.setBlock(pos, pos.equals(controllerPos) ? ctrlState : partState, 3);
        }
    }

    /**
     * Removes all 62 structural part blocks belonging to a broken controller (Creative/commands).
     */
    public static void removeAllGateParts(Level level, BlockPos controllerPos, Direction facing) {
        for (BlockPos pos : getAllGatePositions(controllerPos, facing)) {
            if (!pos.equals(controllerPos) && level.isLoaded(pos)
                    && level.getBlockState(pos).is(ModCinematicBlocks.KINGS_VAULT_DOOR_PART.get())) {
                level.removeBlock(pos, false);
            }
        }
    }

    /**
     * Unlocks and opens the vault gate linked to {@code doorPos} without force-loading unloaded chunks.
     */
    public static UnlockResult unlockVaultWithResult(ServerLevel level, BlockPos doorPos, @Nullable BlockPos pedestalPos) {
        if (!level.isLoaded(doorPos)) {
            return UnlockResult.UNLOADED;
        }
        BlockEntity be = level.getBlockEntity(doorPos);
        if (!(be instanceof KingsVaultDoorBlockEntity tile)) {
            return UnlockResult.ALREADY_OPEN;
        }
        if (tile.isUnlocked() || tile.isOpening()) {
            return UnlockResult.ALREADY_OPEN;
        }
        KingsVaultUnlockEvent event = new KingsVaultUnlockEvent(level, doorPos.immutable(),
                pedestalPos != null ? pedestalPos.immutable() : tile.getPedestalPos());
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return UnlockResult.CANCELED;
        }

        tile.startOpening();
        level.playSound(null, doorPos, ModCinematicSounds.KINGS_VAULT_UNSEAL.get(), SoundSource.BLOCKS, 3.0f, 1.0f);
        for (ServerPlayer sp : level.players()) {
            if (sp.blockPosition().distSqr(doorPos) <= 80.0d * 80.0d) {
                sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.kings_vault_unsealed"), true);
            }
        }
        return UnlockResult.STARTED;
    }

    /**
     * Unlocks and opens the vault gate linked to {@code doorPos} (posts {@link KingsVaultUnlockEvent}).
     *
     * @return {@code true} if unsealing started; {@code false} if unloaded, already open, missing, or canceled.
     */
    public static boolean unlockVault(ServerLevel level, BlockPos doorPos, @Nullable BlockPos pedestalPos) {
        return unlockVaultWithResult(level, doorPos, pedestalPos) == UnlockResult.STARTED;
    }

    /**
     * Relocks the vault gate if loaded, closing all 63 blocks and ejecting entities/players inside
     * the sealed doorway or Treasury back into the Rotunda.
     *
     * @return {@code true} if relocked; {@code false} if chunk is unloaded or door BlockEntity is missing.
     */
    public static boolean relockVaultIfLoaded(ServerLevel level, BlockPos doorPos) {
        if (!level.isLoaded(doorPos)) {
            return false;
        }
        BlockEntity be = level.getBlockEntity(doorPos);
        if (!(be instanceof KingsVaultDoorBlockEntity tile)) {
            return false;
        }
        Direction facing = tile.getBlockState().hasProperty(KingsVaultDoorBlock.FACING)
                ? tile.getBlockState().getValue(KingsVaultDoorBlock.FACING)
                : Direction.SOUTH;
        tile.markLocked();
        applyOpenStateToAll(level, doorPos, facing, false);
        ejectEntitiesFromDoorAndTreasury(level, doorPos, facing);
        return true;
    }

    /**
     * Relocks the vault gate (closes all 63 blocks back to solid collision if loaded).
     */
    public static void relockVault(ServerLevel level, BlockPos doorPos) {
        relockVaultIfLoaded(level, doorPos);
    }

    public static void applyOpenStateToAll(ServerLevel level, BlockPos controllerPos, Direction facing, boolean open) {
        for (BlockPos pos : getAllGatePositions(controllerPos, facing)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState cur = level.getBlockState(pos);
            if (cur.is(ModCinematicBlocks.KINGS_VAULT_DOOR.get())) {
                if (cur.getValue(KingsVaultDoorBlock.OPEN) != open) {
                    level.setBlock(pos, cur.setValue(KingsVaultDoorBlock.OPEN, open), 3);
                }
            } else if (cur.is(ModCinematicBlocks.KINGS_VAULT_DOOR_PART.get())) {
                if (cur.getValue(KingsVaultDoorPartBlock.OPEN) != open) {
                    level.setBlock(pos, cur.setValue(KingsVaultDoorPartBlock.OPEN, open), 3);
                }
            }
        }
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, KingsVaultDoorBlockEntity tile) {
        Direction facing = state.hasProperty(KingsVaultDoorBlock.FACING)
                ? state.getValue(KingsVaultDoorBlock.FACING)
                : Direction.SOUTH;
        if (tile.isOpening()) {
            int next = tile.incrementOpeningTicks();
            if (next >= OPENING_DURATION_TICKS) {
                tile.finishOpening();
                applyOpenStateToAll(level, pos, facing, true);
            }
            return;
        }
        if (tile.isDoorSealed() && level.getGameTime() % 20L == 0L) {
            ejectTrappedPlayers(level, pos, facing);
        }
    }
}
