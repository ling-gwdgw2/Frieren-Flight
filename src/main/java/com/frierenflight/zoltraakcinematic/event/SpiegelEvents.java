// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.event;

import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-only lifecycle registry and stealth-window tracker for the Spiegel encounter,
 * {@link MirrorRefractionEntity} O(1) fast-path, and player-summoned {@link MirrorCloneEntity} ownership.
 * Strictly gated to {@code ServerLevel}, registers on {@code EntityJoinLevelEvent (LOWEST)} + tick backup,
 * unregisters on {@code EntityLeaveLevelEvent} + {@code Entity.remove()} + {@code LevelEvent.Unload}, and
 * lazily prunes stale entity IDs.
 */
public final class SpiegelEvents {

    private static final Map<ResourceKey<Level>, Set<Integer>> ACTIVE_CORES = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Set<Integer>> ACTIVE_CLONES = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Set<Integer>> ACTIVE_REFRACTIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, UUID> PLAYER_SUMMONED_CLONES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> BLINDSPOT_STEALTH_UNTIL = new ConcurrentHashMap<>();

    private SpiegelEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SpiegelEvents::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(SpiegelEvents::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(SpiegelEvents::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(SpiegelEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(SpiegelEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(SpiegelEvents::onServerStopping);
    }

    private static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel sl)) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof SpiegelCoreEntity core) {
            registerCore(sl, core.getId());
        } else if (entity instanceof MirrorCloneEntity clone) {
            registerClone(sl, clone.getId());
        } else if (entity instanceof MirrorRefractionEntity mirror) {
            registerRefraction(sl, mirror.getId());
        }
    }

    private static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof SpiegelCoreEntity core) {
            unregisterCore(sl, core.getId());
        } else if (entity instanceof MirrorCloneEntity clone) {
            unregisterClone(sl, clone.getId());
        } else if (entity instanceof MirrorRefractionEntity mirror) {
            unregisterRefraction(sl, mirror.getId());
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel sl) {
            ACTIVE_CORES.remove(sl.dimension());
            ACTIVE_CLONES.remove(sl.dimension());
            ACTIVE_REFRACTIONS.remove(sl.dimension());
        }
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() != null) {
            UUID pid = event.getEntity().getUUID();
            BLINDSPOT_STEALTH_UNTIL.remove(pid);
            FirstClassPrivilegeItem.clearThrottle(pid);
            discardTrackedPlayerCloneAcrossLevels(event.getEntity(), pid);
        }
    }

    private static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() != null) {
            discardTrackedPlayerCloneAcrossLevels(event.getEntity(), event.getEntity().getUUID());
        }
    }

    private static void discardTrackedPlayerCloneAcrossLevels(Entity player, UUID playerId) {
        UUID cloneId = PLAYER_SUMMONED_CLONES.remove(playerId);
        if (cloneId == null) {
            return;
        }
        net.minecraft.server.MinecraftServer server = player.getServer();
        if (server != null) {
            for (ServerLevel level : server.getAllLevels()) {
                Entity clone = level.getEntity(cloneId);
                if (clone != null && !clone.isRemoved()) {
                    clone.discard();
                    return;
                }
            }
        }
        if (player.level() instanceof ServerLevel sl) {
            Entity clone = sl.getEntity(cloneId);
            if (clone != null && !clone.isRemoved()) {
                clone.discard();
            }
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        clearAll();
    }

    public static void registerCore(ServerLevel level, int entityId) {
        ACTIVE_CORES.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet()).add(entityId);
    }

    public static void unregisterCore(@Nullable Level level, int entityId) {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        Set<Integer> ids = ACTIVE_CORES.get(sl.dimension());
        if (ids != null) {
            ids.remove(entityId);
            if (ids.isEmpty()) {
                ACTIVE_CORES.remove(sl.dimension(), ids);
            }
        }
    }

    public static int countActiveCores(ServerLevel level) {
        return countAndPrune(level, ACTIVE_CORES, SpiegelCoreEntity.class);
    }

    public static void registerClone(ServerLevel level, int entityId) {
        ACTIVE_CLONES.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet()).add(entityId);
    }

    public static void unregisterClone(@Nullable Level level, int entityId) {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        Set<Integer> ids = ACTIVE_CLONES.get(sl.dimension());
        if (ids != null) {
            ids.remove(entityId);
            if (ids.isEmpty()) {
                ACTIVE_CLONES.remove(sl.dimension(), ids);
            }
        }
    }

    public static int countActiveClones(ServerLevel level) {
        return countAndPrune(level, ACTIVE_CLONES, MirrorCloneEntity.class);
    }

    public static void registerRefraction(ServerLevel level, int entityId) {
        ACTIVE_REFRACTIONS.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet()).add(entityId);
    }

    public static void unregisterRefraction(@Nullable Level level, int entityId) {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        Set<Integer> ids = ACTIVE_REFRACTIONS.get(sl.dimension());
        if (ids != null) {
            ids.remove(entityId);
            if (ids.isEmpty()) {
                ACTIVE_REFRACTIONS.remove(sl.dimension(), ids);
            }
        }
    }

    /**
     * O(1) fast-path gate used by {@code DefenseBarrierInterceptor} and {@code ZoltraakCinematicBeamEntity}.
     */
    public static boolean hasActiveRefractions(@Nullable Level level) {
        if (!(level instanceof ServerLevel sl)) {
            return false;
        }
        Set<Integer> ids = ACTIVE_REFRACTIONS.get(sl.dimension());
        return ids != null && !ids.isEmpty();
    }

    public static void trackPlayerMirrorClone(@Nullable UUID ownerPlayerUuid, @Nullable UUID cloneUuid) {
        if (ownerPlayerUuid == null) {
            return;
        }
        if (cloneUuid == null) {
            PLAYER_SUMMONED_CLONES.remove(ownerPlayerUuid);
        } else {
            PLAYER_SUMMONED_CLONES.put(ownerPlayerUuid, cloneUuid);
        }
    }

    @Nullable
    public static MirrorCloneEntity getPlayerMirrorClone(@Nullable ServerLevel level, @Nullable UUID ownerPlayerUuid) {
        if (level == null || ownerPlayerUuid == null) {
            return null;
        }
        UUID cloneId = PLAYER_SUMMONED_CLONES.get(ownerPlayerUuid);
        if (cloneId == null) {
            return null;
        }
        Entity entity = level.getEntity(cloneId);
        if (entity instanceof MirrorCloneEntity clone && clone.isAlive() && !clone.isRemoved() && clone.isPlayerSummoned()) {
            return clone;
        }
        PLAYER_SUMMONED_CLONES.remove(ownerPlayerUuid, cloneId);
        return null;
    }

    public static void clearPlayerMirrorClone(@Nullable ServerLevel level, @Nullable UUID ownerPlayerUuid, boolean discardEntity) {
        if (ownerPlayerUuid == null) {
            return;
        }
        UUID cloneId = PLAYER_SUMMONED_CLONES.remove(ownerPlayerUuid);
        if (discardEntity && level != null && cloneId != null) {
            Entity entity = level.getEntity(cloneId);
            if (entity != null && !entity.isRemoved()) {
                entity.discard();
            }
        }
    }

    public static int countPlayerSummonedClonesInLevel(ServerLevel level) {
        Set<Integer> ids = ACTIVE_CLONES.get(level.dimension());
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int live = 0;
        Iterator<Integer> it = ids.iterator();
        while (it.hasNext()) {
            Integer id = it.next();
            Entity e = level.getEntity(id);
            if (!(e instanceof MirrorCloneEntity clone) || e.isRemoved() || !e.isAlive()) {
                it.remove();
            } else if (clone.isPlayerSummoned()) {
                live++;
            }
        }
        if (ids.isEmpty()) {
            ACTIVE_CLONES.remove(level.dimension(), ids);
        }
        return live;
    }

    private static int countAndPrune(ServerLevel level, Map<ResourceKey<Level>, Set<Integer>> map, Class<?> expectedType) {
        Set<Integer> ids = map.get(level.dimension());
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        int live = 0;
        Iterator<Integer> it = ids.iterator();
        while (it.hasNext()) {
            Integer id = it.next();
            Entity e = level.getEntity(id);
            if (e == null || e.isRemoved() || !e.isAlive() || !expectedType.isInstance(e)) {
                it.remove();
            } else {
                live++;
            }
        }
        if (ids.isEmpty()) {
            map.remove(level.dimension(), ids);
        }
        return live;
    }

    /**
     * Grants temporary Blindspot Stealth eligibility (e.g. after Phase B Mirror Clone Recast Swap).
     */
    public static void grantBlindspotStealth(@Nullable UUID playerId, long untilGameTime) {
        if (playerId == null) {
            return;
        }
        BLINDSPOT_STEALTH_UNTIL.put(playerId, untilGameTime);
        if (BLINDSPOT_STEALTH_UNTIL.size() > 256) {
            BLINDSPOT_STEALTH_UNTIL.entrySet().removeIf(e -> e.getValue() == null || e.getValue() < untilGameTime - 2400L);
        }
    }

    public static boolean hasActiveBlindspotStealth(@Nullable ServerLevel level, @Nullable UUID playerId) {
        if (level == null || playerId == null) {
            return false;
        }
        Long until = BLINDSPOT_STEALTH_UNTIL.get(playerId);
        if (until == null) {
            return false;
        }
        long now = level.getGameTime();
        if (now > until) {
            BLINDSPOT_STEALTH_UNTIL.remove(playerId, until);
            return false;
        }
        return true;
    }

    public static void clearAll() {
        ACTIVE_CORES.clear();
        ACTIVE_CLONES.clear();
        ACTIVE_REFRACTIONS.clear();
        PLAYER_SUMMONED_CLONES.clear();
        BLINDSPOT_STEALTH_UNTIL.clear();
        FirstClassPrivilegeItem.clearAllThrottles();
    }
}
