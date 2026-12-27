// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.api.event.ExplosionDetonateEvent;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import com.frierenflight.zoltraakcinematic.spell.ExplosionSpell;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ExplosionMagicEntity
 * Handles the downward sky-strike beam, catastrophic blast damage,
 * shallow parabolic bowl crater carving with flung FallingBlockEntity debris,
 * and client detonation state for ExplosionMagicRenderer.
 */
public class ExplosionMagicEntity extends Entity implements TraceableEntity, OwnableEntity {

    public static final int DETONATE_TICK = 28;
    public static final int LIFETIME_TICKS = 220;

    private static final EntityDataAccessor<Integer> DATA_CASTER_ID =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_START_X =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_START_Y =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_START_Z =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_X =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Y =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Z =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_POWER =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CRATER_DEPTH =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TIME_SCALE =
            SynchedEntityData.defineId(ExplosionMagicEntity.class, EntityDataSerializers.FLOAT);

    private static final int CRATER_CARVE_SLICES = 4;
    private static final int CRATER_SCORCH_SLICES = 4;

    // Server-only per-dimension active tracker (never mutated by ClientLevel in Shared-JVM Singleplayer/LAN)
    private static final com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks.ActiveIdRegistry<ResourceKey<Level>> ACTIVE_EXPLOSIONS =
            new com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks.ActiveIdRegistry<>();

    private UUID casterUuid;
    private boolean castByPlayer = false;
    private transient java.lang.ref.WeakReference<LivingEntity> cachedFakeOwner;
    private boolean blastResolved = false;
    private transient CraterJob pendingCrater;
    public transient boolean clientDetonated = false;

    public static int countActiveInLevel(ServerLevel level) {
        if (level == null) return 0;
        return ACTIVE_EXPLOSIONS.countAlive(level.dimension(), id -> {
            Entity e = level.getEntity(id);
            return e instanceof ExplosionMagicEntity && !e.isRemoved();
        });
    }

    public static void clearLevel(ServerLevel level) {
        if (level != null) {
            ACTIVE_EXPLOSIONS.clearKey(level.dimension());
        }
    }

    public static void clearAll() {
        ACTIVE_EXPLOSIONS.clearAll();
    }

    public void onJoinServerLevel(ServerLevel serverLevel) {
        if (serverLevel != null && !this.isRemoved()) {
            ACTIVE_EXPLOSIONS.register(serverLevel.dimension(), this.getId());
        }
    }

    public void onLeaveServerLevel(ServerLevel serverLevel) {
        if (serverLevel != null) {
            ACTIVE_EXPLOSIONS.unregister(serverLevel.dimension(), this.getId());
        }
        this.pendingCrater = null;
    }

    private void registerActiveExplosion() {
        if (this.level() instanceof ServerLevel serverLevel && !this.isRemoved()) {
            ACTIVE_EXPLOSIONS.register(serverLevel.dimension(), this.getId());
        }
    }

    private void unregisterActiveExplosion() {
        if (this.level() instanceof ServerLevel serverLevel) {
            ACTIVE_EXPLOSIONS.unregister(serverLevel.dimension(), this.getId());
        }
    }

    public ExplosionMagicEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    protected boolean updateInWaterStateAndDoFluidPushing() {
        this.wasTouchingWater = false;
        return false;
    }

    @Override
    protected void doWaterSplashEffect() {
        // Pure-energy blast entity must never spawn vanilla water splash/bubble particles or splash sounds
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    public ExplosionMagicEntity(Level level, LivingEntity caster, Vec3 startPos, Vec3 targetPos, float power) {
        this(ModCinematicEntities.EXPLOSION.get(), level);
        this.setOwner(caster);
        this.setPos(targetPos.x, targetPos.y, targetPos.z);
        this.entityData.set(DATA_START_X, (float) startPos.x);
        this.entityData.set(DATA_START_Y, (float) startPos.y);
        this.entityData.set(DATA_START_Z, (float) startPos.z);
        this.entityData.set(DATA_TARGET_X, (float) targetPos.x);
        this.entityData.set(DATA_TARGET_Y, (float) targetPos.y);
        this.entityData.set(DATA_TARGET_Z, (float) targetPos.z);
        this.entityData.set(DATA_POWER, power);
        this.entityData.set(DATA_RADIUS, (float) ZoltraakCinematicConfig.getExplosionRadius());
        this.entityData.set(DATA_CRATER_DEPTH, (float) ZoltraakCinematicConfig.getExplosionCraterDepth());
        this.entityData.set(DATA_SEED, level.random.nextInt());
        this.entityData.set(DATA_TIME_SCALE, ZoltraakCinematicConfig.getExplosionAnimationScale());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CASTER_ID, -1);
        builder.define(DATA_START_X, 0.0f);
        builder.define(DATA_START_Y, 0.0f);
        builder.define(DATA_START_Z, 0.0f);
        builder.define(DATA_TARGET_X, 0.0f);
        builder.define(DATA_TARGET_Y, 0.0f);
        builder.define(DATA_TARGET_Z, 0.0f);
        builder.define(DATA_POWER, 100.0f);
        builder.define(DATA_RADIUS, 22.0f);
        builder.define(DATA_CRATER_DEPTH, 6.0f);
        builder.define(DATA_SEED, 1337);
        builder.define(DATA_TIME_SCALE, 1.0f);
    }

    public void setOwner(LivingEntity owner) {
        if (owner != null) {
            this.casterUuid = owner.getUUID();
            this.castByPlayer = owner instanceof Player;
            this.cachedFakeOwner = Services.PLATFORM.isFakePlayer(owner) ? new java.lang.ref.WeakReference<>(owner) : null;
            this.entityData.set(DATA_CASTER_ID, owner.getId());
        }
    }

    @Override
    public UUID getOwnerUUID() {
        return this.casterUuid;
    }

    @Override
    public LivingEntity getOwner() {
        if (this.casterUuid != null && this.level() instanceof ServerLevel sl) {
            Entity byUuid = sl.getEntity(this.casterUuid);
            if (byUuid instanceof LivingEntity living) return living;
        }
        int id = this.entityData.get(DATA_CASTER_ID);
        if (id >= 0) {
            Entity byId = this.level().getEntity(id);
            if (byId instanceof LivingEntity living) return living;
        }
        if (this.cachedFakeOwner != null) {
            LivingEntity fake = this.cachedFakeOwner.get();
            if (fake != null && Services.PLATFORM.isFakePlayer(fake) && fake.isAlive() && !fake.isRemoved()
                    && fake.level() == this.level()) {
                return fake;
            }
        }
        return null;
    }

    public Vec3 getStartPos() {
        return new Vec3(this.entityData.get(DATA_START_X), this.entityData.get(DATA_START_Y), this.entityData.get(DATA_START_Z));
    }

    public Vec3 getTargetPos() {
        return new Vec3(this.entityData.get(DATA_TARGET_X), this.entityData.get(DATA_TARGET_Y), this.entityData.get(DATA_TARGET_Z));
    }

    public float getPower() {
        return this.entityData.get(DATA_POWER);
    }

    public float getRadius() {
        return Math.max(4.0f, this.entityData.get(DATA_RADIUS));
    }

    public float getCraterDepth() {
        return Math.max(1.0f, this.entityData.get(DATA_CRATER_DEPTH));
    }

    public int getSeed() {
        return this.entityData.get(DATA_SEED);
    }

    public float getTimeScale() {
        return Math.max(0.4f, Math.min(2.5f, this.entityData.get(DATA_TIME_SCALE)));
    }

    public int getDetonateTick() {
        return Math.max(4, Math.round(DETONATE_TICK * getTimeScale()));
    }

    public int getLifetimeTicks() {
        return Math.max(getDetonateTick() + 20, Math.round(LIFETIME_TICKS * getTimeScale()));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            // Idempotent registration so NBT-reloaded entities are tracked across both loaders
            registerActiveExplosion();
            float timeScale = getTimeScale();
            float pitchScale = Mth.clamp(1.0f / timeScale, 0.55f, 1.65f);
            int skyLockTick = Math.max(2, Math.round(7.0f * timeScale));
            int pillarDropTick = Math.max(skyLockTick + 2, Math.round(15.0f * timeScale));
            int detonateTick = getDetonateTick();

            // Stage 1-2 (t = 1..skyLockTick): Dedicated crimson diagonal launch + sky apex lens-flare lock
            if (this.tickCount == 1) {
                Vec3 s = getStartPos();
                serverLevel.playSound(null, s.x, s.y, s.z, ModCinematicSounds.EXPLOSION_LAUNCH.get(), SoundSource.PLAYERS, 2.8f, 1.0f * pitchScale);
            }
            // Stage 3 (t = 15..28): Dedicated orbital crimson pillar drop + vacuum constriction into custom detonation
            if (this.tickCount == pillarDropTick) {
                Vec3 tPos = getTargetPos();
                serverLevel.playSound(null, tPos.x, tPos.y, tPos.z, ModCinematicSounds.EXPLOSION_PILLAR.get(), SoundSource.PLAYERS, 3.2f, 1.0f * pitchScale);
            }

            if (this.tickCount >= detonateTick && !this.blastResolved) {
                this.blastResolved = true;
                resolveDetonation(serverLevel);
            } else if (this.pendingCrater != null) {
                advanceCraterJob(serverLevel);
            }

            if (this.tickCount >= getLifetimeTicks()) {
                if (this.pendingCrater != null) {
                    flushPendingCrater(serverLevel);
                }
                this.discard();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        unregisterActiveExplosion();
        // Do not flush pendingCrater on KILLED/UNLOADED/early removal; normal lifetime completion flushes in tick()
        this.pendingCrater = null;
        super.remove(reason);
    }

    private void resolveDetonation(ServerLevel level) {
        Vec3 center = getTargetPos();
        float initialRadius = getRadius();
        LivingEntity owner = getOwner();
        float initialBaseDamage = ExplosionSpell.computeBlastDamage(getPower());
        boolean initialBreakBlocks = ZoltraakCinematicConfig.isExplosionBreakBlocks()
                && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        boolean initialVolcanicCrater = ZoltraakCinematicConfig.isExplosionVolcanicCrater();

        ExplosionDetonateEvent detonateEvent = new ExplosionDetonateEvent(
                level, this, owner, center, initialBaseDamage, initialRadius, initialBreakBlocks, initialVolcanicCrater
        );
        NeoForge.EVENT_BUS.post(detonateEvent);
        if (detonateEvent.isCanceled()) {
            return;
        }

        float resolvedRadius = detonateEvent.getRadius();
        float resolvedBaseDamage = detonateEvent.getBaseDamage();
        boolean resolvedBreakBlocks = detonateEvent.isBreakBlocks();
        boolean resolvedVolcanicCrater = detonateEvent.isVolcanicCrater();

        if (resolvedRadius > 0.01f && Math.abs(resolvedRadius - initialRadius) > 0.01f) {
            this.entityData.set(DATA_RADIUS, resolvedRadius);
        }

        // Dedicated Megumin-style anime Explosion detonation sound
        level.playSound(null, center.x, center.y, center.z, ModCinematicSounds.EXPLOSION_DETONATE.get(), SoundSource.PLAYERS, 5.0f, 1.0f);

        if (resolvedRadius > 0.01f && resolvedBaseDamage > 0.001f) {
            applyBlastDamage(level, center, resolvedRadius, resolvedBaseDamage, owner);
        }

        if (resolvedBreakBlocks && resolvedRadius > 0.01f) {
            startProgressiveCrater(level, center, resolvedRadius, resolvedVolcanicCrater);
        }
    }

    public static float computeRadialDamage(float baseDamage, double dist, double reach) {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.computeExplosionRadialDamage(baseDamage, dist, reach);
    }

    private void applyBlastDamage(ServerLevel level, Vec3 center, double radius, float baseDamage, Entity owner) {
        double reach = radius * 1.15;
        AABB bounds = new AABB(
                center.x - reach, center.y - reach * 0.75, center.z - reach,
                center.x + reach, center.y + reach * 1.25, center.z + reach
        );
        var school = ModCinematicSpells.EXPLOSION.get().getSchoolType();
        DamageSource mobDmgSource = ExplosionDamage.source(level, this, this);
        DamageSource playerDmgSource = owner != null ? ExplosionDamage.source(level, this, owner) : mobDmgSource;
        boolean respectFF = ZoltraakCinematicConfig.isProtectAllies();

        List<Entity> candidates = level.getEntities(this, bounds, Entity::isAlive);
        java.util.Map<UUID, Entity> bestHitByTarget = new java.util.LinkedHashMap<>();
        java.util.Map<UUID, Double> bestDistByTarget = new java.util.HashMap<>();

        for (Entity e : candidates) {
            LivingEntity target = ZoltraakDamage.resolveLivingTarget(e);
            if (target == null || !target.isAlive() || target instanceof ArmorStand) continue;
            if (target.getType().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) continue;
            if (owner != null && target == owner) continue;
            if (owner != null && respectFF && DamageSources.isFriendlyFireBetween(owner, target)) continue;
            if (target instanceof Player player && (player.isCreative() || player.isSpectator()
                    || (owner instanceof Player op && !op.canHarmPlayer(player))
                    || (owner == null && this.castByPlayer && !level.getServer().isPvpAllowed()))) continue;

            double dist = Math.sqrt(e.getBoundingBox().distanceToSqr(center));
            if (dist > reach) continue;

            UUID id = target.getUUID();
            Entity prev = bestHitByTarget.get(id);
            if (prev == null || ZoltraakDamage.isPreferredPart(e, prev)
                    || (!ZoltraakDamage.isPreferredPart(prev, e) && dist < bestDistByTarget.get(id))) {
                bestHitByTarget.put(id, e);
                bestDistByTarget.put(id, dist);
            }
        }

        for (java.util.Map.Entry<UUID, Entity> entry : bestHitByTarget.entrySet()) {
            Entity rawEntity = entry.getValue();
            LivingEntity target = ZoltraakDamage.resolveLivingTarget(rawEntity);
            if (target == null || !target.isAlive()) continue;
            double dist = bestDistByTarget.get(entry.getKey());

            // Use blast entity as causingEntity for mobs/bosses so range-capped bosses (e.g. L_Ender's Cataclysm)
            // measure distance from the detonation epicenter rather than the distant caster, while preserving kill credit.
            DamageSource dmgSource = (target instanceof Player && owner != null) ? playerDmgSource : mobDmgSource;
            if (owner instanceof Player player) {
                target.setLastHurtByPlayer(player);
            }

            float dmg = computeRadialDamage(baseDamage, dist, reach);
            if (dmg > 0.0f) {
                ZoltraakDamage.applyToHitEntity(rawEntity, target, dmg, dmgSource, school, true, this.castByPlayer);
            }
        }
    }

    private void startProgressiveCrater(ServerLevel level, Vec3 center, float resolvedRadius, boolean volcanicCrater) {
        double craterR = com.frierenflight.zoltraakcinematic.logic.SpellMath.computeExplosionCraterRadius(resolvedRadius);
        if (craterR <= 0.01d) {
            return;
        }
        double depth = Math.min(getCraterDepth(), craterR * 0.55);
        int minY = Math.max(level.getMinBuildHeight() + 1, Mth.floor(center.y - depth - 2.0));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.ceil(center.y + craterR * 0.78));
        int minX = Mth.floor(center.x - craterR);
        int maxX = Mth.ceil(center.x + craterR);
        int minZ = Mth.floor(center.z - craterR);
        int maxZ = Mth.ceil(center.z + craterR);

        this.pendingCrater = new CraterJob(center, craterR, depth, resolvedRadius, volcanicCrater, minX, maxX, minY, maxY, minZ, maxZ);
        // Carve first 25% slice immediately on detonation tick; remaining 3 slices + volcanic scorch run over next 4 ticks while blast flash hides the crater
        advanceCraterJob(level);
    }

    private void advanceCraterJob(ServerLevel level) {
        CraterJob job = this.pendingCrater;
        if (job == null) return;

        if (job.nextSlice < CRATER_CARVE_SLICES) {
            int[] bounds = com.frierenflight.zoltraakcinematic.logic.SpellMath.computeCraterSliceBounds(
                    job.minX, job.maxX, job.nextSlice, CRATER_CARVE_SLICES
            );
            job.nextSlice++;
            if (bounds[0] <= bounds[1]) {
                carveCraterSlice(level, job, bounds[0], bounds[1]);
            }
            if (job.nextSlice >= CRATER_CARVE_SLICES && !job.volcanicCrater) {
                this.pendingCrater = null;
            }
        } else if (job.nextScorchSlice < CRATER_SCORCH_SLICES) {
            int[] bounds = com.frierenflight.zoltraakcinematic.logic.SpellMath.computeCraterSliceBounds(
                    job.minX, job.maxX, job.nextScorchSlice, CRATER_SCORCH_SLICES
            );
            job.nextScorchSlice++;
            if (bounds[0] <= bounds[1]) {
                scorchCraterSlice(level, job, bounds[0], bounds[1]);
            }
            if (job.nextScorchSlice >= CRATER_SCORCH_SLICES) {
                this.pendingCrater = null;
            }
        } else {
            this.pendingCrater = null;
        }
    }

    private void flushPendingCrater(ServerLevel level) {
        while (this.pendingCrater != null) {
            advanceCraterJob(level);
        }
    }

    // Pass 1 slice: Carve parabolic blast bowl for X columns in [sliceMinX..sliceMaxX] with claim-mod filtering
    private void carveCraterSlice(ServerLevel level, CraterJob job, int sliceMinX, int sliceMaxX) {
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        List<BlockPos> candidates = new ArrayList<>();
        for (int x = sliceMinX; x <= sliceMaxX; x++) {
            double dx = x + 0.5 - job.center.x;
            int ix = x - job.minX;
            for (int z = job.minZ; z <= job.maxZ; z++) {
                double dz = z + 0.5 - job.center.z;
                double hr2 = (dx * dx + dz * dz) * job.invR2;
                if (hr2 > 1.02) continue;

                // Subtle organic edge roughness so crater isn't a smooth geometric cone
                double jitter = (Math.sin(x * 0.71 + z * 0.53) + Math.cos(x * 0.47 - z * 0.83)) * 0.45;
                if (hr2 > 0.94 + jitter * 0.08) continue;

                double bowlFloorY = job.center.y - job.depth * (1.0 - Math.min(1.0, hr2)) + jitter * 0.65;
                int floorBlockY = Math.max(job.minY, Mth.floor(bowlFloorY));
                int iz = z - job.minZ;
                job.insideCrater[ix][iz] = true;
                job.carvedFloor[ix][iz] = floorBlockY;

                for (int y = job.maxY; y >= floorBlockY; y--) {
                    double dy = Math.max(0.0, y + 0.5 - job.center.y);
                    if ((dx * dx + dy * dy + dz * dz) * job.invR2 > 1.04) continue;

                    mPos.set(x, y, z);
                    if (!level.isLoaded(mPos)) continue;
                    BlockState state = level.getBlockState(mPos);
                    if (state.isAir() || state.hasBlockEntity()
                            || state.is(ModCinematicTags.Blocks.EXPLOSION_UNBREAKABLE)) continue;
                    float destroySpeed = state.getDestroySpeed(level, mPos);
                    if (destroySpeed < 0.0f || state.getBlock().getExplosionResistance() >= 900.0f) continue;

                    candidates.add(mPos.immutable());
                }
            }
        }

        if (!candidates.isEmpty()) {
            List<BlockPos> allowed = Services.PLATFORM.filterExplosionAffectedBlocks(
                    level, this, getOwner(), job.center, job.resolvedRadius, candidates);
            BlockState air = Blocks.AIR.defaultBlockState();
            for (BlockPos bp : allowed) {
                if (level.isLoaded(bp)) {
                    level.setBlock(bp, air, 2);
                }
            }
        }
    }

    // Pass 2 slice: Scorch the carved crater slice [sliceMinX..sliceMaxX] into volcanic magma, fissures, charred stone & fire
    // while filtering all planned surface/wall/fire mutations through ExplosionEvent.Detonate for 2D & 3D claim safety.
    private void scorchCraterSlice(ServerLevel level, CraterJob job, int sliceMinX, int sliceMaxX) {
        if (!job.volcanicCrater) {
            return;
        }

        boolean igniteFire = ZoltraakCinematicConfig.isExplosionCraterFire();
        int seed = getSeed();
        double angleOffset1 = (seed & 255) * 0.02454369;
        double angleOffset2 = ((seed >> 8) & 255) * 0.02454369;

        BlockState magmaState = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState blackstoneState = Blocks.BLACKSTONE.defaultBlockState();
        BlockState basaltState = Blocks.BASALT.defaultBlockState();
        BlockState deepslateState = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        BlockState fireState = Blocks.FIRE.defaultBlockState();
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos abovePos = new BlockPos.MutableBlockPos();

        Map<BlockPos, BlockState> plannedBlocks = new LinkedHashMap<>();
        Map<BlockPos, BlockPos> plannedFires = new LinkedHashMap<>();

        for (int x = sliceMinX; x <= sliceMaxX; x++) {
            double dx = x + 0.5 - job.center.x;
            int ix = x - job.minX;
            for (int z = job.minZ; z <= job.maxZ; z++) {
                int iz = z - job.minZ;
                if (!job.insideCrater[ix][iz]) continue;

                double dz = z + 0.5 - job.center.z;
                double rNorm = Math.sqrt(Math.max(0.0, (dx * dx + dz * dz) * job.invR2));
                int floorBlockY = job.carvedFloor[ix][iz];

                // Locate exposed solid terrain block at or just below the carved floor (avoids floating blocks over caves/air)
                int surfaceY = -9999;
                int searchMinY = Math.max(level.getMinBuildHeight() + 1, floorBlockY - 3);
                for (int sy = floorBlockY - 1; sy >= searchMinY; sy--) {
                    mPos.set(x, sy, z);
                    if (!level.isLoaded(mPos)) {
                        surfaceY = -9999;
                        break;
                    }
                    BlockState s = level.getBlockState(mPos);
                    if (!s.getFluidState().isEmpty()) {
                        surfaceY = -9999; // Never scorch underwater or inside lava pools
                        break;
                    }
                    if (!s.isAir()) {
                        if (isScorchableTerrain(level, mPos, s)) {
                            surfaceY = sy;
                        }
                        break;
                    }
                }
                if (surfaceY == -9999) continue;

                // Ensure the block directly above the crater surface is open air (not under a roof or fluid)
                abovePos.set(x, surfaceY + 1, z);
                if (!level.isLoaded(abovePos)) continue;
                BlockState aboveState = level.getBlockState(abovePos);
                if (!aboveState.isAir() || !aboveState.getFluidState().isEmpty()) continue;

                // Organic multi-frequency noise & domain-warped radial fissures radiating outward from the epicenter
                double nCoarse = volcanicNoise(x * 0.16, z * 0.16, seed);
                double nFine = volcanicNoise(x * 0.42 + 17.3, z * 0.42 - 11.7, seed ^ 0x5A3C);
                double hRand = columnHash(x, z, seed);
                double angle = Math.atan2(dz, dx);

                double warp = (nCoarse - 0.5) * 2.4 + (nFine - 0.5) * 0.9;
                double fissure1 = Math.pow(1.0 - Math.abs(Math.sin((angle * 6.0 + rNorm * 3.6 + warp + angleOffset1) * 0.5)), 3.2);
                double fissure2 = Math.pow(1.0 - Math.abs(Math.sin((angle * 11.0 - rNorm * 5.0 - warp * 0.8 + angleOffset2) * 0.5)), 4.0) * 0.84;
                double fissure = Math.max(fissure1, fissure2);

                // Ragged outer scorch edge so the rim blends naturally into surrounding grass/dirt/stone
                double scorchReach = 0.86 + (nCoarse - 0.5) * 0.22 + fissure * 0.14;
                if (rNorm > scorchReach) continue;

                // Determine volcanic block type for surface crust
                double coreRadius = 0.34 + (nCoarse - 0.5) * 0.16;
                boolean isMagmaCore = rNorm < coreRadius && hRand < (0.86 - rNorm * 0.35);
                boolean isMagmaFissure = rNorm < 0.86 && fissure > (0.48 + rNorm * 0.22);

                BlockState chosenSurface;
                if (isMagmaCore || isMagmaFissure) {
                    chosenSurface = magmaState;
                } else {
                    chosenSurface = pickScorchedStone(rNorm, nCoarse, nFine, hRand, blackstoneState, basaltState, deepslateState);
                }

                BlockPos surfacePos = new BlockPos(x, surfaceY, z);
                plannedBlocks.put(surfacePos, chosenSurface);

                // Also scorch exposed stepped wall sides on steeper inner crater slopes (no raw dirt seams peeking out)
                int minNeighborFloor = floorBlockY;
                if (ix > 0 && job.insideCrater[ix - 1][iz]) minNeighborFloor = Math.min(minNeighborFloor, job.carvedFloor[ix - 1][iz]);
                if (ix + 1 < job.sizeX && job.insideCrater[ix + 1][iz]) minNeighborFloor = Math.min(minNeighborFloor, job.carvedFloor[ix + 1][iz]);
                if (iz > 0 && job.insideCrater[ix][iz - 1]) minNeighborFloor = Math.min(minNeighborFloor, job.carvedFloor[ix][iz - 1]);
                if (iz + 1 < job.sizeZ && job.insideCrater[ix][iz + 1]) minNeighborFloor = Math.min(minNeighborFloor, job.carvedFloor[ix][iz + 1]);

                int wallBottomY = Math.max(level.getMinBuildHeight() + 1, Math.min(surfaceY - 1, minNeighborFloor - 1));
                int wallLimitY = Math.max(wallBottomY, surfaceY - 2);
                for (int wy = surfaceY - 1; wy >= wallLimitY; wy--) {
                    mPos.set(x, wy, z);
                    BlockState ws = level.getBlockState(mPos);
                    if (!isScorchableTerrain(level, mPos, ws)) break;
                    BlockState wallMat = (isMagmaFissure && wy == surfaceY - 1 && hRand < 0.45)
                            ? magmaState
                            : pickScorchedStone(rNorm, nCoarse, nFine, columnHash(x, z + wy * 13, seed), blackstoneState, basaltState, deepslateState);
                    plannedBlocks.put(mPos.immutable(), wallMat);
                }

                // Scattered surface fire on magma veins & charred rock
                if (igniteFire && rNorm < 0.84) {
                    double fireChance = (chosenSurface == magmaState)
                            ? (0.14 - rNorm * 0.06)
                            : (0.065 * (1.0 - rNorm * 0.65));
                    double fireRoll = columnHash(x * 3 + 11, z * 5 - 7, seed ^ 0x2F91);
                    if (fireRoll < fireChance) {
                        plannedFires.put(abovePos.immutable(), surfacePos);
                    }
                }
            }
        }

        if (plannedBlocks.isEmpty() && plannedFires.isEmpty()) {
            return;
        }

        List<BlockPos> allCandidates = new ArrayList<>(plannedBlocks.size() + plannedFires.size());
        allCandidates.addAll(plannedBlocks.keySet());
        for (BlockPos firePos : plannedFires.keySet()) {
            if (!plannedBlocks.containsKey(firePos)) {
                allCandidates.add(firePos);
            }
        }

        List<BlockPos> allowedList = Services.PLATFORM.filterExplosionAffectedBlocks(
                level, this, getOwner(), job.center, job.resolvedRadius, allCandidates);
        if (allowedList.isEmpty()) {
            return;
        }
        Set<BlockPos> allowedSet = new HashSet<>(allowedList);

        for (Map.Entry<BlockPos, BlockState> entry : plannedBlocks.entrySet()) {
            BlockPos pos = entry.getKey();
            if (allowedSet.contains(pos) && level.isLoaded(pos)) {
                level.setBlock(pos, entry.getValue(), 2);
            }
        }

        for (Map.Entry<BlockPos, BlockPos> entry : plannedFires.entrySet()) {
            BlockPos firePos = entry.getKey();
            BlockPos surfacePos = entry.getValue();
            if (allowedSet.contains(firePos) && allowedSet.contains(surfacePos)
                    && level.isLoaded(firePos) && fireState.canSurvive(level, firePos)) {
                level.setBlock(firePos, fireState, 2);
            }
        }
    }

    private static final class CraterJob {
        final Vec3 center;
        final double depth;
        final double invR2;
        final float resolvedRadius;
        final boolean volcanicCrater;
        final int minX;
        final int maxX;
        final int minY;
        final int maxY;
        final int minZ;
        final int maxZ;
        final int sizeX;
        final int sizeZ;
        final int[][] carvedFloor;
        final boolean[][] insideCrater;
        int nextSlice = 0;
        int nextScorchSlice = 0;

        CraterJob(Vec3 center, double craterR, double depth, float resolvedRadius, boolean volcanicCrater,
                  int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
            this.center = center;
            this.depth = depth;
            this.invR2 = 1.0 / (craterR * craterR);
            this.resolvedRadius = resolvedRadius;
            this.volcanicCrater = volcanicCrater;
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.minZ = minZ;
            this.maxZ = maxZ;
            this.sizeX = maxX - minX + 1;
            this.sizeZ = maxZ - minZ + 1;
            this.carvedFloor = new int[this.sizeX][this.sizeZ];
            this.insideCrater = new boolean[this.sizeX][this.sizeZ];
        }
    }

    private static boolean isScorchableTerrain(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || state.is(ModCinematicTags.Blocks.EXPLOSION_UNBREAKABLE)) {
            return false;
        }
        float destroySpeed = state.getDestroySpeed(level, pos);
        if (destroySpeed < 0.0f || state.getBlock().getExplosionResistance() >= 900.0f) {
            return false;
        }
        return state.isFaceSturdy(level, pos, Direction.UP);
    }

    private static BlockState pickScorchedStone(
            double rNorm, double nCoarse, double nFine, double hRand,
            BlockState blackstone, BlockState basalt, BlockState cobbledDeepslate
    ) {
        // Inner crater leans charred blackstone + basalt; outer rim transitions softly through cobbled deepslate
        double rimBlend = Mth.clamp((rNorm - 0.32) / 0.55, 0.0, 1.0);
        double patch = nCoarse * 0.62 + nFine * 0.28 + hRand * 0.10;
        if (patch < 0.44 - rimBlend * 0.14) {
            return blackstone;
        }
        if (patch < 0.78 - rimBlend * 0.16) {
            return basalt;
        }
        return cobbledDeepslate;
    }

    private static double volcanicNoise(double x, double z, int seed) {
        double s1 = (seed & 0xFF) * 0.13;
        double s2 = ((seed >> 8) & 0xFF) * 0.17;
        double a = Math.sin(x * 1.13 + s1) * Math.cos(z * 1.07 - s2);
        double b = Math.sin((x * 0.71 - z * 0.89) * 1.65 + s2);
        double c = Math.cos((x * 0.93 + z * 0.61) * 2.35 - s1);
        return Mth.clamp(0.5 + (a * 0.45 + b * 0.35 + c * 0.20) * 0.5, 0.0, 1.0);
    }

    private static double columnHash(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= (h >>> 16);
        return (h & 0x7FFFFFFF) / (double) 0x7FFFFFFF;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("CasterUuid")) this.casterUuid = tag.getUUID("CasterUuid");
        this.castByPlayer = tag.getBoolean("CastByPlayer");
        this.blastResolved = tag.getBoolean("BlastResolved");
        this.entityData.set(DATA_START_X, tag.getFloat("SX"));
        this.entityData.set(DATA_START_Y, tag.getFloat("SY"));
        this.entityData.set(DATA_START_Z, tag.getFloat("SZ"));
        this.entityData.set(DATA_TARGET_X, tag.getFloat("TX"));
        this.entityData.set(DATA_TARGET_Y, tag.getFloat("TY"));
        this.entityData.set(DATA_TARGET_Z, tag.getFloat("TZ"));
        this.entityData.set(DATA_POWER, tag.contains("Power") ? tag.getFloat("Power") : 100.0f);
        this.entityData.set(DATA_RADIUS, tag.contains("Radius") ? tag.getFloat("Radius") : 22.0f);
        this.entityData.set(DATA_CRATER_DEPTH, tag.contains("Depth") ? tag.getFloat("Depth") : 6.0f);
        this.entityData.set(DATA_SEED, tag.getInt("Seed"));
        this.entityData.set(DATA_TIME_SCALE, tag.contains("TimeScale") ? tag.getFloat("TimeScale") : 1.0f);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.casterUuid != null) tag.putUUID("CasterUuid", this.casterUuid);
        tag.putBoolean("CastByPlayer", this.castByPlayer);
        tag.putBoolean("BlastResolved", this.blastResolved);
        tag.putFloat("SX", this.entityData.get(DATA_START_X));
        tag.putFloat("SY", this.entityData.get(DATA_START_Y));
        tag.putFloat("SZ", this.entityData.get(DATA_START_Z));
        tag.putFloat("TX", this.entityData.get(DATA_TARGET_X));
        tag.putFloat("TY", this.entityData.get(DATA_TARGET_Y));
        tag.putFloat("TZ", this.entityData.get(DATA_TARGET_Z));
        tag.putFloat("Power", this.entityData.get(DATA_POWER));
        tag.putFloat("Radius", this.entityData.get(DATA_RADIUS));
        tag.putFloat("Depth", this.entityData.get(DATA_CRATER_DEPTH));
        tag.putInt("Seed", this.entityData.get(DATA_SEED));
        tag.putFloat("TimeScale", this.entityData.get(DATA_TIME_SCALE));
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Vec3 start = getStartPos();
        Vec3 target = getTargetPos();
        double r = Math.max(32.0d, (double) getRadius() * 1.8d);
        double minX = Math.min(start.x, target.x) - r;
        double minY = Math.min(start.y, target.y) - r;
        double minZ = Math.min(start.z, target.z) - r;
        double maxX = Math.max(start.x, target.x) + r;
        double maxY = Math.max(start.y, target.y + getRadius() * 3.5d) + r + 48.0d;
        double maxZ = Math.max(start.z, target.z) + r;
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
