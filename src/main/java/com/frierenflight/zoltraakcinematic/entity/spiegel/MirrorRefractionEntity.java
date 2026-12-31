// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.api.event.MirrorRefractionReflectEvent;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.event.SpiegelEvents;
import com.frierenflight.zoltraakcinematic.item.FirstClassPrivilegeItem;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Water-Mirror Refraction Pane ({@code mirror_refraction}):
 * Short-window tactical parry summoned by {@code MirrorRefractionSpell}.
 * Reflects incoming projectiles (arrows, magic projectiles, barrage bolts) and
 * {@link ZoltraakCinematicBeamEntity} beams back at the original caster with boosted damage,
 * and parries incoming melee strikes (-45% damage + attacker knockback).
 */
public class MirrorRefractionEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(MirrorRefractionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> DATA_NORMAL =
            SynchedEntityData.defineId(MirrorRefractionEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_LIFE_TICKS =
            SynchedEntityData.defineId(MirrorRefractionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REFLECT_FLASH_TICKS =
            SynchedEntityData.defineId(MirrorRefractionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SHATTER_TICKS =
            SynchedEntityData.defineId(MirrorRefractionEntity.class, EntityDataSerializers.INT);

    private static final double FORWARD_OFFSET = 1.90d;
    private static final int SHATTER_ANIM_TICKS = 6;
    private static final String TAG_MIRROR_BOUNCES = "zoltraak_mirror_bounces";
    private static final double MAX_MELEE_PARRY_DIST_SQR = 5.5d * 5.5d;

    @Nullable
    private LivingEntity cachedOwner;
    @Nullable
    private UUID ownerUuid;
    private int spellLevel = 1;
    private int graceShatterCountdown = -1;
    private int reflectedProjectileCount = 0;
    private final Set<Integer> reflectedEntityIds = new HashSet<>();

    public MirrorRefractionEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public static MirrorRefractionEntity create(ServerLevel level, LivingEntity owner, int spellLevel, int durationTicks) {
        MirrorRefractionEntity mirror = new MirrorRefractionEntity(ModCinematicEntities.MIRROR_REFRACTION.get(), level);
        mirror.cachedOwner = owner;
        mirror.ownerUuid = owner.getUUID();
        mirror.spellLevel = Math.max(1, spellLevel);
        mirror.entityData.set(DATA_OWNER_ID, owner.getId());
        mirror.entityData.set(DATA_LIFE_TICKS, Math.max(20, durationTicks));
        mirror.followOwner(owner);
        return mirror;
    }

    @Nullable
    public static MirrorRefractionEntity findActiveFor(LivingEntity owner) {
        if (owner == null || !(owner.level() instanceof ServerLevel sl) || !SpiegelEvents.hasActiveRefractions(sl)) {
            return null;
        }
        List<MirrorRefractionEntity> list = sl.getEntitiesOfClass(
                MirrorRefractionEntity.class,
                owner.getBoundingBox().inflate(5.0d),
                m -> m.isActive() && owner.getUUID().equals(m.ownerUuid)
        );
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_NORMAL, new Vector3f(0.0f, 0.0f, 1.0f));
        builder.define(DATA_LIFE_TICKS, MirrorSpellMath.DEFAULT_REFRACTION_BASE_TICKS);
        builder.define(DATA_REFLECT_FLASH_TICKS, 0);
        builder.define(DATA_SHATTER_TICKS, 0);
    }

    public void refresh(int spellLevel, int durationTicks) {
        this.spellLevel = Math.max(1, spellLevel);
        this.graceShatterCountdown = -1;
        this.reflectedProjectileCount = 0;
        this.reflectedEntityIds.clear();
        this.entityData.set(DATA_LIFE_TICKS, this.tickCount + Math.max(20, durationTicks));
        this.entityData.set(DATA_SHATTER_TICKS, 0);
        this.entityData.set(DATA_REFLECT_FLASH_TICKS, 4);
    }

    @Nullable
    public LivingEntity getOwner() {
        if (this.level() instanceof ServerLevel sl && this.ownerUuid != null) {
            Entity e = sl.getEntity(this.ownerUuid);
            if (e instanceof LivingEntity living) {
                this.cachedOwner = living;
                return living;
            }
        }
        if (this.cachedOwner != null && this.cachedOwner.level() == this.level() && !this.cachedOwner.isRemoved()) {
            return this.cachedOwner;
        }
        int id = this.entityData.get(DATA_OWNER_ID);
        if (id >= 0) {
            Entity e = this.level().getEntity(id);
            if (e instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    public Vec3 getNormal() {
        Vector3f v = this.entityData.get(DATA_NORMAL);
        double lenSq = (double) v.x * v.x + (double) v.y * v.y + (double) v.z * v.z;
        if (lenSq < 1.0e-6d) {
            return new Vec3(0.0d, 0.0d, 1.0d);
        }
        double inv = 1.0d / Math.sqrt(lenSq);
        return new Vec3(v.x * inv, v.y * inv, v.z * inv);
    }

    public int getLifeTicks() {
        return this.entityData.get(DATA_LIFE_TICKS);
    }

    public int getReflectFlashTicks() {
        return this.entityData.get(DATA_REFLECT_FLASH_TICKS);
    }

    public int getShatterTicks() {
        return this.entityData.get(DATA_SHATTER_TICKS);
    }

    public boolean isShattering() {
        return getShatterTicks() > 0;
    }

    public boolean isActive() {
        LivingEntity owner = getOwner();
        return !this.isRemoved() && !isShattering() && owner != null && owner.isAlive() && !owner.isSpectator();
    }

    public boolean isFriendly(@Nullable Entity source) {
        LivingEntity owner = getOwner();
        if (source == null || owner == null) {
            return false;
        }
        if (source == owner || source.isAlliedTo(owner) || owner.isAlliedTo(source)
                || DamageSources.isFriendlyFireBetween(source, owner)) {
            return true;
        }
        return source instanceof Player sp && owner instanceof Player cp && !sp.canHarmPlayer(cp);
    }

    private void followOwner(LivingEntity owner) {
        Vec3 look = owner.getLookAngle();
        if (look.lengthSqr() < 1.0e-5d) {
            look = new Vec3(0.0d, 0.0d, 1.0d);
        } else {
            look = look.normalize();
        }
        Vec3 pos = owner.getEyePosition().add(look.scale(FORWARD_OFFSET));
        this.setPos(pos.x, pos.y, pos.z);
        this.entityData.set(DATA_NORMAL, new Vector3f((float) look.x, (float) look.y, (float) look.z));
    }

    private void triggerShatter(ServerLevel sl) {
        if (!isShattering()) {
            this.entityData.set(DATA_SHATTER_TICKS, 1);
            SpiegelEvents.unregisterRefraction(sl, this.getId());
            sl.playSound(null, this.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.25f, 1.35f);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }

        if (isShattering()) {
            int st = getShatterTicks() + 1;
            this.entityData.set(DATA_SHATTER_TICKS, st);
            if (st >= SHATTER_ANIM_TICKS) {
                this.discard();
            }
            return;
        }

        LivingEntity owner = getOwner();
        if (owner == null || !owner.isAlive() || owner.isSpectator() || this.tickCount >= getLifeTicks()) {
            SpiegelEvents.unregisterRefraction(sl, this.getId());
            this.discard();
            return;
        }

        SpiegelEvents.registerRefraction(sl, this.getId());
        followOwner(owner);

        int flash = getReflectFlashTicks();
        if (flash > 0) {
            this.entityData.set(DATA_REFLECT_FLASH_TICKS, flash - 1);
        }

        if (this.graceShatterCountdown > 0) {
            this.graceShatterCountdown--;
            if (this.graceShatterCountdown == 0) {
                triggerShatter(sl);
                return;
            }
        }

        scanAndReflectProjectiles(sl, owner);
    }

    private void scanAndReflectProjectiles(ServerLevel sl, LivingEntity owner) {
        AABB box = this.getBoundingBox().inflate(MirrorSpellMath.MIRROR_PANE_RADIUS + 0.85d);
        List<Projectile> projectiles = sl.getEntitiesOfClass(Projectile.class, box, p -> p.isAlive() && !p.isRemoved());
        if (projectiles.isEmpty()) {
            return;
        }

        Vec3 center = this.position();
        Vec3 normal = getNormal();
        float baseMult = MirrorSpellMath.computeRefractionMultiplier(
                this.spellLevel, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier());

        for (Projectile proj : projectiles) {
            if (this.reflectedEntityIds.contains(proj.getId())) {
                continue;
            }
            Entity shooter = proj.getOwner();
            if (isFriendly(shooter)) {
                continue;
            }
            Vec3 vel = proj.getDeltaMovement();
            double speed = vel.length();
            if (speed < 0.04d) {
                continue;
            }
            // Verify projectile is moving toward the front of the water-mirror pane
            if (vel.dot(normal) >= 0.0d) {
                continue;
            }
            double distSq = proj.position().distanceToSqr(center);
            double hitRad = MirrorSpellMath.MIRROR_PANE_RADIUS + 0.65d;
            if (distSq > hitRad * hitRad) {
                continue;
            }
            CompoundTag pData = proj.getPersistentData();
            int priorBounces = pData.getInt(TAG_MIRROR_BOUNCES);
            if (!MirrorSpellMath.canReflectBeam(priorBounces, MirrorSpellMath.MAX_BEAM_REFLECTION_BOUNCES)) {
                this.reflectedEntityIds.add(proj.getId());
                continue;
            }

            MirrorRefractionReflectEvent event = new MirrorRefractionReflectEvent(
                    sl, owner, proj, shooter, false, false, baseMult);
            NeoForge.EVENT_BUS.post(event);
            if (event.isCanceled()) {
                this.reflectedEntityIds.add(proj.getId());
                continue;
            }

            float mult = event.getDamageMultiplier();
            Vec3 reflectDir;
            if (shooter != null && shooter.isAlive() && shooter != owner) {
                Vec3 toShooter = shooter.getEyePosition().subtract(proj.position());
                reflectDir = toShooter.lengthSqr() > 1.0e-6d ? toShooter.normalize() : normal;
            } else {
                reflectDir = normal;
            }
            Vec3 newVel = reflectDir.scale(Math.max(1.25d, speed * 1.15d));

            pData.putInt(TAG_MIRROR_BOUNCES, priorBounces + 1);
            proj.setOwner(owner);
            proj.setDeltaMovement(newVel);
            proj.hurtMarked = true;
            double horiz = Math.sqrt(newVel.x * newVel.x + newVel.z * newVel.z);
            proj.setYRot((float) (Mth.atan2(newVel.x, newVel.z) * (180.0d / Math.PI)));
            proj.setXRot((float) (Mth.atan2(newVel.y, Math.max(0.001d, horiz)) * (180.0d / Math.PI)));

            if (proj instanceof AbstractArrow arrow) {
                arrow.setBaseDamage(arrow.getBaseDamage() * mult);
            } else if (proj instanceof AbstractMagicProjectile magicProj) {
                magicProj.setDamage(magicProj.getDamage() * mult);
            } else if (proj instanceof ZoltraakBarrageProjectileEntity barrage) {
                barrage.setDamage(barrage.getDamage() * mult);
            }

            this.reflectedEntityIds.add(proj.getId());
            this.reflectedProjectileCount++;
            this.entityData.set(DATA_REFLECT_FLASH_TICKS, 8);
            sl.playSound(null, this.blockPosition(), ModCinematicSounds.MIRROR_REFRACTION_CAST.get(), SoundSource.PLAYERS, 1.5f, 1.22f);
            FirstClassPrivilegeItem.onDefensiveSuccess(owner);

            if (this.reflectedProjectileCount >= MirrorSpellMath.MAX_RAPID_PROJECTILE_REFLECTS) {
                triggerShatter(sl);
                return;
            }
            if (this.graceShatterCountdown < 0) {
                this.graceShatterCountdown = MirrorSpellMath.MULTI_REFLECT_GRACE_TICKS;
            }
        }
    }

    /**
     * Finds the closest hostile active {@link MirrorRefractionEntity} intersected by a Zoltraak beam ray.
     */
    @Nullable
    public static BeamMirrorHit findBlockingMirror(
            Level level,
            Vec3 start,
            Vec3 dir,
            float maxDist,
            @Nullable LivingEntity beamOwner,
            int reflectionDepth
    ) {
        if (!(level instanceof ServerLevel sl)
                || !SpiegelEvents.hasActiveRefractions(sl)
                || !MirrorSpellMath.canReflectBeam(reflectionDepth, MirrorSpellMath.MAX_BEAM_REFLECTION_BOUNCES)) {
            return null;
        }
        Vec3 end = start.add(dir.scale(maxDist));
        List<MirrorRefractionEntity> candidates = sl.getEntitiesOfClass(
                MirrorRefractionEntity.class,
                new AABB(start, end).inflate(MirrorSpellMath.MIRROR_PANE_RADIUS + 1.0d),
                m -> m.isActive() && !m.isFriendly(beamOwner)
        );
        MirrorRefractionEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (MirrorRefractionEntity m : candidates) {
            Vec3 c = m.position();
            Vec3 n = m.getNormal();
            double d = MirrorSpellMath.intersectMirrorPane(
                    start.x, start.y, start.z,
                    dir.x, dir.y, dir.z,
                    maxDist,
                    c.x, c.y, c.z,
                    n.x, n.y, n.z,
                    MirrorSpellMath.MIRROR_PANE_RADIUS
            );
            if (d >= 0.0d && d < bestDist) {
                bestDist = d;
                best = m;
            }
        }
        return best != null ? new BeamMirrorHit(best, (float) bestDist, start.add(dir.scale(bestDist))) : null;
    }

    public record BeamMirrorHit(MirrorRefractionEntity mirror, float distance, Vec3 contactPoint) {}

    /**
     * Reflects an incoming {@link ZoltraakCinematicBeamEntity} back toward its caster with boosted damage.
     *
     * @return {@code true} if the beam was intercepted and reflected; {@code false} if canceled by event.
     */
    public boolean reflectBeam(
            ServerLevel sl,
            ZoltraakCinematicBeamEntity incomingBeam,
            @Nullable LivingEntity incomingCaster,
            Vec3 contactPoint,
            float incomingDamage
    ) {
        LivingEntity owner = getOwner();
        if (!isActive() || owner == null) {
            return false;
        }
        float baseMult = MirrorSpellMath.computeRefractionMultiplier(
                this.spellLevel, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier());
        MirrorRefractionReflectEvent event = new MirrorRefractionReflectEvent(
                sl, owner, incomingBeam, incomingCaster, true, false, baseMult);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return false;
        }

        Vec3 reflectDir;
        if (incomingCaster != null && incomingCaster.isAlive() && incomingCaster != owner) {
            Vec3 toCaster = incomingCaster.getEyePosition().subtract(contactPoint);
            reflectDir = toCaster.lengthSqr() > 1.0e-6d ? toCaster.normalize() : getNormal();
        } else {
            reflectDir = getNormal();
        }
        float reflectedDamage = Math.max(1.0f, incomingDamage * event.getDamageMultiplier());
        float range = (float) ZoltraakCinematicConfig.getBeamRange();

        ZoltraakCinematicBeamEntity counterBeam = new ZoltraakCinematicBeamEntity(
                sl, owner, reflectedDamage, range, incomingBeam.black() ? 1 : 0);
        Vec3 spawnPos = contactPoint.add(reflectDir.scale(0.35d));
        counterBeam.configureReflectedBeam(
                spawnPos, reflectDir, incomingBeam.getReflectionDepth() + 1,
                incomingBeam.chargeRatio(), incomingBeam.mode());
        sl.addFreshEntity(counterBeam);

        sl.playSound(null, this.blockPosition(), ModCinematicSounds.MIRROR_REFRACTION_CAST.get(), SoundSource.PLAYERS, 1.85f, 1.32f);
        FirstClassPrivilegeItem.onDefensiveSuccess(owner);
        triggerShatter(sl);
        return true;
    }

    /**
     * Checks whether {@code target} has an active {@link MirrorRefractionEntity} that can parry
     * an incoming direct melee strike (-45% damage + knockback attacker + shatter pane).
     */
    public static float tryParryMelee(LivingEntity target, DamageSource source, float incomingAmount) {
        if (target == null || source == null || incomingAmount <= 0.0f
                || !(target.level() instanceof ServerLevel sl)
                || !SpiegelEvents.hasActiveRefractions(sl)) {
            return incomingAmount;
        }
        if (!(source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK_NO_AGGRO))) {
            return incomingAmount;
        }
        Entity direct = source.getDirectEntity();
        if (!(direct instanceof LivingEntity attacker) || attacker == target || source.getEntity() != attacker) {
            return incomingAmount;
        }
        if (attacker.distanceToSqr(target) > MAX_MELEE_PARRY_DIST_SQR) {
            return incomingAmount;
        }
        MirrorRefractionEntity mirror = findActiveFor(target);
        if (mirror == null || mirror.isFriendly(attacker)) {
            return incomingAmount;
        }
        // Only parry frontal attacks facing the mirror pane
        Vec3 toAttacker = attacker.position().subtract(target.position());
        if (toAttacker.lengthSqr() > 0.01d && toAttacker.normalize().dot(mirror.getNormal()) < 0.05d) {
            return incomingAmount;
        }

        MirrorRefractionReflectEvent event = new MirrorRefractionReflectEvent(
                sl, target, attacker, attacker, false, true, 1.0f);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return incomingAmount;
        }

        float remaining = MirrorSpellMath.computeMeleeParryRemainingDamage(
                incomingAmount, MirrorSpellMath.MELEE_PARRY_REDUCTION);
        Vec3 pushDir = toAttacker.lengthSqr() > 0.01d
                ? new Vec3(toAttacker.x, 0.0d, toAttacker.z).normalize()
                : mirror.getNormal();
        attacker.push(pushDir.x * 0.85d, 0.28d, pushDir.z * 0.85d);
        attacker.hurtMarked = true;

        sl.playSound(null, mirror.blockPosition(), ModCinematicSounds.SPIEGEL_SHIELD_DEFLECT.get(), SoundSource.PLAYERS, 1.5f, 1.12f);
        FirstClassPrivilegeItem.onDefensiveSuccess(target);
        mirror.triggerShatter(sl);
        return remaining;
    }

    @Override
    public void remove(RemovalReason reason) {
        SpiegelEvents.unregisterRefraction(this.level(), this.getId());
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        // Non-saved transient combat entity
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        // Non-saved transient combat entity
    }
}
