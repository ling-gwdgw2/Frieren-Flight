// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.api.event.ZoltraakBeamImpactEvent;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicTags;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

import com.frierenflight.zoltraakcinematic.ZoltraakDamage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class ZoltraakCinematicBeamEntity extends Entity implements IZoltraakVisualEntity {
    private static final EntityDataAccessor<Float> DATA_LENGTH =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLOR_THEME =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DID_IMPACT =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_IMPACT_DIST =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_IMPACT_NORMAL_X =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_IMPACT_NORMAL_Y =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_IMPACT_NORMAL_Z =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_X =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_Y =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_Z =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_HAS_SYNCED_VEC =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_TRANSFORM_LOCKED =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_CHARGE_TICKS =
            SynchedEntityData.defineId(ZoltraakCinematicBeamEntity.class, EntityDataSerializers.INT);

    public static final int LIFETIME = 46; // Minimum 2.3s duration; auto-extends to chargeTicks + 28 when configured > 18t
    public static final int FIRE_TICK = 18; // Default 0.90s charge (0.20s Snap-In + 0.70s Anticipation Hold); configurable 8-30t
    public static final float SINGLE_SMEAR_TICKS = 0.85F; // ~1 anime frame @ 24fps for instant full-length Smear stretch
    public static final float SINGLE_BEAM_SPEED = 140.0F; // Minimum synced blocks/tick for Single/Black instant-snap smear
    public static final int MAX_BEAM_DRILL_BLOCKS = 256;
    public static final int MAX_LARGE_BEAM_DRILL_BLOCKS = 768;

    private LivingEntity owner;
    private UUID ownerUUID;
    private float damage = 14.0f;
    private float maxRange = 128.0f;
    private boolean soundPlayed = false;
    private boolean barrierAbsorbed = false;
    private float barrierAbsorbedAmount = 0.0f;
    private float barrierHitDistance = Float.MAX_VALUE;
    private float resolvedBeamDamage = -1.0f;
    private boolean beamEventCanceled = false;
    private int reflectionDepth = 0;
    private boolean mirrorReflected = false;
    private boolean clientFireShockTriggered = false;
    private boolean clientImpactShockTriggered = false;
    private final Set<Integer> hitEntityIds = new HashSet<>();
    private final Map<BlockPos, Boolean> drillPermissionCache = new HashMap<>();

    private record PreRaycastResult(
            com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity.BeamMirrorHit hitMirror,
            DefenseBarrierEntity hitBarrier,
            float barrierHitDist,
            Vec3 barrierContact,
            float blockHitDist,
            Vec3 blockHitPos,
            Vec3 blockNormal
    ) {}

    public int getReflectionDepth() {
        return this.reflectionDepth;
    }

    public void setReflectionDepth(int depth) {
        this.reflectionDepth = Math.max(0, depth);
    }

    /**
     * Locks origin, direction, and fast snap-fire timing for beams reflected by {@code MirrorRefractionEntity}.
     */
    public void configureReflectedBeam(Vec3 origin, Vec3 dir, int reflectionDepth) {
        Vec3 norm = dir.lengthSqr() > 1.0E-6 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
        this.reflectionDepth = Math.max(1, reflectionDepth);
        this.lockedOrigin = origin;
        this.lockedDirection = norm;
        this.syncedLockedTransform = true;
        this.setPos(origin.x, origin.y, origin.z);
        double horiz = Math.sqrt(norm.x * norm.x + norm.z * norm.z);
        float yaw = (float) (Mth.atan2(norm.z, norm.x) * (180.0d / Math.PI)) - 90.0f;
        float pitch = (float) -(Mth.atan2(norm.y, Math.max(0.001d, horiz)) * (180.0d / Math.PI));
        this.setYRot(Mth.wrapDegrees(yaw));
        this.setXRot(Mth.clamp(pitch, -90.0f, 90.0f));
        this.entityData.set(DATA_CHARGE_TICKS, 2);
        this.entityData.set(DATA_TRANSFORM_LOCKED, true);
        setSyncedBeamTransform(origin, norm);
    }

    public boolean markClientFireShockTriggered() {
        if (!clientFireShockTriggered) {
            clientFireShockTriggered = true;
            return true;
        }
        return false;
    }

    public boolean markClientImpactShockTriggered() {
        if (!clientImpactShockTriggered) {
            clientImpactShockTriggered = true;
            return true;
        }
        return false;
    }

    public ZoltraakCinematicBeamEntity(EntityType<?> entityType, Level level) {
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
        // Pure-energy beam must never spawn vanilla water splash/bubble particles or splash sounds
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    public ZoltraakCinematicBeamEntity(Level level, LivingEntity owner, float damage, float maxRange) {
        this(level, owner, damage, maxRange, 0);
    }

    public ZoltraakCinematicBeamEntity(Level level, LivingEntity owner, float damage, float maxRange, int colorTheme) {
        this(ModCinematicEntities.ZOLTRAAK_BEAM.get(), level);
        this.owner = owner;
        if (owner != null) {
            this.ownerUUID = owner.getUUID();
        }
        this.damage = damage;
        this.maxRange = maxRange;
        this.entityData.set(DATA_LENGTH, maxRange);
        this.entityData.set(DATA_OWNER_ID, owner != null ? owner.getId() : -1);
        this.entityData.set(DATA_COLOR_THEME, colorTheme);
        this.entityData.set(DATA_MODE, 0);
        this.entityData.set(DATA_CHARGE_TICKS, com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBeamChargeTicks());
        if (owner != null) {
            Vec3 initialOrigin = getStaffAnchorPos(owner, 1.0f);
            Vec3 initialDir = getAccurateLookVector(owner, 1.0f);
            setPos(initialOrigin.x, initialOrigin.y, initialOrigin.z);
            setYRot(Mth.wrapDegrees(owner.getYRot()));
            setXRot(Mth.clamp(owner.getXRot(), -90.0f, 90.0f));
            setSyncedBeamTransform(initialOrigin, initialDir);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LENGTH, 128.0f);
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_COLOR_THEME, 0);
        builder.define(DATA_MODE, 0);
        builder.define(DATA_DID_IMPACT, false);
        builder.define(DATA_IMPACT_DIST, 128.0f);
        builder.define(DATA_IMPACT_NORMAL_X, 0.0f);
        builder.define(DATA_IMPACT_NORMAL_Y, 1.0f);
        builder.define(DATA_IMPACT_NORMAL_Z, 0.0f);
        builder.define(DATA_DIR_X, 0.0f);
        builder.define(DATA_DIR_Y, 0.0f);
        builder.define(DATA_DIR_Z, 1.0f);
        builder.define(DATA_ORIGIN_X, 0.0f);
        builder.define(DATA_ORIGIN_Y, 0.0f);
        builder.define(DATA_ORIGIN_Z, 0.0f);
        builder.define(DATA_HAS_SYNCED_VEC, false);
        builder.define(DATA_TRANSFORM_LOCKED, false);
        builder.define(DATA_CHARGE_TICKS, FIRE_TICK);
    }

    private void setSyncedBeamTransform(Vec3 origin, Vec3 dir) {
        Vec3 norm = dir.lengthSqr() > 1.0E-6 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
        if (hasSyncedVec()) {
            double ox = origin.x - this.entityData.get(DATA_ORIGIN_X);
            double oy = origin.y - this.entityData.get(DATA_ORIGIN_Y);
            double oz = origin.z - this.entityData.get(DATA_ORIGIN_Z);
            double dx = norm.x - this.entityData.get(DATA_DIR_X);
            double dy = norm.y - this.entityData.get(DATA_DIR_Y);
            double dz = norm.z - this.entityData.get(DATA_DIR_Z);
            if ((ox * ox + oy * oy + oz * oz) < 1.0E-6 && (dx * dx + dy * dy + dz * dz) < 1.0E-6) {
                return;
            }
        }
        this.entityData.set(DATA_ORIGIN_X, (float) origin.x);
        this.entityData.set(DATA_ORIGIN_Y, (float) origin.y);
        this.entityData.set(DATA_ORIGIN_Z, (float) origin.z);
        this.entityData.set(DATA_DIR_X, (float) norm.x);
        this.entityData.set(DATA_DIR_Y, (float) norm.y);
        this.entityData.set(DATA_DIR_Z, (float) norm.z);
        this.entityData.set(DATA_HAS_SYNCED_VEC, true);
    }

    private boolean hasSyncedVec() {
        return this.entityData.get(DATA_HAS_SYNCED_VEC);
    }

    private boolean isTransformLocked() {
        return this.entityData.get(DATA_TRANSFORM_LOCKED);
    }

    private Vec3 getSyncedOrigin() {
        if (hasSyncedVec()) {
            return new Vec3(
                    this.entityData.get(DATA_ORIGIN_X),
                    this.entityData.get(DATA_ORIGIN_Y),
                    this.entityData.get(DATA_ORIGIN_Z)
            );
        }
        return position();
    }

    private Vec3 getSyncedDirection() {
        if (hasSyncedVec()) {
            Vec3 d = new Vec3(
                    this.entityData.get(DATA_DIR_X),
                    this.entityData.get(DATA_DIR_Y),
                    this.entityData.get(DATA_DIR_Z)
            );
            if (d.lengthSqr() > 1.0E-6) {
                return d.normalize();
            }
        }
        return Vec3.directionFromRotation(getXRot(), Mth.wrapDegrees(getYRot())).normalize();
    }

    public float getImpactDist() {
        return this.entityData.get(DATA_IMPACT_DIST);
    }

    public Vec3 getImpactNormal() {
        return new Vec3(
            this.entityData.get(DATA_IMPACT_NORMAL_X),
            this.entityData.get(DATA_IMPACT_NORMAL_Y),
            this.entityData.get(DATA_IMPACT_NORMAL_Z)
        );
    }

    public int getColorTheme() {
        return this.entityData.get(DATA_COLOR_THEME);
    }

    public void setColorTheme(int theme) {
        this.entityData.set(DATA_COLOR_THEME, theme);
    }

    @Override
    public ZoltraakMode mode() {
        return ZoltraakMode.from(this.entityData.get(DATA_MODE));
    }

    public void setMode(ZoltraakMode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        int charge = mode == ZoltraakMode.SINGLE
                ? com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBeamChargeTicks()
                : mode.charge;
        this.entityData.set(DATA_CHARGE_TICKS, charge);
    }

    @Override
    public int chargeTicks() {
        if (mode() == ZoltraakMode.SINGLE) {
            return Mth.clamp(this.entityData.get(DATA_CHARGE_TICKS), 8, 30);
        }
        return mode().charge;
    }

    @Override
    public boolean black() {
        return getColorTheme() == 1;
    }

    @Override
    public float rawAge(float partial) {
        return (float) this.tickCount + partial;
    }

    public static int maxLifetimeForMode(ZoltraakMode mode) {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.beamMaxLifetimeForMode(mode);
    }

    public static int maxLifetimeForMode(ZoltraakMode mode, int chargeTicks) {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.beamMaxLifetimeForMode(mode, chargeTicks);
    }

    public static float computeVisualAge(ZoltraakMode mode, float rawAge) {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.computeBeamVisualAge(mode, rawAge);
    }

    @Override
    public float age(float partial) {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.computeBeamVisualAge(mode(), rawAge(partial), chargeTicks());
    }

    private void ensureOwnerResolved() {
        if (owner == null && level().isClientSide) {
            int ownerId = this.entityData.get(DATA_OWNER_ID);
            if (ownerId != -1 && level().getEntity(ownerId) instanceof LivingEntity living) {
                this.owner = living;
            }
        }
    }

    private Vec3 lockedOrigin = null;
    private Vec3 lockedDirection = null;
    private boolean syncedLockedTransform = false;
    private boolean clientLockedFromServer = false;

    private void syncClientLockedTransform() {
        if (level().isClientSide && !clientLockedFromServer && isTransformLocked() && hasSyncedVec()) {
            lockedOrigin = getSyncedOrigin();
            lockedDirection = getSyncedDirection();
            clientLockedFromServer = true;
        }
    }

    @Override
    public Vec3 visualOrigin(float partial) {
        ensureOwnerResolved();
        if (!fired()) {
            if (owner != null && owner.isAlive()) {
                return getStaffAnchorPos(owner, partial);
            }
            return hasSyncedVec() ? getSyncedOrigin() : getPosition(partial);
        }
        syncClientLockedTransform();
        if (lockedOrigin == null) {
            if (hasSyncedVec()) {
                lockedOrigin = getSyncedOrigin();
            } else if (owner != null && owner.isAlive()) {
                lockedOrigin = getStaffAnchorPos(owner, 1.0f);
            } else {
                lockedOrigin = getPosition(1.0f);
            }
        }
        return lockedOrigin;
    }

    @Override
    public Vec3 visualDirection(float partial) {
        ensureOwnerResolved();
        if (!fired()) {
            if (owner != null && owner.isAlive()) {
                return getAccurateLookVector(owner, partial);
            }
            return getSyncedDirection();
        }
        syncClientLockedTransform();
        if (lockedDirection == null) {
            if (hasSyncedVec()) {
                lockedDirection = getSyncedDirection();
            } else if (owner != null && owner.isAlive()) {
                lockedDirection = getAccurateLookVector(owner, 1.0f);
            } else {
                lockedDirection = getSyncedDirection();
            }
        }
        return lockedDirection;
    }

    @Override
    public int casterId() {
        return owner != null ? owner.getId() : this.entityData.get(DATA_OWNER_ID);
    }

    @Override
    public double length() {
        return (double) getBeamLength();
    }

    @Override
    public float scale() {
        return mode().scale;
    }

    @Override
    public boolean fired() {
        return (float) this.tickCount >= (float) chargeTicks();
    }

    @Override
    public boolean impact() {
        return this.entityData.get(DATA_DID_IMPACT);
    }

    private double singleSmearSpeed() {
        return Math.max((double) SINGLE_BEAM_SPEED, length() / (double) SINGLE_SMEAR_TICKS);
    }

    @Override
    public float impactAge() {
        float dist = impact() ? getImpactDist() : (float) length();
        return mode() == ZoltraakMode.LARGE ? largeImpactTime() : 14.0F + (float) (dist / singleSmearSpeed());
    }

    private double largeBeamSpeed() {
        return com.frierenflight.zoltraakcinematic.logic.SpellMath.computeGreatZoltraakBeamSpeed(length());
    }

    @Override
    public float largeImpactTime() {
        float dist = impact() ? getImpactDist() : (float) length();
        return 20.0F + (float) (dist / largeBeamSpeed());
    }

    @Override
    public Vec3 end() {
        if (impact()) {
            return visualOrigin(1.0f).add(visualDirection(1.0f).scale((double) getImpactDist()));
        }
        return visualOrigin(1.0f).add(visualDirection(1.0f).scale(length()));
    }

    @Override
    public Vec3 normal() {
        if (impact()) {
            Vec3 n = getImpactNormal();
            if (n.lengthSqr() > 0.001) {
                return n.normalize();
            }
        }
        return visualDirection(1.0f).scale(-1.0);
    }

    @Override
    public double beamFront(float partial) {
        return Math.min(length(), Math.max(0.0, mode() == ZoltraakMode.LARGE ? (rawAge(partial) - 20.0F) * largeBeamSpeed() : (age(partial) - 14.0F) * singleSmearSpeed()));
    }

    @Override
    public float guidedFade(float partial) {
        return 1.0f;
    }

    @Override
    public List<Vec3> guidedPath(float partial) {
        return Collections.emptyList();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    public float getBeamLength() {
        return this.entityData.get(DATA_LENGTH);
    }

    public LivingEntity getOwner() {
        return this.owner;
    }

    public static Vec3 getAccurateLookVector(LivingEntity caster, float partial) {
        float xRot = partial >= 1.0f ? caster.getXRot() : Mth.rotLerp(partial, caster.xRotO, caster.getXRot());
        float yRot = partial >= 1.0f ? caster.getYRot() : Mth.rotLerp(partial, caster.yRotO, caster.getYRot());
        return Vec3.directionFromRotation(Mth.clamp(xRot, -90.0f, 90.0f), Mth.wrapDegrees(yRot)).normalize();
    }

    public static Vec3 getStaffAnchorPos(LivingEntity caster, float partial) {
        Vec3 eyePos = caster.getEyePosition(partial);
        Vec3 look = getAccurateLookVector(caster, partial);
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 right = look.cross(up);
        if (right.lengthSqr() < 0.001) {
            right = new Vec3(1, 0, 0);
        } else {
            right = right.normalize();
        }
        Vec3 desiredAnchor = eyePos.add(right.scale(0.32)).add(0, -0.22, 0).add(look.scale(1.25));
        if (caster.level() != null) {
            BlockHitResult hit = caster.level().clip(new ClipContext(
                    eyePos, desiredAnchor,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                return eyePos.lerp(hit.getLocation(), 0.70);
            }
        }
        return desiredAnchor;
    }

    public static Vec3 getStaffAnchorPos(LivingEntity caster) {
        return getStaffAnchorPos(caster, 1.0f);
    }

    @Override
    public void tick() {
        super.tick();

        int maxLifetime = maxLifetimeForMode(mode(), chargeTicks());
        if (tickCount >= maxLifetime) {
            discard();
            return;
        }

        if (owner == null && level().isClientSide) {
            int ownerId = this.entityData.get(DATA_OWNER_ID);
            if (ownerId != -1 && level().getEntity(ownerId) instanceof LivingEntity living) {
                this.owner = living;
            }
        }

        if (owner != null && owner.isAlive() && !fired()) {
            Vec3 staffPos = getStaffAnchorPos(owner, 1.0f);
            Vec3 aimDir = getAccurateLookVector(owner, 1.0f);
            setPos(staffPos.x, staffPos.y, staffPos.z);
            setYRot(Mth.wrapDegrees(owner.getYRot()));
            setXRot(Mth.clamp(owner.getXRot(), -90.0f, 90.0f));
            if (!level().isClientSide) {
                setSyncedBeamTransform(staffPos, aimDir);
            }
        } else if (fired()) {
            syncClientLockedTransform();
            if (lockedDirection == null) {
                if (!level().isClientSide && owner != null && owner.isAlive()) {
                    lockedDirection = getAccurateLookVector(owner, 1.0f);
                } else if (hasSyncedVec()) {
                    lockedDirection = getSyncedDirection();
                } else if (owner != null && owner.isAlive()) {
                    lockedDirection = getAccurateLookVector(owner, 1.0f);
                } else {
                    lockedDirection = getSyncedDirection();
                }
            }
            if (lockedOrigin == null) {
                if (!level().isClientSide && owner != null && owner.isAlive()) {
                    lockedOrigin = getStaffAnchorPos(owner, 1.0f);
                } else if (hasSyncedVec()) {
                    lockedOrigin = getSyncedOrigin();
                } else if (owner != null && owner.isAlive()) {
                    lockedOrigin = getStaffAnchorPos(owner, 1.0f);
                } else {
                    lockedOrigin = getPosition(1.0f);
                }
            }
            if (!level().isClientSide && !syncedLockedTransform && lockedOrigin != null && lockedDirection != null) {
                setSyncedBeamTransform(lockedOrigin, lockedDirection);
                this.entityData.set(DATA_TRANSFORM_LOCKED, true);
                syncedLockedTransform = true;
            }
        }

        Vec3 start = lockedOrigin != null ? lockedOrigin : (hasSyncedVec() ? getSyncedOrigin() : position());
        Vec3 look = lockedDirection != null ? lockedDirection : getSyncedDirection();

        float currentLength = getBeamLength();
        Vec3 end = start.add(look.scale(currentLength));

        int fireTick = chargeTicks();
        if (level().isClientSide) {
            if (tickCount == 1 && com.frierenflight.zoltraakcinematic.platform.Services.PLATFORM.isClient()) {
                if (mode() == ZoltraakMode.LARGE) {
                    ClientHandler.triggerGreatCutscene(this);
                } else if (mode() == ZoltraakMode.SINGLE) {
                    ClientHandler.triggerSingleOverShoulder(this);
                }
            }

            if (tickCount >= fireTick && tickCount <= fireTick + mode().pulse) {
                float len = getBeamLength();

                // Ground physical debris tracer
                for (float d = 2.5f; d < len; d += 1.8f) {
                    Vec3 bpWorld = start.add(look.scale(d));
                    for (double dy = 0.2; dy >= -2.4; dy -= 0.6) {
                        BlockPos checkBp = BlockPos.containing(bpWorld.x, bpWorld.y + dy, bpWorld.z);
                        BlockState bs = level().getBlockState(checkBp);
                        if (!bs.isAir() && bs.isSolidRender(level(), checkBp)) {
                            double groundY = checkBp.getY() + 1.0;
                            double beamHeightAboveGround = bpWorld.y - groundY;

                            if (beamHeightAboveGround >= -0.5 && beamHeightAboveGround <= 2.2) {
                                if (random.nextFloat() < 0.45f) {
                                    level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, bs),
                                            bpWorld.x + (random.nextDouble() - 0.5) * 0.65,
                                            groundY + 0.1,
                                            bpWorld.z + (random.nextDouble() - 0.5) * 0.65,
                                            (random.nextDouble() - 0.5) * 0.32,
                                            0.22 + random.nextDouble() * 0.30,
                                            (random.nextDouble() - 0.5) * 0.32);
                                }
                                if (random.nextFloat() < 0.35f) {
                                    level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                                            bpWorld.x + (random.nextDouble() - 0.5) * 0.4,
                                            groundY + 0.15,
                                            bpWorld.z + (random.nextDouble() - 0.5) * 0.4,
                                            (random.nextDouble() - 0.5) * 0.08,
                                            0.06 + random.nextDouble() * 0.08,
                                            (random.nextDouble() - 0.5) * 0.08);
                                }
                                if (random.nextFloat() < 0.25f) {
                                    level().addParticle(black() ? ParticleTypes.PORTAL : ParticleTypes.ELECTRIC_SPARK,
                                            bpWorld.x, groundY + 0.1, bpWorld.z,
                                            (random.nextDouble() - 0.5) * 0.2, 0.15, (random.nextDouble() - 0.5) * 0.2);
                                }
                            }
                            break;
                        }
                    }
                }
            }
            return;
        }

        if (tickCount >= fireTick && tickCount <= fireTick + mode().pulse) {
            if (!soundPlayed) {
                soundPlayed = true;

                // Stage A: Read-only pre-raycast (probes barriers & solid blocks WITHOUT mutating HP or drilling)
                PreRaycastResult pre = preRaycast(start, look, maxRange);
                boolean barrierFirst = pre.hitBarrier() != null && pre.barrierHitDist() <= pre.blockHitDist();
                boolean blockFirst = !barrierFirst && pre.blockHitPos() != null && pre.blockHitDist() < maxRange;
                boolean preliminaryImpact = barrierFirst || blockFirst;
                Vec3 preliminaryImpactPos = barrierFirst
                        ? pre.barrierContact()
                        : (blockFirst ? pre.blockHitPos() : start.add(look.scale(maxRange)));

                boolean isLarge = mode() == ZoltraakMode.LARGE;
                float initialDamage = effectiveBeamDamage();
                double initialSplashRadius = isLarge
                        ? ZoltraakCinematicConfig.getGreatBeamSplashRadius()
                        : ZoltraakCinematicConfig.getBeamSplashRadius();
                boolean mobGriefing = (level() instanceof ServerLevel slCheck)
                        && slCheck.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
                boolean initialAllowBreak = ZoltraakCinematicConfig.isBeamBreakBlocks() && mobGriefing;

                double resolvedSplashRadius = initialSplashRadius;
                boolean resolvedAllowBreak = initialAllowBreak;

                // Stage B: Fire ZoltraakBeamImpactEvent on ServerLevel (even for mid-air shots where didImpact == false)
                if (level() instanceof ServerLevel serverLevel) {
                    ZoltraakBeamImpactEvent impactEvent = new ZoltraakBeamImpactEvent(
                            serverLevel, this, this.owner, preliminaryImpactPos,
                            preliminaryImpact, barrierFirst, black(), isLarge,
                            initialDamage, initialSplashRadius, initialAllowBreak
                    );
                    NeoForge.EVENT_BUS.post(impactEvent);
                    if (impactEvent.isCanceled()) {
                        this.beamEventCanceled = true;
                        this.resolvedBeamDamage = 0.0f;
                        float stoppedLen = barrierFirst ? pre.barrierHitDist() : (blockFirst ? pre.blockHitDist() : maxRange);
                        this.entityData.set(DATA_DID_IMPACT, false);
                        this.entityData.set(DATA_IMPACT_DIST, stoppedLen);
                        this.entityData.set(DATA_LENGTH, stoppedLen);
                        this.drillPermissionCache.clear();
                        return;
                    }
                    this.resolvedBeamDamage = impactEvent.getDamage();
                    resolvedSplashRadius = impactEvent.getSplashRadius();
                    resolvedAllowBreak = impactEvent.isAllowBlockBreaking();
                } else {
                    this.resolvedBeamDamage = initialDamage;
                }

                // Stage C: Finalize barrier absorption & piercing penetration distance using event-resolved values
                float actualLength = finalizeBeamTrajectory(start, look, maxRange, pre, this.resolvedBeamDamage, resolvedAllowBreak);
                this.entityData.set(DATA_LENGTH, actualLength);
                currentLength = actualLength;
                end = start.add(look.scale(currentLength));

                // Pure custom Zoltraak beam discharge audio (zero vanilla lightning/sonic overlays)
                level().playSound(null, getX(), getY(), getZ(),
                        (isLarge ? ModCinematicSounds.ZOLTRAAK_GREAT_FIRE.get() : ModCinematicSounds.ZOLTRAAK_FIRE.get()),
                        SoundSource.PLAYERS, isLarge ? 2.8f : 2.2f,
                        isLarge ? (black() ? 0.9f : 1.0f) : (black() ? 0.78f : 1.0f));

                boolean didImpact = this.entityData.get(DATA_DID_IMPACT);
                float impactDist = this.entityData.get(DATA_IMPACT_DIST);
                Vec3 impactPos = start.add(look.scale(impactDist));

                // Target impact explosion sound ONLY if an obstacle was hit
                if (didImpact) {
                    level().playSound(null, impactPos.x, impactPos.y, impactPos.z,
                            ModCinematicSounds.ZOLTRAAK_IMPACT.get(),
                            SoundSource.PLAYERS, isLarge ? 2.8f : 2.1f,
                            (black() ? 0.78f : 1.0f) * (isLarge ? 0.82f : 1.0f));
                }

                if (owner != null) {
                    Vec3 recoil = look.scale(mode() == ZoltraakMode.LARGE ? -0.32 : -0.16);
                    owner.push(recoil.x, 0.04, recoil.z);
                    owner.hurtMarked = true;
                }

                if (level() instanceof ServerLevel serverLevel) {
                    // Run direct piercing core beam damage FIRST so entities directly in the beam path
                    // receive 100% core beam damage rather than reduced radial splash falloff.
                    applyPiercingBeamDamage(serverLevel, start, look);

                    if (didImpact && !this.mirrorReflected) {
                        // Guard resolvedSplashRadius > 0.01 to prevent 0.0 / 0.0 = NaN damage when splash is disabled
                        if (resolvedSplashRadius > 0.01d && this.resolvedBeamDamage > 0.001f) {
                            double blastRadius = resolvedSplashRadius;
                            AABB blastBox = new AABB(impactPos.x - blastRadius, impactPos.y - blastRadius, impactPos.z - blastRadius,
                                    impactPos.x + blastRadius, impactPos.y + blastRadius, impactPos.z + blastRadius);
                            List<Entity> rawBlastEntities = serverLevel.getEntities(this, blastBox, Entity::isAlive);

                            float directBeamDamage = this.resolvedBeamDamage;
                            net.minecraft.world.damagesource.DamageSource spellSource = getSpellDamageSource();
                            java.util.Map<Integer, Entity> blastHits = new java.util.LinkedHashMap<>();
                            java.util.Map<Integer, Double> blastDists = new java.util.HashMap<>();

                            for (Entity rawEntity : rawBlastEntities) {
                                LivingEntity target = ZoltraakDamage.resolveLivingTarget(rawEntity);
                                if (!isValidTarget(target) || hitEntityIds.contains(target.getId())) {
                                    continue;
                                }
                                if (barrierAbsorbed) {
                                    List<DefenseBarrierEntity> prot = serverLevel.getEntitiesOfClass(
                                            DefenseBarrierEntity.class, target.getBoundingBox().inflate(3.5),
                                            b -> b.active() && b.friendly(target));
                                    if (!prot.isEmpty()) {
                                        continue;
                                    }
                                }

                                double dist = Math.sqrt(rawEntity.getBoundingBox().distanceToSqr(impactPos));
                                if (dist <= blastRadius) {
                                    int id = target.getId();
                                    Entity prev = blastHits.get(id);
                                    if (prev == null || ZoltraakDamage.isPreferredPart(rawEntity, prev)
                                            || (!ZoltraakDamage.isPreferredPart(prev, rawEntity) && dist < blastDists.get(id))) {
                                        blastHits.put(id, rawEntity);
                                        blastDists.put(id, dist);
                                    }
                                }
                            }

                            for (java.util.Map.Entry<Integer, Entity> entry : blastHits.entrySet()) {
                                Entity rawEntity = entry.getValue();
                                LivingEntity target = ZoltraakDamage.resolveLivingTarget(rawEntity);
                                if (target == null || !hitEntityIds.add(target.getId())) {
                                    continue;
                                }
                                double dist = blastDists.get(entry.getKey());
                                float factor = (float) (1.0 - (dist / blastRadius));
                                float effectiveBaseDamage = Math.max(0.0f, directBeamDamage - barrierAbsorbedAmount);
                                if (effectiveBaseDamage <= 0.001f) {
                                    continue;
                                }
                                float blastDmg = effectiveBaseDamage * factor;
                                if (blastDmg <= 0.01f) {
                                    continue;
                                }

                                applyBeamDamage(rawEntity, target, blastDmg, spellSource);
                            }
                        }

                        // Impact explosion particles at the real obstacle contact point
                        if (mode() == ZoltraakMode.LARGE) {
                            if (black()) {
                                serverLevel.sendParticles(ParticleTypes.WITCH, impactPos.x, impactPos.y, impactPos.z, 28, 1.2, 1.2, 1.2, 0.35);
                                serverLevel.sendParticles(ParticleTypes.SMOKE, impactPos.x, impactPos.y, impactPos.z, 20, 0.8, 0.8, 0.8, 0.08);
                                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, impactPos.x, impactPos.y, impactPos.z, 10, 0.6, 0.6, 0.6, 0.05);
                            } else {
                                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, impactPos.x, impactPos.y, impactPos.z, 36, 1.2, 1.2, 1.2, 0.45);
                                serverLevel.sendParticles(ParticleTypes.POOF, impactPos.x, impactPos.y, impactPos.z, 16, 0.8, 0.8, 0.8, 0.12);
                                serverLevel.sendParticles(ParticleTypes.FLASH, impactPos.x, impactPos.y, impactPos.z, 1, 0.0, 0.0, 0.0, 0.0);
                            }
                        } else {
                            // Keep custom 3D pyroclast smoke clean of chunky vanilla POOF/SMOKE sprites; keep only crisp sparks
                            if (black()) {
                                serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, impactPos.x, impactPos.y, impactPos.z, 18, 0.9, 0.9, 0.9, 0.45);
                            } else {
                                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, impactPos.x, impactPos.y, impactPos.z, 22, 0.9, 0.9, 0.9, 0.45);
                            }
                        }
                    }

                    // Carve limited penetration pocket (2-4 solid blocks by default) strictly where beam struck solid blocks
                    boolean hitBlockSurface = this.entityData.get(DATA_DID_IMPACT);
                    if (!barrierAbsorbed && hitBlockSurface && resolvedAllowBreak) {
                        float firstImpact = this.entityData.get(DATA_IMPACT_DIST);
                        double drillR = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBeamBreakRadius()
                                * (mode() == ZoltraakMode.LARGE ? 1.85 : 1.0);
                        int rInt = (int) Math.ceil(drillR);

                        // Read-only pass: collect centerline sample distances inside solid breakable blocks so flying over open plains never carves floor trenches
                        List<Float> solidSamples = new ArrayList<>();
                        float scanStart = Math.max(0.5f, firstImpact);
                        for (float d = scanStart; d <= currentLength; d += 0.5f) {
                            Vec3 rayPoint = start.add(look.scale(d));
                            BlockPos centerBp = BlockPos.containing(rayPoint);
                            if (!serverLevel.isLoaded(centerBp)) break;
                            BlockState centerState = serverLevel.getBlockState(centerBp);
                            if (!centerState.isAir() && centerState.blocksMotion() && !isBeamUnbreakable(serverLevel, centerBp, centerState)) {
                                solidSamples.add(d);
                            }
                        }
                        if (solidSamples.isEmpty() && firstImpact >= 0.5f && firstImpact <= currentLength) {
                            solidSamples.add(firstImpact);
                        }

                        Set<BlockPos> drilledPositions = new HashSet<>();
                        int maxDrillBlocks = (mode() == ZoltraakMode.LARGE) ? MAX_LARGE_BEAM_DRILL_BLOCKS : MAX_BEAM_DRILL_BLOCKS;
                        int brokenCount = 0;
                        drillLoop:
                        for (float solidD : solidSamples) {
                            Vec3 rayPoint = start.add(look.scale(solidD));
                            BlockPos centerBp = BlockPos.containing(rayPoint);

                            for (int dx = -rInt; dx <= rInt; dx++) {
                                for (int dy = -rInt; dy <= rInt; dy++) {
                                    for (int dz = -rInt; dz <= rInt; dz++) {
                                        if (brokenCount >= maxDrillBlocks) {
                                            break drillLoop;
                                        }
                                        Vec3 checkV = new Vec3(centerBp.getX() + dx + 0.5, centerBp.getY() + dy + 0.5, centerBp.getZ() + dz + 0.5);
                                        Vec3 diff = checkV.subtract(start);
                                        double proj = diff.dot(look);
                                        if (proj >= firstImpact - 0.25 && proj <= currentLength && Math.abs(proj - solidD) <= 0.55) {
                                            Vec3 closestOnRay = start.add(look.scale(proj));
                                            if (checkV.distanceToSqr(closestOnRay) <= drillR * drillR) {
                                                BlockPos bp = centerBp.offset(dx, dy, dz);
                                                if (drilledPositions.add(bp) && serverLevel.isLoaded(bp)) {
                                                    BlockState state = serverLevel.getBlockState(bp);
                                                    if (!state.isAir() && !isBeamUnbreakable(serverLevel, bp, state)
                                                            && canDrillBlock(serverLevel, bp, state)) {
                                                        if (random.nextFloat() < 0.20f) {
                                                            serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                                                                    bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.15);
                                                        }
                                                        serverLevel.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                                                        brokenCount++;
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    this.drillPermissionCache.clear();
                }
            } else if (!this.beamEventCanceled && level() instanceof ServerLevel serverLevel) {
                // Piercing beam active raycast damage on subsequent pulse ticks (uses event-resolved damage)
                applyPiercingBeamDamage(serverLevel, start, look);
            }
        }
    }

    private void applyPiercingBeamDamage(ServerLevel serverLevel, Vec3 start, Vec3 look) {
        if (this.beamEventCanceled) {
            return;
        }
        float fullBeamDamage = (this.resolvedBeamDamage >= 0.0f) ? this.resolvedBeamDamage : effectiveBeamDamage();
        if (fullBeamDamage <= 0.001f) {
            return;
        }
        float postBarrierDamage = Math.max(0.0f, fullBeamDamage - barrierAbsorbedAmount);
        Vec3 pEnd = start.add(look.scale(getBeamLength()));
        AABB beamBox = new AABB(start, pEnd).inflate(mode() == ZoltraakMode.LARGE ? 5.25 : 2.25);
        List<Entity> rawBeamEntities = serverLevel.getEntities(this, beamBox, Entity::isAlive);

        net.minecraft.world.damagesource.DamageSource spellSource = getSpellDamageSource();
        java.util.Map<Integer, Entity> beamHits = new java.util.LinkedHashMap<>();
        java.util.Map<Integer, Double> beamProjs = new java.util.HashMap<>();

        for (Entity rawEntity : rawBeamEntities) {
            LivingEntity target = ZoltraakDamage.resolveLivingTarget(rawEntity);
            if (!isValidTarget(target) || hitEntityIds.contains(target.getId())) {
                continue;
            }

            Vec3 toTarget = rawEntity.getBoundingBox().getCenter().subtract(start);
            double proj = toTarget.dot(look);
            if (proj >= 0 && proj <= getBeamLength()) {
                Vec3 closest = start.add(look.scale(proj));
                if (rawEntity.getBoundingBox().distanceToSqr(closest) <= (mode() == ZoltraakMode.LARGE ? 20.25 : 4.05)) {
                    int id = target.getId();
                    Entity prev = beamHits.get(id);
                    if (prev == null || ZoltraakDamage.isPreferredPart(rawEntity, prev)
                            || (!ZoltraakDamage.isPreferredPart(prev, rawEntity) && proj < beamProjs.get(id))) {
                        beamHits.put(id, rawEntity);
                        beamProjs.put(id, proj);
                    }
                }
            }
        }

        for (java.util.Map.Entry<Integer, Entity> entry : beamHits.entrySet()) {
            Entity rawEntity = entry.getValue();
            LivingEntity target = ZoltraakDamage.resolveLivingTarget(rawEntity);
            if (target == null) {
                continue;
            }
            double proj = beamProjs.get(entry.getKey());
            boolean behindBarrier = (barrierHitDistance < Float.MAX_VALUE) && (proj >= barrierHitDistance - 0.15);
            float targetDamage = behindBarrier ? postBarrierDamage : fullBeamDamage;
            if (targetDamage <= 0.001f) {
                continue;
            }
            hitEntityIds.add(target.getId());

            applyBeamDamage(rawEntity, target, targetDamage, spellSource);
        }
    }

    private float effectiveBeamDamage() {
        boolean isQualBoss = owner instanceof com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
        float largeMult = (mode() == ZoltraakMode.LARGE) ? (isQualBoss ? 1.35f : 2.0f) : 1.0f;
        float bossMult = isQualBoss
                ? (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getQualDamageScale()
                : 1.0f;
        return this.damage * largeMult * bossMult * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBeamDamageScale();
    }

    private boolean isValidTarget(LivingEntity target) {
        if (target == null || target == owner || !target.isAlive() || target.isSpectator()) {
            return false;
        }
        if (target instanceof net.minecraft.world.entity.decoration.ArmorStand
                || target.getType().is(ModCinematicTags.EntityTypes.SPELL_TARGET_BLACKLIST)) {
            return false;
        }
        if (target instanceof Player p && (p.isCreative() || (owner instanceof Player op && !op.canHarmPlayer(p)))) {
            return false;
        }
        boolean respectFF = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isProtectAllies();
        return owner == null || !respectFF || !DamageSources.isFriendlyFireBetween(owner, target);
    }

    private boolean applyBeamDamage(Entity rawEntity, LivingEntity target, float amount, net.minecraft.world.damagesource.DamageSource spellSource) {
        boolean damaged = ZoltraakDamage.applyToHitEntity(rawEntity, target, amount, spellSource, ModCinematicSchools.ORDINARY_MAGIC.get(), true);
        if (!damaged) {
            return false;
        }
        if (black()) {
            int witherTicks = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBlackWitherTicks();
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, witherTicks, 1));
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        }
        if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isBreakShieldOnHit() && target.isBlocking() && target instanceof Player p) {
            p.disableShield();
        }
        return true;
    }

    private boolean canDrillBlock(ServerLevel serverLevel, BlockPos pos, BlockState state) {
        BlockPos imm = pos.immutable();
        Boolean cached = this.drillPermissionCache.get(imm);
        if (cached != null) {
            return cached;
        }
        boolean allowed = Services.PLATFORM.canSpellBreakBlock(serverLevel, imm, state, this.owner);
        this.drillPermissionCache.put(imm, allowed);
        return allowed;
    }

    private static boolean isBeamUnbreakable(Level level, BlockPos pos, BlockState state) {
        if (state.is(ModCinematicTags.Blocks.BEAM_UNBREAKABLE)) {
            return true;
        }
        if (!state.getFluidState().isEmpty() || state.hasBlockEntity() || state.getBlock().getExplosionResistance() >= 900.0f) {
            return true;
        }
        float speed = state.getDestroySpeed(level, pos);
        return speed < 0.0f || speed >= 50.0f;
    }

    private net.minecraft.world.damagesource.DamageSource getSpellDamageSource() {
        if (owner != null) {
            return black()
                    ? ModCinematicSpells.CORRUPTED_ZOLTRAAK.get().getDamageSource(this, owner)
                    : ModCinematicSpells.ZOLTRAAK.get().getDamageSource(this, owner);
        }
        return damageSources().magic();
    }

    private PreRaycastResult preRaycast(Vec3 start, Vec3 look, float maxDist) {
        Vec3 end = start.add(look.scale(maxDist));

        // 0. Probe hostile MirrorRefractionEntity panes read-only (O(1) skip when none active or bounce cap reached)
        com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity.BeamMirrorHit hitMirror =
                com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity.findBlockingMirror(
                        level(), start, look, maxDist, this.owner, this.reflectionDepth
                );

        // 1. Probe Defense Barriers read-only (O(1) skip when no barriers are active or blockMagic is disabled)
        float barrierHitDist = Float.MAX_VALUE;
        DefenseBarrierEntity hitBarrier = null;
        Vec3 barrierContact = null;

        if (ZoltraakCinematicConfig.isBarrierBlockMagic()
                && DefenseBarrierEntity.hasActiveBarriers(level())) {
            List<DefenseBarrierEntity> barriers = level().getEntitiesOfClass(
                    DefenseBarrierEntity.class,
                    new AABB(start, end).inflate(DefenseBarrierEntity.DOME_RADIUS + 1.5),
                    b -> b.active() && !b.friendly(owner)
            );

            for (DefenseBarrierEntity barrier : barriers) {
                Optional<Vec3> hit = barrier.intersection(start, end);
                if (hit.isPresent()) {
                    float dist = (float) hit.get().distanceTo(start);
                    if (dist < barrierHitDist) {
                        barrierHitDist = dist;
                        hitBarrier = barrier;
                        barrierContact = hit.get();
                    }
                }
            }
        }

        // 2. Probe Solid Blocks read-only using Minecraft native voxel raycaster
        ClipContext clipContext = new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this);
        BlockHitResult blockHit = level().clip(clipContext);

        float blockHitDist = Float.MAX_VALUE;
        Vec3 blockHitPos = null;
        Vec3 blockNormal = null;
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            blockHitPos = blockHit.getLocation();
            blockHitDist = (float) start.distanceTo(blockHitPos);
            Direction dir = blockHit.getDirection();
            blockNormal = new Vec3(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        }

        return new PreRaycastResult(hitMirror, hitBarrier, barrierHitDist, barrierContact, blockHitDist, blockHitPos, blockNormal);
    }

    private float finalizeBeamTrajectory(Vec3 start, Vec3 look, float maxDist, PreRaycastResult pre,
                                         float beamDamage, boolean allowBlockBreaking) {
        com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity.BeamMirrorHit hitMirror = pre.hitMirror();
        DefenseBarrierEntity hitBarrier = pre.hitBarrier();
        float barrierHitDist = pre.barrierHitDist();
        Vec3 barrierContact = pre.barrierContact();
        float blockHitDist = pre.blockHitDist();
        Vec3 blockHitPos = pre.blockHitPos();
        Vec3 blockNormal = pre.blockNormal();

        // 0. Check Mirror Refraction reflection if the mirror stands closer than any barrier or solid block
        if (hitMirror != null
                && hitMirror.distance() <= barrierHitDist
                && hitMirror.distance() <= blockHitDist
                && level() instanceof ServerLevel sl) {
            if (hitMirror.mirror().reflectBeam(sl, this, this.owner, hitMirror.contactPoint(), beamDamage)) {
                this.mirrorReflected = true;
                this.barrierAbsorbed = true;
                this.barrierHitDistance = hitMirror.distance();
                this.barrierAbsorbedAmount = beamDamage;
                Vec3 mNorm = hitMirror.mirror().getNormal();
                this.entityData.set(DATA_DID_IMPACT, true);
                this.entityData.set(DATA_IMPACT_DIST, hitMirror.distance());
                this.entityData.set(DATA_IMPACT_NORMAL_X, (float) mNorm.x);
                this.entityData.set(DATA_IMPACT_NORMAL_Y, (float) mNorm.y);
                this.entityData.set(DATA_IMPACT_NORMAL_Z, (float) mNorm.z);
                return hitMirror.distance();
            }
        }

        boolean hitAnyObstacle = false;
        float firstHitDist = maxDist;
        Vec3 firstHitNormal = look.scale(-1.0);

        if (hitBarrier != null && barrierHitDist <= blockHitDist) {
            float barrierMult = black() ? (float) ZoltraakCinematicConfig.getCorruptedBarrierMultiplier() : 1.0f;
            float absorbed = hitBarrier.absorb(beamDamage * barrierMult, barrierContact);
            float absorbedEquiv = absorbed / Math.max(0.001f, barrierMult);

            // Honor DefenseBarrierAbsorbEvent cancellation / zero-absorb: only intercept the beam and protect
            // behind-barrier targets when the barrier actually absorbed damage (or for 0-damage visual beams).
            if (beamDamage <= 0.001f || absorbed > 0.0f) {
                this.barrierHitDistance = barrierHitDist;
                this.barrierAbsorbedAmount = absorbedEquiv;

                // Corrupted Zoltraak breaks barriers faster (corruptedBarrierMultiplier) and pierces through if shattered.
                if (com.frierenflight.zoltraakcinematic.logic.SpellMath.shouldBarrierStopBeam(
                        black(), hitBarrier.active(), beamDamage, absorbedEquiv)) {
                    hitAnyObstacle = true;
                    firstHitDist = barrierHitDist;
                    Vec3 bNorm = hitBarrier.normal();
                    firstHitNormal = (bNorm != null && bNorm.lengthSqr() > 0.001) ? bNorm : look.scale(-1.0);
                    this.barrierAbsorbed = true;

                    this.entityData.set(DATA_DID_IMPACT, true);
                    this.entityData.set(DATA_IMPACT_DIST, firstHitDist);
                    this.entityData.set(DATA_IMPACT_NORMAL_X, (float) firstHitNormal.x);
                    this.entityData.set(DATA_IMPACT_NORMAL_Y, (float) firstHitNormal.y);
                    this.entityData.set(DATA_IMPACT_NORMAL_Z, (float) firstHitNormal.z);

                    return firstHitDist;
                }
            }
        }
        if (blockHitPos != null && blockHitDist < maxDist) {
            hitAnyObstacle = true;
            firstHitDist = blockHitDist;
            firstHitNormal = blockNormal;
        }

        if (!hitAnyObstacle) {
            // Empty sky / air - clean laser traversal with NO fake impact
            this.entityData.set(DATA_DID_IMPACT, false);
            this.entityData.set(DATA_IMPACT_DIST, maxDist);
            this.entityData.set(DATA_IMPACT_NORMAL_X, (float) -look.x);
            this.entityData.set(DATA_IMPACT_NORMAL_Y, (float) -look.y);
            this.entityData.set(DATA_IMPACT_NORMAL_Z, (float) -look.z);
            return maxDist;
        }

        // Real block obstacle was struck:
        this.entityData.set(DATA_DID_IMPACT, true);
        this.entityData.set(DATA_IMPACT_DIST, firstHitDist);
        this.entityData.set(DATA_IMPACT_NORMAL_X, (float) firstHitNormal.x);
        this.entityData.set(DATA_IMPACT_NORMAL_Y, (float) firstHitNormal.y);
        this.entityData.set(DATA_IMPACT_NORMAL_Z, (float) firstHitNormal.z);

        if (!allowBlockBreaking) {
            return firstHitDist;
        }

        // In drilling mode, penetrate up to maxPenetration blocks of solid destructible terrain
        // (default: 2 blocks for Standard/Corrupted Zoltraak, 4 blocks for Great Zoltraak),
        // stopping immediately at claim-protected walls so neither beam nor piercing damage leaks inside.
        float maxPenetration = (float) com.frierenflight.zoltraakcinematic.logic.SpellMath.computeBeamMaxPenetrationBlocks(
                mode(), ZoltraakCinematicConfig.getBeamBreakDepth());
        float step = 0.25f;
        float solidTraversed = 0.0f;
        ServerLevel slCheck = (level() instanceof ServerLevel sl) ? sl : null;
        for (float d = firstHitDist; d < maxDist; d += step) {
            Vec3 checkPos = start.add(look.scale(d));
            BlockPos bp = BlockPos.containing(checkPos);
            if (!level().isLoaded(bp)) {
                return d;
            }
            BlockState bs = level().getBlockState(bp);
            if (!bs.isAir() && bs.blocksMotion()) {
                if (isBeamUnbreakable(level(), bp, bs)) {
                    return d;
                }
                if (slCheck != null && !canDrillBlock(slCheck, bp, bs)) {
                    return d;
                }
                solidTraversed += step;
                if (solidTraversed >= maxPenetration) {
                    return Math.min(maxDist, d + step);
                }
            }
        }

        return maxDist;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.damage = compound.getFloat("Damage");
        this.maxRange = compound.getFloat("MaxRange");
        setColorTheme(compound.getInt("ColorTheme"));
        setMode(ZoltraakMode.from(compound.getInt("Mode")));
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0d * 512.0d;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Vec3 start = visualOrigin(1.0F);
        Vec3 tip = end();
        double inflate = mode() == ZoltraakMode.LARGE ? 26.0d : 14.0d;
        return new AABB(start, tip).inflate(inflate);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putFloat("Damage", this.damage);
        compound.putFloat("MaxRange", this.maxRange);
        compound.putInt("ColorTheme", getColorTheme());
        compound.putInt("Mode", mode().ordinal());
    }

    private static final class ClientHandler {
        private static void triggerGreatCutscene(ZoltraakCinematicBeamEntity beam) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player != null && (beam.owner == mc.player || (beam.owner == null && beam.entityData.get(DATA_OWNER_ID) == mc.player.getId()))) {
                com.frierenflight.zoltraakcinematic.client.cinematic.ZoltraakCutscenes.playGreatZoltraak(mc.player, beam);
            }
        }

        private static void triggerSingleOverShoulder(ZoltraakCinematicBeamEntity beam) {
            if (!"OVER_SHOULDER".equals(com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getFirstPersonBeamStyle())) {
                return;
            }
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player != null
                    && mc.options != null
                    && mc.options.getCameraType().isFirstPerson()
                    && (beam.owner == mc.player || (beam.owner == null && beam.entityData.get(DATA_OWNER_ID) == mc.player.getId()))) {
                com.frierenflight.zoltraakcinematic.client.cinematic.ZoltraakCutscenes.playSingleOverShoulder(mc.player, beam);
            }
        }
    }
}
