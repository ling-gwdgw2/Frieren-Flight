// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierAbsorbEvent;
import com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierBreakEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakNeoForgeEvents;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem;
import com.frierenflight.zoltraakcinematic.logic.ActiveIdRegistry;
import com.frierenflight.zoltraakcinematic.logic.BarrierGeometry;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Hexagonal 61-cell directional Defense Barrier and 360-degree Geodesic Dome (MC 26.4).
 * Backed by Pure-Java {@link BarrierGeometry} and {@link ActiveIdRegistry}.
 */
public final class DefenseBarrierEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_CAPACITY =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_MAXIMUM =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> DATA_BIRTH_TICK =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_BREAK_TICK =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_DISSOLVE_TICK =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_UPGRADE_TICK =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_HIT_TICK =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3fc> DATA_NORMAL =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3fc> DATA_HIT_LOCAL =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3fc> DATA_HIT_UV =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.VECTOR3);

    private static final ActiveIdRegistry<ResourceKey<Level>> ACTIVE_BARRIERS = new ActiveIdRegistry<>();

    public static final double CELL_RADIUS = BarrierGeometry.CELL_RADIUS;
    public static final double BARRIER_RADIUS = BarrierGeometry.BARRIER_RADIUS;
    public static final double DOME_RADIUS = BarrierGeometry.DOME_RADIUS;

    public static final int MODE_DIRECTIONAL = 0;
    public static final int MODE_DOME = 1;

    private static final List<Vec3> CACHED_MC_CELLS = BarrierGeometry.cells().stream()
            .map(c -> new Vec3(c.x(), c.y(), c.z()))
            .toList();

    private UUID ownerUUID;
    private VisualPose lastVisualPose;

    public DefenseBarrierEntity(EntityType<? extends DefenseBarrierEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static boolean isPerimeterCell(Vec3 cell) {
        return BarrierGeometry.isPerimeterCell(new Vec3d(cell.x, cell.y, cell.z));
    }

    public static boolean hasActiveBarriers(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return true;
        }
        return ACTIVE_BARRIERS.hasAnyAlive(serverLevel.dimension(), id -> {
            Entity e = serverLevel.getEntity(id);
            return e instanceof DefenseBarrierEntity barrier
                    && !barrier.isRemoved()
                    && !barrier.isDissolving()
                    && barrier.capacity() > 0.0F;
        });
    }

    public static void clearLevel(ServerLevel level) {
        if (level != null) {
            ACTIVE_BARRIERS.clearKey(level.dimension());
        }
    }

    public static void clearAll() {
        ACTIVE_BARRIERS.clearAll();
    }

    public void onJoinServerLevel(ServerLevel serverLevel) {
        if (serverLevel != null && !this.isRemoved() && this.capacity() > 0.0F && !isDissolving()) {
            ACTIVE_BARRIERS.register(serverLevel.dimension(), this.getId());
        }
    }

    public void onLeaveServerLevel(ServerLevel serverLevel) {
        if (serverLevel != null) {
            ACTIVE_BARRIERS.unregister(serverLevel.dimension(), this.getId());
        }
    }

    private void registerActiveBarrier() {
        if (this.level() instanceof ServerLevel serverLevel && !this.isRemoved()) {
            ACTIVE_BARRIERS.register(serverLevel.dimension(), this.getId());
        }
    }

    private void unregisterActiveBarrier() {
        if (this.level() instanceof ServerLevel serverLevel) {
            ACTIVE_BARRIERS.unregister(serverLevel.dimension(), this.getId());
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

    public static DefenseBarrierEntity create(ServerLevel level, LivingEntity caster, float capacity, int mode) {
        int defaultDuration = ZoltraakCinematicConfig.getBarrierDurationTicks();
        return create(level, caster, capacity, mode, defaultDuration);
    }

    public static DefenseBarrierEntity create(ServerLevel level, LivingEntity caster, float capacity, int mode, int duration) {
        DefenseBarrierEntity entity = new DefenseBarrierEntity(ModCinematicEntities.DEFENSE_BARRIER.get(), level);
        entity.ownerUUID = caster.getUUID();

        float scaledCapacity = capacity * (float) ZoltraakCinematicConfig.getBarrierHpScale();
        Vec3 look = caster.getLookAngle().normalize();

        entity.entityData.set(DATA_OWNER_ID, caster.getId());
        entity.entityData.set(DATA_MODE, mode);
        entity.entityData.set(DATA_DURATION, duration);
        entity.entityData.set(DATA_CAPACITY, scaledCapacity);
        entity.entityData.set(DATA_MAXIMUM, scaledCapacity);
        entity.entityData.set(DATA_BIRTH_TICK, level.getGameTime());
        entity.entityData.set(DATA_BREAK_TICK, -1L);
        entity.entityData.set(DATA_DISSOLVE_TICK, -1L);
        entity.entityData.set(DATA_UPGRADE_TICK, -1L);
        entity.entityData.set(DATA_HIT_TICK, -1L);
        entity.entityData.set(DATA_NORMAL, new Vector3f((float) look.x, (float) look.y, (float) look.z));
        entity.entityData.set(DATA_HIT_LOCAL, new Vector3f(0.0F, 0.0F, 0.0F));
        entity.entityData.set(DATA_HIT_UV, new Vector3f(0.0F, 0.0F, 0.0F));

        if (mode == MODE_DOME) {
            entity.setPos(caster.getX(), caster.getY() + 0.9, caster.getZ());
        } else {
            entity.follow(caster);
        }

        level.playSound(null, entity.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.35F);
        level.playSound(null, entity.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.6F);
        return entity;
    }

    public static DefenseBarrierEntity find(LivingEntity owner) {
        if (owner == null || !hasActiveBarriers(owner.level())) return null;
        for (DefenseBarrierEntity e : owner.level().getEntitiesOfClass(DefenseBarrierEntity.class, owner.getBoundingBox().inflate(10.0))) {
            if (e.active() && (owner.getUUID().equals(e.ownerUUID) || e.owner() == owner)) {
                return e;
            }
        }
        return null;
    }

    public LivingEntity owner() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            int id = this.entityData.get(DATA_OWNER_ID);
            if (id >= 0) {
                Entity e = this.level().getEntity(id);
                return e instanceof LivingEntity living ? living : null;
            }
            return null;
        } else {
            return this.ownerUUID != null && serverLevel.getEntity(this.ownerUUID) instanceof LivingEntity living ? living : null;
        }
    }

    public float capacity() {
        return this.entityData.get(DATA_CAPACITY);
    }

    public float maximum() {
        return Math.max(1.0F, this.entityData.get(DATA_MAXIMUM));
    }

    public int mode() {
        return this.entityData.get(DATA_MODE);
    }

    public float age(float partial) {
        long birth = this.entityData.get(DATA_BIRTH_TICK);
        long ref = (birth >= 0L) ? birth : this.level().getGameTime();
        return (float) (this.level().getGameTime() - ref) + partial;
    }

    public boolean isDissolving() {
        return this.entityData.get(DATA_BREAK_TICK) >= 0L || this.entityData.get(DATA_DISSOLVE_TICK) >= 0L;
    }

    public boolean isBroken() {
        return this.entityData.get(DATA_BREAK_TICK) >= 0L || this.capacity() <= 0.001F;
    }

    public float upgradeAge(float partial) {
        long upgradeTick = this.entityData.get(DATA_UPGRADE_TICK);
        return upgradeTick >= 0L ? (float) (this.level().getGameTime() - upgradeTick) + partial : 100.0F;
    }

    public boolean active() {
        LivingEntity o = this.owner();
        return !this.isRemoved() && this.capacity() > 0.0F && !isDissolving() && o != null && o.isAlive() && !o.isSpectator();
    }

    public Vec3 normal() {
        Vector3fc n = this.entityData.get(DATA_NORMAL);
        double lenSqr = (double) n.x() * n.x() + (double) n.y() * n.y() + (double) n.z() * n.z();
        if (lenSqr < 1.0E-6) {
            return new Vec3(0.0, 0.0, 1.0);
        }
        double inv = 1.0 / Math.sqrt(lenSqr);
        return new Vec3(n.x() * inv, n.y() * inv, n.z() * inv);
    }

    public Vec3 right() {
        Vec3 norm = this.normal();
        Vec3 u = norm.cross(new Vec3(0.0, 1.0, 0.0));
        return u.lengthSqr() < 0.001 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
    }

    public Vec3 up() {
        return this.right().cross(this.normal()).normalize();
    }

    public float hitAge(float partial) {
        long hitTick = this.entityData.get(DATA_HIT_TICK);
        return hitTick >= 0L ? (float) (this.level().getGameTime() - hitTick) + partial : 100.0F;
    }

    public Vec3 hitPoint() {
        Vector3fc local = this.entityData.get(DATA_HIT_LOCAL);
        return this.position().add(local.x(), local.y(), local.z());
    }

    public float fade(float partial) {
        long breakTick = this.entityData.get(DATA_BREAK_TICK);
        if (breakTick >= 0L) {
            return Math.clamp(1.0F - ((float) (this.level().getGameTime() - breakTick) + partial) / 12.0F, 0.0F, 1.0F);
        }
        long dissolveTick = this.entityData.get(DATA_DISSOLVE_TICK);
        if (dissolveTick >= 0L) {
            return Math.clamp(1.0F - ((float) (this.level().getGameTime() - dissolveTick) + partial) / 12.0F, 0.0F, 1.0F);
        }
        int duration = this.entityData.get(DATA_DURATION);
        if (duration <= 0) {
            duration = 300;
        }
        float remaining = duration - this.age(partial);
        if (remaining < 12.0F) {
            return Math.clamp(remaining / 12.0F, 0.0F, 1.0F);
        }
        return 1.0F;
    }

    public void refresh(float newCapacity, int desiredMode, int newDuration) {
        float scaledCapacity = newCapacity * (float) ZoltraakCinematicConfig.getBarrierHpScale();
        this.entityData.set(DATA_BIRTH_TICK, this.level().getGameTime());
        this.entityData.set(DATA_BREAK_TICK, -1L);
        this.entityData.set(DATA_DISSOLVE_TICK, -1L);
        if (desiredMode == MODE_DIRECTIONAL) {
            this.entityData.set(DATA_UPGRADE_TICK, -1L);
        }
        this.entityData.set(DATA_MODE, desiredMode);
        this.entityData.set(DATA_DURATION, newDuration);
        this.entityData.set(DATA_CAPACITY, Math.max(capacity(), scaledCapacity));
        this.entityData.set(DATA_MAXIMUM, Math.max(maximum(), scaledCapacity));
        registerActiveBarrier();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1F, 1.5F);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.8F);
        }
    }

    public void upgradeToDome(float newDomeCapacity) {
        float scaledDomeMax = newDomeCapacity * (float) ZoltraakCinematicConfig.getBarrierHpScale();
        float oldMax = Math.max(1.0F, this.entityData.get(DATA_MAXIMUM));
        float oldCap = Math.max(0.0F, this.entityData.get(DATA_CAPACITY));
        float remainingFraction = Math.clamp(oldCap / oldMax, 0.0F, 1.0F);
        this.entityData.set(DATA_MODE, MODE_DOME);
        this.entityData.set(DATA_UPGRADE_TICK, this.level().getGameTime());
        this.entityData.set(DATA_MAXIMUM, scaledDomeMax);
        this.entityData.set(DATA_CAPACITY, Math.min(oldCap, scaledDomeMax * remainingFraction));
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.3F, 1.5F);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 1.8F);
        }
    }

    public void dismiss() {
        if (this.active() && this.level() instanceof ServerLevel) {
            this.entityData.set(DATA_DISSOLVE_TICK, this.level().getGameTime());
            unregisterActiveBarrier();
        }
    }

    public VisualPose visualPose(float partial) {
        LivingEntity caster = this.owner();
        if (this.active() && caster != null) {
            if (mode() == MODE_DOME) {
                Vec3 center = new Vec3(
                        Mth.lerp(partial, caster.xOld, caster.getX()),
                        Mth.lerp(partial, caster.yOld, caster.getY()) + 0.9,
                        Mth.lerp(partial, caster.zOld, caster.getZ())
                );
                this.lastVisualPose = new VisualPose(center, new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1));
            } else {
                Vec3 n = Vec3.directionFromRotation(caster.getViewXRot(partial), Mth.rotLerp(partial, caster.yRotO, caster.getYRot())).normalize();
                Vec3 eye = caster.getEyePosition(partial);
                Vec3 u = n.cross(new Vec3(0.0, 1.0, 0.0));
                u = u.lengthSqr() < 0.001 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
                this.lastVisualPose = new VisualPose(this.clippedCenter(caster, eye, n), n, u, u.cross(n).normalize());
            }
        }

        return this.lastVisualPose != null
                ? this.lastVisualPose
                : new VisualPose(this.position(), this.normal(), this.right(), this.up());
    }

    private Vec3 clippedCenter(LivingEntity caster, Vec3 eye, Vec3 n) {
        Vec3 target = eye.add(n.scale(1.7));
        BlockHitResult clip = this.level().clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return clip.getType() == HitResult.Type.MISS ? target : clip.getLocation().subtract(n.scale(0.08));
    }

    public Vec3 visualHit(VisualPose pose) {
        if (this.entityData.get(DATA_HIT_TICK) < 0L) {
            return Vec3.ZERO;
        }
        if (this.mode() == MODE_DOME) {
            Vector3fc local = this.entityData.get(DATA_HIT_LOCAL);
            return new Vec3(local.x(), local.y(), local.z());
        }
        Vector3fc uv = this.entityData.get(DATA_HIT_UV);
        return pose.right().scale(uv.x()).add(pose.up().scale(uv.y()));
    }

    public static List<Vec3> cells() {
        return CACHED_MC_CELLS;
    }

    public static boolean inside(double x, double y) {
        return BarrierGeometry.inside(x, y);
    }

    public static Optional<Vec3> intersectDomeSegment(Vec3 center, double radius, Vec3 from, Vec3 to) {
        return BarrierGeometry.intersectDomeSegment(
                new Vec3d(center.x, center.y, center.z),
                radius,
                new Vec3d(from.x, from.y, from.z),
                new Vec3d(to.x, to.y, to.z)
        ).map(v -> new Vec3(v.x(), v.y(), v.z()));
    }

    public static Optional<Vec3> intersectDirectionalSegment(Vec3 center, Vec3 normal, Vec3 right, Vec3 up, Vec3 from, Vec3 to) {
        return BarrierGeometry.intersectDirectionalSegment(
                new Vec3d(center.x, center.y, center.z),
                new Vec3d(normal.x, normal.y, normal.z),
                new Vec3d(right.x, right.y, right.z),
                new Vec3d(up.x, up.y, up.z),
                new Vec3d(from.x, from.y, from.z),
                new Vec3d(to.x, to.y, to.z)
        ).map(v -> new Vec3(v.x(), v.y(), v.z()));
    }

    public Optional<Vec3> intersection(Vec3 from, Vec3 to) {
        if (!this.active()) {
            return Optional.empty();
        }
        if (mode() == MODE_DOME) {
            return intersectDomeSegment(this.position(), DOME_RADIUS, from, to);
        }
        return intersectDirectionalSegment(this.position(), this.normal(), this.right(), this.up(), from, to);
    }

    public boolean friendly(Entity source) {
        LivingEntity c = this.owner();
        if (source == null || c == null) {
            return false;
        }
        if (source == c || source.isAlliedTo(c) || c.isAlliedTo(source)
                || ArcaneDamageResolver.isFriendlyFireBetween(source, c)) {
            return true;
        }
        return source instanceof Player sp && c instanceof Player cp && !sp.canHarmPlayer(cp);
    }

    public float absorb(float amount, Vec3 point) {
        if (!this.active() || amount <= 0.0F) {
            return 0.0F;
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            DefenseBarrierAbsorbEvent absorbEvent = ZoltraakNeoForgeEvents.post(new DefenseBarrierAbsorbEvent(
                    serverLevel, this, this.owner(), new Vec3d(point.x, point.y, point.z), amount, this.capacity()
            ));
            if (absorbEvent.isCanceled()) {
                return 0.0F;
            }
            amount = absorbEvent.getAbsorbAmount();
            if (amount <= 0.0F) {
                return 0.0F;
            }
        }

        float taken = Math.min(this.capacity(), amount);
        float newCap = this.capacity() - taken;
        Vec3 localHit = point.subtract(this.position());
        if (taken > 0.0F) {
            FirstClassPrivilegeItem.onDefensiveSuccess(this.owner());
        }

        this.entityData.set(DATA_CAPACITY, newCap);
        this.entityData.set(DATA_HIT_TICK, this.level().getGameTime());
        this.entityData.set(DATA_HIT_LOCAL, new Vector3f((float) localHit.x, (float) localHit.y, (float) localHit.z));
        this.entityData.set(DATA_HIT_UV, new Vector3f((float) localHit.dot(this.right()), (float) localHit.dot(this.up()), 0.0F));

        boolean broken = newCap <= 0.001f;
        if (broken) {
            this.entityData.set(DATA_BREAK_TICK, this.level().getGameTime());
            unregisterActiveBarrier();
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(
                    null,
                    point.x, point.y, point.z,
                    broken ? SoundEvents.GLASS.breakSound().map(net.minecraft.core.Holder::value).orElse(SoundEvents.AMETHYST_BLOCK_CHIME)
                            : SoundEvents.AMETHYST_BLOCK.hitSound().map(net.minecraft.core.Holder::value).orElse(SoundEvents.AMETHYST_BLOCK_CHIME),
                    SoundSource.PLAYERS,
                    broken ? 1.2F : 0.8F,
                    broken ? 0.85F : 1.4F
            );
            if (broken) {
                serverLevel.playSound(null, point.x, point.y, point.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
                ZoltraakNeoForgeEvents.post(new DefenseBarrierBreakEvent(
                        serverLevel, this, this.owner(), new Vec3d(point.x, point.y, point.z), taken
                ));
            }
        }

        return taken;
    }

    private void follow(LivingEntity caster) {
        Vec3 n = caster.getLookAngle().normalize();
        this.setPos(this.clippedCenter(caster, caster.getEyePosition(), n));
        Vector3fc current = this.entityData.get(DATA_NORMAL);
        double dx = n.x - current.x();
        double dy = n.y - current.y();
        double dz = n.z - current.z();
        if ((dx * dx + dy * dy + dz * dz) > 1.0E-3) {
            this.entityData.set(DATA_NORMAL, new Vector3f((float) n.x, (float) n.y, (float) n.z));
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level() instanceof ServerLevel serverLevel) {
            LivingEntity caster = this.owner();
            if (caster != null && caster.isAlive() && !caster.isSpectator() && this.fade(0.0F) > 0.0F) {
                if (this.entityData.get(DATA_OWNER_ID) != caster.getId()) {
                    this.entityData.set(DATA_OWNER_ID, caster.getId());
                }
                int duration = this.entityData.get(DATA_DURATION);
                if (duration <= 0) {
                    duration = 300;
                }

                if (this.age(0.0F) >= duration && !isDissolving()) {
                    this.entityData.set(DATA_DISSOLVE_TICK, this.level().getGameTime());
                    unregisterActiveBarrier();
                }

                if (this.active()) {
                    registerActiveBarrier();
                    if (mode() == MODE_DOME) {
                        this.setPos(caster.getX(), caster.getY() + 0.9, caster.getZ());
                    } else {
                        this.follow(caster);
                    }

                    boolean deflectArrows = ZoltraakCinematicConfig.isBarrierBlockArrows();
                    boolean deflectMagic = ZoltraakCinematicConfig.isBarrierBlockMagic();
                    if (deflectArrows || deflectMagic) {
                        double checkRadius = mode() == MODE_DOME ? DOME_RADIUS + 2.0 : BARRIER_RADIUS + 2.5;
                        for (Projectile p : serverLevel.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(checkRadius))) {
                            if (p instanceof ZoltraakBarrageProjectileEntity) continue;
                            if (!p.isRemoved() && !this.friendly(p.getOwner())) {
                                if (p instanceof AbstractArrow && !deflectArrows) continue;

                                Vec3 curPos = p.position();
                                Vec3 nextPos = curPos.add(p.getDeltaMovement());
                                Optional<Vec3> contact = this.intersection(curPos, nextPos);
                                if (contact.isEmpty()) {
                                    contact = this.intersection(new Vec3(p.xo, p.yo, p.zo), curPos);
                                }

                                if (contact.isPresent()) {
                                    float pDmg = 6.0f;
                                    if (p instanceof AbstractArrow arrow) {
                                        pDmg = (float) Math.max(2.0d, 2.0d * p.getDeltaMovement().length());
                                    }

                                    float absorbed = this.absorb(pDmg, contact.get());
                                    if (absorbed >= pDmg && pDmg > 0.0F) {
                                        p.discard();
                                    } else if (p instanceof AbstractArrow arrow && pDmg > 0.0F) {
                                        arrow.setBaseDamage(Math.max(0.5d, 2.0d * (1.0F - absorbed / pDmg)));
                                    }
                                }
                            }
                        }
                    }
                } else {
                    unregisterActiveBarrier();
                }
            } else {
                unregisterActiveBarrier();
                this.discard();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        unregisterActiveBarrier();
        super.remove(reason);
    }

    public static boolean tryInterceptBarrageBolt(ServerLevel serverLevel, ZoltraakBarrageProjectileEntity bolt, Vec3 from, Vec3 to) {
        if (bolt == null || bolt.isImpactStopped()
                || !ZoltraakCinematicConfig.isBarrierBlockMagic()
                || !hasActiveBarriers(serverLevel)) {
            return false;
        }
        List<DefenseBarrierEntity> barriers = serverLevel.getEntitiesOfClass(
                DefenseBarrierEntity.class,
                new AABB(from, to).inflate(DOME_RADIUS + 1.5),
                b -> b.active() && !b.friendly(bolt.getOwner())
        );
        if (barriers.isEmpty()) {
            return false;
        }
        barriers.sort(Comparator.comparingDouble(b -> b.position().distanceToSqr(from)));
        for (DefenseBarrierEntity barrier : barriers) {
            Optional<Vec3> contact = barrier.intersection(from, to);
            if (contact.isPresent()) {
                LivingEntity caster = barrier.owner();
                barrier.applyBarrageBoltInterception(serverLevel, caster, bolt, contact.get());
                if (bolt.isImpactStopped()) {
                    return true;
                }
            }
        }
        return bolt.isImpactStopped();
    }

    private void applyBarrageBoltInterception(ServerLevel serverLevel, LivingEntity caster, ZoltraakBarrageProjectileEntity bp, Vec3 contactPoint) {
        float barrageScale = (float) ZoltraakCinematicConfig.getBarrageDamageScale();
        float pDmg = bp.getDamage() * barrageScale;
        if (pDmg <= 0.0F) {
            bp.stopOnImpact(contactPoint);
            return;
        }
        boolean corruptedBolt = bp.black();
        float barrierMult = corruptedBolt ? (float) ZoltraakCinematicConfig.getCorruptedBarrierMultiplier() : 1.0F;
        float absorbed = this.absorb(pDmg * barrierMult, contactPoint);
        float remainingOrig = pDmg * Math.max(0.0F, 1.0F - absorbed / Math.max(0.001F, pDmg * barrierMult));

        if (corruptedBolt) {
            if (remainingOrig <= 0.001F) {
                if (caster != null && caster.isAlive()) {
                    float bleedDmg = pDmg * 0.10F;
                    DamageSource bleedSrc = (bp.getOwner() instanceof LivingEntity livingShooter)
                            ? ModCinematicSpells.CORRUPTED_BARRAGE.get().getDamageSource(bp, livingShooter)
                            : serverLevel.damageSources().magic();
                    ZoltraakDamage.runBypassingBarriers(() -> {
                        if (ZoltraakDamage.apply(caster, bleedDmg, bleedSrc, ModCinematicSchools.ORDINARY_MAGIC.get(), true, bp.isCastByPlayer())) {
                            MobEffectInstance curWither = caster.getEffect(MobEffects.WITHER);
                            if (curWither == null || curWither.getDuration() < 20) {
                                caster.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                            }
                        }
                    });
                }
                bp.stopOnImpact(contactPoint);
            } else {
                bp.setDamage(barrageScale > 0.001F ? (remainingOrig / barrageScale) : 0.0F);
            }
        } else if (absorbed >= pDmg) {
            bp.stopOnImpact(contactPoint);
        } else {
            bp.setDamage(barrageScale > 0.001F ? Math.max(0.0F, (pDmg - absorbed) / barrageScale) : 0.0F);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_MODE, MODE_DIRECTIONAL);
        builder.define(DATA_DURATION, 240);
        builder.define(DATA_CAPACITY, 1.0F);
        builder.define(DATA_MAXIMUM, 1.0F);
        builder.define(DATA_BIRTH_TICK, -1L);
        builder.define(DATA_BREAK_TICK, -1L);
        builder.define(DATA_DISSOLVE_TICK, -1L);
        builder.define(DATA_UPGRADE_TICK, -1L);
        builder.define(DATA_HIT_TICK, -1L);
        builder.define(DATA_NORMAL, new Vector3f(0.0F, 0.0F, 1.0F));
        builder.define(DATA_HIT_LOCAL, new Vector3f(0.0F, 0.0F, 0.0F));
        builder.define(DATA_HIT_UV, new Vector3f(0.0F, 0.0F, 0.0F));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Mode", this.entityData.get(DATA_MODE));
        output.putInt("Duration", this.entityData.get(DATA_DURATION));
        output.putFloat("Capacity", this.entityData.get(DATA_CAPACITY));
        output.putFloat("Maximum", this.entityData.get(DATA_MAXIMUM));
        long birth = this.entityData.get(DATA_BIRTH_TICK);
        if (birth >= 0L) output.putLong("Birth", birth);
        long breakTick = this.entityData.get(DATA_BREAK_TICK);
        if (breakTick >= 0L) output.putLong("Break", breakTick);
        long dissolveTick = this.entityData.get(DATA_DISSOLVE_TICK);
        if (dissolveTick >= 0L) output.putLong("Dissolve", dissolveTick);
        long upgradeTick = this.entityData.get(DATA_UPGRADE_TICK);
        if (upgradeTick >= 0L) output.putLong("UpgradeTick", upgradeTick);
        long hitTick = this.entityData.get(DATA_HIT_TICK);
        if (hitTick >= 0L) output.putLong("Hit", hitTick);

        Vector3fc n = this.entityData.get(DATA_NORMAL);
        output.putFloat("NX", n.x());
        output.putFloat("NY", n.y());
        output.putFloat("NZ", n.z());

        Vector3fc hitLocal = this.entityData.get(DATA_HIT_LOCAL);
        output.putFloat("HitX", hitLocal.x());
        output.putFloat("HitY", hitLocal.y());
        output.putFloat("HitZ", hitLocal.z());

        Vector3fc hitUv = this.entityData.get(DATA_HIT_UV);
        output.putFloat("HitU", hitUv.x());
        output.putFloat("HitV", hitUv.y());

        if (this.ownerUUID != null) {
            output.store("Owner", UUIDUtil.CODEC, this.ownerUUID);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_OWNER_ID, -1);
        this.entityData.set(DATA_MODE, input.getIntOr("Mode", MODE_DIRECTIONAL));
        this.entityData.set(DATA_DURATION, input.getIntOr("Duration", 240));
        this.entityData.set(DATA_CAPACITY, input.getFloatOr("Capacity", 1.0F));
        this.entityData.set(DATA_MAXIMUM, Math.max(1.0F, input.getFloatOr("Maximum", 1.0F)));

        this.entityData.set(DATA_BIRTH_TICK, input.getLongOr("Birth", -1L));
        this.entityData.set(DATA_BREAK_TICK, input.getLongOr("Break", -1L));
        this.entityData.set(DATA_DISSOLVE_TICK, input.getLongOr("Dissolve", -1L));
        this.entityData.set(DATA_UPGRADE_TICK, input.getLongOr("UpgradeTick", -1L));
        this.entityData.set(DATA_HIT_TICK, input.getLongOr("Hit", -1L));

        float nx = input.getFloatOr("NX", 0.0F);
        float ny = input.getFloatOr("NY", 0.0F);
        float nz = input.getFloatOr("NZ", 1.0F);
        if ((nx * nx + ny * ny + nz * nz) < 1.0E-6F) {
            nz = 1.0F;
        }
        this.entityData.set(DATA_NORMAL, new Vector3f(nx, ny, nz));

        float hx = input.getFloatOr("HitX", 0.0F);
        float hy = input.getFloatOr("HitY", 0.0F);
        float hz = input.getFloatOr("HitZ", 0.0F);
        this.entityData.set(DATA_HIT_LOCAL, new Vector3f(hx, hy, hz));

        float hu = input.getFloatOr("HitU", 0.0F);
        float hv = input.getFloatOr("HitV", 0.0F);
        this.entityData.set(DATA_HIT_UV, new Vector3f(hu, hv, 0.0F));

        this.ownerUUID = input.read("Owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 384.0d * 384.0d;
    }

    public AABB computeBarrierCullingBounds() {
        LivingEntity c = this.owner();
        return c != null && this.active()
                ? this.getBoundingBox().minmax(c.getBoundingBox().inflate(12.0))
                : this.getBoundingBox().inflate(12.0);
    }

    public record VisualPose(Vec3 center, Vec3 normal, Vec3 right, Vec3 up) {}
}
