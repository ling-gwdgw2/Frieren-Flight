// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class DefenseBarrierEntity extends Entity {
    private static final EntityDataAccessor<CompoundTag> STATE =
            SynchedEntityData.defineId(DefenseBarrierEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public static final double CELL_RADIUS = com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.CELL_RADIUS;
    public static final double BARRIER_RADIUS = com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.BARRIER_RADIUS;
    public static final double DOME_RADIUS = com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.DOME_RADIUS;

    public static final int MODE_DIRECTIONAL = 0;
    public static final int MODE_DOME = 1;

    /** Returns {@code true} if the given directional hex cell lies on the outer hexagonal perimeter ring. */
    public static boolean isPerimeterCell(Vec3 cell) {
        return com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.isPerimeterCell(cell);
    }

    private UUID ownerUUID;
    private VisualPose lastVisualPose;

    public DefenseBarrierEntity(EntityType<? extends DefenseBarrierEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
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
        // Magic barrier must never spawn vanilla water splash/bubble particles or splash sounds
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    public static DefenseBarrierEntity create(ServerLevel level, LivingEntity caster, float capacity, int mode) {
        int defaultDuration = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrierDurationTicks();
        return create(level, caster, capacity, mode, defaultDuration);
    }

    public static DefenseBarrierEntity create(ServerLevel level, LivingEntity caster, float capacity, int mode, int duration) {
        DefenseBarrierEntity entity = new DefenseBarrierEntity(ModCinematicEntities.DEFENSE_BARRIER.get(), level);
        entity.ownerUUID = caster.getUUID();

        float scaledCapacity = capacity * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrierHpScale();

        CompoundTag tag = new CompoundTag();
        tag.putInt("Owner", caster.getId());
        tag.putFloat("Capacity", scaledCapacity);
        tag.putFloat("Maximum", scaledCapacity);
        tag.putLong("Birth", level.getGameTime());
        tag.putInt("Duration", duration);
        tag.putInt("Mode", mode);

        Vec3 look = caster.getLookAngle().normalize();
        tag.putDouble("NX", look.x);
        tag.putDouble("NY", look.y);
        tag.putDouble("NZ", look.z);

        entity.entityData.set(STATE, tag);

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
        if (owner == null) return null;
        for (DefenseBarrierEntity e : owner.level().getEntitiesOfClass(DefenseBarrierEntity.class, owner.getBoundingBox().inflate(10.0))) {
            if (e.active() && (owner.getUUID().equals(e.ownerUUID) || e.owner() == owner)) {
                return e;
            }
        }
        return null;
    }

    public LivingEntity owner() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            CompoundTag t = this.entityData.get(STATE);
            if (t.contains("Owner")) {
                Entity e = this.level().getEntity(t.getInt("Owner"));
                return e instanceof LivingEntity living ? living : null;
            }
            return null;
        } else {
            return this.ownerUUID != null && serverLevel.getEntity(this.ownerUUID) instanceof LivingEntity living ? living : null;
        }
    }

    public float capacity() {
        return this.entityData.get(STATE).getFloat("Capacity");
    }

    public float maximum() {
        return Math.max(1.0F, this.entityData.get(STATE).getFloat("Maximum"));
    }

    public int mode() {
        return this.entityData.get(STATE).getInt("Mode");
    }

    public float age(float partial) {
        CompoundTag t = this.entityData.get(STATE);
        long birth = t.contains("Birth") ? t.getLong("Birth") : (t.contains("Start") ? t.getLong("Start") : this.level().getGameTime());
        return (float) (this.level().getGameTime() - birth) + partial;
    }

    public boolean isDissolving() {
        CompoundTag t = this.entityData.get(STATE);
        return t.contains("Break") || t.contains("Dissolve");
    }

    /** Returns {@code true} when the barrier shattered from damage rather than peacefully expiring. */
    public boolean isBroken() {
        CompoundTag t = this.entityData.get(STATE);
        return t.contains("Break") || this.capacity() <= 0.001F;
    }

    /** Ticks elapsed since upgrading from a directional shield into a 360-degree dome (100 if spawned as dome). */
    public float upgradeAge(float partial) {
        CompoundTag t = this.entityData.get(STATE);
        return t.contains("UpgradeTick") ? (float) (this.level().getGameTime() - t.getLong("UpgradeTick")) + partial : 100.0F;
    }

    public boolean active() {
        LivingEntity o = this.owner();
        return !this.isRemoved() && this.capacity() > 0.0F && !isDissolving() && o != null && o.isAlive() && !o.isSpectator();
    }

    public Vec3 normal() {
        CompoundTag t = this.entityData.get(STATE);
        return new Vec3(t.getDouble("NX"), t.getDouble("NY"), t.getDouble("NZ")).normalize();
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
        CompoundTag t = this.entityData.get(STATE);
        return t.contains("Hit") ? (float) (this.level().getGameTime() - t.getLong("Hit")) + partial : 100.0F;
    }

    public Vec3 hitPoint() {
        CompoundTag t = this.entityData.get(STATE);
        return new Vec3(t.getDouble("HX"), t.getDouble("HY"), t.getDouble("HZ"));
    }

    public float fade(float partial) {
        CompoundTag t = this.entityData.get(STATE);
        if (t.contains("Break")) {
            return Math.max(0.0F, 1.0F - ((float) (this.level().getGameTime() - t.getLong("Break")) + partial) / 12.0F);
        } else if (t.contains("Dissolve")) {
            return Math.max(0.0F, 1.0F - ((float) (this.level().getGameTime() - t.getLong("Dissolve")) + partial) / 12.0F);
        } else {
            int duration = t.contains("Duration") ? t.getInt("Duration") : 300;
            float remaining = duration - this.age(partial);
            if (remaining < 12.0F) {
                return Math.max(0.0F, remaining / 12.0F);
            }
            return 1.0F;
        }
    }

    public void refresh(float newCapacity, int desiredMode, int newDuration) {
        float scaledCapacity = newCapacity * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrierHpScale();
        CompoundTag t = this.entityData.get(STATE).copy();
        t.putLong("Birth", this.level().getGameTime());
        t.remove("Dissolve");
        t.remove("Break");
        t.putInt("Mode", desiredMode);
        t.putInt("Duration", newDuration);
        t.putFloat("Capacity", Math.max(capacity(), scaledCapacity));
        t.putFloat("Maximum", Math.max(maximum(), scaledCapacity));
        this.entityData.set(STATE, t);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1F, 1.5F);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.8F);
        }
    }

    /**
     * Converts an active directional barrier into a 360-degree dome without restoring lost health or extending duration.
     */
    public void upgradeToDome(float newDomeCapacity) {
        float scaledDomeMax = newDomeCapacity * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrierHpScale();
        CompoundTag t = this.entityData.get(STATE).copy();
        float oldMax = Math.max(1.0F, t.getFloat("Maximum"));
        float oldCap = Math.max(0.0F, t.getFloat("Capacity"));
        float remainingFraction = Mth.clamp(oldCap / oldMax, 0.0F, 1.0F);
        t.putInt("Mode", MODE_DOME);
        t.putLong("UpgradeTick", this.level().getGameTime());
        t.putFloat("Maximum", scaledDomeMax);
        t.putFloat("Capacity", Math.min(oldCap, scaledDomeMax * remainingFraction));
        this.entityData.set(STATE, t);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.3F, 1.5F);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 1.8F);
        }
    }

    public void dismiss() {
        if (this.active() && this.level() instanceof ServerLevel) {
            CompoundTag copy = this.entityData.get(STATE).copy();
            copy.putLong("Dissolve", this.level().getGameTime());
            this.entityData.set(STATE, copy);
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
        CompoundTag t = this.entityData.get(STATE);
        if (!t.contains("Hit")) {
            return Vec3.ZERO;
        }
        if (this.mode() == MODE_DOME) {
            if (t.contains("HitX") && t.contains("HitY") && t.contains("HitZ")) {
                return new Vec3(t.getDouble("HitX"), t.getDouble("HitY"), t.getDouble("HitZ"));
            }
            return this.hitPoint().subtract(this.position());
        }
        Vec3 diff = this.hitPoint().subtract(this.position());
        double x = t.contains("HitU") ? t.getDouble("HitU") : diff.dot(this.right());
        double y = t.contains("HitV") ? t.getDouble("HitV") : diff.dot(this.up());
        return pose.right().scale(x).add(pose.up().scale(y));
    }

    /**
     * 61 High-density hexagonal cells (q = -4..4, r = -4..4, |q+r| <= 4)
     */
    public static List<Vec3> cells() {
        return com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.cells();
    }

    public static boolean inside(double x, double y) {
        return com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.inside(x, y);
    }

    public static Optional<Vec3> intersectDomeSegment(Vec3 center, double radius, Vec3 from, Vec3 to) {
        return com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.intersectDomeSegment(center, radius, from, to);
    }

    public static Optional<Vec3> intersectDirectionalSegment(Vec3 center, Vec3 normal, Vec3 right, Vec3 up, Vec3 from, Vec3 to) {
        return com.frierenflight.zoltraakcinematic.logic.BarrierGeometry.intersectDirectionalSegment(center, normal, right, up, from, to);
    }

    /**
     * Ray intersection test with either flat 61-cell shield or 3D geodesic dome.
     */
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
        return source != null && c != null && (source == c || source.isAlliedTo(c) || c.isAlliedTo(source) || DamageSources.isFriendlyFireBetween(source, c));
    }

    public float absorb(float amount, Vec3 point) {
        if (!this.active() || amount <= 0.0F) {
            return 0.0F;
        }

        float taken = Math.min(this.capacity(), amount);
        CompoundTag t = this.entityData.get(STATE).copy();
        float newCap = this.capacity() - taken;
        t.putFloat("Capacity", newCap);
        t.putLong("Hit", this.level().getGameTime());
        t.putDouble("HX", point.x);
        t.putDouble("HY", point.y);
        t.putDouble("HZ", point.z);

        Vec3 localHit = point.subtract(this.position());
        t.putDouble("HitX", localHit.x);
        t.putDouble("HitY", localHit.y);
        t.putDouble("HitZ", localHit.z);
        t.putDouble("HitU", localHit.dot(this.right()));
        t.putDouble("HitV", localHit.dot(this.up()));

        boolean broken = newCap <= 0.001f;
        if (broken) {
            t.putLong("Break", this.level().getGameTime());
        }

        this.entityData.set(STATE, t);

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(
                    null,
                    point.x, point.y, point.z,
                    broken ? SoundEvents.GLASS_BREAK : SoundEvents.AMETHYST_BLOCK_HIT,
                    SoundSource.PLAYERS,
                    broken ? 1.2F : 0.8F,
                    broken ? 0.85F : 1.4F
            );
            if (broken) {
                serverLevel.playSound(null, point.x, point.y, point.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
            }
        }

        return taken;
    }

    private void follow(LivingEntity caster) {
        Vec3 n = caster.getLookAngle().normalize();
        this.setPos(this.clippedCenter(caster, caster.getEyePosition(), n));
        CompoundTag current = this.entityData.get(STATE);
        double dx = n.x - current.getDouble("NX");
        double dy = n.y - current.getDouble("NY");
        double dz = n.z - current.getDouble("NZ");
        // Skip full CompoundTag copy & SynchedEntityData dirtiness unless normal changed noticeably
        if (!current.contains("NX") || (dx * dx + dy * dy + dz * dz) > 2.5E-5) {
            CompoundTag t = current.copy();
            t.putDouble("NX", n.x);
            t.putDouble("NY", n.y);
            t.putDouble("NZ", n.z);
            this.entityData.set(STATE, t);
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level() instanceof ServerLevel serverLevel) {
            LivingEntity caster = this.owner();
            if (caster != null && caster.isAlive() && !caster.isSpectator() && this.fade(0.0F) > 0.0F) {
                CompoundTag stateTag = this.entityData.get(STATE);
                if (!stateTag.contains("Owner") || stateTag.getInt("Owner") != caster.getId()) {
                    CompoundTag syncedOwner = stateTag.copy();
                    syncedOwner.putInt("Owner", caster.getId());
                    this.entityData.set(STATE, syncedOwner);
                    stateTag = syncedOwner;
                }
                int duration = stateTag.contains("Duration") ? stateTag.getInt("Duration") : 300;

                // When duration is reached, start graceful dissolve
                if (this.age(0.0F) >= duration && !stateTag.contains("Dissolve") && !stateTag.contains("Break")) {
                    CompoundTag copy = stateTag.copy();
                    copy.putLong("Dissolve", this.level().getGameTime());
                    this.entityData.set(STATE, copy);
                }

                if (this.active()) {
                    if (mode() == MODE_DOME) {
                        this.setPos(caster.getX(), caster.getY() + 0.9, caster.getZ());
                    } else {
                        this.follow(caster);
                    }

                    double checkRadius = mode() == MODE_DOME ? DOME_RADIUS + 2.0 : BARRIER_RADIUS + 2.5;
                    for (Projectile p : serverLevel.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(checkRadius))) {
                        if (!p.isRemoved() && !this.friendly(p.getOwner())) {
                            if (p instanceof ZoltraakBarrageProjectileEntity stoppedBp && stoppedBp.isImpactStopped()) continue;

                            boolean deflectArrows = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isBarrierBlockArrows();
                            boolean deflectMagic = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isBarrierBlockMagic();

                            if (p instanceof AbstractArrow && !deflectArrows) continue;
                            if ((p instanceof AbstractMagicProjectile || p instanceof ZoltraakBarrageProjectileEntity) && !deflectMagic) continue;

                            Vec3 curPos = p.position();
                            Vec3 nextPos = curPos.add(p.getDeltaMovement());
                            Optional<Vec3> contact = this.intersection(curPos, nextPos);
                            if (contact.isEmpty()) {
                                contact = this.intersection(new Vec3(p.xo, p.yo, p.zo), curPos);
                            }

                            if (contact.isPresent()) {
                                float pDmg = 6.0f;
                                float barrageScale = 1.0f;
                                if (p instanceof AbstractMagicProjectile m) {
                                    pDmg = m.getDamage();
                                } else if (p instanceof AbstractArrow arrow) {
                                    pDmg = (float) (arrow.getBaseDamage() * p.getDeltaMovement().length());
                                } else if (p instanceof ZoltraakBarrageProjectileEntity bp) {
                                    barrageScale = (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageDamageScale();
                                    pDmg = bp.getDamage() * barrageScale;
                                }

                                // Corrupted Barrage shreds barrier capacity 1.5x faster and pierces 10% wither bleed.
                                if (p instanceof ZoltraakBarrageProjectileEntity bp) {
                                    applyBarrageBoltInterception(serverLevel, caster, bp, contact.get());
                                } else {
                                    float absorbed = this.absorb(pDmg, contact.get());
                                    if (absorbed >= pDmg && pDmg > 0.0F) {
                                        p.discard();
                                    } else if (p instanceof AbstractMagicProjectile m) {
                                        m.setDamage(Math.max(0.0F, pDmg - absorbed));
                                    } else if (p instanceof AbstractArrow arrow && pDmg > 0.0F) {
                                        arrow.setBaseDamage(arrow.getBaseDamage() * (1.0F - absorbed / pDmg));
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                this.discard();
            }
        }
    }

    /**
     * Checks hostile active barriers along a barrage bolt's step segment so reactive barriers always
     * receive Corrupted Barrage's 2x barrier shred and 25% Wither bleed regardless of entity tick order.
     */
    public static boolean tryInterceptBarrageBolt(ServerLevel serverLevel, ZoltraakBarrageProjectileEntity bolt, Vec3 from, Vec3 to) {
        if (bolt == null || bolt.isImpactStopped() || !com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isBarrierBlockMagic()) {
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
        barriers.sort(java.util.Comparator.comparingDouble(b -> b.position().distanceToSqr(from)));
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
        float barrageScale = (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageDamageScale();
        float pDmg = bp.getDamage() * barrageScale;
        if (pDmg <= 0.0F) {
            bp.stopOnImpact(contactPoint);
            return;
        }
        boolean corruptedBolt = bp.black();
        float barrierMult = corruptedBolt ? 1.5F : 1.0F;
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
                        if (ZoltraakDamage.apply(caster, bleedDmg, bleedSrc, ModCinematicSchools.ORDINARY_MAGIC.get(), true)) {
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
        builder.define(STATE, new CompoundTag());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        CompoundTag stateCopy = this.entityData.get(STATE).copy();
        stateCopy.remove("Owner"); // Never persist transient runtime Entity ID across reloads
        t.put("State", stateCopy);
        if (this.ownerUUID != null) {
            t.putUUID("Owner", this.ownerUUID);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        CompoundTag stateCopy = t.getCompound("State").copy();
        stateCopy.remove("Owner"); // Will be freshly resynced from ownerUUID in tick()
        this.entityData.set(STATE, stateCopy);
        this.ownerUUID = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 384.0d * 384.0d;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        LivingEntity c = this.owner();
        return c != null && this.active()
                ? this.getBoundingBox().minmax(c.getBoundingBox().inflate(12.0))
                : this.getBoundingBox().inflate(12.0);
    }

    public record VisualPose(Vec3 center, Vec3 normal, Vec3 right, Vec3 up) {
    }
}
