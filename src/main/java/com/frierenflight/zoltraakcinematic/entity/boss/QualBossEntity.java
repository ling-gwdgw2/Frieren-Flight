// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.boss;

import com.frierenflight.zoltraakcinematic.api.event.QualPhaseChangeEvent;
import com.frierenflight.zoltraakcinematic.api.event.ZoltraakNeoForgeEvents;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.entity.ArcaneSpellcasterMob;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.boss.ai.QualAntiBarrierGoal;
import com.frierenflight.zoltraakcinematic.entity.boss.ai.QualCataclysmicGoal;
import com.frierenflight.zoltraakcinematic.entity.boss.ai.QualCombatGoal;
import com.frierenflight.zoltraakcinematic.entity.boss.ai.QualFollowPlayerGoal;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * QualBossEntity — Qual, The Elder Sage of Corruption (MC 26.4 / Zero ISS / Zero GeckoLib).
 *
 * <p>Extends {@link ArcaneSpellcasterMob} and exposes a clean synced {@link QualAnimationState}
 * mapping directly onto the 6 clips in {@code qual_boss.animation.json} ({@code idle}, {@code fly},
 * {@code cast_beam}, {@code cast_barrage}, {@code cast_charge}, {@code death}) for the Phase 4
 * Built-in Pure-Java Bedrock Keyframe Renderer.</p>
 */
public class QualBossEntity extends ArcaneSpellcasterMob implements Enemy {

    /**
     * Synced animation state mapping 1-to-1 to clips inside {@code qual_boss.animation.json}.
     */
    public enum QualAnimationState {
        IDLE("idle", true),
        FLY("fly", true),
        CAST_BEAM("cast_beam", true),
        CAST_BARRAGE("cast_barrage", true),
        CAST_CHARGE("cast_charge", true),
        DEATH("death", false);

        private final String clipName;
        private final boolean looping;

        QualAnimationState(String clipName, boolean looping) {
            this.clipName = clipName;
            this.looping = looping;
        }

        public String clipName() {
            return this.clipName;
        }

        public boolean isLooping() {
            return this.looping;
        }
    }

    public static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(QualBossEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Boolean> DATA_CHARGING_CATACLYSMIC =
            SynchedEntityData.defineId(QualBossEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Integer> DATA_CASTING_STATE =
            SynchedEntityData.defineId(QualBossEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Boolean> DATA_IS_FLYING =
            SynchedEntityData.defineId(QualBossEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Integer> DATA_TELEPORT_FLASH_TICKS =
            SynchedEntityData.defineId(QualBossEntity.class, EntityDataSerializers.INT);

    public static final int CAST_STATE_IDLE = 0;
    public static final int CAST_STATE_BEAM = 1;
    public static final int CAST_STATE_BARRAGE = 2;
    public static final int CAST_STATE_CATACLYSMIC = 3;

    public static final double BASE_MAX_HEALTH = 750.0;
    public static final double HEALTH_PER_PLAYER = 350.0;

    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(
            UUID.randomUUID(),
            Component.translatable("entity.zoltraak_cinematic.qual_boss"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
    ).setDarkenScreen(true).setPlayBossMusic(true).setCreateWorldFog(true);

    private boolean scaledHealthInitialized = false;
    private QualCataclysmicGoal cataclysmicGoal;
    private int pendingCataclysmicCooldown = -1;
    private int lastKnownPlayerCount = 1;
    private int healthScalingCheckTimer = 0;
    private int phaseTransitionTimer = 0;
    private boolean cataclysmicBarrageEmpowered = false;
    private int cataclysmicBarrageGraceTicks = 0;
    private int combatDelayOverride = 0;

    public QualBossEntity(EntityType<? extends ArcaneSpellcasterMob> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 100;
        this.setPersistenceRequired();
        this.moveControl = new QualFlightMoveControl(this);
        this.setNoGravity(true);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 384.0d * 384.0d;
    }

    public AABB computeBossCullingBounds() {
        return this.getBoundingBox().inflate(12.0d);
    }

    public static AttributeSupplier.Builder prepareAttributes() {
        return ArcaneSpellcasterMob.createSpellcasterAttributes()
                .add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
                .add(Attributes.ARMOR, 18.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(ModCinematicAttributes.MAX_MANA, 6000.0)
                .add(ModCinematicAttributes.MANA_REGEN, 20.0)
                .add(ModCinematicAttributes.SPELL_POWER, 1.00)
                .add(ModCinematicAttributes.SPELL_RESIST, 1.15)
                .add(ModCinematicAttributes.CAST_TIME_REDUCTION, 0.35)
                .add(ModCinematicAttributes.COOLDOWN_REDUCTION, 0.30)
                .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, 1.00)
                .add(ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST, 1.15);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.getNodeEvaluator().setCanOpenDoors(false);
        nav.getNodeEvaluator().setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
        builder.define(DATA_CHARGING_CATACLYSMIC, false);
        builder.define(DATA_CASTING_STATE, CAST_STATE_IDLE);
        builder.define(DATA_IS_FLYING, false);
        builder.define(DATA_TELEPORT_FLASH_TICKS, 0);
    }

    public static double computeScaledMaxHealth(int playerCount, double baseHealth, double healthPerPlayer) {
        return SpellMath.computeQualScaledMaxHealth(playerCount, baseHealth, healthPerPlayer);
    }

    public static int computePhaseForHealthRatio(float hpPercent) {
        return SpellMath.computeQualPhase(hpPercent);
    }

    public int getPhase() {
        return this.entityData.get(PHASE);
    }

    public void setPhase(int phase) {
        this.entityData.set(PHASE, phase);
    }

    public boolean isCataclysmicCharging() {
        return this.entityData.get(DATA_CHARGING_CATACLYSMIC);
    }

    public void setCataclysmicCharging(boolean charging) {
        this.entityData.set(DATA_CHARGING_CATACLYSMIC, charging);
    }

    public boolean isCataclysmicBarrageEmpowered() {
        return this.cataclysmicBarrageEmpowered;
    }

    public void setCataclysmicBarrageEmpowered(boolean empowered) {
        this.cataclysmicBarrageEmpowered = empowered;
        this.cataclysmicBarrageGraceTicks = empowered ? 8 : 0;
    }

    public void setCombatRecovery(int ticks) {
        this.combatDelayOverride = Math.max(this.combatDelayOverride, ticks);
    }

    public int consumeCombatRecovery() {
        int val = this.combatDelayOverride;
        this.combatDelayOverride = 0;
        return val;
    }

    /**
     * Applies Chronos Watch time dilation (MINING_FATIGUE) to Qual's casting &amp; charge timers.
     */
    public boolean shouldSkipActionTick() {
        MobEffectInstance fatigue = this.getEffect(MobEffects.MINING_FATIGUE);
        if (fatigue == null) {
            return false;
        }
        int amp = fatigue.getAmplifier();
        if (amp >= 2) {
            return (this.tickCount % 2) == 0;
        }
        return (this.tickCount % 3) == 0;
    }

    public int getCastingState() {
        return this.entityData.get(DATA_CASTING_STATE);
    }

    public void setCastingState(int state) {
        this.entityData.set(DATA_CASTING_STATE, state);
    }

    public int getTeleportFlashTicks() {
        return this.entityData.get(DATA_TELEPORT_FLASH_TICKS);
    }

    public void triggerTeleportFlash() {
        this.entityData.set(DATA_TELEPORT_FLASH_TICKS, 12);
    }

    public boolean isFlyingMovement() {
        if (this.entityData.get(DATA_IS_FLYING)) {
            return true;
        }
        double dx = this.getX() - this.xo;
        double dy = this.getY() - this.yo;
        double dz = this.getZ() - this.zo;
        return (dx * dx + dy * dy + dz * dz) > 0.002 || this.getDeltaMovement().lengthSqr() > 0.003;
    }

    public int getEffectiveCastingState() {
        int state = this.getCastingState();
        if (state != CAST_STATE_IDLE) {
            return state;
        }
        String spellId = this.getCastingSpellIdString();
        if (spellId != null && !spellId.isEmpty()) {
            return spellId.contains("barrage") ? CAST_STATE_BARRAGE : CAST_STATE_BEAM;
        }
        return CAST_STATE_IDLE;
    }

    /**
     * Resolves the current Built-in Keyframe animation clip for Phase 4 {@code QualBossRenderer}.
     */
    public QualAnimationState getAnimationState() {
        if (this.isDeadOrDying()) {
            return QualAnimationState.DEATH;
        }
        return switch (getEffectiveCastingState()) {
            case CAST_STATE_CATACLYSMIC -> QualAnimationState.CAST_CHARGE;
            case CAST_STATE_BARRAGE -> QualAnimationState.CAST_BARRAGE;
            case CAST_STATE_BEAM -> QualAnimationState.CAST_BEAM;
            default -> isFlyingMovement() ? QualAnimationState.FLY : QualAnimationState.IDLE;
        };
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));

        this.cataclysmicGoal = new QualCataclysmicGoal(this);
        if (this.pendingCataclysmicCooldown >= 0) {
            this.cataclysmicGoal.setCooldown(this.pendingCataclysmicCooldown);
            this.pendingCataclysmicCooldown = -1;
        }
        this.goalSelector.addGoal(1, this.cataclysmicGoal);
        this.goalSelector.addGoal(2, new QualAntiBarrierGoal(this));
        this.goalSelector.addGoal(3, new QualCombatGoal(this));
        this.goalSelector.addGoal(4, new QualFollowPlayerGoal(this));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 48.0f));
        this.goalSelector.addGoal(6, new FloatGoal(this));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        EntitySpawnReason spawnReason, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnReason, spawnGroupData);
        updateDynamicHealthScaling(true);
        return data;
    }

    public void initializeHealthScaling() {
        updateDynamicHealthScaling(true);
    }

    public void updateDynamicHealthScaling(boolean forceInitial) {
        if (this.level().isClientSide()) return;

        List<Player> nearbyPlayers = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(48.0),
                p -> !p.isSpectator() && !p.isCreative() && p.isAlive()
        );

        int playerCount = Math.max(1, nearbyPlayers.size());
        double baseHealth = ZoltraakCinematicConfig.getQualBaseHealth();
        double healthPerPlayer = ZoltraakCinematicConfig.getQualHealthPerPlayer();

        if (forceInitial || !this.scaledHealthInitialized) {
            this.lastKnownPlayerCount = playerCount;
            double scaledMax = computeScaledMaxHealth(playerCount, baseHealth, healthPerPlayer);

            AttributeInstance maxHealthAttr = this.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealthAttr != null) {
                maxHealthAttr.setBaseValue(scaledMax);
                this.setHealth((float) scaledMax);
            }
            AttributeInstance armorAttr = this.getAttribute(Attributes.ARMOR);
            if (armorAttr != null) {
                armorAttr.setBaseValue(ZoltraakCinematicConfig.getQualArmor());
            }
            AttributeInstance toughnessAttr = this.getAttribute(Attributes.ARMOR_TOUGHNESS);
            if (toughnessAttr != null) {
                toughnessAttr.setBaseValue(ZoltraakCinematicConfig.getQualArmorToughness());
            }
            this.scaledHealthInitialized = true;
        } else if (playerCount > this.lastKnownPlayerCount) {
            double oldMax = this.getMaxHealth();
            double newMax = computeScaledMaxHealth(playerCount, baseHealth, healthPerPlayer);
            float currentHealth = this.getHealth();
            float hpRatio = (float) (currentHealth / Math.max(1.0, oldMax));

            AttributeInstance maxHealthAttr = this.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealthAttr != null) {
                maxHealthAttr.setBaseValue(newMax);
                this.setHealth(Math.min((float) newMax, (float) (newMax * hpRatio)));
            }
            this.lastKnownPlayerCount = playerCount;

            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_AMBIENT.get(), SoundSource.HOSTILE, 1.8f, 0.7f);
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel serverLevel) {
        super.customServerAiStep(serverLevel);

        if (!this.scaledHealthInitialized && this.tickCount > 20) {
            updateDynamicHealthScaling(true);
        }

        if (++this.healthScalingCheckTimer >= 60) {
            this.healthScalingCheckTimer = 0;
            updateDynamicHealthScaling(false);
        }

        LivingEntity curTarget = this.getTarget();
        if (curTarget != null) {
            if (!curTarget.isAlive() || (curTarget instanceof Player p && (p.isSpectator() || p.isCreative()))) {
                this.setTarget(null);
            }
        }

        double despawnDist = ZoltraakCinematicConfig.getQualResetDistance();
        if (despawnDist > 0 && this.tickCount % 40 == 0) {
            Player nearest = this.level().getNearestPlayer(this, despawnDist * 1.5);
            if (nearest == null || this.distanceToSqr(nearest) > despawnDist * despawnDist) {
                if (curTarget != null) {
                    this.setTarget(null);
                }
            }
        }

        this.bossEvent.setProgress(Math.max(0.0f, Math.min(1.0f, this.getHealth() / this.getMaxHealth())));

        float hpPercent = this.getHealth() / this.getMaxHealth();
        int targetPhase = computePhaseForHealthRatio(hpPercent);

        if (targetPhase != getPhase()) {
            transitionToPhase(targetPhase);
        }

        if (this.phaseTransitionTimer > 0) {
            this.phaseTransitionTimer--;
        }

        if (this.cataclysmicBarrageGraceTicks > 0) {
            this.cataclysmicBarrageGraceTicks--;
        } else if (this.cataclysmicBarrageEmpowered && !this.isCasting()) {
            this.cataclysmicBarrageEmpowered = false;
        }

        int flash = getTeleportFlashTicks();
        if (flash > 0) {
            this.entityData.set(DATA_TELEPORT_FLASH_TICKS, flash - 1);
        }

        int currentCastState = CAST_STATE_IDLE;
        if (this.isCataclysmicCharging()) {
            currentCastState = CAST_STATE_CATACLYSMIC;
        } else if (this.isCasting()) {
            String spellId = this.getCastingSpellIdString();
            if (spellId != null && spellId.contains("barrage")) {
                currentCastState = CAST_STATE_BARRAGE;
            } else {
                currentCastState = CAST_STATE_BEAM;
            }
        }
        if (this.getCastingState() != currentCastState) {
            this.setCastingState(currentCastState);
        }

        boolean isFlying = this.getDeltaMovement().lengthSqr() > 0.005;
        if (this.entityData.get(DATA_IS_FLYING) != isFlying) {
            this.entityData.set(DATA_IS_FLYING, isFlying);
        }

        LivingEntity focus = this.getTarget();
        if (focus == null || !focus.isAlive()) {
            focus = this.level().getNearestPlayer(this, 48.0);
        }
        if (focus != null && focus.isAlive()) {
            faceTargetDirectly(focus);
        }
    }

    @Override
    public void initiateCastSpell(ArcaneSpell spell, int spellLevel) {
        super.initiateCastSpell(spell, spellLevel);
        if (spell != null) {
            String spellId = spell.getSpellId().toString();
            if (spellId.contains("barrage")) {
                setCastingState(CAST_STATE_BARRAGE);
            } else {
                setCastingState(CAST_STATE_BEAM);
            }
        }
    }

    @Override
    public void cancelCast() {
        super.cancelCast();
        if (this.getCastingState() == CAST_STATE_BEAM || this.getCastingState() == CAST_STATE_BARRAGE) {
            setCastingState(CAST_STATE_IDLE);
        }
    }

    private void transitionToPhase(int newPhase) {
        int oldPhase = getPhase();
        setPhase(newPhase);
        this.phaseTransitionTimer = 30;

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 1.8f, 1.0f);
            ZoltraakNeoForgeEvents.post(new QualPhaseChangeEvent(serverLevel, this, oldPhase, newPhase));
        }
        triggerTeleportFlash();
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 dm = this.getDeltaMovement();
        if (dm.y > 0.85) {
            this.setDeltaMovement(dm.x, 0.4, dm.z);
        }

        if (!this.level().isClientSide()) {
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive()) {
                double maxCombatY = target.getY() + 14.0;
                if (this.getY() > maxCombatY) {
                    this.setDeltaMovement(dm.x, -0.35, dm.z);
                }
            }
        }
    }

    @Override
    public void knockback(double strength, double x, double z, DamageSource source, float damage, boolean applyResistance) {
        // Complete Boss Immunity: Qual's demonic levitation cancels all external knockback forces
    }

    @Override
    public void push(Entity entity) {
        // Boss cannot be shoved around by colliding players or mobs
    }

    @Override
    public void push(double x, double y, double z) {
        // Immune to external velocity pushes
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
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(boolean onGround, BlockState state, BlockPos pos) {
        // Absolute immunity to fall damage
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Phase", getPhase());
        output.putBoolean("ScaledHealth", this.scaledHealthInitialized);
        output.putInt("LastKnownPlayerCount", this.lastKnownPlayerCount);
        if (this.cataclysmicGoal != null) {
            output.putInt("CataclysmicCooldown", this.cataclysmicGoal.getCooldown());
        } else if (this.pendingCataclysmicCooldown >= 0) {
            output.putInt("CataclysmicCooldown", this.pendingCataclysmicCooldown);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setPhase(input.getIntOr("Phase", 1));
        this.scaledHealthInitialized = input.getBooleanOr("ScaledHealth", false);
        this.lastKnownPlayerCount = Math.max(1, input.getIntOr("LastKnownPlayerCount", 1));
        int cd = input.getIntOr("CataclysmicCooldown", -1);
        if (cd >= 0) {
            if (this.cataclysmicGoal != null) {
                this.cataclysmicGoal.setCooldown(cd);
            } else {
                this.pendingCataclysmicCooldown = cd;
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModCinematicSounds.QUAL_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return ModCinematicSounds.QUAL_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModCinematicSounds.QUAL_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.65f;
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        if (this.isInvulnerableTo(serverLevel, source)) {
            return false;
        }

        if (getPhase() >= 3 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if ((source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.WITCH_RESISTANT_TO))
                    && this.getRandom().nextFloat() < 0.25f) {
                serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_TELEPORT.get(), SoundSource.HOSTILE, 1.3f, 1.45f);
                triggerTeleportFlash();
                amount *= 0.65f;
            }
        }

        Entity attacker = source.getEntity();
        if (attacker instanceof LivingEntity livingAttacker && livingAttacker.isAlive() && !(livingAttacker instanceof QualBossEntity)) {
            LivingEntity cur = this.getTarget();
            if (cur != livingAttacker) {
                boolean forceSwitch = cur == null || !cur.isAlive() || amount >= 25.0f;
                float switchChance = forceSwitch ? 1.0f : (amount >= 8.0f ? 0.65f : 0.40f);
                if (this.getRandom().nextFloat() < switchChance) {
                    this.setTarget(livingAttacker);
                    this.setLastHurtByMob(livingAttacker);
                    faceTargetDirectly(livingAttacker);
                }
            }
        }

        return super.hurtServer(serverLevel, source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel serverLevel, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(serverLevel, damageSource, recentlyHit);

        if (!ZoltraakCinematicConfig.isQualRaidBonusDropsEnabled()) {
            return;
        }

        int bonusHorns = Math.max(0, this.lastKnownPlayerCount - 1);
        if (bonusHorns > 0) {
            this.spawnAtLocation(serverLevel, new ItemStack(ModCinematicItems.HORN_OF_CORRUPTION.get(), bonusHorns));
        }

        if (this.lastKnownPlayerCount >= 3 && this.getRandom().nextFloat() < 0.5f) {
            this.spawnAtLocation(serverLevel, new ItemStack(ModCinematicItems.CORRUPTION_CORE.get()));
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        this.bossEvent.removeAllPlayers();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_DEATH.get(), SoundSource.HOSTILE, 2.0f, 1.0f);

            int bonusXp = (this.lastKnownPlayerCount - 1) * 75;
            if (bonusXp > 0) {
                ExperienceOrb.award(serverLevel, this.position(), bonusXp);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bossEvent.removeAllPlayers();
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isLocalInstanceAuthoritative()) {
            if (this.isInWater()) {
                this.moveRelative(0.02F, travelVector);
                this.move(MoverType.SELF, this.getDeltaMovement());
                this.setDeltaMovement(this.getDeltaMovement().scale(0.8D));
            } else if (this.isInLava()) {
                this.moveRelative(0.02F, travelVector);
                this.move(MoverType.SELF, this.getDeltaMovement());
                this.setDeltaMovement(this.getDeltaMovement().scale(0.5D));
            } else {
                this.move(MoverType.SELF, this.getDeltaMovement());
            }
        }
        this.calculateEntityAnimation(false);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            this.yBodyRot = this.yHeadRot;
            this.yBodyRotO = this.yHeadRotO;
        }
    }

    public void faceTargetDirectly(LivingEntity targetEntity) {
        if (targetEntity == null) return;
        double dx = targetEntity.getX() - this.getX();
        double dz = targetEntity.getZ() - this.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        if (horizDist > 0.05) {
            float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
            float smoothYaw = Mth.rotLerp(0.35f, this.getYRot(), targetYaw);
            this.setYRot(smoothYaw);
            this.yRotO = smoothYaw;
            this.yBodyRot = smoothYaw;
            this.yBodyRotO = smoothYaw;
            this.yHeadRot = smoothYaw;
            this.yHeadRotO = smoothYaw;

            double dy = targetEntity.getEyeY() - this.getEyeY();
            float targetPitch = (float) (-(Mth.atan2(dy, horizDist) * (180.0 / Math.PI)));
            this.setXRot(Mth.rotLerp(0.35f, this.getXRot(), targetPitch));
            this.xRotO = this.getXRot();
        }
    }

    /**
     * Dedicated 3D Aerial Kinematics &amp; Flight Controller for Qual.
     */
    public static class QualFlightMoveControl extends MoveControl<QualBossEntity> {
        private final QualBossEntity qual;

        public QualFlightMoveControl(QualBossEntity qual) {
            super(qual);
            this.qual = qual;
        }

        @Override
        public void tick() {
            if (this.operation == Operation.MOVE_TO) {
                this.operation = Operation.WAIT;

                double dx = this.wantedX - this.qual.getX();
                double dy = this.wantedY - this.qual.getY();
                double dz = this.wantedZ - this.qual.getZ();
                double distSqr = dx * dx + dy * dy + dz * dz;

                if (distSqr < 0.06) {
                    this.qual.setDeltaMovement(this.qual.getDeltaMovement().scale(0.6));
                    return;
                }

                double dist = Math.sqrt(distSqr);
                Vec3 dir = new Vec3(dx / dist, dy / dist, dz / dist);

                LivingEntity focus = this.qual.getTarget();
                if (focus == null || !focus.isAlive()) {
                    focus = this.qual.level().getNearestPlayer(this.qual, 48.0);
                }

                if (focus != null && focus.isAlive()) {
                    this.qual.faceTargetDirectly(focus);
                } else if (distSqr > 0.04) {
                    float moveYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
                    float smoothYaw = this.rotlerp(this.qual.getYRot(), moveYaw, 15.0F);
                    this.qual.setYRot(smoothYaw);
                    this.qual.yBodyRot = smoothYaw;
                    this.qual.yHeadRot = smoothYaw;
                }

                double baseSpeed = this.qual.getAttributeValue(Attributes.FLYING_SPEED);
                double targetSpeed = baseSpeed * this.speedModifier;
                float slowMult = 1.0f;
                MobEffectInstance slowness = this.qual.getEffect(MobEffects.SLOWNESS);
                if (slowness != null) {
                    slowMult = Math.clamp(1.0f - 0.15f * (slowness.getAmplifier() + 1), 0.25f, 1.0f);
                    targetSpeed *= slowMult;
                }

                if (dist > 18.0) {
                    targetSpeed *= 1.35;
                }

                Vec3 targetVelocity = dir.scale(targetSpeed);
                Vec3 currentVelocity = this.qual.getDeltaMovement();
                this.qual.setDeltaMovement(currentVelocity.lerp(targetVelocity, 0.22 * slowMult));
            } else {
                Vec3 dm = this.qual.getDeltaMovement();
                this.qual.setDeltaMovement(dm.x * 0.88, dm.y * 0.88, dm.z * 0.88);
            }
        }
    }
}
