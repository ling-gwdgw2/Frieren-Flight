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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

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
public class SpiegelCoreEntity extends Mob implements Enemy {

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

    @Nullable
    private Vec3 anchorPos;
    @Nullable
    private BlockPos pedestalPos;
    @Nullable
    private UUID frierenEchoUuid;
    private final Set<UUID> linkedCloneUuids = new HashSet<>();
    private final Set<UUID> participatingPlayers = new HashSet<>();

    private boolean initialEchoSpawned = false;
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
            sl.playSound(null, this.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.2f, 0.85f);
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
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.HOSTILE, 1.4f, 1.3f);
            return false;
        }

        this.lastHitWasBlindspot = res.blindspotStrike();
        boolean damaged = super.hurt(source, res.appliedDamage());
        if (damaged && res.blindspotStrike()) {
            this.damageTakenInCurrentBlindspot += res.appliedDamage();
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.6f, 1.15f);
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

        int flash = getDeflectFlashTicks();
        if (flash > 0) {
            this.entityData.set(DATA_DEFLECT_FLASH_TICKS, flash - 1);
        }

        List<ServerPlayer> challengers = getNearbyChallengers(serverLevel);
        for (ServerPlayer sp : challengers) {
            this.participatingPlayers.add(sp.getUUID());
        }

        // Initial spawn of Frieren Echo when core enters the world
        if (!this.initialEchoSpawned && this.tickCount >= 5) {
            spawnFrierenEcho(serverLevel, Math.max(1, challengers.size()), 1.0d);
            this.initialEchoSpawned = true;
        }

        // Exposed window countdown & Echo respawn if player failed to break crystal in time
        int exposed = getExposedTicks();
        if (exposed > 0) {
            int next = exposed - 1;
            this.entityData.set(DATA_EXPOSED_TICKS, next);
            this.entityData.set(DATA_BLINDSPOT_ACTIVE, false);
            if (next == 0 && resolveFrierenEcho(serverLevel) == null) {
                spawnFrierenEcho(serverLevel, Math.max(1, challengers.size()), 0.60d);
                serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 1.8f, 1.2f);
                for (ServerPlayer sp : challengers) {
                    sp.displayClientMessage(Component.translatable("message.zoltraak_cinematic.spiegel_echo_reformed"), true);
                }
            }
            return;
        }

        // Sync Echo Blindspot indicator to clients
        FrierenEchoEntity echo = resolveFrierenEcho(serverLevel);
        this.entityData.set(DATA_BLINDSPOT_ACTIVE, echo != null && echo.isInBlindspot());

        // Maintain Mirror Clones for nearby players
        if (--this.cloneMaintenanceTimer <= 0) {
            this.cloneMaintenanceTimer = CLONE_RESPAWN_INTERVAL_TICKS;
            maintainMirrorClones(serverLevel, challengers);
        }
    }

    private void spawnFrierenEcho(ServerLevel serverLevel, int playerCount, double hpFraction) {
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
            return;
        }
        FrierenEchoEntity echo = ModCinematicEntities.FRIEREN_ECHO.get().create(serverLevel);
        if (echo == null) {
            return;
        }
        echo.setLinkedCoreUuid(this.getUUID());
        echo.moveTo(this.getX() + 3.5d, this.getY() + 1.5d, this.getZ(), 0.0f, 0.0f);
        echo.initializeForEncounter(playerCount, hpFraction);
        if (Math.abs(event.getMaxHealth() - desiredHp) > 0.5d) {
            AttributeInstance hpAttr = echo.getAttribute(Attributes.MAX_HEALTH);
            if (hpAttr != null) {
                hpAttr.setBaseValue(event.getMaxHealth());
                echo.setHealth((float) (event.getMaxHealth() * Math.max(0.1d, Math.min(1.0d, hpFraction))));
            }
        }
        serverLevel.addFreshEntity(echo);
        this.frierenEchoUuid = echo.getUUID();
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
            clone.moveTo(this.getX() + Math.cos(angle) * 5.0d, this.getY(), this.getZ() + Math.sin(angle) * 5.0d, 0.0f, 0.0f);
            if (!clone.copyFromPlayer(player, this)) {
                continue;
            }
            serverLevel.addFreshEntity(clone);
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
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.SINGULARITY_EXPLODE.get(), SoundSource.HOSTILE, 2.0f, 1.35f);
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
        return SoundEvents.GLASS_BREAK;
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
        ListTag clonesTag = new ListTag();
        for (UUID id : this.linkedCloneUuids) {
            clonesTag.add(NbtUtils.createUUID(id));
        }
        tag.put("LinkedClones", clonesTag);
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
        this.linkedCloneUuids.clear();
        if (tag.contains("LinkedClones", Tag.TAG_LIST)) {
            ListTag clonesTag = tag.getList("LinkedClones", Tag.TAG_INT_ARRAY);
            for (int i = 0; i < clonesTag.size(); i++) {
                this.linkedCloneUuids.add(NbtUtils.loadUUID(clonesTag.get(i)));
            }
        }
    }
}
