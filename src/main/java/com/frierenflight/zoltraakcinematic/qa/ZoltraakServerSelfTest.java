// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.qa;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierAbsorbEvent;
import com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierBreakEvent;
import com.frierenflight.zoltraakcinematic.api.event.ExplosionDetonateEvent;
import com.frierenflight.zoltraakcinematic.api.event.FlightManaDrainEvent;
import com.frierenflight.zoltraakcinematic.api.event.GargantuaDetonateEvent;
import com.frierenflight.zoltraakcinematic.api.event.KingsVaultUnlockEvent;
import com.frierenflight.zoltraakcinematic.api.event.MirrorRefractionReflectEvent;
import com.frierenflight.zoltraakcinematic.api.event.QualPhaseChangeEvent;
import com.frierenflight.zoltraakcinematic.api.event.QualUnsealEvent;
import com.frierenflight.zoltraakcinematic.api.event.SpiegelAwakenEvent;
import com.frierenflight.zoltraakcinematic.api.event.SpiegelCloneSpawnEvent;
import com.frierenflight.zoltraakcinematic.api.event.SpiegelCoreShatterEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakBeamImpactEvent;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorBlock;
import com.frierenflight.zoltraakcinematic.block.KingsVaultDoorHelper;
import com.frierenflight.zoltraakcinematic.block.QualUnsealHelper;
import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalBlock;
import com.frierenflight.zoltraakcinematic.block.SpiegelPedestalHelper;
import com.frierenflight.zoltraakcinematic.block.entity.KingsVaultDoorBlockEntity;
import com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import com.frierenflight.zoltraakcinematic.compat.IronsSpellSnapshotProvider;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.event.DefenseBarrierInterceptor;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import com.frierenflight.zoltraakcinematic.item.BoundSpellScrollItem;
import com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem;
import com.frierenflight.zoltraakcinematic.logic.KingsTombLayout;
import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import com.frierenflight.zoltraakcinematic.event.FlightController;
import com.frierenflight.zoltraakcinematic.platform.SelfTestPlayerHandle;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import com.frierenflight.zoltraakcinematic.spell.ConvergentZoltraakSpell;
import com.frierenflight.zoltraakcinematic.spell.ExplosionSpell;
import com.frierenflight.zoltraakcinematic.spell.GargantuaSpell;
import com.frierenflight.zoltraakcinematic.spell.ZoltraakCinematicSpell;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.gui.inscription_table.InscriptionTableMenu;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Automated Live-Server QA & Stress Harness for NeoForge 1.21.1 and Forge 1.20.1.
 *
 * Driven by {@code /zoltraak selftest} (14 end-to-end ServerLevel functional integration cases)
 * and {@code /zoltraak stress <standard|raid>} (200-tick multi-entity MSPT & cleanup benchmark).
 * Emits structured {@code [ZOLTRAAK-QA]} log markers parsed by {@code tools/run_server_test.py}.
 */
public final class ZoltraakServerSelfTest {

    public static final double DEFAULT_STRESS_P95_THRESHOLD_MSPT = 45.0d;
    private static final int STRESS_DURATION_TICKS = 200;

    private static ActiveSession activeSession;
    private static long currentTickStartNanos = -1L;

    private ZoltraakServerSelfTest() {}

    public static boolean isRunning() {
        return activeSession != null;
    }

    public static int startSelfTest(CommandSourceStack source) {
        if (activeSession != null) {
            emit(source, "WARN A QA session is already running; wait for completion.");
            return 0;
        }
        ServerLevel level = source.getLevel();
        SelfTestSession session = new SelfTestSession(source, level);
        activeSession = session;
        try {
            session.begin();
            return 1;
        } catch (Throwable t) {
            activeSession = null;
            session.cleanup();
            emit(source, "FAIL selftest_preflight: " + (t.getMessage() != null ? t.getMessage() : t.toString()));
            return 0;
        }
    }

    public static int startStress(CommandSourceStack source, String preset) {
        return startStress(source, preset, DEFAULT_STRESS_P95_THRESHOLD_MSPT);
    }

    public static int startStress(CommandSourceStack source, String preset, double maxP95Mspt) {
        if (activeSession != null) {
            emit(source, "WARN A QA session is already running; wait for completion.");
            return 0;
        }
        String norm = preset == null ? "standard" : preset.trim().toLowerCase(Locale.ROOT);
        if (!"standard".equals(norm) && !"raid".equals(norm)) {
            emit(source, "FAIL stress_preset: unknown preset '" + preset + "' (expected standard|raid)");
            return 0;
        }
        double threshold = (Double.isFinite(maxP95Mspt) && maxP95Mspt > 0.0d)
                ? maxP95Mspt
                : DEFAULT_STRESS_P95_THRESHOLD_MSPT;
        ServerLevel level = source.getLevel();
        StressSession session = new StressSession(source, level, norm, threshold);
        activeSession = session;
        try {
            session.begin();
            return 1;
        } catch (Throwable t) {
            activeSession = null;
            session.cleanup();
            emit(source, "FAIL stress_preflight: " + (t.getMessage() != null ? t.getMessage() : t.toString()));
            return 0;
        }
    }

    public static void onServerTickPre(MinecraftServer server) {
        if (activeSession != null) {
            currentTickStartNanos = System.nanoTime();
        }
    }

    public static void onServerTickPost(MinecraftServer server) {
        ActiveSession session = activeSession;
        if (session == null) {
            return;
        }
        long elapsedNanos = (currentTickStartNanos > 0L) ? Math.max(1L, System.nanoTime() - currentTickStartNanos) : 0L;
        currentTickStartNanos = -1L;
        try {
            boolean done = session.onTick(server, elapsedNanos);
            if (done) {
                activeSession = null;
                session.cleanup();
            }
        } catch (Throwable t) {
            emit(session.source, "FAIL unhandled_exception: " + t.getClass().getSimpleName() + ": " + t.getMessage());
            activeSession = null;
            session.cleanup();
        }
    }

    public static void abortAndCleanup() {
        ActiveSession session = activeSession;
        activeSession = null;
        currentTickStartNanos = -1L;
        if (session != null) {
            session.cleanup();
        }
    }

    private static void emit(CommandSourceStack source, String body) {
        String line = "[ZOLTRAAK-QA] " + body;
        Component msg = Component.literal(line);
        if (source != null) {
            MinecraftServer server = source.getServer();
            if (server != null) {
                server.sendSystemMessage(msg);
            }
            if (source.getEntity() != null) {
                source.sendSystemMessage(msg);
            }
        } else {
            System.out.println(line);
        }
    }

    private static BlockPos resolveArenaOrigin(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        int safeY = Math.min(level.getMaxBuildHeight() - 36, Math.max(180, spawn.getY() + 80));
        // Offset +32,+32 from spawn so default spawn-protection=16 never interferes vacuously with block tests
        return new BlockPos(spawn.getX() + 32, safeY, spawn.getZ() + 32);
    }

    private static IronGolem spawnDummyGolem(ServerLevel level, double x, double y, double z) {
        IronGolem golem = EntityType.IRON_GOLEM.create(level);
        if (golem == null) {
            throw new IllegalStateException("Failed to instantiate EntityType.IRON_GOLEM");
        }
        golem.moveTo(x, y, z, 0.0f, 0.0f);
        golem.setNoAi(true);
        golem.setNoGravity(true);
        golem.setInvulnerable(false);
        golem.setPersistenceRequired();
        level.addFreshEntity(golem);
        return golem;
    }

    private static String formatMessages(List<Component> messages) {
        StringBuilder sb = new StringBuilder();
        for (Component c : messages) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append(c.getString());
        }
        return sb.toString();
    }

    // =========================================================================
    // Base QA Session (Forced Chunks, Entity Tracking, Block & Config Restoration)
    // =========================================================================
    private abstract static class ActiveSession {
        final CommandSourceStack source;
        final ServerLevel level;
        final BlockPos arenaOrigin;
        final List<ChunkPos> forcedChunks = new ArrayList<>();
        final List<Entity> spawnedEntities = new ArrayList<>();
        final Map<BlockPos, BlockState> savedBlocks = new LinkedHashMap<>();
        final List<Object> registeredListeners = new ArrayList<>();
        private ConfigBackup configBackup;
        private Boolean savedMobGriefing;
        private boolean cleanedUp = false;

        ActiveSession(CommandSourceStack source, ServerLevel level) {
            this.source = source;
            this.level = level;
            this.arenaOrigin = resolveArenaOrigin(level);
        }

        void prepareEnvironment() {
            // 1. Refuse to run near live players (prevents Gargantua pull/damage or spell interference on live SMP)
            for (ServerPlayer sp : this.level.players()) {
                if (sp == null || Services.PLATFORM.isFakePlayer(sp)) {
                    continue;
                }
                double dx = sp.getX() - this.arenaOrigin.getX();
                double dz = sp.getZ() - this.arenaOrigin.getZ();
                if ((dx * dx + dz * dz) <= (140.0d * 140.0d)) {
                    throw new IllegalStateException(
                            "Active player '" + sp.getName().getString() + "' is within 140 blocks of QA arena");
                }
            }

            // 2. Force-load 7x7 chunks ([-3..3] = +-48b) so all stress rings & case entities stay entity-ticking
            int cx = this.arenaOrigin.getX() >> 4;
            int cz = this.arenaOrigin.getZ() >> 4;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    ChunkPos cp = new ChunkPos(cx + dx, cz + dz);
                    if (this.level.setChunkForced(cp.x, cp.z, true)) {
                        this.forcedChunks.add(cp);
                    }
                }
            }

            // 3. Refuse if any sky arena edit volume contains existing non-air blocks or BlockEntities
            assertAirVolume(this.arenaOrigin.offset(-3, -3, 7), this.arenaOrigin.offset(3, 3, 14));
            assertAirVolume(this.arenaOrigin.offset(-8, -8, 16), this.arenaOrigin.offset(8, 8, 32));
            assertAirVolume(this.arenaOrigin.offset(-1, -1, -13), this.arenaOrigin.offset(1, 1, -11));

            this.configBackup = ConfigBackup.capture();
            this.savedMobGriefing = this.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        }

        void assertAirVolume(BlockPos min, BlockPos max) {
            BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        mPos.set(x, y, z);
                        BlockState bs = this.level.getBlockState(mPos);
                        if (!bs.isAir() || this.level.getBlockEntity(mPos) != null) {
                            throw new IllegalStateException(
                                    "QA sky arena is not empty at " + mPos.toShortString() + " (" + bs.getBlock().getDescriptionId() + ")");
                        }
                    }
                }
            }
        }

        <T extends Entity> T track(T entity) {
            if (entity != null) {
                this.spawnedEntities.add(entity);
            }
            return entity;
        }

        void setTempBlock(BlockPos pos, BlockState state) {
            BlockPos imm = pos.immutable();
            if (!this.savedBlocks.containsKey(imm)) {
                this.savedBlocks.put(imm, this.level.getBlockState(imm));
            }
            this.level.setBlock(imm, state, 3);
        }

        void saveBlockRegion(BlockPos min, BlockPos max) {
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos bp = new BlockPos(x, y, z);
                        if (!this.savedBlocks.containsKey(bp)) {
                            this.savedBlocks.put(bp, this.level.getBlockState(bp));
                        }
                    }
                }
            }
        }

        void registerListener(Object listener) {
            NeoForge.EVENT_BUS.register(listener);
            this.registeredListeners.add(listener);
        }

        void unregisterListeners() {
            for (Object l : this.registeredListeners) {
                try {
                    NeoForge.EVENT_BUS.unregister(l);
                } catch (Throwable ignored) {
                }
            }
            this.registeredListeners.clear();
        }

        void discardTrackedEntities() {
            for (Entity e : this.spawnedEntities) {
                if (e != null && !e.isRemoved()) {
                    e.discard();
                }
            }
            this.spawnedEntities.clear();
        }

        void restoreSavedBlocks() {
            for (Map.Entry<BlockPos, BlockState> entry : this.savedBlocks.entrySet()) {
                this.level.setBlock(entry.getKey(), entry.getValue(), 2);
            }
            this.savedBlocks.clear();
        }

        void restoreConfigAndRules() {
            if (this.configBackup != null) {
                this.configBackup.restore();
            }
            if (this.savedMobGriefing != null) {
                this.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(this.savedMobGriefing, this.level.getServer());
            }
        }

        void clearArenaDrops() {
            net.minecraft.world.phys.AABB dropBox = new net.minecraft.world.phys.AABB(this.arenaOrigin).inflate(64.0d);
            for (Entity e : this.level.getEntitiesOfClass(Entity.class, dropBox,
                    ent -> ent instanceof ItemEntity || ent instanceof ExperienceOrb)) {
                e.discard();
            }
        }

        void cleanupStepResources() {
            try { unregisterListeners(); } catch (Throwable ignored) {}
            try { discardTrackedEntities(); } catch (Throwable ignored) {}
            try { clearArenaDrops(); } catch (Throwable ignored) {}
            try { restoreSavedBlocks(); } catch (Throwable ignored) {}
            try { restoreConfigAndRules(); } catch (Throwable ignored) {}
        }

        void cleanup() {
            if (this.cleanedUp) {
                return;
            }
            this.cleanedUp = true;
            cleanupStepResources();
            for (ChunkPos cp : this.forcedChunks) {
                try {
                    this.level.setChunkForced(cp.x, cp.z, false);
                } catch (Throwable ignored) {
                }
            }
            this.forcedChunks.clear();
        }

        abstract void begin();

        abstract boolean onTick(MinecraftServer server, long elapsedNanos);
    }

    private static final class ConfigBackup {
        final boolean loaded;
        final double pvpMult;
        final int beamChargeTicks;
        final boolean beamBreakBlocks;
        final double beamSplashRadius;
        final boolean protectAllies;
        final boolean barrierBlockMagic;
        final double barrierHpScale;
        final int emptyManaSafeTicks;
        final boolean explosionBreakBlocks;
        final boolean explosionVolcanicCrater;
        final double explosionAnimationScale;
        final int maxGargantuas;
        final int maxExplosions;
        final List<String> disabledSpellDims;
        final List<String> disabledUltimateDims;
        final List<String> disabledFlightDims;

        private ConfigBackup(boolean loaded, double pvpMult, int beamChargeTicks, boolean beamBreakBlocks,
                             double beamSplashRadius, boolean protectAllies, boolean barrierBlockMagic,
                             double barrierHpScale, int emptyManaSafeTicks,
                             boolean explosionBreakBlocks, boolean explosionVolcanicCrater, double explosionAnimationScale,
                             int maxGargantuas, int maxExplosions,
                             List<String> disabledSpellDims, List<String> disabledUltimateDims, List<String> disabledFlightDims) {
            this.loaded = loaded;
            this.pvpMult = pvpMult;
            this.beamChargeTicks = beamChargeTicks;
            this.beamBreakBlocks = beamBreakBlocks;
            this.beamSplashRadius = beamSplashRadius;
            this.protectAllies = protectAllies;
            this.barrierBlockMagic = barrierBlockMagic;
            this.barrierHpScale = barrierHpScale;
            this.emptyManaSafeTicks = emptyManaSafeTicks;
            this.explosionBreakBlocks = explosionBreakBlocks;
            this.explosionVolcanicCrater = explosionVolcanicCrater;
            this.explosionAnimationScale = explosionAnimationScale;
            this.maxGargantuas = maxGargantuas;
            this.maxExplosions = maxExplosions;
            this.disabledSpellDims = disabledSpellDims;
            this.disabledUltimateDims = disabledUltimateDims;
            this.disabledFlightDims = disabledFlightDims;
        }

        static ConfigBackup capture() {
            boolean loaded = ZoltraakCinematicConfig.SPEC.isLoaded();
            if (!loaded) {
                return new ConfigBackup(false, 1.0, 18, false, 12.0, true, true, 1.0, 80, false, true, 1.0, 2, 3,
                        Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
            }
            return new ConfigBackup(
                    true,
                    ZoltraakCinematicConfig.PVP_DAMAGE_MULTIPLIER.get(),
                    ZoltraakCinematicConfig.BEAM_CHARGE_TICKS.get(),
                    ZoltraakCinematicConfig.BEAM_BREAK_BLOCKS.get(),
                    ZoltraakCinematicConfig.BEAM_SPLASH_RADIUS.get(),
                    ZoltraakCinematicConfig.PROTECT_ALLIES.get(),
                    ZoltraakCinematicConfig.BARRIER_BLOCK_MAGIC.get(),
                    ZoltraakCinematicConfig.BARRIER_HP_SCALE.get(),
                    ZoltraakCinematicConfig.EMPTY_MANA_SAFE_TICKS.get(),
                    ZoltraakCinematicConfig.EXPLOSION_BREAK_BLOCKS.get(),
                    ZoltraakCinematicConfig.EXPLOSION_VOLCANIC_CRATER.get(),
                    ZoltraakCinematicConfig.EXPLOSION_ANIMATION_SCALE.get(),
                    ZoltraakCinematicConfig.MAX_ACTIVE_GARGANTUAS_PER_LEVEL.get(),
                    ZoltraakCinematicConfig.MAX_ACTIVE_EXPLOSIONS_PER_LEVEL.get(),
                    copyStrings(ZoltraakCinematicConfig.DISABLED_SPELL_DIMENSIONS.get()),
                    copyStrings(ZoltraakCinematicConfig.DISABLED_ULTIMATE_DIMENSIONS.get()),
                    copyStrings(ZoltraakCinematicConfig.DISABLED_FLIGHT_DIMENSIONS.get())
            );
        }

        private static List<String> copyStrings(List<? extends String> src) {
            if (src == null || src.isEmpty()) return Collections.emptyList();
            return new ArrayList<>(src);
        }

        void restore() {
            if (!this.loaded || !ZoltraakCinematicConfig.SPEC.isLoaded()) {
                return;
            }
            ZoltraakCinematicConfig.PVP_DAMAGE_MULTIPLIER.set(this.pvpMult);
            ZoltraakCinematicConfig.BEAM_CHARGE_TICKS.set(this.beamChargeTicks);
            ZoltraakCinematicConfig.BEAM_BREAK_BLOCKS.set(this.beamBreakBlocks);
            ZoltraakCinematicConfig.BEAM_SPLASH_RADIUS.set(this.beamSplashRadius);
            ZoltraakCinematicConfig.PROTECT_ALLIES.set(this.protectAllies);
            ZoltraakCinematicConfig.BARRIER_BLOCK_MAGIC.set(this.barrierBlockMagic);
            ZoltraakCinematicConfig.BARRIER_HP_SCALE.set(this.barrierHpScale);
            ZoltraakCinematicConfig.EMPTY_MANA_SAFE_TICKS.set(this.emptyManaSafeTicks);
            ZoltraakCinematicConfig.EXPLOSION_BREAK_BLOCKS.set(this.explosionBreakBlocks);
            ZoltraakCinematicConfig.EXPLOSION_VOLCANIC_CRATER.set(this.explosionVolcanicCrater);
            ZoltraakCinematicConfig.EXPLOSION_ANIMATION_SCALE.set(this.explosionAnimationScale);
            ZoltraakCinematicConfig.MAX_ACTIVE_GARGANTUAS_PER_LEVEL.set(this.maxGargantuas);
            ZoltraakCinematicConfig.MAX_ACTIVE_EXPLOSIONS_PER_LEVEL.set(this.maxExplosions);
            ZoltraakCinematicConfig.DISABLED_SPELL_DIMENSIONS.set(new ArrayList<>(this.disabledSpellDims));
            ZoltraakCinematicConfig.DISABLED_ULTIMATE_DIMENSIONS.set(new ArrayList<>(this.disabledUltimateDims));
            ZoltraakCinematicConfig.DISABLED_FLIGHT_DIMENSIONS.set(new ArrayList<>(this.disabledFlightDims));
            ZoltraakCinematicConfig.invalidateCaches();
        }
    }

    // =========================================================================
    // Functional Integration Suite: /zoltraak selftest (14 Live Server Cases)
    // =========================================================================
    private static final class SelfTestSession extends ActiveSession {
        private static final int TOTAL_CASES = 14;
        private int stage = 0;
        private int waitTicks = 0;
        private int passed = 0;
        private int failed = 0;

        // Multi-tick state for async cases 4, 5, 6, 8, 14
        private BeamTestState beamState;
        private ExplosionTestState explosionState;
        private GargantuaTestState gargantuaState;
        private QualTestState qualState;
        private ConvergentTestState convergentState;

        SelfTestSession(CommandSourceStack source, ServerLevel level) {
            super(source, level);
        }

        @Override
        void begin() {
            prepareEnvironment();
            emit(this.source, "SELFTEST_START platform=" + Services.PLATFORM.getPlatformName() + " cases=" + TOTAL_CASES);
        }

        private void pass(String name, String detail) {
            this.passed++;
            emit(this.source, "PASS " + name + " (" + detail + ")");
        }

        private void fail(String name, String reason) {
            this.failed++;
            emit(this.source, "FAIL " + name + ": " + reason);
        }

        private void check(boolean cond, String msg) {
            if (!cond) {
                throw new AssertionError(msg);
            }
        }

        @Override
        boolean onTick(MinecraftServer server, long elapsedNanos) {
            switch (this.stage) {
                case 0:
                    runSyncCase("datapack_tags_and_loot", () -> testDatapackTagsAndLoot(server));
                    this.stage = 1;
                    return false;
                case 1:
                    runSyncCase("pvp_damage_scaling", this::testPvpDamageScaling);
                    this.stage = 2;
                    return false;
                case 2:
                    runSyncCase("barrier_absorb_and_break_events", this::testBarrierAbsorbAndBreakEvents);
                    this.stage = 3;
                    return false;
                case 3:
                    return tickBeamCase();
                case 4:
                    return tickExplosionCase();
                case 5:
                    return tickGargantuaCase();
                case 6:
                    runSyncCase("flight_mana_drain_event_and_blacklist", this::testFlightManaDrainAndBlacklist);
                    this.stage = 7;
                    return false;
                case 7:
                    return tickQualCase();
                case 8:
                    runSyncCase("dimension_rules_and_active_caps", this::testDimensionRulesAndActiveCaps);
                    this.stage = 9;
                    return false;
                case 9:
                    runSyncCase("spiegel_phase_a_live_hooks", () -> testSpiegelPhaseALiveHooks(server));
                    this.stage = 10;
                    return false;
                case 10:
                    runSyncCase("spiegel_phase_b_spells_and_relic", () -> testSpiegelPhaseBSpellsAndRelic(server));
                    this.stage = 11;
                    return false;
                case 11:
                    runSyncCase("spiegel_phase_c_d_live_hooks", () -> testSpiegelPhaseCDLiveHooks(server));
                    this.stage = 12;
                    return false;
                case 12:
                    runSyncCase("kings_tomb_worldgen_and_vault_door", () -> testKingsTombWorldgenAndVaultDoor(server));
                    this.stage = 13;
                    return false;
                case 13:
                    return tickConvergentCase(server);
                default:
                    return true;
            }
        }

        private void runSyncCase(String name, Runnable body) {
            try {
                body.run();
                pass(name, "ok");
            } catch (Throwable t) {
                fail(name, t.getMessage() != null ? t.getMessage() : t.toString());
            } finally {
                cleanupStepResources();
            }
        }

        // Case 1: Datapack Tags & Qual Boss Loot Table
        private void testDatapackTagsAndLoot(MinecraftServer server) {
            Registry<Block> blockReg = server.registryAccess().registryOrThrow(Registries.BLOCK);
            Registry<EntityType<?>> entReg = server.registryAccess().registryOrThrow(Registries.ENTITY_TYPE);

            check(blockReg.getTag(ModCinematicTags.Blocks.BEAM_UNBREAKABLE).isPresent(),
                    "Missing block tag zoltraak_cinematic:beam_unbreakable");
            check(blockReg.getTag(ModCinematicTags.Blocks.EXPLOSION_UNBREAKABLE).isPresent(),
                    "Missing block tag zoltraak_cinematic:explosion_unbreakable");

            Optional<HolderSet.Named<EntityType<?>>> gargImmune = entReg.getTag(ModCinematicTags.EntityTypes.GARGANTUA_IMMUNE);
            check(gargImmune.isPresent() && gargImmune.get().size() >= 5,
                    "Missing or empty entity_type tag zoltraak_cinematic:gargantua_immune");
            check(EntityType.ARMOR_STAND.is(ModCinematicTags.EntityTypes.GARGANTUA_IMMUNE),
                    "minecraft:armor_stand must belong to gargantua_immune");
            check(ModCinematicEntities.GARGANTUA.get().is(ModCinematicTags.EntityTypes.GARGANTUA_IMMUNE),
                    "zoltraak_cinematic:gargantua must belong to gargantua_immune");

            check(entReg.getTag(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST).isPresent(),
                    "Missing entity_type tag zoltraak_cinematic:spell_target_blacklist");
            check(entReg.getTag(ModCinematicTags.EntityTypes.TIME_DILATION_IMMUNE).isPresent(),
                    "Missing entity_type tag zoltraak_cinematic:time_dilation_immune");
            check(entReg.getTag(ModCinematicTags.EntityTypes.TIME_DILATION_BOSS).isPresent(),
                    "Missing entity_type tag zoltraak_cinematic:time_dilation_boss");

            ResourceLocation qualLoot = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "entities/qual_boss");
            check(Services.PLATFORM.hasLootTable(server, qualLoot),
                    "Missing or empty loot table " + qualLoot);
            ResourceLocation tombAnteLoot = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "chests/kings_tomb_antechamber");
            check(Services.PLATFORM.hasLootTable(server, tombAnteLoot),
                    "Missing or empty chest loot table " + tombAnteLoot);
            ResourceLocation tombTreasLoot = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "chests/kings_tomb_treasury");
            check(Services.PLATFORM.hasLootTable(server, tombTreasLoot),
                    "Missing or empty chest loot table " + tombTreasLoot);

            // Verify custom Scroll Forge focus tags (Tier 1 Arcane Mana Crystal / Tier 3 Singularity Shard)
            Registry<Item> itemReg = server.registryAccess().registryOrThrow(Registries.ITEM);
            Optional<HolderSet.Named<Item>> ordFocus = itemReg.getTag(ModCinematicSchools.ORDINARY_MAGIC_FOCUS);
            check(ordFocus.isPresent() && tagContainsItem(ordFocus.get(), ModCinematicItems.ARCANE_MANA_CRYSTAL.get()),
                    "ordinary_magic_focus must contain zoltraak_cinematic:arcane_mana_crystal");
            check(!tagContainsItem(ordFocus.get(), Items.NETHER_STAR),
                    "ordinary_magic_focus must not contain minecraft:nether_star");

            Optional<HolderSet.Named<Item>> bhFocus = itemReg.getTag(ModCinematicSchools.BLACK_HOLE_FOCUS);
            check(bhFocus.isPresent() && tagContainsItem(bhFocus.get(), ModCinematicItems.SINGULARITY_SHARD.get()),
                    "black_hole_focus must contain zoltraak_cinematic:singularity_shard");
            check(!tagContainsItem(bhFocus.get(), Items.DRAGON_EGG),
                    "black_hole_focus must not contain minecraft:dragon_egg");

            // ISS 3.16+ lazily builds SpellConfigManager.config on the first OnDatapackSyncEvent
            // (first player join or /reload). Trigger it here so headless console selftests observe
            // real DefaultConfig values (e.g. allowCrafting=false) rather than generic fallbacks.
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(server.getPlayerList(), null));

            // Verify spell looting & Scroll Forge crafting matrix
            assertSpellRules(ModCinematicSpells.DEFENSE_MAGIC.get(), true, true);
            assertSpellRules(ModCinematicSpells.FLIGHT.get(), true, true);
            assertSpellRules(ModCinematicSpells.ZOLTRAAK.get(), true, true);
            assertSpellRules(ModCinematicSpells.ZOLTRAAK_BARRAGE.get(), true, true);
            assertSpellRules(ModCinematicSpells.CORRUPTED_ZOLTRAAK.get(), false, false);
            assertSpellRules(ModCinematicSpells.CORRUPTED_BARRAGE.get(), false, false);
            assertSpellRules(ModCinematicSpells.EXPLOSION.get(), false, false);
            assertSpellRules(ModCinematicSpells.GARGANTUA.get(), false, true);
            assertSpellRules(ModCinematicSpells.MIRROR_REFRACTION.get(), false, false);
            assertSpellRules(ModCinematicSpells.MIRROR_CLONE.get(), false, false);

            // Verify dedicated bound scroll items & crafting recipes produce Inscription Table-compatible irons_spellbooks:scroll stacks
            SelfTestPlayerHandle scrollTester = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaScrolls");
            InscriptionTableMenu inscriptionMenu = new InscriptionTableMenu(
                    0, scrollTester.player().getInventory(), ContainerLevelAccess.NULL);
            assertBoundScrollAndRecipe(server, scrollTester, inscriptionMenu, "gargantua_scroll",
                    ModCinematicItems.GARGANTUA_SCROLL.get(), ModCinematicSpells.GARGANTUA.get());
            assertBoundScrollAndRecipe(server, scrollTester, inscriptionMenu, "explosion_scroll",
                    ModCinematicItems.EXPLOSION_SCROLL.get(), ModCinematicSpells.EXPLOSION.get());
            assertBoundScrollAndRecipe(server, scrollTester, inscriptionMenu, "corrupted_zoltraak_scroll",
                    ModCinematicItems.CORRUPTED_ZOLTRAAK_SCROLL.get(), ModCinematicSpells.CORRUPTED_ZOLTRAAK.get());
            assertBoundScrollAndRecipe(server, scrollTester, inscriptionMenu, "corrupted_barrage_scroll",
                    ModCinematicItems.CORRUPTED_BARRAGE_SCROLL.get(), ModCinematicSpells.CORRUPTED_BARRAGE.get());
        }

        private void assertSpellRules(AbstractSpell spell, boolean expectedLooting, boolean expectedCrafting) {
            boolean actualLooting = spell.allowLooting();
            boolean actualCrafting = spell.allowCrafting();
            boolean defaultCrafting = spell.getDefaultConfig().allowCrafting;
            check(defaultCrafting == expectedCrafting
                            && actualLooting == expectedLooting
                            && actualCrafting == expectedCrafting,
                    spell.getSpellId() + " rule mismatch: expected(looting=" + expectedLooting
                            + ", crafting=" + expectedCrafting + ") got(looting=" + actualLooting
                            + ", crafting=" + actualCrafting + ", defaultCrafting=" + defaultCrafting + ")");
        }

        private static boolean tagContainsItem(HolderSet.Named<Item> tag, Item target) {
            for (var holder : tag) {
                if (holder.value() == target) {
                    return true;
                }
            }
            return false;
        }

        private void assertBoundScrollAndRecipe(
                MinecraftServer server,
                SelfTestPlayerHandle scrollTester,
                InscriptionTableMenu inscriptionMenu,
                String recipeName,
                Item scrollItem,
                AbstractSpell expectedSpell
        ) {
            ItemStack legacyStack = scrollItem.getDefaultInstance();
            check(ISpellContainer.isSpellContainer(legacyStack),
                    scrollItem + " default instance must be an ISpellContainer");
            ISpellContainer container = ISpellContainer.get(legacyStack);
            check(container != null && !container.isEmpty(),
                    scrollItem + " default instance must contain a spell");
            SpellData data = container.getSpellAtIndex(0);
            check(data != null && expectedSpell.getSpellId().equals(data.getSpell().getSpellId()),
                    scrollItem + " must bind to " + expectedSpell.getSpellId());
            // Confirm legacy custom scroll class is rejected by ISS InscriptionTableMenu$4 (proving migration is necessary)
            check(!inscriptionMenu.getScrollSlot().mayPlace(legacyStack),
                    scrollItem + " unexpectedly passed InscriptionTableMenu scrollSlot check");

            // Confirm crafting recipe directly outputs genuine inscribable irons_spellbooks:scroll
            ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, recipeName);
            ItemStack recipeResult = Services.PLATFORM.getRecipeResult(server, recipeId);
            check(!recipeResult.isEmpty(), "Missing recipe result for " + recipeId);
            check(recipeResult.is(ItemRegistry.SCROLL.get()),
                    recipeId + " must output irons_spellbooks:scroll, got " + recipeResult.getItem());
            check(ISpellContainer.isSpellContainer(recipeResult),
                    recipeId + " recipe result must satisfy ISpellContainer.isSpellContainer (required for animated model & tooltip)");
            ISpellContainer recipeContainer = ISpellContainer.get(recipeResult);
            check(recipeContainer != null && !recipeContainer.isEmpty(),
                    recipeId + " recipe result missing ISpellContainer");
            SpellData recipeSpell = recipeContainer.getSpellAtIndex(0);
            check(recipeSpell != null && expectedSpell.getSpellId().equals(recipeSpell.getSpell().getSpellId())
                            && recipeSpell.getLevel() == 1,
                    recipeId + " recipe result spell mismatch: " + recipeSpell);
            check(inscriptionMenu.getScrollSlot().mayPlace(recipeResult),
                    recipeId + " recipe result rejected by InscriptionTableMenu scroll slot!");

            // Confirm crafted scroll matches ISpellContainer.createScrollContainer byte-for-byte so stacks merge cleanly
            ItemStack referenceScroll = BoundSpellScrollItem.createVanillaScrollStack(expectedSpell, 1, 1);
            check(Services.PLATFORM.canStacksMerge(recipeResult, referenceScroll),
                    recipeId + " recipe result does not stack cleanly with ISpellContainer.createScrollContainer scroll!");

            // End-to-end inscription into a real SpellBook via InscriptionTableMenu.doInscription(0)
            ItemStack grimoire = new ItemStack(ModCinematicItems.ELDER_SAGE_GRIMOIRE.get());
            ((io.redspace.ironsspellbooks.item.SpellBook) grimoire.getItem()).initializeSpellContainer(grimoire);
            inscriptionMenu.getSpellBookSlot().set(grimoire);
            inscriptionMenu.getScrollSlot().set(recipeResult.copy());
            inscriptionMenu.doInscription(0);
            ItemStack inscribedBook = inscriptionMenu.getSpellBookSlot().getItem();
            SpellData inscribed = ISpellContainer.get(inscribedBook).getSpellAtIndex(0);
            check(inscribed != null && expectedSpell.getSpellId().equals(inscribed.getSpell().getSpellId())
                            && inscribed.getLevel() == 1,
                    recipeId + " failed end-to-end InscriptionTableMenu.doInscription(0): " + inscribed);
            check(inscriptionMenu.getScrollSlot().getItem().isEmpty(),
                    recipeId + " scroll was not consumed after InscriptionTableMenu.doInscription(0)");
            inscriptionMenu.getSpellBookSlot().set(ItemStack.EMPTY);
            inscriptionMenu.getScrollSlot().set(ItemStack.EMPTY);

            // Confirm BoundSpellScrollItem migration preserves upgraded level & stack count (direct + hotbar/offhand Inventory.tick)
            check(scrollItem instanceof BoundSpellScrollItem, scrollItem + " must extend BoundSpellScrollItem");
            ItemStack upgradedLegacy = new ItemStack(scrollItem, 3);
            ISpellContainer.createScrollContainer(expectedSpell, 2, upgradedLegacy);
            ItemStack migrated = ((BoundSpellScrollItem) scrollItem).toVanillaScroll(upgradedLegacy);
            check(migrated.is(ItemRegistry.SCROLL.get()) && migrated.getCount() == 3,
                    scrollItem + " migration failed item/count preservation: " + migrated);
            SpellData migratedData = ISpellContainer.get(migrated).getSpellAtIndex(0);
            check(migratedData != null
                            && expectedSpell.getSpellId().equals(migratedData.getSpell().getSpellId())
                            && migratedData.getLevel() == 2,
                    scrollItem + " migration failed spell/level preservation: " + migratedData);
            check(inscriptionMenu.getScrollSlot().mayPlace(migrated),
                    scrollItem + " migrated scroll rejected by InscriptionTableMenu scroll slot!");

            var inv = scrollTester.player().getInventory();
            ItemStack hotbarLegacy = new ItemStack(scrollItem, 2);
            ISpellContainer.createScrollContainer(expectedSpell, 2, hotbarLegacy);
            ItemStack offhandLegacy = new ItemStack(scrollItem, 1);
            ISpellContainer.createScrollContainer(expectedSpell, 1, offhandLegacy);
            inv.setItem(0, hotbarLegacy);
            inv.offhand.set(0, offhandLegacy);
            inv.tick();
            ItemStack hotbarAfter = inv.getItem(0);
            ItemStack offhandAfter = inv.offhand.get(0);
            check(hotbarAfter.is(ItemRegistry.SCROLL.get()) && hotbarAfter.getCount() == 2
                            && ISpellContainer.get(hotbarAfter).getSpellAtIndex(0).getLevel() == 2,
                    scrollItem + " hotbar Inventory.tick migration failed: " + hotbarAfter);
            check(offhandAfter.is(ItemRegistry.SCROLL.get()) && offhandAfter.getCount() == 1
                            && expectedSpell.getSpellId().equals(ISpellContainer.get(offhandAfter).getSpellAtIndex(0).getSpell().getSpellId()),
                    scrollItem + " offhand Inventory.tick migration failed: " + offhandAfter);
            inv.clearContent();
        }

        // Case 2: PvP Damage Scaling (Single-spot scaling, no mult^2, zero disables)
        private void testPvpDamageScaling() {
            SelfTestPlayerHandle attacker = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaAttacker");
            SelfTestPlayerHandle victim = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaVictim");
            IronGolem mob = track(spawnDummyGolem(this.level, this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY(), this.arenaOrigin.getZ() + 0.5));

            victim.player().setHealth(victim.player().getMaxHealth());
            mob.setHealth(mob.getMaxHealth());

            ZoltraakCinematicConfig.PVP_DAMAGE_MULTIPLIER.set(0.25d);
            DamageSource pvpSrc = this.level.damageSources().indirectMagic(attacker.player(), attacker.player());

            float victimBefore = victim.player().getHealth();
            boolean pvpHit = ZoltraakDamage.applyToHitEntity(victim.player(), victim.player(), 20.0f, pvpSrc, null, true);
            check(pvpHit, "PvP hit at 0.25x should succeed");
            float pvpDealt = victimBefore - victim.player().getHealth();
            check(Math.abs(pvpDealt - 5.0f) <= 0.25f,
                    "Expected ~5.0 PvP damage at 0.25x (no mult^2), got " + pvpDealt);

            float mobBefore = mob.getHealth();
            boolean mobHit = ZoltraakDamage.applyToHitEntity(mob, mob, 20.0f, pvpSrc, null, true);
            check(mobHit, "Mob hit should succeed");
            float mobDealt = mobBefore - mob.getHealth();
            check(Math.abs(mobDealt - 20.0f) <= 0.25f,
                    "Expected ~20.0 PvE damage on mob, got " + mobDealt);

            // castByPlayer offline-caster protection (source without Player entity)
            DamageSource offlineSrc = this.level.damageSources().magic();
            float beforeOffline = victim.player().getHealth();
            boolean offlineHit = ZoltraakDamage.applyToHitEntity(victim.player(), victim.player(), 20.0f, offlineSrc, null, true, true);
            check(offlineHit, "Offline castByPlayer PvP hit should succeed");
            float offlineDealt = beforeOffline - victim.player().getHealth();
            check(Math.abs(offlineDealt - 5.0f) <= 0.25f,
                    "Expected ~5.0 PvP damage with castByPlayer=true, got " + offlineDealt);

            // 0.0x disables PvP damage cleanly
            ZoltraakCinematicConfig.PVP_DAMAGE_MULTIPLIER.set(0.0d);
            float beforeZero = victim.player().getHealth();
            boolean zeroHit = ZoltraakDamage.applyToHitEntity(victim.player(), victim.player(), 20.0f, pvpSrc, null, true);
            check(!zeroHit && Math.abs(victim.player().getHealth() - beforeZero) < 0.001f,
                    "0.0x pvpDamageMultiplier must return false and deal 0 damage");
        }

        // Case 3: DefenseBarrierAbsorbEvent & DefenseBarrierBreakEvent (incl. Forge LivingAttack -> LivingHurt handoff)
        private void testBarrierAbsorbAndBreakEvents() {
            ZoltraakCinematicConfig.BARRIER_BLOCK_MAGIC.set(true);
            ZoltraakCinematicConfig.BARRIER_HP_SCALE.set(1.0d);
            IronGolem ownerMob = track(spawnDummyGolem(this.level, this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY(), this.arenaOrigin.getZ() + 0.5));
            ownerMob.setHealth(100.0f);

            DefenseBarrierEntity barrier = track(DefenseBarrierEntity.create(
                    this.level, ownerMob, 50.0f, DefenseBarrierEntity.MODE_DOME, 240));
            this.level.addFreshEntity(barrier);
            check(DefenseBarrierEntity.hasActiveBarriers(this.level), "Barrier should register in ACTIVE_BARRIERS on tick 0");

            AtomicInteger absorbCalls = new AtomicInteger();
            AtomicInteger breakCalls = new AtomicInteger();
            final boolean[] cancelAbsorb = {true};
            final float[] overrideAbsorb = {-1.0f};

            Object listener = new Object() {
                @SubscribeEvent
                public void onAbsorb(DefenseBarrierAbsorbEvent event) {
                    if (event.getBarrier() != barrier) return;
                    absorbCalls.incrementAndGet();
                    if (cancelAbsorb[0]) {
                        event.setCanceled(true);
                    } else if (overrideAbsorb[0] >= 0.0f) {
                        event.setAbsorbAmount(overrideAbsorb[0]);
                    }
                }

                @SubscribeEvent
                public void onBreak(DefenseBarrierBreakEvent event) {
                    if (event.getBarrier() == barrier) {
                        breakCalls.incrementAndGet();
                    }
                }
            };
            registerListener(listener);

            SelfTestPlayerHandle attacker = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaBarrierAtk");
            attacker.player().setPos(this.arenaOrigin.getX() + 8.5, this.arenaOrigin.getY(), this.arenaOrigin.getZ() + 0.5);
            DamageSource hitSrc = this.level.damageSources().indirectMagic(attacker.player(), attacker.player());

            // 3a: Canceled absorb -> fires ONCE (critical Forge 1.20.1 handoff lock), barrier HP intact, mob takes full 10 dmg
            float capBefore = barrier.capacity();
            float hpBefore = ownerMob.getHealth();
            ownerMob.invulnerableTime = 0;
            ownerMob.hurt(hitSrc, 10.0f);
            check(absorbCalls.get() == 1, "Canceled DefenseBarrierAbsorbEvent must fire exactly once, got " + absorbCalls.get());
            check(Math.abs(barrier.capacity() - capBefore) < 0.01f, "Canceled absorb must not drain barrier HP");
            check(Math.abs((hpBefore - ownerMob.getHealth()) - 10.0f) <= 0.25f,
                    "Canceled absorb must pass full 10.0 damage, took " + (hpBefore - ownerMob.getHealth()));

            // 3b: Reduced absorbAmount (4.0 of 10.0) -> fires ONCE, barrier loses 4.0, mob takes 6.0
            absorbCalls.set(0);
            cancelAbsorb[0] = false;
            overrideAbsorb[0] = 4.0f;
            capBefore = barrier.capacity();
            hpBefore = ownerMob.getHealth();
            ownerMob.invulnerableTime = 0;
            ownerMob.hurt(hitSrc, 10.0f);
            check(absorbCalls.get() == 1, "Reduced DefenseBarrierAbsorbEvent must fire exactly once, got " + absorbCalls.get());
            check(Math.abs((capBefore - barrier.capacity()) - 4.0f) <= 0.05f,
                    "Expected 4.0 barrier drain, got " + (capBefore - barrier.capacity()));
            check(Math.abs((hpBefore - ownerMob.getHealth()) - 6.0f) <= 0.25f,
                    "Expected 6.0 bleed-through damage, got " + (hpBefore - ownerMob.getHealth()));

            // 3c: Shatter barrier -> DefenseBarrierBreakEvent fires once
            overrideAbsorb[0] = -1.0f;
            ownerMob.invulnerableTime = 0;
            ownerMob.hurt(hitSrc, 200.0f);
            check(breakCalls.get() == 1, "DefenseBarrierBreakEvent must fire once on shatter, got " + breakCalls.get());
            check(!barrier.active(), "Barrier must become inactive after shattering");
        }

        // Case 4: ZoltraakBeamImpactEvent (cancel, modify, mid-air firing, and splashRadius = 0.0 NaN guard)
        private static final class BeamTestState {
            int subPhase = 0; // 0 = canceled beam, 1 = modified + zero-splash + mid-air
            final AtomicInteger impactCalls = new AtomicInteger();
            final AtomicInteger midAirCalls = new AtomicInteger();
            IronGolem target;
            IronGolem splashTarget;
            DefenseBarrierEntity barrier;
            BlockPos wallPos;
            float barrierCapBefore;
            float targetHpBefore;
        }

        private boolean tickBeamCase() {
            if (this.beamState == null) {
                try {
                    this.beamState = new BeamTestState();
                    ZoltraakCinematicConfig.BEAM_CHARGE_TICKS.set(8);
                    ZoltraakCinematicConfig.BEAM_BREAK_BLOCKS.set(true);
                    ZoltraakCinematicConfig.BARRIER_BLOCK_MAGIC.set(true);
                    ZoltraakCinematicConfig.PROTECT_ALLIES.set(false);
                    this.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, this.level.getServer());

                    // Sub-phase 0: Cancel ZoltraakBeamImpactEvent -> barrier, wall, and target all untouched across pulse ticks
                    SelfTestPlayerHandle caster = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaBeam1");
                    double bx = this.arenaOrigin.getX() + 0.5;
                    double by = this.arenaOrigin.getY();
                    double bz = this.arenaOrigin.getZ() + 0.5;
                    caster.player().setPos(bx, by, bz);
                    caster.player().setYRot(0.0f);
                    caster.player().setXRot(0.0f);
                    caster.player().yRotO = 0.0f;
                    caster.player().xRotO = 0.0f;

                    Vec3 anchor = ZoltraakCinematicBeamEntity.getStaffAnchorPos(caster.player(), 1.0f);
                    IronGolem target = track(spawnDummyGolem(this.level, anchor.x, anchor.y - 1.2, anchor.z + 6.0));
                    target.setHealth(100.0f);
                    IronGolem splashTarget = track(spawnDummyGolem(this.level, anchor.x + 3.2, anchor.y - 1.2, anchor.z + 9.2));
                    splashTarget.setHealth(100.0f);
                    DefenseBarrierEntity barrier = track(DefenseBarrierEntity.create(
                            this.level, target, 40.0f, DefenseBarrierEntity.MODE_DOME, 240));
                    this.level.addFreshEntity(barrier);
                    BlockPos wallCenter = BlockPos.containing(anchor.x, anchor.y, anchor.z + 10.0);
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            setTempBlock(wallCenter.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
                        }
                    }

                    this.beamState.target = target;
                    this.beamState.splashTarget = splashTarget;
                    this.beamState.barrier = barrier;
                    this.beamState.wallPos = wallCenter;
                    this.beamState.barrierCapBefore = barrier.capacity();
                    this.beamState.targetHpBefore = target.getHealth();

                    BeamTestState st = this.beamState;
                    registerListener(new Object() {
                        @SubscribeEvent
                        public void onBeamImpact(ZoltraakBeamImpactEvent event) {
                            if (st.subPhase == 0) {
                                st.impactCalls.incrementAndGet();
                                event.setCanceled(true);
                            } else if (st.subPhase == 1) {
                                if (!event.isDidImpact()) {
                                    st.midAirCalls.incrementAndGet();
                                } else {
                                    st.impactCalls.incrementAndGet();
                                    event.setDamage(15.0f);
                                    event.setSplashRadius(0.0d);
                                    event.setAllowBlockBreaking(false);
                                }
                            } else if (st.subPhase == 2) {
                                event.setDamage(14.0f);
                                event.setSplashRadius(0.0d);
                                event.setAllowBlockBreaking(false);
                            }
                        }

                        @SubscribeEvent
                        public void onBarrierAbsorb(DefenseBarrierAbsorbEvent event) {
                            if (st.subPhase == 2 && event.getBarrier() == st.barrier) {
                                event.setCanceled(true);
                            }
                        }
                    });

                    ZoltraakCinematicBeamEntity beam = track(new ZoltraakCinematicBeamEntity(this.level, caster.player(), 30.0f, 32.0f));
                    this.level.addFreshEntity(beam);
                    this.waitTicks = 18;
                } catch (Throwable t) {
                    fail("beam_impact_event_and_zero_splash", String.valueOf(t.getMessage()));
                    this.beamState = null;
                    cleanupStepResources();
                    this.stage = 4;
                }
                return false;
            }

            if (--this.waitTicks > 0) {
                return false;
            }

            boolean finished = true;
            try {
                if (this.beamState.subPhase == 0) {
                    check(this.beamState.impactCalls.get() == 1,
                            "Canceled ZoltraakBeamImpactEvent should fire once, got " + this.beamState.impactCalls.get());
                    check(Math.abs(this.beamState.barrier.capacity() - this.beamState.barrierCapBefore) < 0.01f,
                            "Canceled beam must not drain barrier HP");
                    check(Math.abs(this.beamState.target.getHealth() - this.beamState.targetHpBefore) < 0.01f,
                            "Canceled beam must deal 0 damage across pulse ticks");
                    check(this.level.getBlockState(this.beamState.wallPos).is(Blocks.STONE),
                            "Canceled beam must not break stone wall");

                    // Start sub-phase 1: Modified damage=15, splashRadius=0.0 (NaN guard), allowBlockBreaking=false + mid-air beam
                    this.beamState.barrier.discard();
                    this.beamState.impactCalls.set(0);
                    this.beamState.subPhase = 1;
                    this.beamState.target.setHealth(100.0f);
                    this.beamState.targetHpBefore = 100.0f;

                    SelfTestPlayerHandle caster2 = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaBeam2");
                    double bx = this.arenaOrigin.getX() + 0.5;
                    double by = this.arenaOrigin.getY();
                    double bz = this.arenaOrigin.getZ() + 0.5;
                    caster2.player().setPos(bx, by, bz);
                    caster2.player().setYRot(0.0f);
                    caster2.player().setXRot(0.0f);
                    caster2.player().yRotO = 0.0f;
                    caster2.player().xRotO = 0.0f;
                    ZoltraakCinematicBeamEntity beam2 = track(new ZoltraakCinematicBeamEntity(this.level, caster2.player(), 30.0f, 32.0f));
                    this.level.addFreshEntity(beam2);

                    // Mid-air beam aimed straight up (-85 pitch) -> must fire ZoltraakBeamImpactEvent with didImpact=false
                    SelfTestPlayerHandle skyCaster = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaBeamSky");
                    skyCaster.player().setPos(bx + 12.0, by, bz);
                    skyCaster.player().setYRot(0.0f);
                    skyCaster.player().setXRot(-85.0f);
                    skyCaster.player().yRotO = 0.0f;
                    skyCaster.player().xRotO = -85.0f;
                    ZoltraakCinematicBeamEntity skyBeam = track(new ZoltraakCinematicBeamEntity(this.level, skyCaster.player(), 20.0f, 32.0f));
                    this.level.addFreshEntity(skyBeam);

                    this.waitTicks = 18;
                    finished = false;
                    return false;
                }

                if (this.beamState.subPhase == 1) {
                    // Verify sub-phase 1
                    check(this.beamState.impactCalls.get() == 1,
                            "Modified beam impact event should fire once, got " + this.beamState.impactCalls.get());
                    check(this.beamState.midAirCalls.get() == 1,
                            "Mid-air beam should fire ZoltraakBeamImpactEvent with didImpact=false, got " + this.beamState.midAirCalls.get());
                    float targetHp = this.beamState.target.getHealth();
                    float splashHp = this.beamState.splashTarget.getHealth();
                    check(Float.isFinite(targetHp) && Float.isFinite(splashHp),
                            "Target HPs must remain finite (zero NaN when splashRadius == 0.0)");
                    check(Math.abs((this.beamState.targetHpBefore - targetHp) - 15.0f) <= 0.5f,
                            "Expected ~15.0 modified beam damage, dealt " + (this.beamState.targetHpBefore - targetHp));
                    check(Math.abs(splashHp - 100.0f) < 0.01f,
                            "splashRadius=0.0 must deal 0 splash damage to nearby off-axis target, hp=" + splashHp);
                    check(this.level.getBlockState(this.beamState.wallPos).is(Blocks.STONE),
                            "allowBlockBreaking=false must preserve stone wall");

                    // Start sub-phase 2: Canceled DefenseBarrierAbsorbEvent MUST allow beam to pass through barrier & hit target
                    this.beamState.subPhase = 2;
                    this.beamState.target.setHealth(100.0f);
                    this.beamState.targetHpBefore = 100.0f;
                    DefenseBarrierEntity bypassBarrier = track(DefenseBarrierEntity.create(
                            this.level, this.beamState.target, 80.0f, DefenseBarrierEntity.MODE_DOME, 240));
                    this.level.addFreshEntity(bypassBarrier);
                    this.beamState.barrier = bypassBarrier;
                    this.beamState.barrierCapBefore = bypassBarrier.capacity();

                    SelfTestPlayerHandle caster3 = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaBeam3");
                    double bx = this.arenaOrigin.getX() + 0.5;
                    double by = this.arenaOrigin.getY();
                    double bz = this.arenaOrigin.getZ() + 0.5;
                    caster3.player().setPos(bx, by, bz);
                    caster3.player().setYRot(0.0f);
                    caster3.player().setXRot(0.0f);
                    caster3.player().yRotO = 0.0f;
                    caster3.player().xRotO = 0.0f;
                    ZoltraakCinematicBeamEntity beam3 = track(new ZoltraakCinematicBeamEntity(this.level, caster3.player(), 30.0f, 32.0f));
                    this.level.addFreshEntity(beam3);

                    this.waitTicks = 18;
                    finished = false;
                    return false;
                }

                // Verify sub-phase 2: barrier HP untouched AND target behind barrier received full 14.0 beam damage
                check(Math.abs(this.beamState.barrier.capacity() - this.beamState.barrierCapBefore) < 0.01f,
                        "Canceled DefenseBarrierAbsorbEvent must leave barrier HP untouched");
                float bypassDealt = this.beamState.targetHpBefore - this.beamState.target.getHealth();
                check(Math.abs(bypassDealt - 14.0f) <= 0.5f,
                        "Canceled DefenseBarrierAbsorbEvent must let beam pass through to target (expected ~14.0), dealt " + bypassDealt);
                pass("beam_impact_event_and_zero_splash", "cancel + modify + zero-splash NaN-free + mid-air + barrier-bypass verified");
            } catch (Throwable t) {
                fail("beam_impact_event_and_zero_splash", t.getMessage() != null ? t.getMessage() : t.toString());
            } finally {
                if (finished) {
                    this.beamState = null;
                    cleanupStepResources();
                    this.stage = 4;
                }
            }
            return false;
        }

        // Case 5: ExplosionDetonateEvent multi-tick CraterJob slice parity
        private static final class ExplosionTestState {
            final AtomicInteger calls = new AtomicInteger();
            boolean casterMatched = false;
            SelfTestPlayerHandle caster;
            BlockPos minPlatform;
            BlockPos maxPlatform;
            int initialStoneCount;
        }

        private boolean tickExplosionCase() {
            if (this.explosionState == null) {
                try {
                    this.explosionState = new ExplosionTestState();
                    ZoltraakCinematicConfig.EXPLOSION_BREAK_BLOCKS.set(true);
                    ZoltraakCinematicConfig.EXPLOSION_VOLCANIC_CRATER.set(true);
                    ZoltraakCinematicConfig.EXPLOSION_ANIMATION_SCALE.set(0.5d);
                    this.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, this.level.getServer());

                    BlockPos center = this.arenaOrigin.offset(0, 0, 24);
                    BlockPos minP = center.offset(-5, -5, -5);
                    BlockPos maxP = center.offset(5, 1, 5);
                    // Cover up to center.y + 7 so carveCraterSlice upper bound (center.y + 6) is completely restored
                    saveBlockRegion(minP.offset(-2, -2, -2), maxP.offset(2, 6, 2));

                    int stones = 0;
                    for (int x = minP.getX(); x <= maxP.getX(); x++) {
                        for (int y = minP.getY(); y <= maxP.getY(); y++) {
                            for (int z = minP.getZ(); z <= maxP.getZ(); z++) {
                                this.level.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState(), 2);
                                stones++;
                            }
                        }
                    }
                    this.explosionState.minPlatform = minP;
                    this.explosionState.maxPlatform = maxP;
                    this.explosionState.initialStoneCount = stones;

                    SelfTestPlayerHandle caster = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaExp");
                    this.explosionState.caster = caster;

                    ExplosionTestState st = this.explosionState;
                    registerListener(new Object() {
                        @SubscribeEvent
                        public void onDetonate(ExplosionDetonateEvent event) {
                            st.calls.incrementAndGet();
                            if (st.caster != null && event.getCaster() == st.caster.player()) {
                                st.casterMatched = true;
                            }
                            event.setRadius(7.0f);
                            event.setBreakBlocks(true);
                            event.setVolcanicCrater(false);
                        }
                    });

                    Vec3 targetVec = new Vec3(center.getX() + 0.5, center.getY() + 1.5, center.getZ() + 0.5);
                    ExplosionMagicEntity exp = track(new ExplosionMagicEntity(
                            this.level, caster.player(), targetVec.add(0, 12, -12), targetVec, 100.0f));
                    this.level.addFreshEntity(exp);
                    this.waitTicks = 28; // detonateTick (~14) + 8 crater slices + margin
                } catch (Throwable t) {
                    fail("explosion_detonate_event_slices", String.valueOf(t.getMessage()));
                    if (this.explosionState != null) {
                        this.explosionState.caster = null;
                    }
                    this.explosionState = null;
                    cleanupStepResources();
                    this.stage = 5;
                }
                return false;
            }

            if (--this.waitTicks > 0) {
                return false;
            }

            try {
                check(this.explosionState.calls.get() == 1,
                        "ExplosionDetonateEvent should fire once, got " + this.explosionState.calls.get());
                check(this.explosionState.casterMatched,
                        "ExplosionDetonateEvent.getCaster() must resolve to QaFakePlayer via cachedFakeOwner");
                int remainingStone = 0;
                int volcanicCount = 0;
                    BlockPos minCheck = this.explosionState.minPlatform.offset(-2, -2, -2);
                    BlockPos maxCheck = this.explosionState.maxPlatform.offset(2, 6, 2);
                for (int x = minCheck.getX(); x <= maxCheck.getX(); x++) {
                    for (int y = minCheck.getY(); y <= maxCheck.getY(); y++) {
                        for (int z = minCheck.getZ(); z <= maxCheck.getZ(); z++) {
                            BlockState bs = this.level.getBlockState(new BlockPos(x, y, z));
                            if (bs.is(Blocks.STONE)) {
                                remainingStone++;
                            } else if (bs.is(Blocks.MAGMA_BLOCK) || bs.is(Blocks.BLACKSTONE)
                                    || bs.is(Blocks.BASALT) || bs.is(Blocks.FIRE)) {
                                volcanicCount++;
                            }
                        }
                    }
                }
                int carved = this.explosionState.initialStoneCount - remainingStone;
                check(carved > 0, "Crater carving should remove at least 1 stone block, carved=" + carved);
                check(volcanicCount == 0,
                        "Multi-tick CraterJob must honor event.setVolcanicCrater(false), found volcanic blocks=" + volcanicCount);
                pass("explosion_detonate_event_slices", "carved=" + carved + " volcanicBlocks=0");
            } catch (Throwable t) {
                fail("explosion_detonate_event_slices", t.getMessage() != null ? t.getMessage() : t.toString());
            } finally {
                if (this.explosionState != null) {
                    this.explosionState.caster = null;
                }
                this.explosionState = null;
                cleanupStepResources();
                this.stage = 5;
            }
            return false;
        }

        // Case 6: GargantuaDetonateEvent (modify + cancel)
        private static final class GargantuaTestState {
            final AtomicInteger calls = new AtomicInteger();
            final AtomicInteger casterMatches = new AtomicInteger();
            SelfTestPlayerHandle caster;
            GargantuaEntity modifiedHole;
            GargantuaEntity canceledHole;
            IronGolem modTarget;
            IronGolem cancelTarget;
        }

        private boolean tickGargantuaCase() {
            if (this.gargantuaState == null) {
                try {
                    this.gargantuaState = new GargantuaTestState();
                    ZoltraakCinematicConfig.PROTECT_ALLIES.set(false);
                    SelfTestPlayerHandle caster = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaGarg");
                    this.gargantuaState.caster = caster;

                    Vec3 c1 = new Vec3(this.arenaOrigin.getX() - 20.0, this.arenaOrigin.getY() + 10.0, this.arenaOrigin.getZ());
                    Vec3 c2 = new Vec3(this.arenaOrigin.getX() + 20.0, this.arenaOrigin.getY() + 10.0, this.arenaOrigin.getZ());
                    Vec3 axis = new Vec3(0.0, 1.0, 0.0);

                    // Short custom lifetime = 70 ticks -> blastTick = 61 ticks
                    GargantuaEntity gMod = track(new GargantuaEntity(this.level, caster.player(), c1, axis, 500.0f, 70));
                    GargantuaEntity gCan = track(new GargantuaEntity(this.level, caster.player(), c2, axis, 500.0f, 70));
                    IronGolem tMod = track(spawnDummyGolem(this.level, c1.x + 6.0, c1.y, c1.z));
                    IronGolem tCan = track(spawnDummyGolem(this.level, c2.x + 6.0, c2.y, c2.z));
                    tMod.setHealth(100.0f);
                    tCan.setHealth(100.0f);
                    // Guard against tidal pull killing targets before Supernova detonation tick
                    tMod.setInvulnerable(true);
                    tCan.setInvulnerable(true);

                    this.gargantuaState.modifiedHole = gMod;
                    this.gargantuaState.canceledHole = gCan;
                    this.gargantuaState.modTarget = tMod;
                    this.gargantuaState.cancelTarget = tCan;

                    GargantuaTestState st = this.gargantuaState;
                    registerListener(new Object() {
                        @SubscribeEvent
                        public void onGargDetonate(GargantuaDetonateEvent event) {
                            if (event.getGargantua() == st.modifiedHole) {
                                st.calls.incrementAndGet();
                                if (st.caster != null && event.getCaster() == st.caster.player()) {
                                    st.casterMatches.incrementAndGet();
                                }
                                st.modTarget.setInvulnerable(false);
                                st.modTarget.setHealth(100.0f);
                                st.modTarget.setPos(st.modifiedHole.getX() + 2.0, st.modifiedHole.getY(), st.modifiedHole.getZ());
                                event.setBlastDamage(25.0f);
                                event.setBlastRadius(24.0d);
                            } else if (event.getGargantua() == st.canceledHole) {
                                st.calls.incrementAndGet();
                                if (st.caster != null && event.getCaster() == st.caster.player()) {
                                    st.casterMatches.incrementAndGet();
                                }
                                st.cancelTarget.setInvulnerable(false);
                                st.cancelTarget.setHealth(100.0f);
                                st.cancelTarget.setPos(st.canceledHole.getX() + 2.0, st.canceledHole.getY(), st.canceledHole.getZ());
                                event.setCanceled(true);
                            }
                        }
                    });

                    this.level.addFreshEntity(gMod);
                    this.level.addFreshEntity(gCan);
                    this.waitTicks = 76;
                } catch (Throwable t) {
                    fail("gargantua_detonate_event", String.valueOf(t.getMessage()));
                    if (this.gargantuaState != null) {
                        this.gargantuaState.caster = null;
                    }
                    this.gargantuaState = null;
                    cleanupStepResources();
                    this.stage = 6;
                }
                return false;
            }

            if (--this.waitTicks > 0) {
                return false;
            }

            try {
                check(this.gargantuaState.calls.get() == 2,
                        "Expected 2 GargantuaDetonateEvent calls (modify + cancel), got " + this.gargantuaState.calls.get());
                check(this.gargantuaState.casterMatches.get() == 2,
                        "GargantuaDetonateEvent.getCaster() must resolve to QaFakePlayer via cachedFakeOwner on both holes, matched="
                                + this.gargantuaState.casterMatches.get());
                float modDealt = 100.0f - this.gargantuaState.modTarget.getHealth();
                check(modDealt > 5.0f && modDealt <= 30.0f,
                        "Modified Gargantua Supernova should deal <=25 scaled damage, dealt " + modDealt);
                float canDealt = 100.0f - this.gargantuaState.cancelTarget.getHealth();
                check(canDealt < 0.01f,
                        "Canceled Gargantua Supernova must deal 0 damage, dealt " + canDealt);
                pass("gargantua_detonate_event", "modifiedDealt=" + String.format(Locale.ROOT, "%.1f", modDealt) + " canceledDealt=0");
            } catch (Throwable t) {
                fail("gargantua_detonate_event", t.getMessage() != null ? t.getMessage() : t.toString());
            } finally {
                if (this.gargantuaState != null) {
                    this.gargantuaState.caster = null;
                }
                this.gargantuaState = null;
                cleanupStepResources();
                this.stage = 6;
            }
            return false;
        }

        // Case 7: FlightManaDrainEvent (instant tick 0 firing, 20-tick cache, cancel = 0 drain) & Dimension Blacklist
        private void testFlightManaDrainAndBlacklist() {
            ZoltraakCinematicConfig.EMPTY_MANA_SAFE_TICKS.set(80);
            SelfTestPlayerHandle flyer = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaFlyer");
            ServerPlayer p = flyer.player();
            try {
                p.setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 10.0, this.arenaOrigin.getZ() + 0.5);
                p.setOnGround(false);

                MagicData magicData = MagicData.getPlayerMagicData(p);
                // Default fresh player MAX_MANA is 100.0; set within cap so MagicData does not clamp it before tick
                magicData.setMana(80.0f);
                float manaBefore = magicData.getMana();
                check(manaBefore >= 79.0f, "Expected >=79 initial mana within default cap, got " + manaBefore);
                p.addEffect(new MobEffectInstance(ModCinematicMobEffects.FLIGHT, 200, 0, false, false, true));
                FlightController.enableFlight(p);

                AtomicInteger drainCalls = new AtomicInteger();
                registerListener(new Object() {
                    @SubscribeEvent
                    public void onFlightDrain(FlightManaDrainEvent event) {
                        if (event.getPlayer() == p) {
                            drainCalls.incrementAndGet();
                            event.setCanceled(true);
                        }
                    }
                });

                // Must fire IMMEDIATELY on first tick (zero 19-tick gap) and cache across next ticks
                FlightController.onServerPlayerTick(p);
                check(drainCalls.get() == 1,
                        "FlightManaDrainEvent must fire immediately on first flight tick, got " + drainCalls.get());
                check(Math.abs(magicData.getMana() - manaBefore) < 0.01f,
                        "Canceled FlightManaDrainEvent must drain 0 mana, before=" + manaBefore + " remaining=" + magicData.getMana());

                for (int i = 0; i < 5; i++) {
                    FlightController.onServerPlayerTick(p);
                }
                check(drainCalls.get() == 1,
                        "FlightManaDrainEvent should stay cached within 20-tick window, calls=" + drainCalls.get());

                // Now add current dimension to disabledFlightDimensions -> auto-disables Flight + grants Slow Falling
                String dimStr = this.level.dimension().location().toString();
                ZoltraakCinematicConfig.DISABLED_FLIGHT_DIMENSIONS.set(Collections.singletonList(dimStr));
                ZoltraakCinematicConfig.invalidateCaches();
                flyer.capturedMessages().clear();
                FlightController.onServerPlayerTick(p);

                check(!p.hasEffect(ModCinematicMobEffects.FLIGHT),
                        "Flight effect must be removed inside disabledFlightDimensions");
                check(p.hasEffect(MobEffects.SLOW_FALLING),
                        "Slow Falling safety buff must be granted when Flight is auto-disabled");
                check(!flyer.capturedMessages().isEmpty(),
                        "Player must receive disabledFlightDimensions notification");

                // Verify third-party flight mod compatibility: pre-existing mayfly (e.g. Angel Ring / Jetpack)
                // must NOT be stripped when Zoltraak Flight Magic is enabled and then disabled!
                p.getAbilities().mayfly = true;
                p.getAbilities().flying = true;
                FlightController.enableFlight(p);
                FlightController.disableFlight(p);
                check(p.getAbilities().mayfly,
                        "FlightController.disableFlight must preserve pre-existing mayfly granted by third-party flight mods");
                p.getAbilities().mayfly = false;
                p.getAbilities().flying = false;
            } finally {
                FlightController.onPlayerLoggedOut(p);
            }
        }

        // Case 8: QualUnsealEvent (denyMessage + cancel + allow) & QualPhaseChangeEvent (1->2->3->4)
        private static final class QualTestState {
            final List<Integer> phases = new ArrayList<>();
            QualBossEntity boss;
            int step = 0;
        }

        private boolean tickQualCase() {
            if (this.qualState == null) {
                try {
                    this.qualState = new QualTestState();
                    BlockPos stonePos = this.arenaOrigin.offset(0, 0, -12);
                    setTempBlock(stonePos, ModCinematicBlocks.QUAL_SEALING_STONE.get().defaultBlockState());
                    BlockEntity be = this.level.getBlockEntity(stonePos);
                    check(be instanceof QualSealingStoneBlockEntity, "QualSealingStoneBlockEntity must exist at placed stone");
                    QualSealingStoneBlockEntity tile = (QualSealingStoneBlockEntity) be;

                    SelfTestPlayerHandle playerHandle = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaUnseal");
                    AtomicInteger unsealCalls = new AtomicInteger();
                    final boolean[] deny = {true};
                    QualTestState st = this.qualState;

                    registerListener(new Object() {
                        @SubscribeEvent
                        public void onUnseal(QualUnsealEvent event) {
                            if (stonePos.equals(event.getPos())) {
                                unsealCalls.incrementAndGet();
                                if (deny[0]) {
                                    event.setDenyMessage(Component.literal("QA_UNSEAL_DENIED"));
                                    event.setCanceled(true);
                                }
                            }
                        }

                        @SubscribeEvent
                        public void onPhase(QualPhaseChangeEvent event) {
                            if (event.getQual() == st.boss) {
                                st.phases.add(event.getNewPhase());
                            }
                        }
                    });

                    boolean canceledResult = QualUnsealHelper.tryStartUnseal(this.level, stonePos, playerHandle.player(), tile);
                    check(!canceledResult && !tile.isUnsealing(), "Canceled QualUnsealEvent must block unsealing");
                    check(unsealCalls.get() == 1, "QualUnsealEvent should fire once on cancel, got " + unsealCalls.get());
                    check(formatMessages(playerHandle.capturedMessages()).contains("QA_UNSEAL_DENIED"),
                            "Player must receive QualUnsealEvent denyMessage");

                    deny[0] = false;
                    boolean allowedResult = QualUnsealHelper.tryStartUnseal(this.level, stonePos, playerHandle.player(), tile);
                    check(allowedResult && tile.isUnsealing(), "Allowed QualUnsealEvent must start unsealing");

                    // Spawn Qual Boss and drive HP thresholds across phases 1 -> 2 -> 3 -> 4
                    QualBossEntity qual = track(ModCinematicEntities.QUAL_BOSS.get().create(this.level));
                    check(qual != null, "Failed to create QualBossEntity");
                    qual.moveTo(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 6.0, this.arenaOrigin.getZ() - 12.0, 0.0f, 0.0f);
                    qual.initializeHealthScaling();
                    this.level.addFreshEntity(qual);
                    this.qualState.boss = qual;
                    qual.setHealth(qual.getMaxHealth() * 0.70f);
                    this.qualState.step = 1;
                    this.waitTicks = 3;
                } catch (Throwable t) {
                    fail("qual_unseal_and_phase_events", String.valueOf(t.getMessage()));
                    this.qualState = null;
                    cleanupStepResources();
                    this.stage = 8;
                }
                return false;
            }

            if (--this.waitTicks > 0) {
                return false;
            }

            boolean finished = true;
            try {
                QualBossEntity qual = this.qualState.boss;
                if (this.qualState.step == 1) {
                    qual.setHealth(qual.getMaxHealth() * 0.35f);
                    this.qualState.step = 2;
                    this.waitTicks = 3;
                    finished = false;
                    return false;
                }
                if (this.qualState.step == 2) {
                    qual.setHealth(qual.getMaxHealth() * 0.15f);
                    this.qualState.step = 3;
                    this.waitTicks = 3;
                    finished = false;
                    return false;
                }
                check(this.qualState.phases.contains(2) && this.qualState.phases.contains(3) && this.qualState.phases.contains(4),
                        "QualPhaseChangeEvent must fire for phases 2, 3, 4; observed=" + this.qualState.phases);
                pass("qual_unseal_and_phase_events", "unseal deny+allow & phases=" + this.qualState.phases);
            } catch (Throwable t) {
                fail("qual_unseal_and_phase_events", t.getMessage() != null ? t.getMessage() : t.toString());
            } finally {
                if (finished) {
                    this.qualState = null;
                    cleanupStepResources();
                    this.stage = 8;
                }
            }
            return false;
        }

        // Case 9: Dimension Blacklists (Survival vs Creative vs Qual Boss) & Active Ultimate Caps
        private void testDimensionRulesAndActiveCaps() {
            String dimStr = this.level.dimension().location().toString();
            SelfTestPlayerHandle player = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaRules");
            MagicData md = MagicData.getPlayerMagicData(player.player());

            ZoltraakCinematicSpell zoltraak = (ZoltraakCinematicSpell) ModCinematicSpells.ZOLTRAAK.get();
            GargantuaSpell gargSpell = (GargantuaSpell) ModCinematicSpells.GARGANTUA.get();
            ExplosionSpell expSpell = (ExplosionSpell) ModCinematicSpells.EXPLOSION.get();

            // Dimension blacklist blocks non-Creative player, allows Creative player, never blocks Qual Boss
            ZoltraakCinematicConfig.DISABLED_SPELL_DIMENSIONS.set(Collections.singletonList(dimStr));
            ZoltraakCinematicConfig.invalidateCaches();
            player.setCreativeMode().accept(false);
            check(!zoltraak.checkPreCastConditions(this.level, 1, player.player(), md),
                    "disabledSpellDimensions must block Survival player pre-cast");

            player.setCreativeMode().accept(true);
            check(zoltraak.checkPreCastConditions(this.level, 1, player.player(), md),
                    "Creative player must bypass disabledSpellDimensions");

            QualBossEntity qual = track(ModCinematicEntities.QUAL_BOSS.get().create(this.level));
            check(qual != null && zoltraak.checkPreCastConditions(this.level, 1, qual, new MagicData(true)),
                    "Qual Boss must NOT be silenced by disabledSpellDimensions");

            // Test disabledUltimateDimensions specifically (blocks Ultimates for Survival, allows normal spells)
            ZoltraakCinematicConfig.DISABLED_SPELL_DIMENSIONS.set(Collections.emptyList());
            ZoltraakCinematicConfig.DISABLED_ULTIMATE_DIMENSIONS.set(Collections.singletonList(dimStr));
            ZoltraakCinematicConfig.invalidateCaches();
            player.setCreativeMode().accept(false);
            check(zoltraak.checkPreCastConditions(this.level, 1, player.player(), md),
                    "disabledUltimateDimensions must NOT block general Zoltraak spell");
            check(!gargSpell.checkPreCastConditions(this.level, 1, player.player(), md),
                    "disabledUltimateDimensions must block Survival Gargantua pre-cast");
            check(!expSpell.checkPreCastConditions(this.level, 1, player.player(), md),
                    "disabledUltimateDimensions must block Survival Explosion pre-cast");

            // Clear dimension blacklist; test active ultimate caps (enforced for BOTH Survival and Creative!)
            int baseGarg = GargantuaEntity.countActiveInLevel(this.level);
            int baseExp = ExplosionMagicEntity.countActiveInLevel(this.level);
            ZoltraakCinematicConfig.DISABLED_SPELL_DIMENSIONS.set(Collections.emptyList());
            ZoltraakCinematicConfig.DISABLED_ULTIMATE_DIMENSIONS.set(Collections.emptyList());
            ZoltraakCinematicConfig.MAX_ACTIVE_GARGANTUAS_PER_LEVEL.set(baseGarg + 1);
            ZoltraakCinematicConfig.MAX_ACTIVE_EXPLOSIONS_PER_LEVEL.set(baseExp + 1);
            ZoltraakCinematicConfig.invalidateCaches();

            Vec3 pos = new Vec3(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 12.0, this.arenaOrigin.getZ() + 0.5);
            GargantuaEntity g = track(new GargantuaEntity(this.level, player.player(), pos, new Vec3(0, 1, 0), 500.0f, 200));
            this.level.addFreshEntity(g);
            ExplosionMagicEntity e = track(new ExplosionMagicEntity(this.level, player.player(), pos.add(0, 8, 0), pos, 100.0f));
            this.level.addFreshEntity(e);

            check(GargantuaEntity.countActiveInLevel(this.level) >= baseGarg + 1, "ACTIVE_GARGANTUAS must track spawned entity");
            check(ExplosionMagicEntity.countActiveInLevel(this.level) >= baseExp + 1, "ACTIVE_EXPLOSIONS must track spawned entity");

            player.setCreativeMode().accept(true);
            check(!gargSpell.checkPreCastConditions(this.level, 1, player.player(), md),
                    "maxActiveGargantuasPerLevel must enforce cap even for Creative casters");
            check(!expSpell.checkPreCastConditions(this.level, 1, player.player(), md),
                    "maxActiveExplosionsPerLevel must enforce cap even for Creative casters");

            // Verify cleanup drops ACTIVE_* counters back to baseline
            g.discard();
            e.discard();
            check(GargantuaEntity.countActiveInLevel(this.level) <= baseGarg,
                    "ACTIVE_GARGANTUAS must return to baseline after discard, got " + GargantuaEntity.countActiveInLevel(this.level));
            check(ExplosionMagicEntity.countActiveInLevel(this.level) <= baseExp,
                    "ACTIVE_EXPLOSIONS must return to baseline after discard, got " + ExplosionMagicEntity.countActiveInLevel(this.level));
            check(!DefenseBarrierEntity.hasActiveBarriers(this.level),
                    "ACTIVE_BARRIERS must contain no leaked entries after Case 9");
        }

        // Case 10: Spiegel Phase A Live Third-Party Hooks (Curios, ISS Spellbook Snapshot, Pedestal Events, Dual-Path Core)
        private void testSpiegelPhaseALiveHooks(MinecraftServer server) {
            // 1. Verify Spiegel loot table and pedestal recipe are loaded on server
            ResourceLocation spiegelLoot = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "entities/spiegel_core");
            check(Services.PLATFORM.hasLootTable(server, spiegelLoot),
                    "Missing live boss loot table: " + spiegelLoot);
            ItemStack pedRecipeResult = Services.PLATFORM.getRecipeResult(
                    server, ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "spiegel_pedestal"));
            check(pedRecipeResult.is(ModCinematicItems.SPIEGEL_PEDESTAL.get()),
                    "spiegel_pedestal recipe must yield SPIEGEL_PEDESTAL, got " + pedRecipeResult.getItem());

            // 2. Verify real Curios equip + Services.PLATFORM.hasEquippedCurio across loaders
            SelfTestPlayerHandle handle = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaSpiegel");
            ServerPlayer p = handle.player();
            p.setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 2.0, this.arenaOrigin.getZ() - 10.0);

            Item pendant = ModCinematicItems.MANA_CONCEALMENT_PENDANT.get();
            check(!Services.PLATFORM.hasEquippedCurio(p, pendant),
                    "Fresh player must not have ManaConcealmentPendant equipped");
            boolean equippedPendant = Services.PLATFORM.tryEquipCurioForTest(p, "necklace", new ItemStack(pendant));
            check(equippedPendant, "Curios necklace slot must accept ManaConcealmentPendant in QA test");
            check(Services.PLATFORM.hasEquippedCurio(p, pendant),
                    "Services.PLATFORM.hasEquippedCurio must return true after real Curios equip");

            // 3. Verify real Iron's Spells Spellbook snapshot & blacklist filtering via IronsSpellSnapshotProvider
            ItemStack grimoire = new ItemStack(ModCinematicItems.ELDER_SAGE_GRIMOIRE.get());
            io.redspace.ironsspellbooks.api.spells.ISpellContainerMutable mut =
                    ISpellContainer.create(4, true, false).mutableCopy();
            mut.addSpell(ModCinematicSpells.ZOLTRAAK.get(), 4, false);
            mut.addSpell(ModCinematicSpells.DEFENSE_MAGIC.get(), 3, false);
            mut.addSpell(ModCinematicSpells.GARGANTUA.get(), 1, false);
            mut.addSpell(ModCinematicSpells.EXPLOSION.get(), 1, false);
            ISpellContainer.set(grimoire, mut.toImmutable());
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, grimoire);

            List<MirrorCloneProfile.MirrorSpellEntry> extracted = IronsSpellSnapshotProvider.INSTANCE.capturePlayerSpells(
                    p, Collections.emptySet(), false, 6, 6);
            check(extracted.size() == 2, "Expected 2 safe spells extracted (zoltraak+defense), got " + extracted.size());
            check(extracted.stream().anyMatch(e -> e.spellId().equals("zoltraak_cinematic:zoltraak")),
                    "Extracted spells must include zoltraak");
            check(extracted.stream().noneMatch(e -> e.spellId().contains("gargantua") || e.spellId().contains("explosion")),
                    "Blacklisted ultimate spells must be stripped from MirrorClone snapshot");

            // 4. Verify SpiegelPedestalBlock + SpiegelAwakenEvent cancel & allow
            BlockPos pedPos = this.arenaOrigin.offset(0, 0, -12);
            setTempBlock(pedPos, ModCinematicBlocks.SPIEGEL_PEDESTAL.get().defaultBlockState());
            BlockEntity be = this.level.getBlockEntity(pedPos);
            check(be instanceof SpiegelPedestalBlockEntity, "SpiegelPedestalBlock must create SpiegelPedestalBlockEntity");
            SpiegelPedestalBlockEntity tile = (SpiegelPedestalBlockEntity) be;

            AtomicInteger awakenCalls = new AtomicInteger();
            AtomicInteger cloneSpawnCalls = new AtomicInteger();
            AtomicInteger shatterCalls = new AtomicInteger();
            boolean[] denyAwaken = {true};
            registerListener(new Object() {
                @SubscribeEvent
                public void onAwaken(SpiegelAwakenEvent event) {
                    if (pedPos.equals(event.getPos())) {
                        awakenCalls.incrementAndGet();
                        if (denyAwaken[0]) {
                            event.setDenyMessage(Component.literal("QA_SPIEGEL_DENIED"));
                            event.setCanceled(true);
                        }
                    }
                }

                @SubscribeEvent
                public void onCloneSpawn(SpiegelCloneSpawnEvent event) {
                    cloneSpawnCalls.incrementAndGet();
                }

                @SubscribeEvent
                public void onCoreShatter(SpiegelCoreShatterEvent event) {
                    shatterCalls.incrementAndGet();
                }
            });

            boolean deniedRes = SpiegelPedestalHelper.handleInteract(this.level, pedPos, p, ItemStack.EMPTY, tile);
            check(!deniedRes && !tile.isAwakening(), "Canceled SpiegelAwakenEvent must block awakening");
            check(awakenCalls.get() == 1, "SpiegelAwakenEvent must fire once on deny, got " + awakenCalls.get());
            check(formatMessages(handle.capturedMessages()).contains("QA_SPIEGEL_DENIED"),
                    "Player must receive SpiegelAwakenEvent denyMessage");

            denyAwaken[0] = false;
            boolean allowedRes = SpiegelPedestalHelper.handleInteract(this.level, pedPos, p, ItemStack.EMPTY, tile);
            check(allowedRes && tile.isAwakening(), "Allowed SpiegelAwakenEvent must start awakening ritual");

            // 5. Verify live MirrorClone copyFromPlayer + SpiegelCore Dual-Path vulnerability + Shatter cleanup
            int baseCores = SpiegelEvents.countActiveCores(this.level);
            SpiegelCoreEntity core = track(ModCinematicEntities.SPIEGEL_CORE.get().create(this.level));
            FrierenEchoEntity echo = track(ModCinematicEntities.FRIEREN_ECHO.get().create(this.level));
            MirrorCloneEntity clone = track(ModCinematicEntities.MIRROR_CLONE.get().create(this.level));
            check(core != null && echo != null && clone != null, "Failed to instantiate Spiegel entities");

            Vec3 anchor = new Vec3(pedPos.getX() + 0.5, pedPos.getY() + 2.35, pedPos.getZ() + 0.5);
            core.initializeAnchor(anchor, pedPos);
            core.setLinkedFrierenEcho(echo);
            echo.setLinkedCoreUuid(core.getUUID());
            echo.moveTo(anchor.x + 3.0, anchor.y, anchor.z, 0.0f, 0.0f);
            echo.initializeForEncounter(1, 1.0d);

            this.level.addFreshEntity(core);
            this.level.addFreshEntity(echo);
            check(SpiegelEvents.countActiveCores(this.level) >= baseCores + 1,
                    "SpiegelEvents must track spawned SpiegelCoreEntity");

            clone.moveTo(anchor.x - 3.0, anchor.y, anchor.z, 0.0f, 0.0f);
            boolean copied = clone.copyFromPlayer(p, core);
            check(copied && cloneSpawnCalls.get() >= 1, "MirrorClone.copyFromPlayer must fire SpiegelCloneSpawnEvent and succeed");
            check(clone.getMaxHealth() >= 50.0f && clone.getMaxHealth() <= 180.0f,
                    "MirrorClone maxHealth must respect SMP clamp [50..180], got " + clone.getMaxHealth());
            this.level.addFreshEntity(clone);

            // Shielded normal hit must deflect
            float startCoreHp = core.getHealth();
            DamageSource hit = this.level.damageSources().playerAttack(p);
            core.invulnerableTime = 0;
            check(!core.hurt(hit, 15.0f), "Shielded SpiegelCore must deflect hit outside Blindspot");
            check(Math.abs(core.getHealth() - startCoreHp) < 0.01f, "Deflected hit must deal 0 damage");

            // Blindspot + Equipped ManaConcealmentPendant -> capped at 10.0 HP per window
            echo.openBlindspotWindow(30);
            core.invulnerableTime = 0;
            check(core.hurt(hit, 18.0f), "Blindspot Strike with ManaConcealmentPendant must pierce shield");
            float expectedAfterCap = Math.max(0.0f, startCoreHp - (float) ZoltraakCinematicConfig.getSpiegelBlindspotMaxDamage());
            check(Math.abs(core.getHealth() - expectedAfterCap) < 0.05f,
                    "Blindspot Strike must clamp to per-window cap; expected=" + expectedAfterCap + " got=" + core.getHealth());
            core.invulnerableTime = 0;
            check(!core.hurt(hit, 12.0f), "Second hit in same Blindspot window must be deflected after cap exhausted");

            // Defeating Echo exposes Core for full damage -> shatter fires event & cleans Echo
            core.onFrierenEchoDefeated();
            check(core.isExposed(), "onFrierenEchoDefeated must open exposed window");
            core.invulnerableTime = 0;
            check(core.hurt(hit, startCoreHp + 10.0f), "Exposed SpiegelCore must take full lethal damage");
            check(!core.isAlive(), "Lethal hit on exposed SpiegelCore must shatter it");
            check(shatterCalls.get() >= 1, "SpiegelCoreShatterEvent must fire on core destruction");
            check(echo.isRemoved(), "Shattering SpiegelCore must clear linked FrierenEchoEntity");

            clone.discard();
            check(SpiegelEvents.countActiveCores(this.level) <= baseCores,
                    "SpiegelEvents active core count must return to baseline after shatter");
        }

        // Case 11: Spiegel Phase B Live Hooks (New Scroll Inscription, Curios Charm Passive, Refraction Reflect/Parry & Mirror Clone Recast Swap)
        private void testSpiegelPhaseBSpellsAndRelic(MinecraftServer server) {
            SelfTestPlayerHandle handle = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaSpiegelB");
            ServerPlayer p = handle.player();
            p.setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 2.0, this.arenaOrigin.getZ() + 2.0);
            p.setYRot(0.0f); // Facing +Z
            p.setXRot(0.0f);

            // 1. Verify both Phase B scroll recipes output inscribable irons_spellbooks:scroll + stack cleanly
            InscriptionTableMenu inscriptionMenu = new InscriptionTableMenu(
                    0, p.getInventory(), ContainerLevelAccess.create(this.level, this.arenaOrigin));
            AbstractSpell[] newSpells = {
                    ModCinematicSpells.MIRROR_REFRACTION.get(),
                    ModCinematicSpells.MIRROR_CLONE.get()
            };
            String[] scrollRecipeIds = {
                    "mirror_refraction_scroll",
                    "mirror_clone_scroll"
            };
            for (int i = 0; i < newSpells.length; i++) {
                AbstractSpell sp = newSpells[i];
                check(!sp.allowLooting() && !sp.allowCrafting(),
                        sp.getSpellId() + " must disable dungeon looting & Scroll Forge crafting");
                ResourceLocation rid = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, scrollRecipeIds[i]);
                ItemStack crafted = Services.PLATFORM.getRecipeResult(server, rid);
                check(crafted.is(ItemRegistry.SCROLL.get()), rid + " must yield genuine irons_spellbooks:scroll");
                check(inscriptionMenu.getScrollSlot().mayPlace(crafted),
                        rid + " must be accepted by InscriptionTableMenu scroll slot");
                ItemStack ref = BoundSpellScrollItem.createVanillaScrollStack(sp, 1, 1);
                check(Services.PLATFORM.canStacksMerge(crafted, ref),
                        rid + " must stack merge cleanly with ISpellContainer.createScrollContainer");

                ItemStack book = new ItemStack(ModCinematicItems.ELDER_SAGE_GRIMOIRE.get());
                ((io.redspace.ironsspellbooks.item.SpellBook) book.getItem()).initializeSpellContainer(book);
                inscriptionMenu.getSpellBookSlot().set(book);
                inscriptionMenu.getScrollSlot().set(crafted.copy());
                inscriptionMenu.doInscription(0);
                SpellData inscribed = ISpellContainer.get(inscriptionMenu.getSpellBookSlot().getItem()).getSpellAtIndex(0);
                check(inscribed != null && sp.getSpellId().equals(inscribed.getSpell().getSpellId()),
                        rid + " end-to-end doInscription(0) failed: " + inscribed);
                check(inscriptionMenu.getScrollSlot().getItem().isEmpty(),
                        rid + " scroll was not consumed on inscription");
                inscriptionMenu.getSpellBookSlot().set(ItemStack.EMPTY);
                inscriptionMenu.getScrollSlot().set(ItemStack.EMPTY);
            }

            // 2. Verify First-Class Mage Privilege recipe + Curios charm equip + cooldown refund passive + throttle
            ItemStack privRecipe = Services.PLATFORM.getRecipeResult(
                    server, ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "first_class_privilege"));
            check(privRecipe.is(ModCinematicItems.FIRST_CLASS_PRIVILEGE.get()),
                    "first_class_privilege recipe must yield FIRST_CLASS_PRIVILEGE");
            boolean equippedCharm = Services.PLATFORM.tryEquipCurioForTest(p, "charm", privRecipe);
            check(equippedCharm, "Curios charm slot must accept first_class_privilege");
            check(Services.PLATFORM.hasEquippedCurio(p, ModCinematicItems.FIRST_CLASS_PRIVILEGE.get()),
                    "hasEquippedCurio must detect equipped first_class_privilege");

            MagicData md = MagicData.getPlayerMagicData(p);
            String defenseId = ModCinematicSpells.DEFENSE_MAGIC.get().getSpellId();
            md.getPlayerCooldowns().addCooldown(defenseId, 100);
            FirstClassPrivilegeItem.clearThrottle(p.getUUID());
            boolean refunded = FirstClassPrivilegeItem.onDefensiveSuccess(p);
            check(refunded, "FirstClassPrivilegeItem.onDefensiveSuccess must trigger when charm is equipped");
            int remAfter = md.getPlayerCooldowns().getSpellCooldowns().get(defenseId).getCooldownRemaining();
            check(remAfter == 70, "Expected defense cooldown 100 -> 70 after 30t refund, got " + remAfter);
            check(!FirstClassPrivilegeItem.onDefensiveSuccess(p),
                    "Same-tick second call must be throttled by 20-tick internal guard");
            md.getPlayerCooldowns().clearCooldowns();

            // 3. Verify MirrorRefractionEntity live projectile reflection + melee parry + MirrorRefractionReflectEvent
            AtomicInteger projReflectCalls = new AtomicInteger();
            AtomicInteger meleeParryCalls = new AtomicInteger();
            registerListener(new Object() {
                @SubscribeEvent
                public void onMirrorReflect(MirrorRefractionReflectEvent event) {
                    if (event.getMirrorOwner() == p) {
                        if (event.isMeleeParry()) {
                            meleeParryCalls.incrementAndGet();
                        } else if (!event.isBeamReflection()) {
                            projReflectCalls.incrementAndGet();
                        }
                    }
                }
            });

            MirrorRefractionEntity mirror = track(MirrorRefractionEntity.create(this.level, p, 1, 60));
            this.level.addFreshEntity(mirror);
            check(SpiegelEvents.hasActiveRefractions(this.level), "SpiegelEvents must track active MirrorRefractionEntity");

            net.minecraft.world.entity.monster.Zombie attacker = track(EntityType.ZOMBIE.create(this.level));
            check(attacker != null, "Failed to create Zombie attacker");
            attacker.moveTo(p.getX(), p.getY(), p.getZ() + 4.0, 180.0f, 0.0f);
            this.level.addFreshEntity(attacker);

            net.minecraft.world.entity.projectile.Arrow arrow = track(new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, this.level));
            arrow.setOwner(attacker);
            arrow.setBaseDamage(4.0d);
            arrow.setPos(mirror.getX(), mirror.getY(), mirror.getZ() + 0.4d);
            arrow.setDeltaMovement(0.0d, 0.0d, -1.5d); // Flying toward mirror front face (+Z normal)
            this.level.addFreshEntity(arrow);

            mirror.tick();
            check(projReflectCalls.get() == 1, "Expected 1 projectile MirrorRefractionReflectEvent, got " + projReflectCalls.get());
            check(arrow.getOwner() == p, "Reflected arrow owner must switch to mirror owner");
            check(arrow.getDeltaMovement().z > 0.5d, "Reflected arrow velocity must reverse toward attacker (+Z)");
            check(arrow.getBaseDamage() > 4.5d, "Reflected arrow damage must be amplified, got " + arrow.getBaseDamage());

            // Test live melee parry via DefenseBarrierInterceptor.intercept (works identically on NF & FG)
            float parriedRem = DefenseBarrierInterceptor.intercept(p, this.level.damageSources().mobAttack(attacker), 20.0f);
            check(meleeParryCalls.get() == 1, "Expected 1 melee parry MirrorRefractionReflectEvent, got " + meleeParryCalls.get());
            check(Math.abs(parriedRem - 11.0f) < 0.05f, "Melee parry must reduce 20.0 -> 11.0 (-45%), got " + parriedRem);
            mirror.discard();
            arrow.discard();

            // 4. Verify MirrorCloneSpell Cast 1 (Summon + Native Recast) -> Cast 2 (Recast Swap + Blindspot Stealth)
            AbstractSpell mirrorCloneSpell = ModCinematicSpells.MIRROR_CLONE.get();
            Vec3 beforeSwapPos = p.position();
            mirrorCloneSpell.onCast(this.level, 1, p, io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK, md);
            MirrorCloneEntity summoned = SpiegelEvents.getPlayerMirrorClone(this.level, p.getUUID());
            check(summoned != null && summoned.isAlive() && summoned.isPlayerSummoned(),
                    "MirrorCloneSpell Cast 1 must summon an allied MirrorCloneEntity");
            track(summoned);
            check(md.getPlayerRecasts().hasRecastForSpell(mirrorCloneSpell.getSpellId()),
                    "MirrorCloneSpell Cast 1 must register native ISS RecastInstance");

            // Move clone away so swap teleport is unambiguous
            Vec3 swapTarget = beforeSwapPos.add(0.0d, 0.0d, 6.0d);
            summoned.moveTo(swapTarget.x, swapTarget.y, swapTarget.z, 90.0f, 0.0f);
            mirrorCloneSpell.onCast(this.level, 1, p, io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK, md);
            check(summoned.isRemoved(), "MirrorCloneSpell Cast 2 (Recast Swap) must discard the clone");
            check(p.position().distanceTo(swapTarget) < 0.5d,
                    "Recast Swap must teleport player to clone's position; dist=" + p.position().distanceTo(swapTarget));
            check(SpiegelEvents.hasActiveBlindspotStealth(this.level, p.getUUID()),
                    "Recast Swap must grant 4s Blindspot Stealth");

            io.redspace.ironsspellbooks.capabilities.magic.RecastInstance recastInst =
                    md.getPlayerRecasts().getRecastInstance(mirrorCloneSpell.getSpellId());
            if (recastInst != null) {
                md.getPlayerRecasts().removeRecast(recastInst, io.redspace.ironsspellbooks.capabilities.magic.RecastResult.COMMAND);
            }
            SpiegelEvents.clearPlayerMirrorClone(this.level, p.getUUID(), true);
            attacker.discard();
        }

        // Case 12: Spiegel Phase C & D Live Hooks (6 Spiegel SoundEvents, GeoEntity + ServerBossEvent,
        // 3-State Pedestal Awakening/Dormant/Crystal-Recharge Cycle, and Live Beam Reflection + Bounce Cap)
        private void testSpiegelPhaseCDLiveHooks(MinecraftServer server) {
            // 1. Verify all 6 Phase C Spiegel/Mirror SoundEvents resolve cleanly on Dedicated Server
            net.minecraft.sounds.SoundEvent[] spiegelSounds = {
                    ModCinematicSounds.SPIEGEL_AWAKEN.get(),
                    ModCinematicSounds.SPIEGEL_SHIELD_DEFLECT.get(),
                    ModCinematicSounds.SPIEGEL_BLINDSPOT_CHIME.get(),
                    ModCinematicSounds.SPIEGEL_CORE_SHATTER.get(),
                    ModCinematicSounds.MIRROR_REFRACTION_CAST.get(),
                    ModCinematicSounds.MIRROR_CLONE_SWAP.get()
            };
            String[] expectedSoundPaths = {
                    "spiegel_awaken",
                    "spiegel_shield_deflect",
                    "spiegel_blindspot_chime",
                    "spiegel_core_shatter",
                    "mirror_refraction_cast",
                    "mirror_clone_swap"
            };
            for (int i = 0; i < spiegelSounds.length; i++) {
                check(spiegelSounds[i] != null, "Missing SoundEvent for " + expectedSoundPaths[i]);
                ResourceLocation loc = spiegelSounds[i].getLocation();
                check(ZoltraakCinematicMod.MODID.equals(loc.getNamespace())
                                && expectedSoundPaths[i].equals(loc.getPath()),
                        "Unexpected SoundEvent ID: " + loc + " (expected " + expectedSoundPaths[i] + ")");
            }

            // 2. Verify SpiegelPedestalBlock full 3-state cycle: SEALED(0) -> 60t Awakening -> ACTIVE(1)
            //    -> Core GeoEntity + ServerBossEvent -> Shatter -> DORMANT(2) -> ArcaneManaCrystal Recharge -> SEALED(0)
            SelfTestPlayerHandle handle = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaSpiegelCD");
            ServerPlayer p = handle.player();
            handle.setCreativeMode().accept(false);
            p.setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 2.0, this.arenaOrigin.getZ() - 10.0);

            BlockPos pedPos = this.arenaOrigin.offset(0, 0, -12);
            setTempBlock(pedPos, ModCinematicBlocks.SPIEGEL_PEDESTAL.get().defaultBlockState());
            check(this.level.getBlockState(pedPos).getValue(SpiegelPedestalBlock.STATE) == SpiegelPedestalHelper.STATE_SEALED,
                    "Fresh SpiegelPedestalBlock must start in STATE_SEALED (0)");
            BlockEntity be = this.level.getBlockEntity(pedPos);
            check(be instanceof SpiegelPedestalBlockEntity, "SpiegelPedestalBlock must host SpiegelPedestalBlockEntity");
            SpiegelPedestalBlockEntity tile = (SpiegelPedestalBlockEntity) be;

            int baseCores = SpiegelEvents.countActiveCores(this.level);
            boolean started = SpiegelPedestalHelper.handleInteract(this.level, pedPos, p, ItemStack.EMPTY, tile);
            check(started && tile.isAwakening(), "SpiegelPedestalHelper.handleInteract must start 60t awakening ritual");

            for (int t = 0; t < SpiegelPedestalHelper.TOTAL_AWAKEN_TICKS; t++) {
                SpiegelPedestalHelper.serverTick(this.level, pedPos, this.level.getBlockState(pedPos), tile);
            }
            check(!tile.isAwakening() && tile.getPedestalState() == SpiegelPedestalHelper.STATE_ACTIVE,
                    "Pedestal must enter STATE_ACTIVE after 60t ritual, got " + tile.getPedestalState());
            check(this.level.getBlockState(pedPos).getValue(SpiegelPedestalBlock.STATE) == SpiegelPedestalHelper.STATE_ACTIVE,
                    "SpiegelPedestalBlock blockstate must sync to state=1 (ACTIVE)");
            check(tile.getActiveCoreUuid() != null, "Active pedestal must record spawned SpiegelCore UUID");

            Entity spawnedEnt = this.level.getEntity(tile.getActiveCoreUuid());
            check(spawnedEnt instanceof SpiegelCoreEntity, "Active pedestal must spawn a live SpiegelCoreEntity");
            SpiegelCoreEntity spawnedCore = track((SpiegelCoreEntity) spawnedEnt);
            // Track any linked FrierenEchoEntity or MirrorCloneEntity spawned during awakening so exceptions leak nothing
            net.minecraft.world.phys.AABB spiegelArenaBox = new net.minecraft.world.phys.AABB(pedPos).inflate(40.0d);
            for (Entity helper : this.level.getEntitiesOfClass(Entity.class, spiegelArenaBox,
                    e -> e instanceof FrierenEchoEntity || e instanceof MirrorCloneEntity)) {
                track(helper);
            }

            // Verify SDF v3 synced state fields + ServerBossEvent lifecycle safely on Dedicated Server
            check(spawnedCore.getActiveCloneCount() >= 0 && spawnedCore.getDeflectFlashTicks() >= 0
                            && spawnedCore.getExposedTicks() >= 0 && !spawnedCore.isExposed(),
                    "Fresh SpiegelCoreEntity SDF v3 synced state must be initialized & sealed");
            spawnedCore.startSeenByPlayer(p);
            spawnedCore.tick();
            spawnedCore.stopSeenByPlayer(p);

            // Shatter spawned core -> pedestal must automatically transition to DORMANT (2) with cooldown > 0
            spawnedCore.onFrierenEchoDefeated();
            spawnedCore.invulnerableTime = 0;
            boolean killed = spawnedCore.hurt(this.level.damageSources().playerAttack(p), spawnedCore.getMaxHealth() + 20.0f);
            check(killed && !spawnedCore.isAlive(), "Exposed SpiegelCore spawned by pedestal must shatter cleanly");
            check(tile.getPedestalState() == SpiegelPedestalHelper.STATE_DORMANT,
                    "Pedestal must transition to STATE_DORMANT after linked core shatters, got " + tile.getPedestalState());
            check(this.level.getBlockState(pedPos).getValue(SpiegelPedestalBlock.STATE) == SpiegelPedestalHelper.STATE_DORMANT,
                    "SpiegelPedestalBlock blockstate must sync to state=2 (DORMANT)");
            check(tile.getDormantCooldownTicks() > 0, "DORMANT pedestal must enforce non-zero SMP cooldown");
            check(!SpiegelPedestalHelper.handleInteract(this.level, pedPos, p,
                            new ItemStack(ModCinematicItems.ARCANE_MANA_CRYSTAL.get()), tile),
                    "DORMANT pedestal must reject recharge before cooldown expires");

            // Expire cooldown: Survival empty hand rejected; Survival ArcaneManaCrystal consumed & resets to SEALED(0)
            tile.enterDormantState(0);
            check(!SpiegelPedestalHelper.handleInteract(this.level, pedPos, p, ItemStack.EMPTY, tile),
                    "Survival recharge without ArcaneManaCrystal must be rejected");
            ItemStack crystal = new ItemStack(ModCinematicItems.ARCANE_MANA_CRYSTAL.get(), 1);
            check(SpiegelPedestalHelper.handleInteract(this.level, pedPos, p, crystal, tile),
                    "Survival recharge with ArcaneManaCrystal must succeed once cooldown reaches 0");
            check(crystal.isEmpty(), "Survival recharge must consume 1 ArcaneManaCrystal");
            check(tile.getPedestalState() == SpiegelPedestalHelper.STATE_SEALED
                            && this.level.getBlockState(pedPos).getValue(SpiegelPedestalBlock.STATE) == SpiegelPedestalHelper.STATE_SEALED,
                    "Recharged pedestal must return to STATE_SEALED (0)");
            check(SpiegelEvents.countActiveCores(this.level) <= baseCores,
                    "SpiegelEvents active core count must return to baseline after pedestal cycle");

            // 3. Verify live ZoltraakCinematicBeamEntity reflection via MirrorRefractionEntity + Bounce Cap (<= 2)
            p.setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 2.0, this.arenaOrigin.getZ() + 2.0);
            p.setYRot(0.0f); // Facing +Z
            p.setXRot(0.0f);

            MirrorRefractionEntity mirror = track(MirrorRefractionEntity.create(this.level, p, 1, 80));
            this.level.addFreshEntity(mirror);
            mirror.tick(); // Registers mirror in SpiegelEvents and aligns normal along +Z

            IronGolem hostileCaster = track(spawnDummyGolem(this.level, p.getX(), p.getY(), p.getZ() + 9.0d));
            Vec3 beamStart = new Vec3(hostileCaster.getX(), mirror.getY(), hostileCaster.getZ());
            Vec3 beamDir = new Vec3(0.0d, 0.0d, -1.0d); // Aimed straight at mirror front face

            MirrorRefractionEntity.BeamMirrorHit hitDepth0 = MirrorRefractionEntity.findBlockingMirror(
                    this.level, beamStart, beamDir, 32.0f, hostileCaster, 0);
            check(hitDepth0 != null && hitDepth0.mirror() == mirror,
                    "findBlockingMirror must detect active MirrorRefractionEntity at reflectionDepth=0");
            MirrorRefractionEntity.BeamMirrorHit hitDepthCap = MirrorRefractionEntity.findBlockingMirror(
                    this.level, beamStart, beamDir, 32.0f, hostileCaster, 2);
            check(hitDepthCap == null,
                    "findBlockingMirror must return null at reflectionDepth=2 (MAX_BEAM_REFLECTION_BOUNCES)");

            AtomicInteger beamEventCalls = new AtomicInteger();
            boolean[] cancelBeamReflect = {true};
            registerListener(new Object() {
                @SubscribeEvent
                public void onBeamReflect(MirrorRefractionReflectEvent event) {
                    if (event.getMirrorOwner() == p && event.isBeamReflection()) {
                        beamEventCalls.incrementAndGet();
                        event.setDamageMultiplier(1.5f);
                        if (cancelBeamReflect[0]) {
                            event.setCanceled(true);
                        }
                    }
                }
            });

            ZoltraakCinematicBeamEntity incomingBeam = track(new ZoltraakCinematicBeamEntity(
                    this.level, hostileCaster, 16.0f, 32.0f, 0));
            incomingBeam.setPos(beamStart.x, beamStart.y, beamStart.z);
            this.level.addFreshEntity(incomingBeam);

            // Canceled event: must not reflect or shatter mirror
            boolean canceledReflect = mirror.reflectBeam(this.level, incomingBeam, hostileCaster, hitDepth0.contactPoint(), 16.0f);
            check(!canceledReflect && !mirror.isShattering(),
                    "Canceled MirrorRefractionReflectEvent(beamReflection=true) must leave mirror intact");
            check(beamEventCalls.get() == 1, "Expected 1 beam reflection event on cancel, got " + beamEventCalls.get());

            // Allowed event: must shatter mirror and spawn a counter ZoltraakCinematicBeamEntity with reflectionDepth == 1
            cancelBeamReflect[0] = false;
            boolean allowedReflect = mirror.reflectBeam(this.level, incomingBeam, hostileCaster, hitDepth0.contactPoint(), 16.0f);
            check(allowedReflect && mirror.isShattering(),
                    "Allowed MirrorRefractionReflectEvent(beamReflection=true) must reflect beam and shatter mirror");
            check(beamEventCalls.get() == 2, "Expected 2 beam reflection events total, got " + beamEventCalls.get());

            net.minecraft.world.phys.AABB scanBox = new net.minecraft.world.phys.AABB(this.arenaOrigin).inflate(32.0d);
            List<ZoltraakCinematicBeamEntity> reflectedBeams = this.level.getEntitiesOfClass(
                    ZoltraakCinematicBeamEntity.class, scanBox,
                    b -> b != incomingBeam && b.getReflectionDepth() == 1 && b.getOwner() == p);
            for (ZoltraakCinematicBeamEntity rb : reflectedBeams) {
                track(rb);
            }
            check(reflectedBeams.size() == 1,
                    "Expected 1 reflected counter-beam (reflectionDepth=1, owner=defender), found " + reflectedBeams.size());
        }

        // Case 13: Ruins of the King's Tomb, Vault Gate, Anti-Cheese & Recovery Hardening
        private void testKingsTombWorldgenAndVaultDoor(MinecraftServer server) {
            // 1. Verify structure tag & unique land-seeking placement resolve identically in Overworld within [1500, 1700]
            var genState = server.overworld().getChunkSource().getGeneratorState();
            net.minecraft.world.level.ChunkPos expectedUniqueChunk = null;
            for (var setHolder : genState.possibleStructureSets()) {
                if (setHolder.value().placement() instanceof com.frierenflight.zoltraakcinematic.worldgen.UniqueRingPlacement urp
                        && setHolder.value().structures().stream().anyMatch(e -> e.structure().is(ModCinematicTags.Structures.KINGS_TOMB))) {
                    expectedUniqueChunk = urp.resolveUniqueChunk(genState);
                    break;
                }
            }
            check(expectedUniqueChunk != null, "Overworld structure sets must include UniqueRingPlacement for Ruins of the King's Tomb");

            BlockPos tombPos = server.overworld().findNearestMapStructure(
                    ModCinematicTags.Structures.KINGS_TOMB, BlockPos.ZERO, 150, false);
            check(tombPos != null, "findNearestMapStructure must locate unique Ruins of the King's Tomb");
            int centerX = (tombPos.getX() & ~15) + 8;
            int centerZ = (tombPos.getZ() & ~15) + 8;
            check((tombPos.getX() >> 4) == expectedUniqueChunk.x && (tombPos.getZ() >> 4) == expectedUniqueChunk.z,
                    "findNearestMapStructure chunk (" + (tombPos.getX() >> 4) + "," + (tombPos.getZ() >> 4)
                            + ") must match UniqueRingPlacement.resolveUniqueChunk " + expectedUniqueChunk);
            double centerDist = Math.hypot(centerX, centerZ);
            check(centerDist >= 1500.0d && centerDist <= 1700.0d,
                    "Unique King's Tomb chunk center must lie within [1500, 1700] blocks from (0,0), got " + centerDist + " at " + tombPos);

            // 1b. Exercise live KingsTombStructurePiece.postProcess across key zones (step = top_layer_modification)
            //     and verify SpiegelPedestal + indestructible Vault Gate + Warded Stone materialize intact!
            int tombChunkX = centerX >> 4;
            int tombChunkZ = centerZ >> 4;
            int[][] probeOffsets = {
                    {0, 0},
                    {2, 0}, {-2, 0}, {0, 2}, {0, -2},
                    {3, 0}, {-3, 0}, {0, 3}, {0, -3},
                    {4, 0}, {-4, 0}, {0, 4}, {0, -4}
            };
            for (int[] off : probeOffsets) {
                server.overworld().getChunk(tombChunkX + off[0], tombChunkZ + off[1]);
            }
            boolean foundLivePedestal = false;
            boolean foundLiveVaultDoor = false;
            boolean foundLiveWarded = false;
            int minScanY = server.overworld().getMinBuildHeight();
            int maxScanY = Math.min(server.overworld().getMaxBuildHeight() - 1, 220);
            for (int y = minScanY; y <= maxScanY; y++) {
                if (server.overworld().getBlockState(new BlockPos(centerX, y, centerZ))
                        .is(ModCinematicBlocks.SPIEGEL_PEDESTAL.get())) {
                    foundLivePedestal = true;
                    break;
                }
            }
            int[][] gateCandidates = {
                    {centerX, centerZ + KingsTombLayout.VAULT_GATE_Z},
                    {centerX, centerZ - KingsTombLayout.VAULT_GATE_Z},
                    {centerX + KingsTombLayout.VAULT_GATE_Z, centerZ},
                    {centerX - KingsTombLayout.VAULT_GATE_Z, centerZ}
            };
            for (int[] gc : gateCandidates) {
                for (int y = minScanY; y <= maxScanY; y++) {
                    BlockPos pCheck = new BlockPos(gc[0], y, gc[1]);
                    BlockState stCheck = server.overworld().getBlockState(pCheck);
                    if (stCheck.is(ModCinematicBlocks.KINGS_VAULT_DOOR.get())) {
                        foundLiveVaultDoor = true;
                        if (server.overworld().getBlockState(pCheck.below()).is(ModCinematicBlocks.TOMB_WARDED_STONE.get())) {
                            foundLiveWarded = true;
                        }
                        break;
                    }
                }
                if (foundLiveVaultDoor) {
                    break;
                }
            }
            check(foundLivePedestal && foundLiveVaultDoor && foundLiveWarded,
                    "Live worldgen postProcess must materialize SpiegelPedestal, KingsVaultDoorBlock & TombWardedStoneBlock at tombPos=" + tombPos);

            // 2. Verify chest loot tables, blocks in unbreakable/wither/dragon/push tags, sounds & locator recipe
            check(Services.PLATFORM.hasLootTable(server,
                            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "chests/kings_tomb_antechamber")),
                    "Missing chest loot table chests/kings_tomb_antechamber");
            check(Services.PLATFORM.hasLootTable(server,
                            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "chests/kings_tomb_treasury")),
                    "Missing chest loot table chests/kings_tomb_treasury");
            check(ModCinematicSounds.KINGS_VAULT_LOCKED.get() != null
                            && ModCinematicSounds.KINGS_VAULT_UNSEAL.get() != null,
                    "King's Tomb SoundEvents must be registered");
            ResourceLocation locatorRecipeId = ResourceLocation.fromNamespaceAndPath(
                    ZoltraakCinematicMod.MODID, "kings_tomb_locator");
            ItemStack locatorStack = Services.PLATFORM.getRecipeResult(server, locatorRecipeId);
            check(!locatorStack.isEmpty() && locatorStack.is(ModCinematicItems.KINGS_TOMB_LOCATOR.get()),
                    "kings_tomb_locator recipe must produce King's Tomb Divining Mirror");

            BlockState wardedSt = ModCinematicBlocks.TOMB_WARDED_STONE.get().defaultBlockState();
            BlockState pedSt = ModCinematicBlocks.SPIEGEL_PEDESTAL.get().defaultBlockState();
            BlockState doorSt = ModCinematicBlocks.KINGS_VAULT_DOOR.get().defaultBlockState();
            BlockState partSt = ModCinematicBlocks.KINGS_VAULT_DOOR_PART.get().defaultBlockState();
            check(wardedSt.is(ModCinematicTags.Blocks.BEAM_UNBREAKABLE)
                            && wardedSt.is(ModCinematicTags.Blocks.EXPLOSION_UNBREAKABLE)
                            && wardedSt.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)
                            && wardedSt.is(net.minecraft.tags.BlockTags.DRAGON_IMMUNE)
                            && wardedSt.getPistonPushReaction() == net.minecraft.world.level.material.PushReaction.BLOCK,
                    "TombWardedStone must be beam/explosion/wither/dragon immune and PushReaction.BLOCK");
            check(pedSt.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)
                            && pedSt.is(net.minecraft.tags.BlockTags.DRAGON_IMMUNE),
                    "SpiegelPedestal must belong to #wither_immune and #dragon_immune");
            check(doorSt.is(ModCinematicTags.Blocks.BEAM_UNBREAKABLE)
                            && partSt.is(ModCinematicTags.Blocks.EXPLOSION_UNBREAKABLE)
                            && doorSt.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)
                            && partSt.is(net.minecraft.tags.BlockTags.DRAGON_IMMUNE),
                    "King's Vault Gate blocks must belong to unbreakable/wither/dragon immunity tags");

            // 3. Reserve & snapshot arena region so ANY failed check leaks 0 blocks
            BlockPos doorPos = this.arenaOrigin.offset(0, 1, 6);
            BlockPos pedPos = this.arenaOrigin.offset(0, 1, -2);
            BlockPos pedCapPos = this.arenaOrigin.offset(0, 1, -5);
            BlockPos gateMin = doorPos.offset(-3, 0, 0);
            BlockPos gateMax = doorPos.offset(3, 8, 0);
            assertAirVolume(gateMin, gateMax);
            assertAirVolume(pedPos, pedPos);
            assertAirVolume(pedCapPos, pedCapPos);
            saveBlockRegion(gateMin, gateMax);
            saveBlockRegion(pedPos, pedPos);
            saveBlockRegion(pedCapPos, pedCapPos);

            KingsVaultDoorHelper.placeGateBlocks(this.level, doorPos, net.minecraft.core.Direction.SOUTH, false);
            List<BlockPos> gatePositions = KingsVaultDoorHelper.getAllGatePositions(doorPos, net.minecraft.core.Direction.SOUTH);
            check(gatePositions.size() == 63, "Expected 63 Vault Gate blocks, got " + gatePositions.size());

            setTempBlock(pedPos, pedSt.setValue(SpiegelPedestalBlock.STATE, SpiegelPedestalHelper.STATE_SEALED));
            BlockEntity doorBe = this.level.getBlockEntity(doorPos);
            BlockEntity pedBe = this.level.getBlockEntity(pedPos);
            check(doorBe instanceof KingsVaultDoorBlockEntity, "Controller block must create KingsVaultDoorBlockEntity");
            check(pedBe instanceof SpiegelPedestalBlockEntity, "Pedestal block must create SpiegelPedestalBlockEntity");
            KingsVaultDoorBlockEntity doorTile = (KingsVaultDoorBlockEntity) doorBe;
            SpiegelPedestalBlockEntity pedTile = (SpiegelPedestalBlockEntity) pedBe;
            doorTile.bindToPedestal(pedPos);
            pedTile.bindToDungeon(doorPos);

            // Check part block collision when sealed
            BlockPos partPos = doorPos.offset(2, 3, 0);
            check(!this.level.getBlockState(partPos).getCollisionShape(this.level, partPos).isEmpty(),
                    "Closed KingsVaultDoorPartBlock must have solid collision");

            // Check MirrorCloneSpell cannot summon/swap straight through the closed 1-block Vault Gate
            SelfTestPlayerHandle antiCheese = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaGateCheese");
            ServerPlayer acp = antiCheese.player();
            acp.setPos(doorPos.getX() + 0.5, doorPos.getY() + 1.0, doorPos.getZ() - 0.6);
            acp.setYRot(0.0f); // facing +Z straight into gate
            acp.setXRot(0.0f);
            MagicData acMd = MagicData.getPlayerMagicData(acp);
            AbstractSpell mcSpell = ModCinematicSpells.MIRROR_CLONE.get();
            mcSpell.onCast(this.level, 1, acp, io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK, acMd);
            MirrorCloneEntity cheeseClone = SpiegelEvents.getPlayerMirrorClone(this.level, acp.getUUID());
            if (cheeseClone != null) {
                track(cheeseClone);
                check(cheeseClone.getZ() < doorPos.getZ(),
                        "MirrorCloneSpell must NOT spawn clone past closed Vault Gate (cloneZ=" + cheeseClone.getZ() + ", gateZ=" + doorPos.getZ() + ")");
                mcSpell.onCast(this.level, 1, acp, io.redspace.ironsspellbooks.api.spells.CastSource.SPELLBOOK, acMd);
                check(acp.getZ() < doorPos.getZ(),
                        "MirrorCloneSpell Recast Swap must NOT teleport player past closed Vault Gate (playerZ=" + acp.getZ() + ")");
            }
            var cheeseRecast = acMd.getPlayerRecasts().getRecastInstance(mcSpell.getSpellId());
            if (cheeseRecast != null) {
                acMd.getPlayerRecasts().removeRecast(cheeseRecast, io.redspace.ironsspellbooks.capabilities.magic.RecastResult.COMMAND);
            }
            SpiegelEvents.clearPlayerMirrorClone(this.level, acp.getUUID(), true);

            // Check MirrorRefractionEntity projectile bounce cap (<= 2)
            MirrorRefractionEntity mirror = track(MirrorRefractionEntity.create(this.level, acp, 1, 60));
            this.level.addFreshEntity(mirror);
            net.minecraft.world.entity.projectile.Arrow cappedArrow = track(
                    new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, this.level));
            cappedArrow.setOwner(acp);
            cappedArrow.getPersistentData().putInt("zoltraak_mirror_bounces", 2);
            cappedArrow.setPos(mirror.getX(), mirror.getY(), mirror.getZ() + 0.4d);
            cappedArrow.setDeltaMovement(0.0d, 0.0d, -1.5d);
            this.level.addFreshEntity(cappedArrow);
            mirror.tick();
            check(cappedArrow.getDeltaMovement().z < 0.0d
                            && cappedArrow.getPersistentData().getInt("zoltraak_mirror_bounces") == 2,
                    "MirrorRefractionEntity must enforce projectile bounce cap <= 2");
            mirror.discard();
            cappedArrow.discard();

            // Check unlockVaultWithResult cancel -> STARTED -> 50t OPEN -> ALREADY_OPEN -> relockVaultIfLoaded
            AtomicInteger unlockCalls = new AtomicInteger();
            boolean[] cancelUnlock = {true};
            registerListener(new Object() {
                @SubscribeEvent
                public void onUnlock(KingsVaultUnlockEvent event) {
                    if (event.getDoorPos().equals(doorPos)) {
                        unlockCalls.incrementAndGet();
                        if (cancelUnlock[0]) {
                            event.setCanceled(true);
                        }
                    }
                }
            });

            check(KingsVaultDoorHelper.unlockVaultWithResult(this.level, doorPos, pedPos)
                            == KingsVaultDoorHelper.UnlockResult.CANCELED,
                    "Canceled KingsVaultUnlockEvent must return UnlockResult.CANCELED");
            check(!doorTile.isOpening() && !doorTile.isUnlocked() && unlockCalls.get() == 1,
                    "Canceled unlock must keep Vault Gate sealed");

            cancelUnlock[0] = false;
            check(KingsVaultDoorHelper.unlockVaultWithResult(this.level, doorPos, pedPos)
                            == KingsVaultDoorHelper.UnlockResult.STARTED,
                    "Allowed KingsVaultUnlockEvent must return UnlockResult.STARTED");
            check(doorTile.isOpening() && unlockCalls.get() == 2,
                    "Allowed unlock must enter opening state");
            for (int t = 0; t < KingsVaultDoorHelper.OPENING_DURATION_TICKS; t++) {
                KingsVaultDoorHelper.serverTick(this.level, doorPos, this.level.getBlockState(doorPos), doorTile);
            }
            check(doorTile.isUnlocked() && !doorTile.isOpening(), "Gate must be unlocked after 50 ticks");
            check(KingsVaultDoorHelper.unlockVaultWithResult(this.level, doorPos, pedPos)
                            == KingsVaultDoorHelper.UnlockResult.ALREADY_OPEN,
                    "Re-unlocking an open gate must return UnlockResult.ALREADY_OPEN");
            for (BlockPos gp : gatePositions) {
                var st = this.level.getBlockState(gp);
                check(st.getValue(KingsVaultDoorBlock.OPEN), "Gate block at " + gp + " must be OPEN=true after unseal");
            }
            check(this.level.getBlockState(partPos).getCollisionShape(this.level, partPos).isEmpty(),
                    "Open KingsVaultDoorPartBlock must release collision");

            check(KingsVaultDoorHelper.relockVaultIfLoaded(this.level, doorPos),
                    "relockVaultIfLoaded must succeed when door chunk is loaded");
            check(!doorTile.isUnlocked() && !doorTile.isOpening(), "Relocked gate must be sealed");
            for (BlockPos gp : gatePositions) {
                check(!this.level.getBlockState(gp).getValue(KingsVaultDoorBlock.OPEN),
                        "Relocked gate block at " + gp + " must be OPEN=false");
            }
            check(!this.level.getBlockState(partPos).getCollisionShape(this.level, partPos).isEmpty(),
                    "Relocked KingsVaultDoorPartBlock must restore solid collision");

            // 4. Verify SpiegelPedestalHelper missing-core self-heal (100 loaded ticks) without unlocking vault
            check(SpiegelPedestalHelper.handleInteract(this.level, pedPos, acp, ItemStack.EMPTY, pedTile),
                    "Pedestal must start awakening ritual");
            for (int t = 0; t < SpiegelPedestalHelper.TOTAL_AWAKEN_TICKS; t++) {
                SpiegelPedestalHelper.serverTick(this.level, pedPos, this.level.getBlockState(pedPos), pedTile);
            }
            check(pedTile.getPedestalState() == SpiegelPedestalHelper.STATE_ACTIVE && pedTile.getActiveCoreUuid() != null,
                    "Pedestal must reach STATE_ACTIVE after ritual");
            Entity spawnedCoreEnt = this.level.getEntity(pedTile.getActiveCoreUuid());
            check(spawnedCoreEnt instanceof SpiegelCoreEntity, "Active pedestal must spawn SpiegelCoreEntity");
            SpiegelCoreEntity activeCore = track((SpiegelCoreEntity) spawnedCoreEnt);
            for (int t = 0; t < 6; t++) {
                activeCore.tickCount++;
                activeCore.tick(); // Allow initial Echo spawn (SpiegelCoreEntity triggers at tickCount >= 5)
            }
            net.minecraft.world.phys.AABB recoveryBox = new net.minecraft.world.phys.AABB(pedPos).inflate(40.0d);
            for (Entity helper : this.level.getEntitiesOfClass(Entity.class, recoveryBox,
                    e -> e instanceof FrierenEchoEntity || e instanceof MirrorCloneEntity)) {
                track(helper);
            }
            // Test SpiegelCoreEntity Echo-missing recovery (120t) before discarding core
            FrierenEchoEntity linkedEcho = activeCore.resolveFrierenEcho(this.level);
            check(linkedEcho != null, "SpiegelCoreEntity must spawn a linked FrierenEchoEntity within its initial 6 ticks");
            linkedEcho.discard();
            for (int t = 0; t < 130; t++) {
                activeCore.tickCount++;
                activeCore.tick();
            }
            FrierenEchoEntity reformed = activeCore.resolveFrierenEcho(this.level);
            if (reformed != null) {
                track(reformed);
            }
            check(reformed != null || activeCore.isExposed(),
                    "SpiegelCoreEntity must reform Echo or expose itself after Echo vanishes");
            activeCore.discard();
            for (int t = 0; t < 105; t++) {
                SpiegelPedestalHelper.serverTick(this.level, pedPos, this.level.getBlockState(pedPos), pedTile);
            }
            check(pedTile.getPedestalState() == SpiegelPedestalHelper.STATE_SEALED,
                    "Pedestal must self-heal to STATE_SEALED after core disappears for 100 loaded ticks");
            check(!doorTile.isOpening() && !doorTile.isUnlocked(),
                    "Missing-core self-heal must NOT unlock the Vault Gate");

            // 5. Verify concurrent-ritual active core cap (> 0; 0 = unlimited) aborts second pedestal cleanly to STATE_SEALED
            int prevMaxCores = ZoltraakCinematicConfig.MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL.get();
            try {
                int baseCores = SpiegelEvents.countActiveCores(this.level);
                ZoltraakCinematicConfig.MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL.set(baseCores + 1);
                setTempBlock(pedCapPos, pedSt.setValue(SpiegelPedestalBlock.STATE, SpiegelPedestalHelper.STATE_SEALED));
                SpiegelPedestalBlockEntity capTile = (SpiegelPedestalBlockEntity) this.level.getBlockEntity(pedCapPos);
                check(SpiegelPedestalHelper.handleInteract(this.level, pedPos, acp, ItemStack.EMPTY, pedTile),
                        "First concurrent pedestal must start awakening under cap " + (baseCores + 1));
                check(SpiegelPedestalHelper.handleInteract(this.level, pedCapPos, acp, ItemStack.EMPTY, capTile),
                        "Second concurrent pedestal must pass initial interaction before first completes");
                for (int t = 0; t < SpiegelPedestalHelper.TOTAL_AWAKEN_TICKS; t++) {
                    SpiegelPedestalHelper.serverTick(this.level, pedPos, this.level.getBlockState(pedPos), pedTile);
                }
                if (pedTile.getActiveCoreUuid() != null) {
                    Entity firstCore = this.level.getEntity(pedTile.getActiveCoreUuid());
                    if (firstCore != null) {
                        track(firstCore);
                    }
                }
                check(pedTile.getPedestalState() == SpiegelPedestalHelper.STATE_ACTIVE,
                        "First concurrent pedestal must reach STATE_ACTIVE");
                for (int t = 0; t < SpiegelPedestalHelper.TOTAL_AWAKEN_TICKS; t++) {
                    SpiegelPedestalHelper.serverTick(this.level, pedCapPos, this.level.getBlockState(pedCapPos), capTile);
                }
                check(capTile.getPedestalState() == SpiegelPedestalHelper.STATE_SEALED && !capTile.isAwakening(),
                        "Active Spiegel cap must abort concurrent completion and keep second pedestal STATE_SEALED");
                if (capTile.getActiveCoreUuid() != null) {
                    Entity strayCore = this.level.getEntity(capTile.getActiveCoreUuid());
                    if (strayCore != null) {
                        track(strayCore);
                    }
                    throw new AssertionError("Aborted concurrent pedestal must not hold an active core UUID");
                }
            } finally {
                ZoltraakCinematicConfig.MAX_ACTIVE_SPIEGEL_CORES_PER_LEVEL.set(prevMaxCores);
            }
            // Note: savedBlocks & spawnedEntities cleaned up unconditionally by cleanupStepResources() in runSyncCase finally
        }

        // Case 14: Convergent Zoltraak (Lv.1 Legendary, Inscription, RMB-only, Per-Player 0.5s Cooldown, Hitbox/Occlusion/Barrier/Mirror Parity)
        private static final class ConvergentTestState {
            int subPhase = 0;
            SelfTestPlayerHandle caster;
            ZoltraakChargeCircleEntity circle;
            MagicData magicData;
            float manaAfterShot1;
            int chargeDuringCd;
            float shot2ManaSpent;
            IronGolem pointBlankGolem;
            IronGolem shelteredGolem;
            IronGolem humanDefender;
            DefenseBarrierEntity humanBarrier;
            IronGolem corruptDefender;
            DefenseBarrierEntity corruptBarrier;
            IronGolem mirrorOwner;
            MirrorRefractionEntity mirrorPane;
        }

        private void assertRecipeScrollInscribes(
                MinecraftServer server,
                InscriptionTableMenu inscriptionMenu,
                String recipeName,
                AbstractSpell expectedSpell
        ) {
            ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, recipeName);
            ItemStack recipeResult = Services.PLATFORM.getRecipeResult(server, recipeId);
            check(!recipeResult.isEmpty(), "Missing recipe result for " + recipeId);
            check(recipeResult.is(ItemRegistry.SCROLL.get()),
                    recipeId + " must output irons_spellbooks:scroll, got " + recipeResult.getItem());
            check(ISpellContainer.isSpellContainer(recipeResult),
                    recipeId + " must satisfy ISpellContainer.isSpellContainer");
            ISpellContainer recipeContainer = ISpellContainer.get(recipeResult);
            check(recipeContainer != null && !recipeContainer.isEmpty(), recipeId + " missing ISpellContainer");
            SpellData recipeSpell = recipeContainer.getSpellAtIndex(0);
            check(recipeSpell != null
                            && expectedSpell.getSpellId().equals(recipeSpell.getSpell().getSpellId())
                            && recipeSpell.getLevel() == 1,
                    recipeId + " spell mismatch: " + recipeSpell);
            check(inscriptionMenu.getScrollSlot().mayPlace(recipeResult),
                    recipeId + " rejected by InscriptionTableMenu scroll slot");
            ItemStack referenceScroll = BoundSpellScrollItem.createVanillaScrollStack(expectedSpell, 1, 1);
            check(Services.PLATFORM.canStacksMerge(recipeResult, referenceScroll),
                    recipeId + " does not merge cleanly with ISpellContainer.createScrollContainer");

            ItemStack grimoire = new ItemStack(ModCinematicItems.ELDER_SAGE_GRIMOIRE.get());
            ((io.redspace.ironsspellbooks.item.SpellBook) grimoire.getItem()).initializeSpellContainer(grimoire);
            inscriptionMenu.getSpellBookSlot().set(grimoire);
            inscriptionMenu.getScrollSlot().set(recipeResult.copy());
            inscriptionMenu.doInscription(0);
            ItemStack inscribedBook = inscriptionMenu.getSpellBookSlot().getItem();
            SpellData inscribed = ISpellContainer.get(inscribedBook).getSpellAtIndex(0);
            check(inscribed != null
                            && expectedSpell.getSpellId().equals(inscribed.getSpell().getSpellId())
                            && inscribed.getLevel() == 1,
                    recipeId + " failed InscriptionTableMenu.doInscription(0): " + inscribed);
            check(inscriptionMenu.getScrollSlot().getItem().isEmpty(),
                    recipeId + " scroll was not consumed by InscriptionTableMenu.doInscription(0)");
            inscriptionMenu.getSpellBookSlot().set(ItemStack.EMPTY);
            inscriptionMenu.getScrollSlot().set(ItemStack.EMPTY);
        }

        private void cleanupConvergentArenaEntities(SelfTestPlayerHandle caster) {
            if (caster != null) {
                ZoltraakChargeEvents.clearShotCooldown(caster.player().getUUID());
            }
            net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(this.arenaOrigin).inflate(48.0d);
            for (Entity e : this.level.getEntitiesOfClass(Entity.class, box,
                    ent -> ent instanceof ZoltraakChargeCircleEntity
                            || ent instanceof ZoltraakCinematicBeamEntity
                            || ent instanceof DefenseBarrierEntity
                            || ent instanceof MirrorRefractionEntity)) {
                e.discard();
            }
        }

        private boolean tickConvergentCase(MinecraftServer server) {
            if (this.convergentState == null) {
                try {
                    this.convergentState = new ConvergentTestState();

                    // 1. Verify Lv.1 Legendary metadata, base power (16 / 20), mana (54 / 72), config defaults & MirrorClone blacklist
                    ConvergentZoltraakSpell humanSpell = (ConvergentZoltraakSpell) ModCinematicSpells.CONVERGENT_ZOLTRAAK.get();
                    ConvergentZoltraakSpell corruptSpell = (ConvergentZoltraakSpell) ModCinematicSpells.CORRUPTED_CONVERGENT_ZOLTRAAK.get();
                    assertSpellRules(humanSpell, false, false);
                    assertSpellRules(corruptSpell, false, false);
                    check(humanSpell.getMaxLevel() == 1 && corruptSpell.getMaxLevel() == 1,
                            "Convergent spells must be maxLevel=1 (got " + humanSpell.getMaxLevel() + "/" + corruptSpell.getMaxLevel() + ")");
                    check(humanSpell.getRarity(1) == SpellRarity.LEGENDARY && corruptSpell.getRarity(1) == SpellRarity.LEGENDARY,
                            "Convergent spells must be SpellRarity.LEGENDARY");
                    check(Math.abs(humanSpell.getSpellPower(1, null) - 16.0f) < 0.01f,
                            "Convergent Human baseSpellPower must be 16.0, got " + humanSpell.getSpellPower(1, null));
                    check(Math.abs(corruptSpell.getSpellPower(1, null) - 20.0f) < 0.01f,
                            "Convergent Corrupted baseSpellPower must be 20.0, got " + corruptSpell.getSpellPower(1, null));
                    check(humanSpell.getManaCost(1) == 54 && corruptSpell.getManaCost(1) == 72,
                            "Convergent Lv.1 base mana must be 54/72, got " + humanSpell.getManaCost(1) + "/" + corruptSpell.getManaCost(1));
                    check(ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks() == 10,
                            "Default convergentMinFireIntervalTicks must be 10 (0.5s), got " + ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks());
                    check(Math.abs(ZoltraakCinematicConfig.getConvergentMaxSplashMultiplier() - 1.35d) < 1.0e-6d,
                            "Default convergentMaxSplashMultiplier must be 1.35, got " + ZoltraakCinematicConfig.getConvergentMaxSplashMultiplier());
                    check(MirrorCloneProfile.isBlacklisted(humanSpell.getSpellId(), Collections.emptySet())
                                    && MirrorCloneProfile.isBlacklisted(corruptSpell.getSpellId(), Collections.emptySet()),
                            "MirrorCloneProfile must blacklist both Convergent Zoltraak spells");

                    // 2. Verify craftable scroll recipes inscribe cleanly via real InscriptionTableMenu
                    SelfTestPlayerHandle caster = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaConv");
                    this.convergentState.caster = caster;
                    ServerPlayer sp = caster.player();
                    sp.setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 2.0, this.arenaOrigin.getZ() + 0.5);
                    sp.setYRot(0.0f);
                    sp.setXRot(0.0f);
                    sp.yRotO = 0.0f;
                    sp.xRotO = 0.0f;
                    ZoltraakChargeEvents.clearShotCooldown(sp.getUUID());

                    InscriptionTableMenu menu = new InscriptionTableMenu(0, sp.getInventory(), ContainerLevelAccess.NULL);
                    assertRecipeScrollInscribes(server, menu, "convergent_zoltraak_scroll", humanSpell);
                    assertRecipeScrollInscribes(server, menu, "corrupted_convergent_zoltraak_scroll", corruptSpell);

                    // 3. Verify RMB-only casting enforcement (rejects R Cast Key / empty stack & direct Scroll clicks)
                    AttributeInstance maxManaAttr = sp.getAttribute(AttributeRegistry.MAX_MANA);
                    if (maxManaAttr != null) {
                        maxManaAttr.setBaseValue(300.0d);
                    }
                    MagicData md = MagicData.getPlayerMagicData(sp);
                    md.setMana(200.0f);
                    this.convergentState.magicData = md;
                    sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    check(!humanSpell.attemptInitiateCast(ItemStack.EMPTY, 1, this.level, sp, CastSource.SPELLBOOK, true, "mainhand"),
                            "R Cast Key / empty stack must be rejected by ConvergentZoltraakSpell");
                    check(!humanSpell.attemptInitiateCast(new ItemStack(ItemRegistry.SCROLL.get()), 1, this.level, sp, CastSource.SCROLL, true, "mainhand"),
                            "Direct CastSource.SCROLL must be rejected by ConvergentZoltraakSpell");

                    // 4. Open RMB stance with Frieren Staff -> 0 upfront mana deducted
                    ItemStack staff = new ItemStack(ModCinematicItems.FRIEREN_STAFF.get());
                    sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, staff);
                    check(humanSpell.attemptInitiateCast(staff, 1, this.level, sp, CastSource.SPELLBOOK, true, "mainhand"),
                            "Staff RMB attemptInitiateCast must open Convergent stance");
                    check(Math.abs(md.getMana() - 200.0f) < 0.01f,
                            "Opening Convergent stance must spend 0 mana, remaining=" + md.getMana());
                    ZoltraakChargeCircleEntity circle1 = track(ZoltraakChargeEvents.findActiveStance(sp));
                    check(circle1 != null && circle1.isCharging() && circle1.getFireCooldownTicks() == 0,
                            "Active Convergent stance circle must exist with 0 initial cooldown");

                    // 5. Fire Shot #1 -> deducts 54 MP (1.2x), spawns charged beam, engages 10-tick (0.5s) per-player cooldown
                    check(circle1.tryFireBeam(sp), "First Convergent LMB shot must succeed");
                    check(Math.abs(md.getMana() - 146.0f) < 0.1f,
                            "Shot #1 at 0% charge must deduct 54 MP (200 -> 146), remaining=" + md.getMana());
                    check(ZoltraakChargeEvents.getRemainingShotCooldownTicks(sp) == 10,
                            "Shot #1 must engage 10-tick per-player cooldown, got " + ZoltraakChargeEvents.getRemainingShotCooldownTicks(sp));
                    List<ZoltraakCinematicBeamEntity> beams1 = this.level.getEntitiesOfClass(
                            ZoltraakCinematicBeamEntity.class,
                            new net.minecraft.world.phys.AABB(this.arenaOrigin).inflate(24.0d),
                            b -> b.isChargedShot() && b.skipMagicCircle());
                    check(!beams1.isEmpty(), "Shot #1 must spawn a charged ZoltraakCinematicBeamEntity with skipMagicCircle=true");
                    for (ZoltraakCinematicBeamEntity b : beams1) {
                        track(b);
                    }

                    // 6. Immediate repeat LMB click on same circle must be blocked by 0.5s cooldown
                    check(!circle1.tryFireBeam(sp), "Immediate 2nd LMB shot within 0.5s cooldown must be blocked");
                    check(Math.abs(md.getMana() - 146.0f) < 0.1f, "Blocked 2nd shot must spend 0 mana");

                    // 7. Disperse + immediately re-open RMB stance must NOT bypass per-player 0.5s cooldown
                    circle1.beginDisperse();
                    check(humanSpell.attemptInitiateCast(staff, 1, this.level, sp, CastSource.SPELLBOOK, true, "mainhand"),
                            "Re-opening RMB stance during 0.5s shot cooldown must succeed so charging can begin");
                    ZoltraakChargeCircleEntity circle2 = track(ZoltraakChargeEvents.findActiveStance(sp));
                    check(circle2 != null && circle2 != circle1, "Re-opened stance must be a fresh ZoltraakChargeCircleEntity");
                    check(circle2.getFireCooldownTicks() == 10,
                            "Fresh stance circle must inherit 10-tick per-player shot cooldown, got " + circle2.getFireCooldownTicks());
                    check(!circle2.tryFireBeam(sp), "RMB release/re-open macro must NOT bypass 0.5s per-player shot cooldown");
                    check(Math.abs(md.getMana() - 146.0f) < 0.1f, "Blocked macro bypass shot must spend 0 mana");

                    this.convergentState.circle = circle2;
                    this.convergentState.manaAfterShot1 = md.getMana();
                    this.waitTicks = 11;
                } catch (Throwable t) {
                    fail("convergent_zoltraak_live_hooks", t.getMessage() != null ? t.getMessage() : t.toString());
                    cleanupConvergentArenaEntities(this.convergentState != null ? this.convergentState.caster : null);
                    this.convergentState = null;
                    cleanupStepResources();
                    this.stage = 14;
                    emit(this.source, "SELFTEST_COMPLETE passed=" + this.passed
                            + " failed=" + this.failed
                            + " total=" + TOTAL_CASES
                            + " status=" + (this.failed == 0 ? "PASS" : "FAIL"));
                    return true;
                }
                return false;
            }

            if (--this.waitTicks > 0) {
                return false;
            }

            boolean finished = true;
            try {
                if (this.convergentState.subPhase == 0) {
                    ServerPlayer sp = this.convergentState.caster.player();
                    ZoltraakChargeCircleEntity circle2 = this.convergentState.circle;
                    MagicData md = this.convergentState.magicData;

                    check(ZoltraakChargeEvents.getRemainingShotCooldownTicks(sp) == 0,
                            "Per-player 0.5s cooldown must expire after 11 server ticks, remaining="
                                    + ZoltraakChargeEvents.getRemainingShotCooldownTicks(sp));
                    int chargeDuringCd = circle2.getChargeTicks();
                    check(circle2.isCharging() && chargeDuringCd >= 8,
                            "Charge must keep climbing uninterrupted during 0.5s cooldown (expected >=8 ticks, got "
                                    + chargeDuringCd + ")");
                    check(circle2.getFireCooldownTicks() == 0,
                            "Synced circle fireCooldownTicks must reach 0 once cooldown expires, got " + circle2.getFireCooldownTicks());
                    check(circle2.tryFireBeam(sp), "Shot #2 must succeed cleanly after 0.5s cooldown expires");
                    float spent2 = this.convergentState.manaAfterShot1 - md.getMana();
                    check(spent2 >= 54.0f && spent2 <= 70.0f,
                            "Shot #2 after ~0.55s charge must spend ~59-60 MP (54..70), spent=" + spent2);

                    this.convergentState.chargeDuringCd = chargeDuringCd;
                    this.convergentState.shot2ManaSpent = spent2;
                    circle2.beginDisperse();
                    // Clear Sub-phase 0 beams so Sub-phase 1 damage assertions are 100% isolated
                    cleanupConvergentArenaEntities(null);

                    // Sub-phase 1: Live verification of point-blank throat hit, 2-point solid-wall occlusion,
                    // 1-HP Human barrier zero-splash stop vs. Corrupted barrier shatter+overflow, and 100% charged Mirror reflection.
                    this.convergentState.subPhase = 1;
                    ZoltraakCinematicConfig.BEAM_BREAK_BLOCKS.set(false);
                    ZoltraakCinematicConfig.PROTECT_ALLIES.set(false);

                    double ox = this.arenaOrigin.getX() + 0.5;
                    double oy = this.arenaOrigin.getY() + 2.0;
                    double oz = this.arenaOrigin.getZ() + 0.5;

                    // 1) Point-blank Convergent hit (target 1.0m directly ahead of eyes, inside old 2.05m blind spot)
                    sp.setPos(ox, oy, oz);
                    sp.setYRot(0.0f);
                    sp.setXRot(0.0f);
                    sp.yRotO = 0.0f;
                    sp.xRotO = 0.0f;
                    IronGolem pbGolem = track(spawnDummyGolem(this.level, ox, oy, oz + 1.0));
                    pbGolem.setHealth(100.0f);
                    this.convergentState.pointBlankGolem = pbGolem;
                    ZoltraakCinematicBeamEntity pbBeam = track(new ZoltraakCinematicBeamEntity(this.level, sp, 16.0f, 32.0f, 0));
                    pbBeam.configureChargedShot(ZoltraakChargeCircleEntity.getChargedAnchorPos(sp, 0.0f, 1.0f), new Vec3(0.0, 0.0, 1.0), 0.0f);
                    this.level.addFreshEntity(pbBeam);

                    // 2) Solid-block wall occlusion (5x4 stone wall between 100% charged beam impact and sheltered target, >30m away from Lane 1)
                    BlockPos wallCenter = BlockPos.containing(ox + 24.0, oy + 1.0, oz + 26.0);
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dy = -1; dy <= 2; dy++) {
                            setTempBlock(wallCenter.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
                        }
                    }
                    IronGolem sheltered = track(spawnDummyGolem(this.level, ox + 24.0, oy, oz + 28.0));
                    sheltered.setHealth(100.0f);
                    this.convergentState.shelteredGolem = sheltered;
                    ZoltraakCinematicBeamEntity wallBeam = track(new ZoltraakCinematicBeamEntity(this.level, sp, 30.0f, 32.0f, 0));
                    wallBeam.configureChargedShot(new Vec3(ox + 24.0, oy + 1.5, oz + 22.0), new Vec3(0.0, 0.0, 1.0), 1.0f);
                    this.level.addFreshEntity(wallBeam);

                    // 3a) Human Zoltraak vs. 1-HP Defense Barrier -> barrier shatters, 0 direct & 0 splash leak onto owner
                    IronGolem hDef = track(spawnDummyGolem(this.level, ox - 16.0, oy, oz + 8.0));
                    hDef.setHealth(100.0f);
                    DefenseBarrierEntity hBar = track(DefenseBarrierEntity.create(
                            this.level, hDef, 1.0f, DefenseBarrierEntity.MODE_DOME, 120));
                    this.level.addFreshEntity(hBar);
                    this.convergentState.humanDefender = hDef;
                    this.convergentState.humanBarrier = hBar;
                    ZoltraakCinematicBeamEntity hBeam = track(new ZoltraakCinematicBeamEntity(this.level, sp, 20.0f, 32.0f, 0));
                    hBeam.configureChargedShot(new Vec3(ox - 16.0, oy + 1.5, oz + 2.0), new Vec3(0.0, 0.0, 1.0), 0.0f);
                    this.level.addFreshEntity(hBeam);

                    // 3b) Corrupted Zoltraak vs. 6-HP Defense Barrier (4.0 equiv @ 1.5x) -> shatters AND pierces overflow onto owner
                    IronGolem cDef = track(spawnDummyGolem(this.level, ox - 32.0, oy, oz + 8.0));
                    cDef.setHealth(100.0f);
                    DefenseBarrierEntity cBar = track(DefenseBarrierEntity.create(
                            this.level, cDef, 6.0f, DefenseBarrierEntity.MODE_DOME, 120));
                    this.level.addFreshEntity(cBar);
                    this.convergentState.corruptDefender = cDef;
                    this.convergentState.corruptBarrier = cBar;
                    ZoltraakCinematicBeamEntity cBeam = track(new ZoltraakCinematicBeamEntity(this.level, sp, 20.0f, 32.0f, 1));
                    cBeam.configureChargedShot(new Vec3(ox - 32.0, oy + 1.5, oz + 2.0), new Vec3(0.0, 0.0, 1.0), 0.0f);
                    this.level.addFreshEntity(cBeam);

                    // 4) Mirror Refraction reflecting a 100% charged Convergent beam -> counter-beam preserves chargeRatio=1.0 & scale=4.85
                    SelfTestPlayerHandle mirrorCaster = Services.PLATFORM.createSelfTestPlayer(
                            this.level, UUID.randomUUID(), "ZoltraakQaConvMir");
                    mirrorCaster.player().setPos(ox + 24.0, oy, oz - 20.0);
                    mirrorCaster.player().setYRot(0.0f);
                    mirrorCaster.player().setXRot(0.0f);
                    mirrorCaster.player().yRotO = 0.0f;
                    mirrorCaster.player().xRotO = 0.0f;
                    IronGolem mOwner = track(spawnDummyGolem(this.level, ox + 24.0, oy, oz - 12.0));
                    mOwner.setHealth(100.0f);
                    mOwner.setYRot(180.0f);
                    mOwner.setYHeadRot(180.0f);
                    mOwner.yRotO = 180.0f;
                    mOwner.setXRot(0.0f);
                    mOwner.xRotO = 0.0f;
                    MirrorRefractionEntity mirror = track(MirrorRefractionEntity.create(this.level, mOwner, 1, 80));
                    this.level.addFreshEntity(mirror);
                    this.convergentState.mirrorOwner = mOwner;
                    this.convergentState.mirrorPane = mirror;
                    ZoltraakCinematicBeamEntity mBeam = track(new ZoltraakCinematicBeamEntity(this.level, mirrorCaster.player(), 20.0f, 32.0f, 0));
                    mBeam.configureChargedShot(new Vec3(ox + 24.0, mirror.getY(), oz - 19.0), new Vec3(0.0, 0.0, 1.0), 1.0f);
                    this.level.addFreshEntity(mBeam);

                    this.waitTicks = 6;
                    finished = false;
                    return false;
                }

                // Verify Sub-phase 1 results
                float pbDealt = 100.0f - this.convergentState.pointBlankGolem.getHealth();
                check(Math.abs(pbDealt - 16.0f) <= 0.5f,
                        "Point-blank target 1.0m in front of eyes must take exact ~16.0 Convergent damage, dealt=" + pbDealt);

                float shelteredHp = this.convergentState.shelteredGolem.getHealth();
                check(Math.abs(shelteredHp - 100.0f) < 0.01f,
                        "Target sheltered behind solid 5x4 stone wall must take 0 direct & 0 splash damage, hp=" + shelteredHp);

                check(!this.convergentState.humanBarrier.active(),
                        "Human 20-dmg beam must shatter 1-HP Defense Barrier");
                float hDefHp = this.convergentState.humanDefender.getHealth();
                check(Math.abs(hDefHp - 100.0f) < 0.01f,
                        "Human beam stopped by shattered 1-HP barrier must leak 0 direct & 0 splash damage, hp=" + hDefHp);

                check(!this.convergentState.corruptBarrier.active(),
                        "Corrupted 20-dmg beam must shatter 6-HP Defense Barrier");
                float cDealt = 100.0f - this.convergentState.corruptDefender.getHealth();
                check(Math.abs(cDealt - 16.0f) <= 0.5f,
                        "Corrupted beam shattering 6-HP barrier must pierce exact ~16.0 overflow damage onto defender, dealt=" + cDealt);

                List<ZoltraakCinematicBeamEntity> reflectedBeams = this.level.getEntitiesOfClass(
                        ZoltraakCinematicBeamEntity.class,
                        new net.minecraft.world.phys.AABB(this.arenaOrigin).inflate(48.0d),
                        b -> b.getReflectionDepth() >= 1 && b.isChargedShot());
                check(!reflectedBeams.isEmpty(),
                        "Reflecting a 100% Convergent beam must spawn a charged counter-beam with reflectionDepth>=1");
                ZoltraakCinematicBeamEntity reflected = reflectedBeams.get(0);
                check(Math.abs(reflected.chargeRatio() - 1.0f) < 0.01f,
                        "Reflected 100% Convergent counter-beam must preserve chargeRatio=1.0, got " + reflected.chargeRatio());
                check(Math.abs(reflected.scale() - 4.85f) < 0.02f,
                        "Reflected 100% Convergent counter-beam must preserve scale=4.85, got " + reflected.scale());
                check(reflected.chargeTicks() == 2,
                        "Reflected charged counter-beam must keep 2-tick snap reflection pause, got " + reflected.chargeTicks());

                pass("convergent_zoltraak_live_hooks",
                        "lv1=16/20 cd10t=ok chargeDuringCd=" + this.convergentState.chargeDuringCd
                                + "t shot2Mana=" + Math.round(this.convergentState.shot2ManaSpent)
                                + " pointBlank=" + Math.round(pbDealt)
                                + " wallBlock=0dmg humanBarLeak=0dmg corruptPierce=" + Math.round(cDealt)
                                + " reflectScale=" + reflected.scale());
            } catch (Throwable t) {
                fail("convergent_zoltraak_live_hooks", t.getMessage() != null ? t.getMessage() : t.toString());
            } finally {
                if (finished) {
                    cleanupConvergentArenaEntities(this.convergentState != null ? this.convergentState.caster : null);
                    this.convergentState = null;
                    cleanupStepResources();
                    this.stage = 14;
                    emit(this.source, "SELFTEST_COMPLETE passed=" + this.passed
                            + " failed=" + this.failed
                            + " total=" + TOTAL_CASES
                            + " status=" + (this.failed == 0 ? "PASS" : "FAIL"));
                }
            }
            return finished;
        }
    }

    // =========================================================================
    // Multi-Tick Load & MSPT Stress Benchmark: /zoltraak stress <standard|raid>
    // =========================================================================
    private static final class StressSession extends ActiveSession {
        private final String preset;
        private final double maxP95Mspt;
        private final long[] tickNanos = new long[STRESS_DURATION_TICKS];
        private final List<IronGolem> stressGolems = new ArrayList<>();
        private int tickIndex = 0;
        private long startHeapBytes = 0L;
        private int baselineGargantuas = 0;
        private int baselineExplosions = 0;
        private boolean baselineHadBarriers = false;
        private SelfTestPlayerHandle casterHandle;
        private QualBossEntity raidQual;

        StressSession(CommandSourceStack source, ServerLevel level, String preset, double maxP95Mspt) {
            super(source, level);
            this.preset = preset;
            this.maxP95Mspt = maxP95Mspt;
        }

        @Override
        void begin() {
            prepareEnvironment();
            this.baselineGargantuas = GargantuaEntity.countActiveInLevel(this.level);
            this.baselineExplosions = ExplosionMagicEntity.countActiveInLevel(this.level);
            this.baselineHadBarriers = DefenseBarrierEntity.hasActiveBarriers(this.level);

            ZoltraakCinematicConfig.BEAM_BREAK_BLOCKS.set(false);
            ZoltraakCinematicConfig.EXPLOSION_BREAK_BLOCKS.set(false);
            ZoltraakCinematicConfig.MAX_ACTIVE_GARGANTUAS_PER_LEVEL.set(0);
            ZoltraakCinematicConfig.MAX_ACTIVE_EXPLOSIONS_PER_LEVEL.set(0);

            Runtime rt = Runtime.getRuntime();
            this.startHeapBytes = rt.totalMemory() - rt.freeMemory();
            emit(this.source, "STRESS_START preset=" + this.preset + " ticks=" + STRESS_DURATION_TICKS);

            boolean isRaid = "raid".equals(this.preset);
            int mobCount = isRaid ? 200 : 80;
            int gargCount = isRaid ? 2 : 1;
            int expCount = isRaid ? 2 : 1;
            int barrierCount = isRaid ? 4 : 1;

            this.casterHandle = Services.PLATFORM.createSelfTestPlayer(
                    this.level, UUID.randomUUID(), "ZoltraakQaStress");
            this.casterHandle.player().setPos(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 2.0, this.arenaOrigin.getZ() + 0.5);

            Vec3 center = new Vec3(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 12.0, this.arenaOrigin.getZ() + 0.5);

            // Spawn high-HP dummy mobs strictly within 7x7 force-loaded radius (<= 27b) so all 80/200 survive all 200 ticks
            for (int i = 0; i < mobCount; i++) {
                double angle = (i * 2.399963229728653d);
                double rad = 8.0d + (i % 16) * 1.25d;
                double mx = center.x + Math.cos(angle) * rad;
                double mz = center.z + Math.sin(angle) * rad;
                double my = center.y + ((i % 5) - 2) * 1.5d;
                IronGolem g = track(spawnDummyGolem(this.level, mx, my, mz));
                AttributeInstance maxHp = g.getAttribute(Attributes.MAX_HEALTH);
                if (maxHp != null) {
                    maxHp.setBaseValue(20000.0d);
                }
                g.setHealth(20000.0f);
                this.stressGolems.add(g);
                if (i < barrierCount) {
                    DefenseBarrierEntity barrier = track(DefenseBarrierEntity.create(
                            this.level, g, 50000.0f, DefenseBarrierEntity.MODE_DOME, STRESS_DURATION_TICKS + 40));
                    this.level.addFreshEntity(barrier);
                }
            }

            for (int i = 0; i < gargCount; i++) {
                Vec3 gPos = center.add((i - (gargCount - 1) * 0.5d) * 18.0d, 6.0d, 0.0d);
                GargantuaEntity hole = track(new GargantuaEntity(
                        this.level, this.casterHandle.player(), gPos, new Vec3(0.0, 1.0, 0.0), 500.0f, STRESS_DURATION_TICKS));
                this.level.addFreshEntity(hole);
            }

            for (int i = 0; i < expCount; i++) {
                Vec3 ePos = center.add((i - (expCount - 1) * 0.5d) * 16.0d, -4.0d, 10.0d);
                ExplosionMagicEntity exp = track(new ExplosionMagicEntity(
                        this.level, this.casterHandle.player(), ePos.add(0, 14, -10), ePos, 300.0f));
                this.level.addFreshEntity(exp);
            }

            if (isRaid) {
                QualBossEntity qual = track(ModCinematicEntities.QUAL_BOSS.get().create(this.level));
                if (qual != null) {
                    qual.moveTo(center.x, center.y + 8.0, center.z - 12.0, 0.0f, 0.0f);
                    qual.initializeHealthScaling();
                    this.level.addFreshEntity(qual);
                    this.raidQual = qual;
                }
            }
        }

        @Override
        boolean onTick(MinecraftServer server, long elapsedNanos) {
            if (elapsedNanos <= 0L) {
                // Skip partial command-dispatch tick before the first ServerTickEvent.Pre
                return false;
            }
            if (this.tickIndex < STRESS_DURATION_TICKS) {
                this.tickNanos[this.tickIndex++] = elapsedNanos;
            }

            // Keep stress golems topped up periodically so all 80/200 targets stay alive across all 200 ticks
            if (this.tickIndex % 20 == 0 && this.tickIndex < STRESS_DURATION_TICKS) {
                for (IronGolem g : this.stressGolems) {
                    if (g != null && g.isAlive()) {
                        g.setHealth(g.getMaxHealth());
                    }
                }
            }

            // In raid mode, fire a 24-bolt barrage volley every 25 ticks to stress projectile + barrier paths
            if ("raid".equals(this.preset) && (this.tickIndex % 25 == 0) && this.tickIndex < STRESS_DURATION_TICKS - 20) {
                Vec3 origin = new Vec3(this.arenaOrigin.getX() + 0.5, this.arenaOrigin.getY() + 12.0, this.arenaOrigin.getZ() + 0.5);
                for (int b = 0; b < 24; b++) {
                    double ang = (b / 24.0d) * Math.PI * 2.0d;
                    ZoltraakBarrageProjectileEntity bolt = track(new ZoltraakBarrageProjectileEntity(
                            this.level, this.casterHandle.player(), 2.0f, b % 2));
                    bolt.setPos(origin.x, origin.y, origin.z);
                    bolt.setSpawnOrigin(origin);
                    bolt.setCircleIndex(b);
                    bolt.setDeltaMovement(Math.cos(ang) * 2.2, 0.0, Math.sin(ang) * 2.2);
                    this.level.addFreshEntity(bolt);
                }
            }

            if (this.tickIndex < STRESS_DURATION_TICKS) {
                return false;
            }

            // Capture server-wide tick ring buffer cross-check + cleanup verification
            QaMetrics.TickStats measured = QaMetrics.summarizeNanos(this.tickNanos, this.tickIndex);
            QaMetrics.TickStats serverRing = QaMetrics.summarizeNanos(
                    Services.PLATFORM.getServerTickTimesNanos(server), 100);

            Runtime rt = Runtime.getRuntime();
            double heapDeltaMb = QaMetrics.bytesToMegabytes((rt.totalMemory() - rt.freeMemory()) - this.startHeapBytes);

            // Clean up all spawned entities (plus any secondary spell entities cast by our QA caster/Qual) & drops
            List<Entity> snapshot = new ArrayList<>(this.spawnedEntities);
            ServerPlayer qaCaster = this.casterHandle != null ? this.casterHandle.player() : null;
            QualBossEntity qaQual = this.raidQual;
            cleanupStepResources();
            net.minecraft.world.phys.AABB arenaBox = new net.minecraft.world.phys.AABB(this.arenaOrigin).inflate(64.0d);
            for (Entity extra : this.level.getEntitiesOfClass(Entity.class, arenaBox, e -> {
                if (e instanceof ItemEntity || e instanceof ExperienceOrb) {
                    return true;
                }
                if (e instanceof ZoltraakCinematicBeamEntity beam) {
                    return beam.getOwner() == null || beam.getOwner() == qaCaster || beam.getOwner() == qaQual;
                }
                if (e instanceof ZoltraakBarrageProjectileEntity bolt) {
                    return bolt.getOwner() == null || bolt.getOwner() == qaCaster || bolt.getOwner() == qaQual;
                }
                if (e instanceof DefenseBarrierEntity barrier) {
                    return barrier.owner() == null || this.stressGolems.contains(barrier.owner());
                }
                if (e instanceof GargantuaEntity hole) {
                    return hole.getOwner() == null || hole.getOwner() == qaCaster || hole.getOwner() == qaQual;
                }
                if (e instanceof ExplosionMagicEntity exp) {
                    return exp.getOwner() == null || exp.getOwner() == qaCaster || exp.getOwner() == qaQual;
                }
                return false;
            })) {
                extra.discard();
            }
            int remainingEntities = 0;
            for (Entity e : snapshot) {
                if (e != null && !e.isRemoved()) {
                    remainingEntities++;
                }
            }
            int leakedGarg = Math.max(0, GargantuaEntity.countActiveInLevel(this.level) - this.baselineGargantuas);
            int leakedExp = Math.max(0, ExplosionMagicEntity.countActiveInLevel(this.level) - this.baselineExplosions);
            int leakedBarrier = (!this.baselineHadBarriers && DefenseBarrierEntity.hasActiveBarriers(this.level)) ? 1 : 0;
            int totalLeftovers = remainingEntities + leakedGarg + leakedExp + leakedBarrier;

            boolean ok = QaMetrics.evaluateStressPass(measured, this.maxP95Mspt, totalLeftovers);
            emit(this.source, String.format(Locale.ROOT,
                    "STRESS %s: ticks=%d avg_mspt=%.2f p50_mspt=%.2f p95_mspt=%.2f max_mspt=%.2f server_avg_mspt=%.2f heap_delta_mb=%+.1f entities_after_cleanup=%d",
                    this.preset, measured.count(),
                    measured.avgMspt(), measured.p50Mspt(), measured.p95Mspt(), measured.maxMspt(),
                    serverRing.avgMspt(), heapDeltaMb, totalLeftovers));
            emit(this.source, "STRESS_COMPLETE preset=" + this.preset + " status=" + (ok ? "PASS" : "FAIL"));
            return true;
        }
    }
}
