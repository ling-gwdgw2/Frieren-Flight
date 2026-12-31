// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import com.frierenflight.zoltraakcinematic.logic.ZoltraakChargeMath;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import com.frierenflight.zoltraakcinematic.spell.ConvergentZoltraakSpell;
import com.frierenflight.zoltraakcinematic.spell.SpellRuleChecks;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Persistent Hold-RMB charging magic circle stance entity for {@link ConvergentZoltraakSpell}
 * and {@link com.frierenflight.zoltraakcinematic.spell.CorruptedConvergentZoltraakSpell}.
 *
 * <p>Decoupled from fired {@link ZoltraakCinematicBeamEntity} instances so casters can hold Right-Click
 * to grow a manga/anime-scale magic circle across 0..5.0 seconds and Left-Click repeatedly with zero
 * cooldown (launching multiple overlapping beams) until mana runs out or Right-Click is released.</p>
 */
public class ZoltraakChargeCircleEntity extends Entity {

    public static final int STATE_CHARGING = 0;
    public static final int STATE_DISPERSING = 1;

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLOR_THEME =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE_TICKS =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MAX_CHARGE_TICKS =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_CHARGE_RATIO =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AFFORDABLE_RATIO =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_RECOIL_TICK =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_LAST_FIRED_RATIO =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SHOTS_FIRED =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_NEXT_SHOT_MANA =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MIN_SHOT_MANA =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DISPERSE_TICK =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FIRE_COOLDOWN_TICKS =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MIN_FIRE_INTERVAL_TICKS =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_X =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_Y =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ORIGIN_Z =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_X =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Y =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DIR_Z =
            SynchedEntityData.defineId(ZoltraakChargeCircleEntity.class, EntityDataSerializers.FLOAT);

    @Nullable
    private LivingEntity owner;
    @Nullable
    private UUID ownerUuid;
    private int spellLevel = 1;
    private int chargeTicks = 0;
    private int lastHeartbeatTick = 0;
    private int lastAnnouncedTier = 0;
    private boolean fullChargeChimPlayed = false;
    private long cachedVisualOriginTick = Long.MIN_VALUE;
    private float cachedVisualOriginPartial = Float.NaN;
    private boolean cachedVisualOriginDispersing = false;
    @Nullable
    private Vec3 cachedVisualOrigin = null;

    public ZoltraakChargeCircleEntity(EntityType<?> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public ZoltraakChargeCircleEntity(
            ServerLevel level,
            ServerPlayer owner,
            int spellLevel,
            int colorTheme
    ) {
        this(ModCinematicEntities.ZOLTRAAK_CHARGE_CIRCLE.get(), level);
        this.owner = owner;
        this.ownerUuid = owner.getUUID();
        this.spellLevel = Math.max(1, spellLevel);

        int maxTicks = ZoltraakCinematicConfig.getConvergentMaxChargeTicks();
        int minInterval = ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks();
        boolean corrupted = (colorTheme == 1);
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, corrupted);
        int minMana = ZoltraakChargeMath.computeBaseShotManaCost(
                stdMana, ZoltraakCinematicConfig.getConvergentBaseManaMultiplier());

        this.entityData.set(DATA_OWNER_ID, owner.getId());
        this.entityData.set(DATA_COLOR_THEME, corrupted ? 1 : 0);
        this.entityData.set(DATA_STATE, STATE_CHARGING);
        this.entityData.set(DATA_CHARGE_TICKS, 0);
        this.entityData.set(DATA_MAX_CHARGE_TICKS, maxTicks);
        this.entityData.set(DATA_CHARGE_RATIO, 0.0f);
        this.entityData.set(DATA_AFFORDABLE_RATIO, 1.0f);
        this.entityData.set(DATA_RECOIL_TICK, -100);
        this.entityData.set(DATA_LAST_FIRED_RATIO, 0.0f);
        this.entityData.set(DATA_SHOTS_FIRED, 0);
        this.entityData.set(DATA_NEXT_SHOT_MANA, minMana);
        this.entityData.set(DATA_MIN_SHOT_MANA, minMana);
        this.entityData.set(DATA_DISPERSE_TICK, -1);
        this.entityData.set(DATA_FIRE_COOLDOWN_TICKS, ZoltraakChargeEvents.getRemainingShotCooldownTicks(owner));
        this.entityData.set(DATA_MIN_FIRE_INTERVAL_TICKS, minInterval);

        Vec3 anchor = getChargedAnchorPos(owner, 0.0f, 1.0f);
        Vec3 look = ZoltraakCinematicBeamEntity.getAccurateLookVector(owner, 1.0f);
        this.setPos(anchor.x, anchor.y, anchor.z);
        this.setYRot(Mth.wrapDegrees(owner.getYRot()));
        this.setXRot(Mth.clamp(owner.getXRot(), -90.0f, 90.0f));
        syncTransform(anchor, look);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER_ID, -1);
        builder.define(DATA_COLOR_THEME, 0);
        builder.define(DATA_STATE, STATE_CHARGING);
        builder.define(DATA_CHARGE_TICKS, 0);
        builder.define(DATA_MAX_CHARGE_TICKS, ZoltraakChargeMath.DEFAULT_MAX_CHARGE_TICKS);
        builder.define(DATA_CHARGE_RATIO, 0.0f);
        builder.define(DATA_AFFORDABLE_RATIO, 1.0f);
        builder.define(DATA_RECOIL_TICK, -100);
        builder.define(DATA_LAST_FIRED_RATIO, 0.0f);
        builder.define(DATA_SHOTS_FIRED, 0);
        builder.define(DATA_NEXT_SHOT_MANA, 54);
        builder.define(DATA_MIN_SHOT_MANA, 54);
        builder.define(DATA_DISPERSE_TICK, -1);
        builder.define(DATA_FIRE_COOLDOWN_TICKS, 0);
        builder.define(DATA_MIN_FIRE_INTERVAL_TICKS, ZoltraakChargeMath.DEFAULT_MIN_FIRE_INTERVAL_TICKS);
        builder.define(DATA_ORIGIN_X, 0.0f);
        builder.define(DATA_ORIGIN_Y, 0.0f);
        builder.define(DATA_ORIGIN_Z, 0.0f);
        builder.define(DATA_DIR_X, 0.0f);
        builder.define(DATA_DIR_Y, 0.0f);
        builder.define(DATA_DIR_Z, 1.0f);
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
    protected void doWaterSplashEffect() {}

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0d * 256.0d;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = ZoltraakChargeMath.computeCircleRadius(getChargeRatio(), isCorrupted()) + 2.5d;
        Vec3 pos = position();
        return new AABB(pos.x - r, pos.y - r, pos.z - r, pos.x + r, pos.y + r, pos.z + r);
    }

    public int getOwnerId() {
        return this.entityData.get(DATA_OWNER_ID);
    }

    public boolean isCorrupted() {
        return this.entityData.get(DATA_COLOR_THEME) == 1;
    }

    public int getColorTheme() {
        return this.entityData.get(DATA_COLOR_THEME);
    }

    public boolean isCharging() {
        return this.entityData.get(DATA_STATE) == STATE_CHARGING;
    }

    public boolean isDispersing() {
        return this.entityData.get(DATA_STATE) == STATE_DISPERSING;
    }

    public int getChargeTicks() {
        return this.entityData.get(DATA_CHARGE_TICKS);
    }

    public int getMaxChargeTicks() {
        return Math.max(1, this.entityData.get(DATA_MAX_CHARGE_TICKS));
    }

    public float getChargeRatio() {
        return Mth.clamp(this.entityData.get(DATA_CHARGE_RATIO), 0.0f, 1.0f);
    }

    public float getAffordableRatio() {
        return Mth.clamp(this.entityData.get(DATA_AFFORDABLE_RATIO), 0.0f, 1.0f);
    }

    public int getRecoilTick() {
        return this.entityData.get(DATA_RECOIL_TICK);
    }

    public float getLastFiredChargeRatio() {
        return Mth.clamp(this.entityData.get(DATA_LAST_FIRED_RATIO), 0.0f, 1.0f);
    }

    public int getShotsFired() {
        return this.entityData.get(DATA_SHOTS_FIRED);
    }

    public int getNextShotMana() {
        return Math.max(1, this.entityData.get(DATA_NEXT_SHOT_MANA));
    }

    public int getMinShotMana() {
        return Math.max(1, this.entityData.get(DATA_MIN_SHOT_MANA));
    }

    public int getDisperseTick() {
        return this.entityData.get(DATA_DISPERSE_TICK);
    }

    public int getFireCooldownTicks() {
        return Math.max(0, this.entityData.get(DATA_FIRE_COOLDOWN_TICKS));
    }

    public int getMinFireIntervalTicks() {
        return Math.max(1, this.entityData.get(DATA_MIN_FIRE_INTERVAL_TICKS));
    }

    public float getSmoothedChargeRatio(float partial) {
        if (!isCharging()) {
            return getChargeRatio();
        }
        int maxTicks = getMaxChargeTicks();
        float raw = Mth.clamp((getChargeTicks() + partial) / (float) maxTicks, 0.0f, 1.0f);
        return Math.min(raw, getAffordableRatio());
    }

    /**
     * Smooth visual charge ratio for circle radius &amp; forward anchor positioning:
     * after firing a charged shot, holds the fired size/position across the 4-tick discharge flash
     * and smoothly eases back over 8 ticks instead of snapping/teleporting backward on the firing frame.
     */
    public float getVisualChargeRatio(float partial) {
        float current = getSmoothedChargeRatio(partial);
        int recoilTick = getRecoilTick();
        if (recoilTick < 0) {
            return current;
        }
        float lastFired = getLastFiredChargeRatio();
        float recoilAge;
        if (isDispersing()) {
            int dispTick = getDisperseTick();
            if (dispTick < 0) {
                return current;
            }
            recoilAge = (float) (dispTick - recoilTick);
        } else {
            recoilAge = (float) this.tickCount + partial - (float) recoilTick;
        }
        if (recoilAge < 0.0f || recoilAge >= 12.0f || lastFired <= current) {
            return current;
        }
        if (recoilAge <= 4.0f) {
            return Math.max(current, lastFired);
        }
        float t = Mth.clamp((recoilAge - 4.0f) / 8.0f, 0.0f, 1.0f);
        float smooth = t * t * (3.0f - 2.0f * t);
        return Math.max(current, Mth.lerp(smooth, lastFired, current));
    }

    public float getDisperseProgress(float partial) {
        if (!isDispersing()) {
            return 0.0f;
        }
        int start = getDisperseTick();
        if (start < 0) {
            return 1.0f;
        }
        return Mth.clamp(((float) this.tickCount + partial - (float) start) / (float) ZoltraakChargeMath.DISPERSE_DURATION_TICKS, 0.0f, 1.0f);
    }

    @Nullable
    public LivingEntity resolveOwner() {
        if (this.owner != null && !this.owner.isRemoved()) {
            return this.owner;
        }
        if (this.level().isClientSide) {
            int oid = getOwnerId();
            if (oid != -1 && this.level().getEntity(oid) instanceof LivingEntity living) {
                this.owner = living;
                return living;
            }
        }
        return this.owner;
    }

    public Vec3 getVisualOrigin(float partial) {
        boolean dispersing = isDispersing();
        long gameTick = this.level().getGameTime();
        if (this.level().isClientSide
                && this.cachedVisualOrigin != null
                && this.cachedVisualOriginTick == gameTick
                && this.cachedVisualOriginDispersing == dispersing
                && Math.abs(this.cachedVisualOriginPartial - partial) < 1.0e-5f) {
            return this.cachedVisualOrigin;
        }
        Vec3 computed;
        if (dispersing) {
            computed = new Vec3(
                    this.entityData.get(DATA_ORIGIN_X),
                    this.entityData.get(DATA_ORIGIN_Y),
                    this.entityData.get(DATA_ORIGIN_Z)
            );
        } else {
            LivingEntity living = resolveOwner();
            if (living != null && living.isAlive()) {
                computed = getChargedAnchorPos(living, getVisualChargeRatio(partial), partial);
            } else {
                computed = new Vec3(
                        this.entityData.get(DATA_ORIGIN_X),
                        this.entityData.get(DATA_ORIGIN_Y),
                        this.entityData.get(DATA_ORIGIN_Z)
                );
            }
        }
        if (this.level().isClientSide) {
            this.cachedVisualOrigin = computed;
            this.cachedVisualOriginTick = gameTick;
            this.cachedVisualOriginPartial = partial;
            this.cachedVisualOriginDispersing = dispersing;
        }
        return computed;
    }

    public Vec3 getVisualDirection(float partial) {
        if (isDispersing()) {
            Vec3 d = new Vec3(
                    this.entityData.get(DATA_DIR_X),
                    this.entityData.get(DATA_DIR_Y),
                    this.entityData.get(DATA_DIR_Z)
            );
            return d.lengthSqr() > 1.0E-6 ? d.normalize() : new Vec3(0.0, 0.0, 1.0);
        }
        LivingEntity living = resolveOwner();
        if (living != null && living.isAlive()) {
            return ZoltraakCinematicBeamEntity.getAccurateLookVector(living, partial);
        }
        Vec3 d = new Vec3(
                this.entityData.get(DATA_DIR_X),
                this.entityData.get(DATA_DIR_Y),
                this.entityData.get(DATA_DIR_Z)
        );
        return d.lengthSqr() > 1.0E-6 ? d.normalize() : new Vec3(0.0, 0.0, 1.0);
    }

    /**
     * Computes the world-space magic circle center at a fixed, steady anime stance offset ({@code 2.05m}
     * forward, centered on the aim line) with solid-block collision clamping so the circle never clips into
     * walls or shifts/warps backward after firing.
     */
    public static Vec3 getChargedAnchorPos(LivingEntity caster, float chargeRatio, float partial) {
        Vec3 eyePos = caster.getEyePosition(partial);
        Vec3 look = ZoltraakCinematicBeamEntity.getAccurateLookVector(caster, partial);

        double forward = ZoltraakChargeMath.computeAnchorForwardOffset(chargeRatio);
        Vec3 desired = eyePos.add(0.0, -0.06d, 0.0).add(look.scale(forward));
        if (caster.level() != null) {
            BlockHitResult hit = caster.level().clip(new ClipContext(
                    eyePos, desired,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster
            ));
            if (hit.getType() != HitResult.Type.MISS) {
                return eyePos.lerp(hit.getLocation(), 0.72);
            }
        }
        return desired;
    }

    private void syncTransform(Vec3 origin, Vec3 dir) {
        Vec3 norm = dir.lengthSqr() > 1.0E-6 ? dir.normalize() : new Vec3(0.0, 0.0, 1.0);
        this.entityData.set(DATA_ORIGIN_X, (float) origin.x);
        this.entityData.set(DATA_ORIGIN_Y, (float) origin.y);
        this.entityData.set(DATA_ORIGIN_Z, (float) origin.z);
        this.entityData.set(DATA_DIR_X, (float) norm.x);
        this.entityData.set(DATA_DIR_Y, (float) norm.y);
        this.entityData.set(DATA_DIR_Z, (float) norm.z);
    }

    public void refreshHeartbeat() {
        this.lastHeartbeatTick = this.tickCount;
    }

    public void beginDisperse() {
        if (this.entityData.get(DATA_STATE) == STATE_DISPERSING) {
            return;
        }
        if (!this.level().isClientSide && this.owner != null && this.owner.isAlive()) {
            Vec3 anchor = getChargedAnchorPos(this.owner, getChargeRatio(), 1.0f);
            Vec3 look = ZoltraakCinematicBeamEntity.getAccurateLookVector(this.owner, 1.0f);
            syncTransform(anchor, look);
        }
        this.entityData.set(DATA_STATE, STATE_DISPERSING);
        this.entityData.set(DATA_DISPERSE_TICK, this.tickCount);
        if (!this.level().isClientSide && this.ownerUuid != null) {
            ZoltraakChargeEvents.unregisterStance(this.ownerUuid, this.getId());
        }
    }

    /**
     * Server-authoritative Left-Click discharge handler: validates cadence & mana, deducts mana,
     * spawns an immediately-firing scaled {@link ZoltraakCinematicBeamEntity}, triggers circle recoil,
     * resets charge to 0%, and auto-disperses if remaining mana cannot fund another minimum shot.
     */
    public boolean tryFireBeam(ServerPlayer player) {
        if (this.level().isClientSide || !isCharging() || this.owner != player || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!SpellRuleChecks.canCastGeneralSpell(serverLevel, player)) {
            beginDisperse();
            return false;
        }

        int minInterval = ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks();
        int remainingCooldown = ZoltraakChargeEvents.getRemainingShotCooldownTicks(player);
        if (remainingCooldown > 0) {
            this.entityData.set(DATA_FIRE_COOLDOWN_TICKS, remainingCooldown);
            this.entityData.set(DATA_MIN_FIRE_INTERVAL_TICKS, minInterval);
            return false;
        }

        boolean corrupted = isCorrupted();
        int maxTicks = ZoltraakCinematicConfig.getConvergentMaxChargeTicks();
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, corrupted);
        double baseMult = ZoltraakCinematicConfig.getConvergentBaseManaMultiplier();
        double fullMult = ZoltraakCinematicConfig.getConvergentFullChargeManaMultiplier();

        MagicData magicData = MagicData.getPlayerMagicData(player);
        boolean creative = player.isCreative();
        float currentMana = magicData.getMana();

        float maxAffordable = ZoltraakChargeMath.computeMaxAffordableChargeRatio(
                currentMana, creative, stdMana, baseMult, fullMult);
        if (maxAffordable < 0.0f) {
            player.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.not_enough_mana").withStyle(ChatFormatting.RED),
                    true
            );
            beginDisperse();
            return false;
        }

        float finalChargeRatio = ZoltraakChargeMath.computeChargeRatio(this.chargeTicks, maxTicks, maxAffordable);
        int shotManaCost = ZoltraakChargeMath.computeShotManaCost(stdMana, baseMult, fullMult, finalChargeRatio);

        if (!creative && currentMana < (float) shotManaCost - 1.0e-4f) {
            player.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.not_enough_mana").withStyle(ChatFormatting.RED),
                    true
            );
            beginDisperse();
            return false;
        }

        if (!creative) {
            magicData.setMana(Math.max(0.0f, currentMana - (float) shotManaCost));
            Services.PLATFORM.syncPlayerMana(player, magicData);
        }

        ConvergentZoltraakSpell spell = ConvergentZoltraakSpell.getForTheme(corrupted);
        float basePower = spell.getSpellPower(this.spellLevel, player);
        float damageMult = ZoltraakChargeMath.computeDamageMultiplier(
                finalChargeRatio, ZoltraakCinematicConfig.getConvergentMaxDamageMultiplier());
        float beamDamage = basePower * damageMult;
        float baseRange = (float) ZoltraakCinematicConfig.getBeamRange();
        float greatRange = (float) ZoltraakCinematicConfig.getGreatBeamRange();
        float beamRange = Mth.lerp(finalChargeRatio, baseRange, Math.max(baseRange, greatRange));

        Vec3 fireOrigin = getChargedAnchorPos(player, finalChargeRatio, 1.0f);
        Vec3 fireDir = ZoltraakCinematicBeamEntity.getAccurateLookVector(player, 1.0f);

        ZoltraakCinematicBeamEntity beam = new ZoltraakCinematicBeamEntity(
                serverLevel, player, beamDamage, beamRange, corrupted ? 1 : 0);
        beam.configureChargedShot(fireOrigin, fireDir, finalChargeRatio);
        serverLevel.addFreshEntity(beam);

        ZoltraakChargeEvents.recordShotFired(player);
        this.lastHeartbeatTick = this.tickCount;
        this.chargeTicks = 0;
        this.lastAnnouncedTier = 0;
        this.fullChargeChimPlayed = false;

        int minMana = ZoltraakChargeMath.computeBaseShotManaCost(stdMana, baseMult);
        this.entityData.set(DATA_RECOIL_TICK, this.tickCount);
        this.entityData.set(DATA_LAST_FIRED_RATIO, finalChargeRatio);
        this.entityData.set(DATA_SHOTS_FIRED, getShotsFired() + 1);
        this.entityData.set(DATA_CHARGE_TICKS, 0);
        this.entityData.set(DATA_CHARGE_RATIO, 0.0f);
        this.entityData.set(DATA_NEXT_SHOT_MANA, minMana);
        this.entityData.set(DATA_MIN_SHOT_MANA, minMana);
        this.entityData.set(DATA_FIRE_COOLDOWN_TICKS, minInterval);
        this.entityData.set(DATA_MIN_FIRE_INTERVAL_TICKS, minInterval);

        if (!creative && magicData.getMana() < (float) minMana - 1.0e-4f) {
            player.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.not_enough_mana").withStyle(ChatFormatting.RED),
                    true
            );
            beginDisperse();
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if (!isDispersing()) {
                LivingEntity living = resolveOwner();
                if (living != null && living.isAlive()) {
                    Vec3 pos = getChargedAnchorPos(living, getVisualChargeRatio(1.0f), 1.0f);
                    this.setPos(pos.x, pos.y, pos.z);
                }
            }
            return;
        }

        if (isDispersing()) {
            int start = getDisperseTick();
            if (start < 0 || (this.tickCount - start) >= ZoltraakChargeMath.DISPERSE_DURATION_TICKS) {
                this.discard();
            }
            return;
        }

        if (!(this.owner instanceof ServerPlayer player)
                || !player.isAlive()
                || player.isRemoved()
                || player.isSpectator()
                || player.level() != this.level()) {
            beginDisperse();
            return;
        }

        if (!SpellRuleChecks.canCastGeneralSpell(this.level(), player)
                || !ZoltraakChargeEvents.isPlayerHoldingValidFocus(player)) {
            beginDisperse();
            return;
        }

        if (this.tickCount - this.lastHeartbeatTick > ZoltraakChargeMath.HEARTBEAT_TIMEOUT_TICKS) {
            beginDisperse();
            return;
        }

        boolean corrupted = isCorrupted();
        int maxTicks = ZoltraakCinematicConfig.getConvergentMaxChargeTicks();
        int minInterval = ZoltraakCinematicConfig.getConvergentMinFireIntervalTicks();
        int stdMana = ZoltraakChargeMath.computeReferenceStandardManaCost(1, corrupted);
        double baseMult = ZoltraakCinematicConfig.getConvergentBaseManaMultiplier();
        double fullMult = ZoltraakCinematicConfig.getConvergentFullChargeManaMultiplier();

        MagicData magicData = MagicData.getPlayerMagicData(player);
        boolean creative = player.isCreative();
        float currentMana = magicData.getMana();

        float maxAffordable = ZoltraakChargeMath.computeMaxAffordableChargeRatio(
                currentMana, creative, stdMana, baseMult, fullMult);
        if (maxAffordable < 0.0f) {
            player.displayClientMessage(
                    Component.translatable("ui.irons_spellbooks.not_enough_mana").withStyle(ChatFormatting.RED),
                    true
            );
            beginDisperse();
            return;
        }

        if (this.chargeTicks < maxTicks) {
            int affordableTicks = (int) Math.ceil((double) maxTicks * (double) maxAffordable);
            if (this.chargeTicks < affordableTicks) {
                this.chargeTicks = Math.min(maxTicks, this.chargeTicks + 1);
            }
        }

        float ratio = ZoltraakChargeMath.computeChargeRatio(this.chargeTicks, maxTicks, maxAffordable);
        int minMana = ZoltraakChargeMath.computeBaseShotManaCost(stdMana, baseMult);
        int nextMana = ZoltraakChargeMath.computeShotManaCost(stdMana, baseMult, fullMult, ratio);

        this.entityData.set(DATA_MAX_CHARGE_TICKS, maxTicks);
        this.entityData.set(DATA_CHARGE_TICKS, this.chargeTicks);
        this.entityData.set(DATA_CHARGE_RATIO, ratio);
        this.entityData.set(DATA_AFFORDABLE_RATIO, maxAffordable);
        this.entityData.set(DATA_NEXT_SHOT_MANA, nextMana);
        this.entityData.set(DATA_MIN_SHOT_MANA, minMana);
        this.entityData.set(DATA_FIRE_COOLDOWN_TICKS, ZoltraakChargeEvents.getRemainingShotCooldownTicks(player));
        this.entityData.set(DATA_MIN_FIRE_INTERVAL_TICKS, minInterval);

        // Subtle anime-style ascending harmonic cues at Empowered (30%), Overcharged (70%), and Full Convergence (100%)
        int tier = ZoltraakChargeMath.computeChargeTier(ratio);
        if (tier > this.lastAnnouncedTier) {
            this.lastAnnouncedTier = tier;
            float chimePitch = (tier == 1 ? 1.15f : 1.48f) * (corrupted ? 0.78f : 1.0f);
            this.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75f, chimePitch);
        }
        if (!this.fullChargeChimPlayed && ratio >= 0.995f) {
            this.fullChargeChimPlayed = true;
            this.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModCinematicSounds.SPIEGEL_BLINDSPOT_CHIME.get(), SoundSource.PLAYERS,
                    0.55f, corrupted ? 0.72f : 1.28f);
        }

        Vec3 anchor = getChargedAnchorPos(player, ratio, 1.0f);
        Vec3 look = ZoltraakCinematicBeamEntity.getAccurateLookVector(player, 1.0f);
        this.setPos(anchor.x, anchor.y, anchor.z);
        this.setYRot(Mth.wrapDegrees(player.getYRot()));
        this.setXRot(Mth.clamp(player.getXRot(), -90.0f, 90.0f));
        syncTransform(anchor, look);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.ownerUuid != null) {
            ZoltraakChargeEvents.unregisterStance(this.ownerUuid, this.getId());
        }
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {}
}
