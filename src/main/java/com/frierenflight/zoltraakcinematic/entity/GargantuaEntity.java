// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.api.event.GargantuaDetonateEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakNeoForgeEvents;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.logic.ActiveIdRegistry;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * GargantuaEntity (MC 26.4 / Renderpearl-safe):
 * Supermassive rotating Kerr black hole with gravitational pull, tidal accretion damage,
 * anti-burial clearance, and final supernova detonation. Zero client imports on server.
 */
public class GargantuaEntity extends Entity implements TraceableEntity, OwnableEntity {

    public static final int LIFETIME_TICKS = 1200;
    public static final int TEAR_END_TICK = 60;
    public static final int HOLD_END_TICK = 1060;
    public static final int CRITICAL_START_TICK = 1060;
    public static final int CRITICAL_END_TICK = 1100;
    public static final int BLAST_TICK = 1100;
    public static final int FADE_START_TICK = 1115;

    public static final float GRAVITATIONAL_RADIUS = 4.0f;
    public static final float SPIN = 0.6f;
    public static final float HORIZON_RADIUS = 1.8f;
    public static final float SHADOW_RADIUS = 5.196f;
    public static final float DISK_INNER_RADIUS = 3.83f;
    public static final float DISK_OUTER_RADIUS = 13.5f;
    public static final double PULL_RADIUS = 100.0d;
    public static final double BLAST_RADIUS = 32.0d;
    public static final int MAX_VORTEX_ENTITIES_PER_TICK = 128;

    private static final EntityDataAccessor<Integer> DATA_CASTER_ID =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_START_GAME_TICK =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_SEED =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_AXIS_X =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AXIS_Y =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AXIS_Z =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SWALLOWED =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DISPLAY =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_SPELL_POWER =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_MAX_LIFETIME =
            SynchedEntityData.defineId(GargantuaEntity.class, EntityDataSerializers.INT);

    private static final ActiveIdRegistry<ResourceKey<Level>> ACTIVE_GARGANTUAS = new ActiveIdRegistry<>();

    /** Client-only lifecycle callbacks wired in Phase 4 (zero client imports here). */
    private static volatile Consumer<GargantuaEntity> clientTickHook;
    private static volatile Consumer<GargantuaEntity> clientRemoveHook;

    public static void setClientHooks(@Nullable Consumer<GargantuaEntity> onTick,
                                      @Nullable Consumer<GargantuaEntity> onRemove) {
        clientTickHook = onTick;
        clientRemoveHook = onRemove;
    }

    private UUID casterUuid;
    private boolean castByPlayer = false;
    private transient WeakReference<LivingEntity> cachedFakeOwner;
    private boolean blastResolved = false;
    public transient boolean clientBlastTriggered = false;
    public transient boolean clientCutsceneTriggered = false;

    public GargantuaEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public GargantuaEntity(Level level, LivingEntity caster, Vec3 center, Vec3 spinAxis) {
        this(level, caster, center, spinAxis, 500.0f);
    }

    public GargantuaEntity(Level level, LivingEntity caster, Vec3 center, Vec3 spinAxis, float spellPower) {
        this(level, caster, center, spinAxis, spellPower, LIFETIME_TICKS);
    }

    public GargantuaEntity(Level level, LivingEntity caster, Vec3 center, Vec3 spinAxis, float spellPower, int customLifetime) {
        this(ModCinematicEntities.GARGANTUA.get(), level);
        setPos(center.x, center.y, center.z);
        this.entityData.set(DATA_MAX_LIFETIME, Math.max(60, customLifetime));
        configure(caster, center, spinAxis, level.getRandom().nextInt(), spellPower);
    }

    public static int countActiveInLevel(ServerLevel level) {
        if (level == null) return 0;
        return ACTIVE_GARGANTUAS.countAlive(level.dimension(), id -> {
            Entity e = level.getEntity(id);
            return e instanceof GargantuaEntity && !e.isRemoved();
        });
    }

    public static void clearLevel(ServerLevel level) {
        if (level != null) {
            ACTIVE_GARGANTUAS.clearKey(level.dimension());
        }
    }

    public static void clearAll() {
        ACTIVE_GARGANTUAS.clearAll();
    }

    public void onJoinServerLevel(ServerLevel serverLevel) {
        if (serverLevel != null && !this.isRemoved()) {
            ACTIVE_GARGANTUAS.register(serverLevel.dimension(), this.getId());
        }
    }

    public void onLeaveServerLevel(ServerLevel serverLevel) {
        if (serverLevel != null) {
            ACTIVE_GARGANTUAS.unregister(serverLevel.dimension(), this.getId());
        }
    }

    private void registerActiveGargantua() {
        if (this.level() instanceof ServerLevel serverLevel && !this.isRemoved()) {
            ACTIVE_GARGANTUAS.register(serverLevel.dimension(), this.getId());
        }
    }

    private void unregisterActiveGargantua() {
        if (this.level() instanceof ServerLevel serverLevel) {
            ACTIVE_GARGANTUAS.unregister(serverLevel.dimension(), this.getId());
        }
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
    protected boolean updateFluidInteraction() {
        return false;
    }

    @Override
    protected void doWaterSplashEffect() {}

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    public void configure(LivingEntity caster, Vec3 center, Vec3 spinAxis, int seed) {
        configure(caster, center, spinAxis, seed, 500.0f);
    }

    public void configure(LivingEntity caster, Vec3 center, Vec3 spinAxis, int seed, float spellPower) {
        if (caster != null) {
            this.casterUuid = caster.getUUID();
            this.castByPlayer = caster instanceof Player;
            this.cachedFakeOwner = Services.PLATFORM.isFakePlayer(caster) ? new WeakReference<>(caster) : null;
            this.entityData.set(DATA_CASTER_ID, caster.getId());
        }
        this.entityData.set(DATA_START_GAME_TICK, this.level().getGameTime());
        this.entityData.set(DATA_SEED, seed);
        this.entityData.set(DATA_SPELL_POWER, Math.max(1.0f, spellPower));
        Vec3 normAxis = (spinAxis != null && spinAxis.lengthSqr() > 0.001)
                ? spinAxis.normalize()
                : new Vec3(0.055d, 0.997d, 0.055d).normalize();
        this.entityData.set(DATA_AXIS_X, (float) normAxis.x);
        this.entityData.set(DATA_AXIS_Y, (float) normAxis.y);
        this.entityData.set(DATA_AXIS_Z, (float) normAxis.z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CASTER_ID, -1);
        builder.define(DATA_START_GAME_TICK, -1L);
        builder.define(DATA_SEED, 0);
        builder.define(DATA_AXIS_X, 0.0f);
        builder.define(DATA_AXIS_Y, 1.0f);
        builder.define(DATA_AXIS_Z, 0.0f);
        builder.define(DATA_SWALLOWED, 0);
        builder.define(DATA_DISPLAY, false);
        builder.define(DATA_SPELL_POWER, 500.0f);
        builder.define(DATA_MAX_LIFETIME, LIFETIME_TICKS);
    }

    public int getCasterId() {
        return this.entityData.get(DATA_CASTER_ID);
    }

    public float getSpellPower() {
        return this.entityData.get(DATA_SPELL_POWER);
    }

    public void setSpellPower(float power) {
        this.entityData.set(DATA_SPELL_POWER, Math.max(1.0f, power));
    }

    public int getMaxLifetimeTicks() {
        return this.entityData.get(DATA_MAX_LIFETIME);
    }

    public void setMaxLifetimeTicks(int ticks) {
        this.entityData.set(DATA_MAX_LIFETIME, Math.max(60, ticks));
    }

    public int getTearEndTick() {
        int max = getMaxLifetimeTicks();
        if (max == LIFETIME_TICKS) return TEAR_END_TICK;
        return Math.max(20, Math.round(max * 0.10f));
    }

    public int getBlastTick() {
        int max = getMaxLifetimeTicks();
        if (max == LIFETIME_TICKS) return BLAST_TICK;
        return Math.max(getTearEndTick() + 40, Math.round(max * 0.875f));
    }

    public int getCriticalStartTick() {
        int max = getMaxLifetimeTicks();
        if (max == LIFETIME_TICKS) return CRITICAL_START_TICK;
        return Math.max(getTearEndTick() + 20, getBlastTick() - 30);
    }

    public int getHoldEndTick() {
        return getCriticalStartTick();
    }

    public int getCriticalEndTick() {
        return getBlastTick();
    }

    public int getFadeStartTick() {
        int max = getMaxLifetimeTicks();
        if (max == LIFETIME_TICKS) return FADE_START_TICK;
        return Math.min(max - 10, getBlastTick() + 10);
    }

    public static boolean isEntityImmuneToVortex(Entity entity, LivingEntity caster) {
        if (entity == null || entity == caster) return true;
        if (entity instanceof ArmorStand) return true;
        if (entity instanceof FallingBlockEntity) return true;
        if (entity.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.GARGANTUA_IMMUNE)
                || entity.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) {
            return true;
        }
        LivingEntity living = (entity instanceof LivingEntity l) ? l : ZoltraakDamage.resolveLivingTarget(entity);
        if (living == caster && caster != null) return true;
        if (living != null && (living.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.GARGANTUA_IMMUNE)
                || living.getType().builtInRegistryHolder().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST))) {
            return true;
        }
        if (living instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) return true;
            if (caster instanceof Player cp && !cp.canHarmPlayer(p)) return true;
        }
        if (caster instanceof QualBossEntity && living instanceof QualBossEntity) {
            return true;
        }
        if (caster != null && living != null && ZoltraakCinematicConfig.isProtectAllies()
                && ArcaneDamageResolver.isFriendlyFireBetween(caster, living)) {
            return true;
        }
        return false;
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.casterUuid;
    }

    @Nullable
    @Override
    public EntityReference<LivingEntity> getOwnerReference() {
        return this.casterUuid != null ? EntityReference.of(this.casterUuid) : null;
    }

    @Override
    public LivingEntity getOwner() {
        if (this.level() instanceof ServerLevel serverLevel) {
            return resolveCaster(serverLevel);
        }
        int id = getCasterId();
        if (id >= 0) {
            Entity e = this.level().getEntity(id);
            if (e instanceof LivingEntity living) return living;
        }
        return null;
    }

    public int getSwallowedCount() {
        return this.entityData.get(DATA_SWALLOWED);
    }

    public void noteSwallowed() {
        addSwallowed(1);
    }

    private void addSwallowed(int delta) {
        if (delta > 0) {
            this.entityData.set(DATA_SWALLOWED, this.getSwallowedCount() + delta);
        }
    }

    private static int vortexEntityPriority(Entity e) {
        if (e instanceof Player) return 0;
        if (e instanceof LivingEntity || ZoltraakDamage.resolveLivingTarget(e) != null) return 1;
        if (e instanceof Projectile) return 2;
        return 3;
    }

    public Vec3 spinAxis() {
        return new Vec3(
                this.entityData.get(DATA_AXIS_X),
                this.entityData.get(DATA_AXIS_Y),
                this.entityData.get(DATA_AXIS_Z)
        );
    }

    public int getTimelineAgeTicks() {
        return this.tickCount;
    }

    public static float resolveVisualAgeTicks(long levelGameTime, long startGameTick,
                                              int tickCount, int maxLifetimeTicks, float partialTicks) {
        return SpellMath.resolveGargantuaVisualAge(
                levelGameTime, startGameTick, tickCount, maxLifetimeTicks, partialTicks);
    }

    public static double computePullProximity(double distance, double pullRadius) {
        return SpellMath.computeGargantuaPullProximity(distance, pullRadius);
    }

    public static float computeBlastFalloff(double distance, double blastRadius) {
        return SpellMath.computeGargantuaBlastFalloff(distance, blastRadius);
    }

    public float getVisualAgeTicks(float partialTicks) {
        return resolveVisualAgeTicks(
                this.level().getGameTime(),
                this.entityData.get(DATA_START_GAME_TICK),
                this.tickCount,
                getMaxLifetimeTicks(),
                partialTicks
        );
    }

    public Vec3 centre(float partialTicks) {
        double x = Mth.lerp((double) partialTicks, this.xo, this.getX());
        double y = Mth.lerp((double) partialTicks, this.yo, this.getY());
        double z = Mth.lerp((double) partialTicks, this.zo, this.getZ());
        return new Vec3(x, y, z);
    }

    public float gravitationalRadius(float partialTicks) {
        float age = getVisualAgeTicks(partialTicks);
        if (age <= 0.0f) return 0.15f;
        int tearEnd = getTearEndTick();
        int holdEnd = getHoldEndTick();
        int critEnd = getCriticalEndTick();
        if (age < (float) tearEnd) {
            return SpellMath.computeGargantuaOpeningRadius(age / (float) tearEnd, GRAVITATIONAL_RADIUS);
        }
        if (age <= (float) holdEnd) {
            return GRAVITATIONAL_RADIUS;
        }
        if (age <= (float) critEnd) {
            float p = Math.clamp((age - (float) holdEnd) / Math.max(1.0f, (float) critEnd - (float) holdEnd), 0.0f, 1.0f);
            float pinch = p * p * (0.35f + 0.65f * p);
            return Math.clamp(GRAVITATIONAL_RADIUS - 1.65f * pinch, 2.35f, GRAVITATIONAL_RADIUS);
        }
        float bp = blastProgress(partialTicks);
        float recoil = 1.0f - (float) Math.pow(1.0f - bp, 2.2);
        return 2.35f + 0.75f * recoil;
    }

    public float opened(float partialTicks) {
        float age = getVisualAgeTicks(partialTicks);
        if (age <= 0.0f) return 0.0f;
        int tearEnd = getTearEndTick();
        int blastTick = getBlastTick();
        int maxLife = getMaxLifetimeTicks();
        if (age < (float) tearEnd) {
            float progress = age / (float) tearEnd;
            return Math.clamp(smoothstep(progress), 0.0f, 1.0f);
        }
        float postDuration = Math.max(20.0f, (float) (maxLife - blastTick));
        float dissolveStart = (float) blastTick + postDuration * 0.84f;
        if (age <= dissolveStart) {
            return 1.0f;
        }
        if (age >= (float) maxLife) {
            return 0.0f;
        }
        float dissolveProgress = (age - dissolveStart) / Math.max(1.0f, (float) maxLife - dissolveStart);
        return Math.clamp(1.0f - smoothstep(dissolveProgress), 0.0f, 1.0f);
    }

    public float criticality(float partialTicks) {
        float age = getVisualAgeTicks(partialTicks);
        int holdEnd = getHoldEndTick();
        int critEnd = getCriticalEndTick();
        if (age <= (float) holdEnd) return 0.0f;
        if (age >= (float) critEnd) return 1.0f;
        float p = Math.clamp((age - (float) holdEnd) / Math.max(1.0f, (float) critEnd - (float) holdEnd), 0.0f, 1.0f);
        return Math.clamp(p * p * (1.20f - 0.20f * p), 0.0f, 1.0f);
    }

    public boolean isBlasting(float partialTicks) {
        return getVisualAgeTicks(partialTicks) >= (float) getBlastTick();
    }

    public float blastProgress(float partialTicks) {
        float age = getVisualAgeTicks(partialTicks);
        int blastTick = getBlastTick();
        if (age < (float) blastTick) return 0.0f;
        float duration = Math.max(20.0f, (float) (getMaxLifetimeTicks() - blastTick));
        return Math.clamp((age - (float) blastTick) / duration, 0.0f, 1.0f);
    }

    public float blastFlash(float partialTicks) {
        if (!isBlasting(partialTicks)) return 0.0f;
        float p = blastProgress(partialTicks);
        return (1.0f - p) * (1.0f - p);
    }

    public float fade(float partialTicks) {
        float age = getVisualAgeTicks(partialTicks);
        int fadeStart = getFadeStartTick();
        int maxLife = getMaxLifetimeTicks();
        if (age <= (float) fadeStart) return 0.0f;
        return Math.clamp((age - (float) fadeStart) / ((float) maxLife - (float) fadeStart), 0.0f, 1.0f);
    }

    public float brightness(float partialTicks) {
        float age = getVisualAgeTicks(partialTicks);
        int tearEnd = getTearEndTick();
        int holdEnd = getHoldEndTick();
        int critEnd = getCriticalEndTick();
        int maxLife = getMaxLifetimeTicks();
        if (age <= (float) tearEnd) {
            return 0.5f + 0.5f * opened(partialTicks);
        }
        if (age <= (float) holdEnd) {
            return 1.0f;
        }
        if (age <= (float) critEnd) {
            return 1.0f + 0.45f * criticality(partialTicks);
        }
        if (age <= (float) maxLife) {
            float bp = blastProgress(partialTicks);
            return (1.0f + 0.25f * (1.0f - bp)) * opened(partialTicks);
        }
        return 0.0f;
    }

    private static float smoothstep(float x) {
        float t = Math.clamp(x, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    public AABB computeGargantuaCullingBounds() {
        Vec3 c = centre(1.0f);
        double r = 256.0;
        return new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide()) {
            Consumer<GargantuaEntity> hook = clientTickHook;
            if (hook != null) {
                hook.accept(this);
            }
        }

        if (!this.level().isClientSide()) {
            Vec3 c = centre(1.0f);

            if (this.tickCount == 1) {
                this.level().playSound(null, c.x, c.y, c.z, ModCinematicSounds.SINGULARITY_CHARGE.get(), SoundSource.WEATHER, 4.0f, 0.95f);
            }

            int tearEnd = getTearEndTick();
            int holdEnd = getHoldEndTick();
            if (this.tickCount > tearEnd && this.tickCount <= holdEnd && this.tickCount % 40 == 0) {
                this.level().playSound(null, c.x, c.y, c.z, ModCinematicSounds.SINGULARITY_ACTIVE.get(), SoundSource.WEATHER, 2.5f, 1.0f);
            }
        }

        if (!this.level().isClientSide() && this.level() instanceof ServerLevel serverLevel) {
            registerActiveGargantua();
            applyGroundClearance(serverLevel);

            if (this.tickCount <= getCriticalEndTick()) {
                applyPull(serverLevel);
            }

            if (this.tickCount >= getBlastTick() && !this.blastResolved) {
                this.blastResolved = true;
                resolveBlast(serverLevel);
            }

            if (this.tickCount >= getMaxLifetimeTicks()) {
                this.discard();
                return;
            }
        }

        if (this.tickCount >= getMaxLifetimeTicks()) {
            this.discard();
        }
    }

    private void applyGroundClearance(ServerLevel level) {
        if (this.tickCount > 70) return;

        Vec3 pos = this.position();
        BlockPos blockPos = BlockPos.containing(pos.x, pos.y, pos.z);

        BlockState bs = level.getBlockState(blockPos);
        if (!bs.isAir() && !bs.getCollisionShape(level, blockPos).isEmpty()) {
            for (int dy = 1; dy <= 24; dy++) {
                BlockPos downPos = blockPos.below(dy);
                if (downPos.getY() > level.getMinY() && level.getBlockState(downPos).isAir()) {
                    this.setPos(pos.x, downPos.getY() + 0.5d, pos.z);
                    return;
                }
                BlockPos upPos = blockPos.above(dy);
                if (upPos.getY() < level.getMaxY() && level.getBlockState(upPos).isAir()) {
                    this.setPos(pos.x, upPos.getY() + 0.5d, pos.z);
                    return;
                }
            }
            return;
        }

        Vec3 downTrace = pos.subtract(0.0d, 55.0d, 0.0d);
        HitResult groundHit = level.clip(new ClipContext(
                pos, downTrace,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this
        ));

        Vec3 upTrace = pos.add(0.0d, 40.0d, 0.0d);
        HitResult ceilingHit = level.clip(new ClipContext(
                pos, upTrace,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this
        ));

        if (ceilingHit.getType() != HitResult.Type.MISS) {
            double ceilingY = ceilingHit.getLocation().y;
            double groundY = (groundHit.getType() != HitResult.Type.MISS)
                    ? groundHit.getLocation().y
                    : (pos.y - 4.0d);
            double availableGap = Math.max(0.0d, ceilingY - groundY);
            double minSafeY = groundY + Math.min(2.0d, availableGap * 0.45d);
            double maxSafeY = Math.max(minSafeY, ceilingY - Math.min(4.5d, availableGap * 0.45d));

            if (pos.y < minSafeY || pos.y > maxSafeY) {
                this.setPos(pos.x, Math.clamp(pos.y, minSafeY, maxSafeY), pos.z);
            }
            return;
        }

        if (groundHit.getType() != HitResult.Type.MISS) {
            double groundY = groundHit.getLocation().y;
            double currentClearance = pos.y - groundY;
            double desiredClearance = 34.0d;

            if (currentClearance < desiredClearance) {
                double diff = desiredClearance - currentClearance;
                if (this.tickCount <= 2) {
                    this.setPos(pos.x, pos.y + diff, pos.z);
                } else {
                    double step = Math.min(1.4d, Math.max(0.15d, diff * 0.16d));
                    this.setPos(pos.x, pos.y + step, pos.z);
                }
            }
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        Consumer<GargantuaEntity> hook = clientRemoveHook;
        if (hook != null) {
            hook.accept(this);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        unregisterActiveGargantua();
        super.remove(reason);
        if (this.level().isClientSide()) {
            Consumer<GargantuaEntity> hook = clientRemoveHook;
            if (hook != null) {
                hook.accept(this);
            }
        }
    }

    private void applyPull(ServerLevel level) {
        Vec3 center = centre(1.0f);
        double eventHorizonDist = (double) (HORIZON_RADIUS * GRAVITATIONAL_RADIUS);
        double diskRadius = 32.0d;
        double pullDist = ZoltraakCinematicConfig.getPullRadius();
        double pullDistSq = pullDist * pullDist;
        LivingEntity caster = resolveCaster(level);

        AABB box = new AABB(center.x - pullDist, center.y - pullDist, center.z - pullDist,
                center.x + pullDist, center.y + pullDist, center.z + pullDist);

        List<Entity> list = level.getEntities(this, box, e -> e.isAlive() && !isEntityImmuneToVortex(e, caster));
        int processLimit = list.size();
        int maxVortexCap = Math.max(16, ZoltraakCinematicConfig.getGargantuaMaxEntitiesPerTick());
        if (processLimit > maxVortexCap) {
            list.sort((a, b) -> {
                int pa = vortexEntityPriority(a);
                int pb = vortexEntityPriority(b);
                if (pa != pb) return Integer.compare(pa, pb);
                return Double.compare(a.position().distanceToSqr(center), b.position().distanceToSqr(center));
            });
            processLimit = maxVortexCap;
        }

        float tidalPct = (float) ZoltraakCinematicConfig.getTidalDamage();
        double baseAccel = ZoltraakCinematicConfig.getPullStrength();
        boolean doDamageTick = (this.tickCount % 8 == 0);
        Map<UUID, Entity> tidalHits = doDamageTick ? new LinkedHashMap<>() : null;
        Map<UUID, Double> tidalDists = doDamageTick ? new HashMap<>() : null;
        int swallowedDelta = 0;

        for (int i = 0; i < processLimit; i++) {
            Entity e = list.get(i);
            double boxDistSq = e.getBoundingBox().distanceToSqr(center);
            if (boxDistSq > pullDistSq) continue;
            double boxDist = Math.sqrt(boxDistSq);

            Vec3 delta = center.subtract(e.position().add(0, e.getBbHeight() * 0.5, 0));
            double d = delta.length();
            if (d < 0.001) d = 0.001;

            if (doDamageTick && boxDist <= diskRadius) {
                LivingEntity targetLiving = ZoltraakDamage.resolveLivingTarget(e);
                if (targetLiving != null && targetLiving.isAlive() && !isEntityImmuneToVortex(targetLiving, caster)) {
                    UUID id = targetLiving.getUUID();
                    Entity prev = tidalHits.get(id);
                    if (prev == null || ZoltraakDamage.isPreferredPart(e, prev)
                            || (!ZoltraakDamage.isPreferredPart(prev, e) && boxDist < tidalDists.get(id))) {
                        tidalHits.put(id, e);
                        tidalDists.put(id, boxDist);
                    }
                }
            }

            boolean syncMotionPacket;
            if (e instanceof Player) {
                syncMotionPacket = (d <= 40.0) || (((this.tickCount + e.getId()) % 2) == 0);
            } else if (e instanceof LivingEntity || ZoltraakDamage.resolveLivingTarget(e) != null) {
                syncMotionPacket = (d <= eventHorizonDist) || (((this.tickCount + e.getId()) % 2) == 0);
            } else {
                syncMotionPacket = (((this.tickCount + e.getId()) % 3) == 0);
            }

            if (d <= eventHorizonDist) {
                if (e instanceof Projectile) {
                    swallowedDelta++;
                    e.discard();
                    continue;
                }
                if (e instanceof ItemEntity item) {
                    item.setDeltaMovement(item.getDeltaMovement().scale(0.85));
                    continue;
                }
                Vec3 inward = delta.normalize().scale(0.15);
                e.setDeltaMovement(e.getDeltaMovement().scale(0.50).add(inward));
                if (syncMotionPacket) {
                    e.needsSync = true;
                }
            } else {
                double proximity = computePullProximity(d, pullDist);
                double strength = baseAccel * (1.0 + proximity * 3.5);
                Vec3 accel = delta.scale(strength / d);

                if (e instanceof Projectile) {
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.85).add(accel.scale(2.5)));
                } else if (e instanceof ItemEntity item) {
                    item.setDeltaMovement(item.getDeltaMovement().scale(0.92).add(accel));
                    if (syncMotionPacket) {
                        item.needsSync = true;
                    }
                } else {
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.92).add(accel));
                    if (syncMotionPacket) {
                        e.needsSync = true;
                    }
                }
            }
        }
        if (doDamageTick && !tidalHits.isEmpty()) {
            float spellPowerMult = Math.max(0.1f, getSpellPower() / 500.0f);
            float maxTidalCap = (float) ZoltraakCinematicConfig.getGargantuaMaxTidalDamageCap() * spellPowerMult;
            for (Map.Entry<UUID, Entity> entry : tidalHits.entrySet()) {
                Entity rawEntity = entry.getValue();
                LivingEntity targetLiving = ZoltraakDamage.resolveLivingTarget(rawEntity);
                if (targetLiving == null || !targetLiving.isAlive()) continue;
                double boxDist = tidalDists.get(entry.getKey());
                Entity damageCauser = (targetLiving instanceof Player && caster != null) ? caster : this;
                DamageSource damageSource = GargantuaDamage.source(level, this, damageCauser);
                if (caster instanceof Player player) {
                    targetLiving.setLastHurtByPlayer(player, 100);
                }

                float dmg;
                if (boxDist <= eventHorizonDist) {
                    dmg = Math.max(35.0f * spellPowerMult, targetLiving.getMaxHealth() * (tidalPct * spellPowerMult));
                } else {
                    double proximity = Math.clamp((diskRadius - boxDist) / (diskRadius - eventHorizonDist), 0.0, 1.0);
                    float plasmaFactor = (float) (0.30 + 0.70 * proximity);
                    dmg = Math.max(20.0f * spellPowerMult, targetLiving.getMaxHealth() * (tidalPct * plasmaFactor * spellPowerMult));
                }
                dmg = Math.min(maxTidalCap, dmg);

                if (ZoltraakDamage.applyToHitEntity(rawEntity, targetLiving, dmg, damageSource,
                        ModCinematicSchools.BLACK_HOLE.get(), true, this.castByPlayer)) {
                    swallowedDelta++;
                }
            }
        }
        addSwallowed(swallowedDelta);
    }

    private void resolveBlast(ServerLevel level) {
        Vec3 center = centre(1.0f);
        LivingEntity caster = resolveCaster(level);

        double initialBlastRadius = ZoltraakCinematicConfig.getBlastRadius();
        float spellPowerMult = Math.max(0.1f, getSpellPower() / 500.0f);
        float baseBlast = ((float) ZoltraakCinematicConfig.getBlastDamage() * spellPowerMult);
        float maxSwallowedBonus = baseBlast * 1.0f;
        float swallowedBonus = Math.min((float) getSwallowedCount() * 10.0f * spellPowerMult, maxSwallowedBonus);
        float initialBaseDamage = baseBlast + swallowedBonus;

        GargantuaDetonateEvent detonateEvent = ZoltraakNeoForgeEvents.post(new GargantuaDetonateEvent(
                level, this, caster, new Vec3d(center.x, center.y, center.z),
                getSwallowedCount(), initialBaseDamage, initialBlastRadius
        ));
        if (detonateEvent.isCanceled()) {
            return;
        }

        double blastRadius = detonateEvent.getBlastRadius();
        float baseDamage = detonateEvent.getBlastDamage();

        level.playSound(null, center.x, center.y, center.z, ModCinematicSounds.SINGULARITY_EXPLODE.get(), SoundSource.WEATHER, 8.0f, 0.85f);

        if (blastRadius <= 0.01d || baseDamage <= 0.001f) {
            return;
        }

        AABB blastBox = new AABB(center.x - blastRadius, center.y - blastRadius, center.z - blastRadius,
                center.x + blastRadius, center.y + blastRadius, center.z + blastRadius);

        List<Entity> list = level.getEntities(this, blastBox, e -> e.isAlive() && !isEntityImmuneToVortex(e, caster));
        Map<UUID, Entity> bestBlastHits = new LinkedHashMap<>();
        Map<UUID, Double> bestBlastDists = new HashMap<>();

        for (Entity e : list) {
            LivingEntity target = ZoltraakDamage.resolveLivingTarget(e);
            if (target == null || !target.isAlive() || isEntityImmuneToVortex(target, caster)) continue;
            double dist = Math.sqrt(e.getBoundingBox().distanceToSqr(center));
            if (dist > blastRadius) continue;

            UUID id = target.getUUID();
            Entity prev = bestBlastHits.get(id);
            if (prev == null || ZoltraakDamage.isPreferredPart(e, prev)
                    || (!ZoltraakDamage.isPreferredPart(prev, e) && dist < bestBlastDists.get(id))) {
                bestBlastHits.put(id, e);
                bestBlastDists.put(id, dist);
            }
        }

        for (Map.Entry<UUID, Entity> entry : bestBlastHits.entrySet()) {
            Entity rawEntity = entry.getValue();
            LivingEntity target = ZoltraakDamage.resolveLivingTarget(rawEntity);
            if (target == null || !target.isAlive()) continue;

            Entity damageCauser = (target instanceof Player && caster != null) ? caster : this;
            DamageSource damageSource = GargantuaDamage.source(level, this, damageCauser);
            if (caster instanceof Player player) {
                target.setLastHurtByPlayer(player, 100);
            }

            double dist = bestBlastDists.get(entry.getKey());
            float falloff = computeBlastFalloff(dist, blastRadius);
            if (falloff <= 0.0f) continue;
            float finalDamage = baseDamage * falloff;
            ZoltraakDamage.applyToHitEntity(rawEntity, target, finalDamage, damageSource,
                    ModCinematicSchools.BLACK_HOLE.get(), false, this.castByPlayer);
        }
    }

    private LivingEntity resolveCaster(ServerLevel level) {
        if (this.casterUuid != null) {
            Entity e = level.getEntity(this.casterUuid);
            if (e instanceof LivingEntity living) return living;
        }
        int id = getCasterId();
        if (id >= 0) {
            Entity e = level.getEntity(id);
            if (e instanceof LivingEntity living) return living;
        }
        if (this.cachedFakeOwner != null) {
            LivingEntity fake = this.cachedFakeOwner.get();
            if (fake != null && Services.PLATFORM.isFakePlayer(fake) && fake.isAlive() && !fake.isRemoved()
                    && fake.level() == level) {
                return fake;
            }
        }
        return null;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.casterUuid = input.read("Caster", UUIDUtil.CODEC).orElse(null);
        this.castByPlayer = input.getBooleanOr("CastByPlayer", false);
        this.entityData.set(DATA_SWALLOWED, input.getIntOr("Swallowed", 0));
        setSpellPower(input.getFloatOr("SpellPower", 500.0f));
        setMaxLifetimeTicks(input.getIntOr("MaxLifetime", LIFETIME_TICKS));
        int elapsed = Math.max(0, input.getIntOr("ElapsedTicks", 0));
        if (elapsed > 0) {
            this.tickCount = elapsed;
            if (this.level() != null) {
                this.entityData.set(DATA_START_GAME_TICK, Math.max(1L, this.level().getGameTime() - elapsed));
            }
        }
        this.entityData.set(DATA_SEED, input.getIntOr("Seed", 0));
        float ax = input.getFloatOr("AxisX", 0.0f);
        float ay = input.getFloatOr("AxisY", 1.0f);
        float az = input.getFloatOr("AxisZ", 0.0f);
        Vec3 axis = new Vec3(ax, ay, az);
        Vec3 normAxis = axis.lengthSqr() > 0.001 ? axis.normalize() : new Vec3(0.0, 1.0, 0.0);
        this.entityData.set(DATA_AXIS_X, (float) normAxis.x);
        this.entityData.set(DATA_AXIS_Y, (float) normAxis.y);
        this.entityData.set(DATA_AXIS_Z, (float) normAxis.z);
        this.entityData.set(DATA_DISPLAY, input.getBooleanOr("Display", false));
        this.blastResolved = input.getBooleanOr("BlastResolved", false);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (this.casterUuid != null) {
            output.store("Caster", UUIDUtil.CODEC, this.casterUuid);
        }
        output.putBoolean("CastByPlayer", this.castByPlayer);
        output.putInt("Swallowed", getSwallowedCount());
        output.putFloat("SpellPower", getSpellPower());
        output.putInt("MaxLifetime", getMaxLifetimeTicks());
        output.putInt("ElapsedTicks", this.tickCount);
        output.putInt("Seed", this.entityData.get(DATA_SEED));
        output.putFloat("AxisX", this.entityData.get(DATA_AXIS_X));
        output.putFloat("AxisY", this.entityData.get(DATA_AXIS_Y));
        output.putFloat("AxisZ", this.entityData.get(DATA_AXIS_Z));
        output.putBoolean("Display", this.entityData.get(DATA_DISPLAY));
        output.putBoolean("BlastResolved", this.blastResolved);
    }
}
