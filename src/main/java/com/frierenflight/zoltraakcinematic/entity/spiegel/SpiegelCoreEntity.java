// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.api.event.SpiegelCloneSpawnEvent;
import com.frierenflight.zoltraakcinematic.api.event.SpiegelCoreShatterEvent;
import com.frierenflight.zoltraakcinematic.block.entity.SpiegelPedestalBlockEntity;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Spiegel Core ({@code spiegel_core}): the fragile purple-and-gold crystal true body of the
 * Water-Mirror Demon. Cannot attack directly, stays anchored above its pedestal/spawn point,
 * orchestrates {@link FrierenEchoEntity} and player {@link MirrorCloneEntity} respawns, and
 * enforces Dual-Path vulnerability (full 30s exposure after defeating Echo, OR capped stealth
 * Blindspot Strikes with Mana Concealment Pendant / Mirror Clone swap during Echo's Blindspot).
 */
public class SpiegelCoreEntity extends Mob implements Enemy, GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_EXPOSED_TICKS =
            SynchedEntityData.defineId(SpiegelCoreEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BLINDSPOT_ACTIVE =
            SynchedEntityData.defineId(SpiegelCoreEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DEFLECT_FLASH_TICKS =
            SynchedEntityData.defineId(SpiegelCoreEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_CLONE_COUNT =
            SynchedEntityData.defineId(SpiegelCoreEntity.class, EntityDataSerializers.INT);

    private static final double ARENA_RADIUS = 36.0d;
    private static final int CLONE_RESPAWN_INTERVAL_TICKS = 600; // 30s

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation ANIM_IDLE_SEALED = RawAnimation.begin().thenLoop("idle_sealed");
    private static final RawAnimation ANIM_BLINDSPOT = RawAnimation.begin().thenLoop("blindspot_open");
    private static final RawAnimation ANIM_EXPOSED = RawAnimation.begin().thenLoop("exposed_vulnerable");
    private static final RawAnimation ANIM_DEFLECT = RawAnimation.begin().thenPlay("deflect_flash");
    private static final RawAnimation ANIM_SHATTER_DEATH = RawAnimation.begin().thenPlayAndHold("shatter_death");

    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(
            Component.translatable("entity.zoltraak_cinematic.spiegel_core"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
    ).setDarkenScreen(false).setPlayBossMusic(false).setCreateWorldFog(false);

    @Nullable
    private Vec3 anchorPos;
    @Nullable
    private BlockPos pedestalPos;
    @Nullable
    private UUID frierenEchoUuid;
    private final Set<UUID> linkedCloneUuids = new HashSet<>();
    private final Set<UUID> participatingPlayers = new HashSet<>();

    private boolean initialEchoSpawned = false;
    private int echoRetryCooldown = 0;
    private int echoMissingTicks = 0;
    private int cloneMaintenanceTimer = 100;
    private int lastBlindspotWindowId = -1;
    private float damageTakenInCurrentBlindspot = 0.0f;
    private boolean lastHitWasBlindspot = false;

    public SpiegelCoreEntity(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 80;
        this.setNoGravity(true);
        this.setPersistenceRequired();
        this.noCulling = true;
    }

    public static AttributeSupplier.Builder prepareAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, SpiegelEncounterMath.DEFAULT_CORE_HEALTH)
                .add(Attributes.ARMOR, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_EXPOSED_TICKS, 0);
        builder.define(DATA_BLINDSPOT_ACTIVE, false);
        builder.define(DATA_DEFLECT_FLASH_TICKS, 0);
        builder.define(DATA_ACTIVE_CLONE_COUNT, 0);
    }

    @Override
    protected void registerGoals() {
        // The Spiegel crystal itself never moves or attacks
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spiegel_core_ctrl", 4, state -> {
            if (!this.isAlive() || this.isDeadOrDying()) {
                return state.setAndContinue(ANIM_SHATTER_DEATH);
            }
            if (this.isExposed()) {
                return state.setAndContinue(ANIM_EXPOSED);
            }
            if (this.getDeflectFlashTicks() > 0) {
                return state.setAndContinue(ANIM_DEFLECT);
            }
            if (this.isBlindspotActive()) {
                return state.setAndContinue(ANIM_BLINDSPOT);
            }
            return state.setAndContinue(ANIM_IDLE_SEALED);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animCache;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        double cfgHp = ZoltraakCinematicConfig.getSpiegelCoreHealth();
        AttributeInstance hpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(cfgHp);
            this.setHealth((float) cfgHp);
        }
        if (this.anchorPos == null) {
            this.anchorPos = this.position();
        }
        return data;
    }

    public void initializeAnchor(Vec3 pos, @Nullable BlockPos pedestalPos) {
        this.anchorPos = pos;
        this.pedestalPos = pedestalPos != null ? pedestalPos.immutable() : null;
        this.setPos(pos.x, pos.y, pos.z);
        double cfgHp = ZoltraakCinematicConfig.getSpiegelCoreHealth();
        AttributeInstance hpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(cfgHp);
            this.setHealth((float) cfgHp);
        }
    }

    public int getExposedTicks() {
        return this.entityData.get(DATA_EXPOSED_TICKS);
    }

    public boolean isExposed() {
        return getExposedTicks() > 0;
    }

    public boolean isBlindspotActive() {
        return this.entityData.get(DATA_BLINDSPOT_ACTIVE);
    }

    public int getDeflectFlashTicks() {
        return this.entityData.get(DATA_DEFLECT_FLASH_TICKS);
    }

    public int getActiveCloneCount() {
        return this.entityData.get(DATA_ACTIVE_CLONE_COUNT);
    }

    @Nullable
    public UUID getFrierenEchoUuid() {
        return this.frierenEchoUuid;
    }

    public void setLinkedFrierenEcho(@Nullable FrierenEchoEntity echo) {
        this.frierenEchoUuid = echo != null ? echo.getUUID() : null;
        this.initialEchoSpawned = true;
    }

    @Nullable
    public FrierenEchoEntity resolveFrierenEcho(ServerLevel serverLevel) {
        if (this.frierenEchoUuid == null) {
            return null;
        }
        Entity entity = serverLevel.getEntity(this.frierenEchoUuid);
        return (entity instanceof FrierenEchoEntity echo && echo.isAlive()) ? echo : null;
    }

    public void onFrierenEchoDefeated() {
        int exposedTicks = Math.max(20, ZoltraakCinematicConfig.getSpiegelExposedSeconds() * 20);
        this.entityData.set(DATA_EXPOSED_TICKS, exposedTicks);
        this.entityData.set(DATA_BLINDSPOT_ACTIVE, false);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_CORE_SHATTER.get(), SoundSource.HOSTILE, 2.0f, 1.25f);
            for (ServerPlayer player : getNearbyChallengers(sl)) {
                player.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_shield_broken"), true);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide() || !this.isAlive()) {
            return false;
        }
        ServerLevel serverLevel = (ServerLevel) this.level();
        boolean voidBypass = source != null && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        Entity attacker = source != null ? source.getEntity() : null;
        boolean friendlyFire = attacker instanceof AbstractMirrorHumanoidEntity m && !m.isPlayerSummoned();

        FrierenEchoEntity echo = resolveFrierenEcho(serverLevel);
        boolean echoBlindspot = echo != null && echo.isInBlindspot();
        if (echo != null && echo.getBlindspotWindowId() != this.lastBlindspotWindowId) {
            this.lastBlindspotWindowId = echo.getBlindspotWindowId();
            this.damageTakenInCurrentBlindspot = 0.0f;
        }

        boolean attackerHasStealth = false;
        if (attacker instanceof Player player) {
            this.participatingPlayers.add(player.getUUID());
            attackerHasStealth = Services.PLATFORM.hasEquippedCurio(player, ModCinematicItems.MANA_CONCEALMENT_PENDANT.get())
                    || SpiegelEvents.hasActiveBlindspotStealth(serverLevel, player.getUUID());
        }

        SpiegelEncounterMath.CoreHitResult res = SpiegelEncounterMath.evaluateCoreHit(
                voidBypass,
                friendlyFire,
                isExposed(),
                echoBlindspot,
                ZoltraakCinematicConfig.isSpiegelBlindspotStrikeEnabled(),
                attackerHasStealth,
                amount,
                this.damageTakenInCurrentBlindspot,
                (float) ZoltraakCinematicConfig.getSpiegelBlindspotMaxDamage()
        );

        if (!res.allowed()) {
            this.entityData.set(DATA_DEFLECT_FLASH_TICKS, 10);
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_SHIELD_DEFLECT.get(), SoundSource.HOSTILE, 1.5f, 1.0f);
            return false;
        }

        this.lastHitWasBlindspot = res.blindspotStrike();
        boolean damaged = super.hurt(source, res.appliedDamage());
        if (damaged && res.blindspotStrike()) {
            this.damageTakenInCurrentBlindspot += res.appliedDamage();
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_BLINDSPOT_CHIME.get(), SoundSource.HOSTILE, 1.7f, 1.25f);
            if (attacker instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_blindspot_strike"), true);
            }
        }
        return damaged;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.anchorPos == null) {
            this.anchorPos = this.position();
        }
        this.setDeltaMovement(Vec3.ZERO);
        if (this.distanceToSqr(this.anchorPos) > 0.04d) {
            this.setPos(this.anchorPos.x, this.anchorPos.y, this.anchorPos.z);
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        SpiegelEvents.registerCore(serverLevel, this.getId());

        float hpRatio = this.getMaxHealth() > 0.0f ? (this.getHealth() / this.getMaxHealth()) : 0.0f;
        this.bossEvent.setProgress(Math.max(0.0f, Math.min(1.0f, hpRatio)));

        int flash = getDeflectFlashTicks();
        if (flash > 0) {
            this.entityData.set(DATA_DEFLECT_FLASH_TICKS, flash - 1);
        }

        List<ServerPlayer> challengers = getNearbyChallengers(serverLevel);
        for (ServerPlayer sp : challengers) {
            this.participatingPlayers.add(sp.getUUID());
        }

        // Initial spawn of Frieren Echo when core enters the world (retry if canceled/failed)
        if (!this.initialEchoSpawned && this.tickCount >= 5) {
            if (this.echoRetryCooldown > 0) {
                this.echoRetryCooldown--;
            } else if (spawnFrierenEcho(serverLevel, Math.max(1, challengers.size()), 1.0d)) {
                this.initialEchoSpawned = true;
                this.echoMissingTicks = 0;
            } else {
                this.echoRetryCooldown = 40;
            }
        }

        // Exposed window countdown & Echo respawn if player failed to break crystal in time
        int exposed = getExposedTicks();
        if (exposed > 0) {
            int next = exposed - 1;
            this.entityData.set(DATA_EXPOSED_TICKS, next);
            this.entityData.set(DATA_BLINDSPOT_ACTIVE, false);
            this.echoMissingTicks = 0;
            if (next == 0 && resolveFrierenEcho(serverLevel) == null) {
                spawnFrierenEcho(serverLevel, Math.max(1, challengers.size()), 0.60d);
                serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_AWAKEN.get(), SoundSource.HOSTILE, 1.8f, 1.12f);
                for (ServerPlayer sp : challengers) {
                    sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_echo_reformed"), true);
                }
            }
            return;
        }

        // Sync Echo Blindspot indicator to clients and self-heal if Echo was discarded/unloaded
        FrierenEchoEntity echo = resolveFrierenEcho(serverLevel);
        this.entityData.set(DATA_BLINDSPOT_ACTIVE, echo != null && echo.isInBlindspot());
        if (this.initialEchoSpawned && echo == null) {
            this.echoMissingTicks++;
            if (this.echoMissingTicks >= 120) {
                this.echoMissingTicks = 0;
                if (!spawnFrierenEcho(serverLevel, Math.max(1, challengers.size()), 0.60d)) {
                    // Prevent permanent invulnerability if Echo spawn is blocked by an event listener
                    onFrierenEchoDefeated();
                } else {
                    serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_AWAKEN.get(), SoundSource.HOSTILE, 1.8f, 1.12f);
                    for (ServerPlayer sp : challengers) {
                        sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_echo_reformed"), true);
                    }
                }
            }
        } else {
            this.echoMissingTicks = 0;
        }

        // Maintain Mirror Clones for nearby players
        if (--this.cloneMaintenanceTimer <= 0) {
            this.cloneMaintenanceTimer = CLONE_RESPAWN_INTERVAL_TICKS;
            maintainMirrorClones(serverLevel, challengers);
        }
    }

    private boolean spawnFrierenEcho(ServerLevel serverLevel, int playerCount, double hpFraction) {
        double desiredHp = SpiegelEncounterMath.computeFrierenEchoMaxHealth(
                playerCount,
                ZoltraakCinematicConfig.getFrierenEchoBaseHealth(),
                ZoltraakCinematicConfig.getFrierenEchoHealthPerPlayer(),
                SpiegelEncounterMath.DEFAULT_ECHO_MAX_HEALTH_CAP
        );
        SpiegelCloneSpawnEvent event = new SpiegelCloneSpawnEvent(
                serverLevel, this, null, true, desiredHp, List.of("zoltraak_cinematic:zoltraak", "zoltraak_cinematic:zoltraak_barrage", "zoltraak_cinematic:defense")
        );
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return false;
        }
        FrierenEchoEntity echo = ModCinematicEntities.FRIEREN_ECHO.get().create(serverLevel);
        if (echo == null) {
            return false;
        }
        echo.setLinkedCoreUuid(this.getUUID());
        Vec3 spawnPos = findSafeSpawnPos(serverLevel, echo, 3.5d, 1.5d, 0.0d);
        echo.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, 0.0f, 0.0f);
        echo.initializeForEncounter(playerCount, hpFraction);
        if (Math.abs(event.getMaxHealth() - desiredHp) > 0.5d) {
            AttributeInstance hpAttr = echo.getAttribute(Attributes.MAX_HEALTH);
            if (hpAttr != null) {
                hpAttr.setBaseValue(event.getMaxHealth());
                echo.setHealth((float) (event.getMaxHealth() * Math.max(0.1d, Math.min(1.0d, hpFraction))));
            }
        }
        if (!serverLevel.addFreshEntity(echo)) {
            return false;
        }
        this.frierenEchoUuid = echo.getUUID();
        return true;
    }

    private Vec3 findSafeSpawnPos(ServerLevel serverLevel, Entity entity, double radius, double yOffset, double startAngle) {
        double[] radii = {radius, radius * 0.5d, 0.0d};
        for (double r : radii) {
            int steps = r <= 0.01d ? 1 : 8;
            for (int i = 0; i < steps; i++) {
                double angle = startAngle + i * (Math.PI * 2.0d / steps);
                Vec3 cand = new Vec3(this.getX() + Math.cos(angle) * r, this.getY() + yOffset, this.getZ() + Math.sin(angle) * r);
                if (serverLevel.noCollision(entity, entity.getBoundingBox().move(cand.subtract(entity.position())))) {
                    return cand;
                }
            }
        }
        return this.position();
    }

    private void maintainMirrorClones(ServerLevel serverLevel, List<ServerPlayer> challengers) {
        pruneLinkedClones(serverLevel);
        int desiredCap = SpiegelEncounterMath.computeMaxClonesForArena(
                challengers.size(),
                ZoltraakCinematicConfig.getMirrorCloneMaxPerCore()
        );
        if (this.linkedCloneUuids.size() >= desiredCap || challengers.isEmpty()) {
            this.entityData.set(DATA_ACTIVE_CLONE_COUNT, this.linkedCloneUuids.size());
            return;
        }

        Set<UUID> alreadyCopied = new HashSet<>();
        for (UUID cloneId : this.linkedCloneUuids) {
            Entity e = serverLevel.getEntity(cloneId);
            if (e instanceof MirrorCloneEntity clone && clone.getCopiedPlayerUuid() != null) {
                alreadyCopied.add(clone.getCopiedPlayerUuid());
            }
        }

        int angleIdx = 0;
        for (ServerPlayer player : challengers) {
            if (this.linkedCloneUuids.size() >= desiredCap) {
                break;
            }
            if (alreadyCopied.contains(player.getUUID())) {
                continue;
            }
            MirrorCloneEntity clone = ModCinematicEntities.MIRROR_CLONE.get().create(serverLevel);
            if (clone == null) {
                continue;
            }
            double angle = (angleIdx++) * (Math.PI * 2.0d / Math.max(1, desiredCap));
            Vec3 spawnPos = findSafeSpawnPos(serverLevel, clone, 5.0d, 0.0d, angle);
            clone.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, 0.0f, 0.0f);
            if (!clone.copyFromPlayer(player, this)) {
                continue;
            }
            if (!serverLevel.addFreshEntity(clone)) {
                continue;
            }
            this.linkedCloneUuids.add(clone.getUUID());
            alreadyCopied.add(player.getUUID());
        }
        this.entityData.set(DATA_ACTIVE_CLONE_COUNT, this.linkedCloneUuids.size());
    }

    private void pruneLinkedClones(ServerLevel serverLevel) {
        Iterator<UUID> it = this.linkedCloneUuids.iterator();
        while (it.hasNext()) {
            Entity e = serverLevel.getEntity(it.next());
            if (!(e instanceof MirrorCloneEntity clone) || !clone.isAlive() || clone.isRemoved()) {
                it.remove();
            }
        }
    }

    private List<ServerPlayer> getNearbyChallengers(ServerLevel serverLevel) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : serverLevel.players()) {
            if (!sp.isSpectator() && !sp.isCreative() && sp.isAlive()
                    && sp.distanceToSqr(this) <= ARENA_RADIUS * ARENA_RADIUS) {
                out.add(sp);
            }
        }
        return out;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        this.bossEvent.removeAllPlayers();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_CORE_SHATTER.get(), SoundSource.HOSTILE, 2.2f, 0.95f);
            clearLinkedConstructs(serverLevel);

            if (this.pedestalPos != null) {
                BlockEntity be = serverLevel.getBlockEntity(this.pedestalPos);
                if (be instanceof SpiegelPedestalBlockEntity pedestal) {
                    pedestal.onCoreShattered();
                }
            }

            SpiegelCoreShatterEvent event = new SpiegelCoreShatterEvent(
                    serverLevel,
                    this,
                    cause != null ? cause.getEntity() : null,
                    this.lastHitWasBlindspot,
                    Math.max(1, this.participatingPlayers.size())
            );
            NeoForge.EVENT_BUS.post(event);
        }
    }

    /**
     * Exact signature adapted for Forge 1.20.1 by {@code build_multiloader.py} section #12.
     * Solo drops come from {@code loot_table/entities/spiegel_core.json}; extra shards scale for multiplayer raids.
     */
    @Override
    protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel serverLevel, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(serverLevel, damageSource, recentlyHit);
        int bonus = SpiegelEncounterMath.computeRaidBonusShards(
                this.participatingPlayers.size(),
                ZoltraakCinematicConfig.isQualRaidBonusDropsEnabled()
        );
        if (bonus > 0) {
            this.spawnAtLocation(new ItemStack(ModCinematicItems.SPIEGEL_SHARD.get(), bonus));
        }
    }

    public void clearLinkedConstructs(ServerLevel serverLevel) {
        FrierenEchoEntity echo = resolveFrierenEcho(serverLevel);
        if (echo != null) {
            echo.discard();
        }
        this.frierenEchoUuid = null;
        for (UUID cloneId : new ArrayList<>(this.linkedCloneUuids)) {
            Entity e = serverLevel.getEntity(cloneId);
            if (e != null && !e.isRemoved()) {
                e.discard();
            }
        }
        this.linkedCloneUuids.clear();
        this.entityData.set(DATA_ACTIVE_CLONE_COUNT, 0);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bossEvent.removeAllPlayers();
        SpiegelEvents.unregisterCore(this.level(), this.getId());
        super.remove(reason);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
        // Stationary anchored crystal
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModCinematicSounds.SPIEGEL_CORE_SHATTER.get();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.anchorPos != null) {
            tag.putDouble("AnchorX", this.anchorPos.x);
            tag.putDouble("AnchorY", this.anchorPos.y);
            tag.putDouble("AnchorZ", this.anchorPos.z);
        }
        if (this.pedestalPos != null) {
            tag.putLong("PedestalPos", this.pedestalPos.asLong());
        }
        if (this.frierenEchoUuid != null) {
            tag.putUUID("FrierenEchoUuid", this.frierenEchoUuid);
        }
        tag.putBoolean("InitialEchoSpawned", this.initialEchoSpawned);
        tag.putInt("ExposedTicks", getExposedTicks());
        tag.putInt("LastBlindspotWindowId", this.lastBlindspotWindowId);
        tag.putFloat("DamageTakenInCurrentBlindspot", this.damageTakenInCurrentBlindspot);
        ListTag clonesTag = new ListTag();
        for (UUID id : this.linkedCloneUuids) {
            clonesTag.add(NbtUtils.createUUID(id));
        }
        tag.put("LinkedClones", clonesTag);
        ListTag participantsTag = new ListTag();
        for (UUID id : this.participatingPlayers) {
            participantsTag.add(NbtUtils.createUUID(id));
        }
        tag.put("ParticipatingPlayers", participantsTag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorX")) {
            this.anchorPos = new Vec3(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ"));
        }
        this.pedestalPos = tag.contains("PedestalPos") ? BlockPos.of(tag.getLong("PedestalPos")) : null;
        this.frierenEchoUuid = tag.hasUUID("FrierenEchoUuid") ? tag.getUUID("FrierenEchoUuid") : null;
        this.initialEchoSpawned = tag.getBoolean("InitialEchoSpawned");
        this.entityData.set(DATA_EXPOSED_TICKS, Math.max(0, tag.getInt("ExposedTicks")));
        this.lastBlindspotWindowId = tag.contains("LastBlindspotWindowId") ? tag.getInt("LastBlindspotWindowId") : -1;
        float savedBlindspotDmg = tag.getFloat("DamageTakenInCurrentBlindspot");
        this.damageTakenInCurrentBlindspot = Float.isFinite(savedBlindspotDmg) ? Math.max(0.0f, savedBlindspotDmg) : 0.0f;
        this.linkedCloneUuids.clear();
        if (tag.contains("LinkedClones", Tag.TAG_LIST)) {
            ListTag clonesTag = tag.getList("LinkedClones", Tag.TAG_INT_ARRAY);
            for (int i = 0; i < clonesTag.size(); i++) {
                this.linkedCloneUuids.add(NbtUtils.loadUUID(clonesTag.get(i)));
            }
        }
        this.participatingPlayers.clear();
        if (tag.contains("ParticipatingPlayers", Tag.TAG_LIST)) {
            ListTag participantsTag = tag.getList("ParticipatingPlayers", Tag.TAG_INT_ARRAY);
            for (int i = 0; i < participantsTag.size(); i++) {
                this.participatingPlayers.add(NbtUtils.loadUUID(participantsTag.get(i)));
            }
        }
    }
}
