// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * High-Speed Tapered Projectile for Fern's Rapid Barrage.
 * Implements IZoltraakVisualEntity for RapidZoltraakRenderer with GREAT_PLUME GLSL shaders.
 */
public class ZoltraakBarrageProjectileEntity extends ThrowableProjectile implements IZoltraakVisualEntity {
    private static final EntityDataAccessor<Integer> DATA_COLOR_THEME =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CIRCLE_INDEX =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DONE_AGE =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_IMPACT_STOPPED =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_TARGET_ID =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_IMPACT_NORMAL_X =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_IMPACT_NORMAL_Y =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_IMPACT_NORMAL_Z =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_X =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_Y =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_Z =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_HAS_ORIGIN =
            SynchedEntityData.defineId(ZoltraakBarrageProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    public static final int MAX_LIFETIME = 35; // ~1.75 seconds flight time
    private float damage = 0.35f;
    private boolean castByPlayer = false;
    private Vec3 spawnOrigin;
    private float clientImpactAge = -1.0f;
    private boolean clientEffectsTriggered = false;
    private boolean clientImpactShakeTriggered = false;

    public boolean isCastByPlayer() {
        return this.castByPlayer;
    }

    @Override
    public void setOwner(@org.jetbrains.annotations.Nullable Entity owner) {
        super.setOwner(owner);
        if (owner instanceof Player) {
            this.castByPlayer = true;
        }
    }

    public float getDamage() {
        return this.damage;
    }

    public void setDamage(float damage) {
        this.damage = Math.max(0.0F, damage);
    }
    private LivingEntity targetEntity;
    private java.util.UUID targetUuid;
    private final List<Vec3> pathHistory = new ArrayList<>();
    private Vec3 impactNormal = new Vec3(0, 1, 0);

    public boolean markClientEffectsTriggered() {
        if (!clientEffectsTriggered) {
            clientEffectsTriggered = true;
            return true;
        }
        return false;
    }

    public boolean markClientImpactShakeTriggered() {
        if (!clientImpactShakeTriggered) {
            clientImpactShakeTriggered = true;
            return true;
        }
        return false;
    }

    public void setSpawnOrigin(Vec3 origin) {
        this.spawnOrigin = origin;
        if (origin != null) {
            this.entityData.set(DATA_ORIGIN_X, (float) origin.x);
            this.entityData.set(DATA_ORIGIN_Y, (float) origin.y);
            this.entityData.set(DATA_ORIGIN_Z, (float) origin.z);
            this.entityData.set(DATA_HAS_ORIGIN, true);
        }
    }

    /** Returns the frozen world-space launch origin so fired beam tails never rubber-band when the caster turns. */
    public Vec3 getFrozenOrigin() {
        if (this.spawnOrigin != null) {
            return this.spawnOrigin;
        }
        if (this.entityData.get(DATA_HAS_ORIGIN)) {
            this.spawnOrigin = new Vec3(
                    this.entityData.get(DATA_ORIGIN_X),
                    this.entityData.get(DATA_ORIGIN_Y),
                    this.entityData.get(DATA_ORIGIN_Z)
            );
            return this.spawnOrigin;
        }
        return computeCircleOrigin(0.0f);
    }

    public void setTargetEntity(LivingEntity target) {
        this.targetEntity = target;
        this.targetUuid = (target != null) ? target.getUUID() : null;
        this.entityData.set(DATA_TARGET_ID, target != null ? target.getId() : -1);
    }

    public LivingEntity getTargetEntity() {
        Entity owner = getOwner();
        if (this.targetEntity != null) {
            if (isValidHostileTarget(this.targetEntity, owner)) {
                return this.targetEntity;
            }
            this.targetEntity = null;
        }
        if (this.targetUuid != null && level() instanceof ServerLevel serverLevel) {
            Entity e = serverLevel.getEntity(this.targetUuid);
            if (e instanceof LivingEntity living && isValidHostileTarget(living, owner)) {
                this.targetEntity = living;
                if (this.entityData.get(DATA_TARGET_ID) != living.getId()) {
                    this.entityData.set(DATA_TARGET_ID, living.getId());
                }
                return living;
            }
            return null;
        }
        int id = this.entityData.get(DATA_TARGET_ID);
        if (id != -1 && level() != null) {
            Entity e = level().getEntity(id);
            if (e instanceof LivingEntity living && isValidHostileTarget(living, owner)) {
                this.targetEntity = living;
                return living;
            }
        }
        return null;
    }

    public ZoltraakBarrageProjectileEntity(EntityType<? extends ThrowableProjectile> entityType, Level level) {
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
        // Pure-energy barrage bolt must never spawn vanilla water splash/bubble particles or splash sounds
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    public ZoltraakBarrageProjectileEntity(Level level, LivingEntity shooter, float damage, int colorTheme) {
        this(ModCinematicEntities.ZOLTRAAK_BARRAGE_PROJECTILE.get(), level);
        setOwner(shooter);
        this.castByPlayer = shooter instanceof Player;
        this.damage = damage;
        this.entityData.set(DATA_COLOR_THEME, colorTheme);
        this.entityData.set(DATA_CIRCLE_INDEX, 0);
        this.entityData.set(DATA_OWNER_ID, shooter != null ? shooter.getId() : -1);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_COLOR_THEME, 0);
        builder.define(DATA_CIRCLE_INDEX, 0);
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_TARGET_ID, -1);
        builder.define(DATA_DONE_AGE, -1.0f);
        builder.define(DATA_IMPACT_STOPPED, false);
        builder.define(DATA_IMPACT_NORMAL_X, 0.0f);
        builder.define(DATA_IMPACT_NORMAL_Y, 1.0f);
        builder.define(DATA_IMPACT_NORMAL_Z, 0.0f);
        builder.define(DATA_ORIGIN_X, 0.0f);
        builder.define(DATA_ORIGIN_Y, 0.0f);
        builder.define(DATA_ORIGIN_Z, 0.0f);
        builder.define(DATA_HAS_ORIGIN, false);
    }

    public boolean isImpactStopped() {
        return this.entityData.get(DATA_IMPACT_STOPPED);
    }

    public float getDoneAge() {
        return this.entityData.get(DATA_DONE_AGE);
    }

    public void stopOnImpact(Vec3 hitPos) {
        if (isImpactStopped()) return;
        setPos(hitPos.x, hitPos.y, hitPos.z);
        setDeltaMovement(Vec3.ZERO);
        this.entityData.set(DATA_IMPACT_STOPPED, true);
        this.entityData.set(DATA_DONE_AGE, rawAge(0.0f));
        if (pathHistory.isEmpty() || pathHistory.get(pathHistory.size() - 1).distanceToSqr(hitPos) > 0.01) {
            pathHistory.add(hitPos);
        }
    }

    public int getColorTheme() {
        return this.entityData.get(DATA_COLOR_THEME);
    }

    public void setColorTheme(int theme) {
        this.entityData.set(DATA_COLOR_THEME, theme);
    }

    public int getCircleIndex() {
        return this.entityData.get(DATA_CIRCLE_INDEX);
    }

    public void setCircleIndex(int index) {
        this.entityData.set(DATA_CIRCLE_INDEX, index);
    }

    @Override
    public Entity getOwner() {
        Entity owner = super.getOwner();
        if (owner != null) return owner;
        int id = this.entityData.get(DATA_OWNER_ID);
        if (id != -1 && level() != null) {
            return level().getEntity(id);
        }
        return null;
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
        return new AABB(getFrozenOrigin(), this.position()).inflate(32.0d);
    }

    @Override
    public ZoltraakMode mode() {
        return ZoltraakMode.RAPID;
    }

    @Override
    public boolean black() {
        return getColorTheme() == 1;
    }

    @Override
    public float rawAge(float partial) {
        return (float) this.tickCount + partial;
    }

    @Override
    public float age(float partial) {
        return (float) this.tickCount + partial;
    }

    public Vec3 computeCircleOrigin(float partial) {
        Entity owner = getOwner();
        if (owner instanceof LivingEntity living && living.isAlive()) {
            Vec3 eyePos = living.getEyePosition(partial);
            float yRot = living.getViewYRot(partial);
            float xRot = living.getViewXRot(partial);
            int idx = getCircleIndex();
            if (idx >= 0 && idx < com.frierenflight.zoltraakcinematic.logic.SpellMath.BARRAGE_CIRCLE_COUNT) {
                float formScale = com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell.getFormationScale(living);
                Vec3 desired = com.frierenflight.zoltraakcinematic.logic.SpellMath.computeBarrageCircleWorldPos(
                        eyePos, yRot, xRot, !living.onGround(), idx, 1.0f, formScale);
                return com.frierenflight.zoltraakcinematic.spell.FernBarrageSpell.resolveClearCirclePos(
                        living.level(), living, eyePos, desired);
            }
        }
        if (spawnOrigin != null) {
            return spawnOrigin;
        }
        return pathHistory.isEmpty() ? position() : pathHistory.get(0);
    }

    @Override
    public Vec3 visualOrigin(float partial) {
        return getFrozenOrigin();
    }

    @Override
    public Vec3 visualDirection(float partial) {
        Vec3 vel = getDeltaMovement();
        return vel.lengthSqr() > 0.001 ? vel.normalize() : new Vec3(0, 0, 1);
    }

    @Override
    public int casterId() {
        return this.entityData.get(DATA_OWNER_ID);
    }

    @Override
    public double length() {
        return 12.0;
    }

    @Override
    public float scale() {
        return 0.6f;
    }

    @Override
    public boolean fired() {
        return true;
    }

    @Override
    public boolean impact() {
        return isImpactStopped();
    }

    @Override
    public float impactAge() {
        if (level().isClientSide && isImpactStopped()) {
            if (clientImpactAge < 0.0f) {
                clientImpactAge = rawAge(0.0f);
            }
            return clientImpactAge;
        }
        float done = getDoneAge();
        return done >= 0.0f ? done : 0.0f;
    }

    @Override
    public float largeImpactTime() {
        return 12.0f;
    }

    @Override
    public Vec3 end() {
        return position();
    }

    @Override
    public Vec3 normal() {
        if (isImpactStopped()) {
            Vec3 synched = new Vec3(
                this.entityData.get(DATA_IMPACT_NORMAL_X),
                this.entityData.get(DATA_IMPACT_NORMAL_Y),
                this.entityData.get(DATA_IMPACT_NORMAL_Z)
            );
            if (synched.lengthSqr() > 0.001) {
                return synched.normalize();
            }
        }
        if (impactNormal != null && impactNormal.lengthSqr() > 0.001) {
            return impactNormal;
        }
        if (pathHistory.size() >= 2) {
            Vec3 pLast = pathHistory.get(pathHistory.size() - 1);
            Vec3 pPrev = pathHistory.get(pathHistory.size() - 2);
            Vec3 seg = pLast.subtract(pPrev);
            if (seg.lengthSqr() > 0.001) {
                return seg.normalize().scale(-1.0);
            }
        }
        Vec3 vel = getDeltaMovement();
        return vel.lengthSqr() > 0.001 ? vel.normalize().scale(-1.0) : new Vec3(0, 1, 0);
    }

    @Override
    public double beamFront(float partial) {
        return 12.0;
    }

    @Override
    public float guidedFade(float partial) {
        if (isImpactStopped()) {
            float doneAge = impactAge();
            return 1.0f - Mth.clamp((rawAge(partial) - doneAge) / 12.0f, 0.0f, 1.0f);
        }
        int maxLife = Math.max(12, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageLifeTicks());
        float age = (float) tickCount + partial;
        if (age > (float) (maxLife - 12)) {
            return Mth.clamp(((float) maxLife - age) / 12.0f, 0.0f, 1.0f);
        }
        return 1.0f;
    }

    @Override
    public List<Vec3> guidedPath(float partial) {
        Vec3 frozenOrigin = getFrozenOrigin();
        if (isImpactStopped()) {
            List<Vec3> points = new ArrayList<>();
            points.add(frozenOrigin);
            for (Vec3 p : pathHistory) {
                if (points.get(points.size() - 1).distanceToSqr(p) > 0.01) {
                    points.add(p);
                }
            }
            // Always append the synced impact position so the beam tip & impact VFX never stop 1-3 blocks short
            Vec3 hitPos = position();
            if (points.get(points.size() - 1).distanceToSqr(hitPos) > 0.0025) {
                points.add(hitPos);
            }
            return points.size() > 1 ? points : List.of(frozenOrigin, hitPos);
        }
        List<Vec3> points = new ArrayList<>();
        points.add(frozenOrigin);
        for (Vec3 p : pathHistory) {
            if (points.get(points.size() - 1).distanceToSqr(p) > 0.01) {
                points.add(p);
            }
        }
        Vec3 currentInterp = getPosition(partial);
        if (points.get(points.size() - 1).distanceToSqr(currentInterp) > 0.01) {
            points.add(currentInterp);
        }
        if (points.size() < 2) {
            points.add(currentInterp.add(getDeltaMovement().scale(0.1)));
        }
        return points;
    }

    @Override
    public void tick() {
        super.baseTick();

        if (spawnOrigin == null) {
            if (this.entityData.get(DATA_HAS_ORIGIN)) {
                spawnOrigin = new Vec3(
                        this.entityData.get(DATA_ORIGIN_X),
                        this.entityData.get(DATA_ORIGIN_Y),
                        this.entityData.get(DATA_ORIGIN_Z)
                );
            } else {
                spawnOrigin = computeCircleOrigin(0.0f);
            }
        }

        if (isImpactStopped()) {
            if (level().isClientSide) {
                if (clientImpactAge < 0.0f) {
                    clientImpactAge = rawAge(0.0f);
                }
                Vec3 hitPos = position();
                if (pathHistory.isEmpty() || pathHistory.get(pathHistory.size() - 1).distanceToSqr(hitPos) > 0.01) {
                    pathHistory.add(hitPos);
                }
            } else {
                float doneAge = getDoneAge();
                if (doneAge >= 0.0f && rawAge(0.0f) - doneAge >= 12.0f) {
                    discard();
                }
            }
            return;
        }

        Vec3 pos = position();
        if (pathHistory.isEmpty()) {
            pathHistory.add(spawnOrigin);
        }
        if (pathHistory.get(pathHistory.size() - 1).distanceToSqr(pos) > 0.01) {
            pathHistory.add(pos);
        }

        int maxLife = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageLifeTicks();
        double maxRange = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageMaxRange();
        if (spawnOrigin.distanceTo(pos) >= maxRange || tickCount >= maxLife) {
            if (!level().isClientSide) {
                discard();
            }
            return;
        }

        // Homing Guidance: Dynamically steer toward locked target with elegant curving trajectory
        LivingEntity target = getTargetEntity();
        if (target != null && target.isAlive()) {
            Vec3 targetCenter = target.getBoundingBox().getCenter();
            Vec3 toTarget = targetCenter.subtract(pos);
            double dist = toTarget.length();
            if (dist > 0.3) {
                Vec3 desiredDir = toTarget.normalize();
                Vec3 currentMove = getDeltaMovement();
                double speed = currentMove.length();
                if (speed > 0.001) {
                    Vec3 currentDir = currentMove.normalize();
                    // Gentle initial bloom from circle, followed by swift aerodynamic lock-on
                    float configSteer = (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageHoming();
                    float steerRate = (tickCount < 2) ? configSteer * 0.5f : configSteer;
                    Vec3 newDir = currentDir.lerp(desiredDir, steerRate).normalize();
                    setDeltaMovement(newDir.scale(speed));
                }
            }
        }

        Vec3 movement = getDeltaMovement();
        if (!level().isClientSide && level() instanceof ServerLevel serverLevel) {
            Entity owner = super.getOwner();
            if (owner != null && this.entityData.get(DATA_OWNER_ID) != owner.getId()) {
                this.entityData.set(DATA_OWNER_ID, owner.getId());
            }
            if (DefenseBarrierEntity.tryInterceptBarrageBolt(serverLevel, this, position(), position().add(movement))) {
                return;
            }
        }

        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);

        if (hitResult.getType() != HitResult.Type.MISS) {
            onHit(hitResult);
            return;
        }

        setPos(getX() + movement.x, getY() + movement.y, getZ() + movement.z);

        // Update orientation facing movement
        double horizDist = Math.sqrt(movement.x * movement.x + movement.z * movement.z);
        setYRot((float) (Mth.atan2(movement.x, movement.z) * (180.0 / Math.PI)));
        setXRot((float) (Mth.atan2(movement.y, horizDist) * (180.0 / Math.PI)));
        this.yRotO = getYRot();
        this.xRotO = getXRot();

    }

    @Override
    protected void onHit(HitResult hitResult) {
        LivingEntity directTarget = (hitResult instanceof EntityHitResult ehr)
                ? ZoltraakDamage.resolveLivingTarget(ehr.getEntity())
                : null;
        super.onHit(hitResult);
        if (isImpactStopped()) return;

        Vec3 hitPos = hitResult.getLocation();
        boolean isPurple = getColorTheme() == 1;

        if (hitResult instanceof BlockHitResult bhr) {
            this.impactNormal = new Vec3(bhr.getDirection().getStepX(), bhr.getDirection().getStepY(), bhr.getDirection().getStepZ());
        } else {
            Vec3 move = getDeltaMovement();
            if (move.lengthSqr() > 0.001) {
                this.impactNormal = move.normalize().scale(-1.0);
            } else {
                this.impactNormal = new Vec3(0, 1, 0);
            }
        }
        this.entityData.set(DATA_IMPACT_NORMAL_X, (float) this.impactNormal.x);
        this.entityData.set(DATA_IMPACT_NORMAL_Y, (float) this.impactNormal.y);
        this.entityData.set(DATA_IMPACT_NORMAL_Z, (float) this.impactNormal.z);

        if (!level().isClientSide) {
            stopOnImpact(hitPos);

            if (level() instanceof ServerLevel serverLevel) {
                if (hitResult instanceof BlockHitResult blockHit) {
                    BlockState state = serverLevel.getBlockState(blockHit.getBlockPos());
                    if (!state.isAir()) {
                        serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            hitPos.x, hitPos.y, hitPos.z, 16, 0.25, 0.25, 0.25, 0.15);
                    }
                }

                // Crisp non-occluding micro-impact sparks (ELECTRIC_SPARK for both Human & Corrupted; minimal puff)
                if (isPurple) {
                    serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        hitPos.x, hitPos.y, hitPos.z, 10, 0.18, 0.18, 0.18, 0.24);
                    serverLevel.sendParticles(ParticleTypes.SMOKE,
                        hitPos.x, hitPos.y, hitPos.z, 2, 0.12, 0.12, 0.12, 0.02);
                } else {
                    serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        hitPos.x, hitPos.y, hitPos.z, 12, 0.20, 0.20, 0.20, 0.26);
                    serverLevel.sendParticles(ParticleTypes.POOF,
                        hitPos.x, hitPos.y, hitPos.z, 2, 0.12, 0.12, 0.12, 0.03);
                }

                // Splash damage to nearby targets ONLY (excluding the already directly-hit entity)
                double blastR = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageSplashRadius();
                if (blastR > 0.1) {
                    Entity shooter = getOwner();
                    AABB blastBox = new AABB(hitPos.x - blastR, hitPos.y - blastR, hitPos.z - blastR,
                            hitPos.x + blastR, hitPos.y + blastR, hitPos.z + blastR);
                    float splashBase = damage * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageDamageScale() * 0.5f;
                    java.util.Map<Integer, Entity> splashHits = new java.util.LinkedHashMap<>();
                    java.util.Map<Integer, Double> splashDists = new java.util.HashMap<>();

                    for (Entity candidate : serverLevel.getEntities(this, blastBox, Entity::isAlive)) {
                        LivingEntity spTarget = ZoltraakDamage.resolveLivingTarget(candidate);
                        if (spTarget == null || spTarget == directTarget || !isValidHostileTarget(spTarget, shooter)) {
                            continue;
                        }
                        double dist = Math.sqrt(candidate.getBoundingBox().distanceToSqr(hitPos));
                        if (dist <= blastR) {
                            int id = spTarget.getId();
                            Entity prev = splashHits.get(id);
                            if (prev == null || ZoltraakDamage.isPreferredPart(candidate, prev)
                                    || (!ZoltraakDamage.isPreferredPart(prev, candidate) && dist < splashDists.get(id))) {
                                splashHits.put(id, candidate);
                                splashDists.put(id, dist);
                            }
                        }
                    }

                    for (java.util.Map.Entry<Integer, Entity> entry : splashHits.entrySet()) {
                        Entity candidate = entry.getValue();
                        LivingEntity spTarget = ZoltraakDamage.resolveLivingTarget(candidate);
                        if (spTarget == null) continue;
                        double dist = splashDists.get(entry.getKey());
                        float factor = (float) (1.0 - (dist / blastR));
                        float splashDmg = splashBase * factor;
                        if (splashDmg <= 0.01f) continue;
                        net.minecraft.world.damagesource.DamageSource source = buildDamageSource(isPurple, shooter);
                        ZoltraakDamage.applyToHitEntity(candidate, spTarget, splashDmg, source, ModCinematicSchools.ORDINARY_MAGIC.get(), false, this.castByPlayer);
                    }
                }
            }

            // Rapid sequential barrage impact audio (softened slightly so 20Hz impacts stay crisp without clipping)
            float pitch = isPurple ? (0.82f + random.nextFloat() * 0.08f) : (1.10f + random.nextFloat() * 0.08f);
            level().playSound(null, hitPos.x, hitPos.y, hitPos.z,
                ModCinematicSounds.ZOLTRAAK_IMPACT.get(), SoundSource.PLAYERS, 0.55f, pitch);
        }
    }

    private net.minecraft.world.damagesource.DamageSource buildDamageSource(boolean isPurple, Entity shooter) {
        if (shooter instanceof LivingEntity livingShooter) {
            return isPurple
                    ? ModCinematicSpells.CORRUPTED_BARRAGE.get().getDamageSource(this, livingShooter)
                    : ModCinematicSpells.ZOLTRAAK_BARRAGE.get().getDamageSource(this, livingShooter);
        }
        return damageSources().magic();
    }

    private boolean isValidHostileTarget(LivingEntity target, Entity owner) {
        if (target == null || target == owner || !target.isAlive() || target.isSpectator()) {
            return false;
        }
        if (target instanceof ArmorStand || target.getType().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) {
            return false;
        }
        if (target instanceof Player p) {
            if (p.isCreative()) {
                return false;
            }
            if (owner instanceof Player op) {
                if (!op.canHarmPlayer(p)) {
                    return false;
                }
            } else if (this.castByPlayer && this.level() instanceof ServerLevel sl && !sl.getServer().isPvpAllowed()) {
                return false;
            }
        }
        boolean respectFF = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isProtectAllies();
        if (owner != null && respectFF && DamageSources.isFriendlyFireBetween(owner, target)) {
            return false;
        }
        return true;
    }

    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        super.onHitEntity(entityHitResult);
        if (isImpactStopped()) return;

        Entity rawHit = entityHitResult.getEntity();
        LivingEntity livingTarget = ZoltraakDamage.resolveLivingTarget(rawHit);
        Entity shooter = getOwner();

        if (livingTarget != null && isValidHostileTarget(livingTarget, shooter) && !level().isClientSide) {
            boolean isPurple = getColorTheme() == 1;
            float finalDamage = damage * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageDamageScale();
            net.minecraft.world.damagesource.DamageSource source = buildDamageSource(isPurple, shooter);
            boolean damaged = ZoltraakDamage.applyToHitEntity(rawHit, livingTarget, finalDamage, source, ModCinematicSchools.ORDINARY_MAGIC.get(), true, this.castByPlayer);

            // Only Corrupted Barrage chips away at blocking vanilla shields (15% chance per bolt);
            // avoid stopUsingItem() spam so targets can still heal/eat/drink during a multi-second barrage.
            if (damaged) {
                if (isPurple && livingTarget instanceof Player p && p.isBlocking() && random.nextFloat() < 0.15f) {
                    p.disableShield();
                }

                // Extra human-killing debuff (refresh cleanly without resetting every tick)
                if (isPurple) {
                    MobEffectInstance curWither = livingTarget.getEffect(MobEffects.WITHER);
                    if (curWither == null || curWither.getDuration() < 20) {
                        livingTarget.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                    }
                    MobEffectInstance curSlow = livingTarget.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    if (curSlow == null || curSlow.getDuration() < 12) {
                        livingTarget.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0));
                    }
                }
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        super.onHitBlock(blockHitResult);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (isImpactStopped() || target == null || target instanceof ArmorStand || target instanceof ZoltraakBarrageProjectileEntity) {
            return false;
        }
        LivingEntity resolved = ZoltraakDamage.resolveLivingTarget(target);
        if (!isValidHostileTarget(resolved, getOwner())) {
            return false;
        }
        return super.canHitEntity(target);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putFloat("Damage", this.damage);
        compound.putBoolean("CastByPlayer", this.castByPlayer);
        compound.putInt("ColorTheme", getColorTheme());
        compound.putInt("CircleIndex", getCircleIndex());
        if (this.targetUuid != null) {
            compound.putUUID("TargetUuid", this.targetUuid);
        }
        compound.putFloat("DoneAge", this.entityData.get(DATA_DONE_AGE));
        compound.putBoolean("ImpactStopped", this.entityData.get(DATA_IMPACT_STOPPED));
        if (this.spawnOrigin != null) {
            compound.putDouble("OriginX", this.spawnOrigin.x);
            compound.putDouble("OriginY", this.spawnOrigin.y);
            compound.putDouble("OriginZ", this.spawnOrigin.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.damage = compound.getFloat("Damage");
        this.castByPlayer = compound.getBoolean("CastByPlayer");
        setColorTheme(compound.getInt("ColorTheme"));
        setCircleIndex(compound.getInt("CircleIndex"));
        // Never restore stale runtime Entity IDs across chunk/world reloads; resolve fresh IDs from UUIDs instead
        this.entityData.set(DATA_OWNER_ID, -1);
        this.entityData.set(DATA_TARGET_ID, -1);
        this.targetEntity = null;
        this.targetUuid = compound.hasUUID("TargetUuid") ? compound.getUUID("TargetUuid") : null;
        if (compound.contains("DoneAge")) {
            this.entityData.set(DATA_DONE_AGE, compound.getFloat("DoneAge"));
        }
        if (compound.contains("ImpactStopped")) {
            this.entityData.set(DATA_IMPACT_STOPPED, compound.getBoolean("ImpactStopped"));
        }
        if (compound.contains("OriginX")) {
            setSpawnOrigin(new Vec3(compound.getDouble("OriginX"), compound.getDouble("OriginY"), compound.getDouble("OriginZ")));
        }
    }
}
