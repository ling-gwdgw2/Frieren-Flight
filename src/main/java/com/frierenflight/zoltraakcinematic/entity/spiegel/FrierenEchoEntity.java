// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.logic.SpiegelEncounterMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Frieren Echo ({@code frieren_echo}): Spiegel's signature guardian clone of the ancient elven mage.
 * Renders using a slim humanoid {@code PlayerModel} holding a visual-only 3D {@code FrierenStaffItem}.
 * Features a 3-phase combat state machine, anime-faithful Mana Detection Blindspot counter windows,
 * and Phase 3 "Height of Magic" telekinetic pressure crush.
 */
public class FrierenEchoEntity extends AbstractMirrorHumanoidEntity {

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(FrierenEchoEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(
            Component.translatable("entity.zoltraak_cinematic.frieren_echo"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
    ).setDarkenScreen(false).setPlayBossMusic(false).setCreateWorldFog(false);

    private int blindspotWindowId = 0;
    private int staggerTicks = 0;
    private int heightOfMagicTelegraphRemaining = 0;
    @Nullable
    private Vec3 pendingHeightOfMagicTarget;
    @Nullable
    private Vec3 homePos;

    private static final double ARENA_LEASH_RADIUS = 44.0d; // ARENA_RADIUS (36) + 8

    public FrierenEchoEntity(EntityType<? extends AbstractSpellCastingMob> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
        setSlimModel(true);
        setFrierenEchoVisual(true);
    }

    public static AttributeSupplier.Builder prepareAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 260.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.FLYING_SPEED, 0.42)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(AttributeRegistry.MAX_MANA, 5000.0)
                .add(AttributeRegistry.MANA_REGEN, 25.0)
                .add(AttributeRegistry.SPELL_POWER, 1.00)
                .add(AttributeRegistry.SPELL_RESIST, 1.10)
                .add(AttributeRegistry.CAST_TIME_REDUCTION, 0.25)
                .add(AttributeRegistry.COOLDOWN_REDUCTION, 0.25)
                .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, 1.00)
                .add(ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST, 1.10);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, 1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FrierenEchoCombatGoal(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0f));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                Player.class,
                10,
                true,
                false,
                p -> p instanceof Player pl && !pl.isCreative() && !pl.isSpectator() && pl.isAlive()
        ));
    }

    /**
     * Equips Frieren's Staff visually (zero drop chance) and applies raid-scaled max HP.
     */
    public void initializeForEncounter(int challengerCount, double healthFraction) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModCinematicItems.FRIEREN_STAFF.get()));
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        setSlimModel(true);
        setFrierenEchoVisual(true);

        double maxHp = SpiegelEncounterMath.computeFrierenEchoMaxHealth(
                challengerCount,
                ZoltraakCinematicConfig.getFrierenEchoBaseHealth(),
                ZoltraakCinematicConfig.getFrierenEchoHealthPerPlayer(),
                SpiegelEncounterMath.DEFAULT_ECHO_MAX_HEALTH_CAP
        );
        AttributeInstance hpAttr = this.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(maxHp);
        }
        double clampedFrac = Math.max(0.1d, Math.min(1.0d, healthFraction));
        this.setHealth((float) (maxHp * clampedFrac));

        // Ordinary Magic spells scale via ZOLTRAAK_SPELL_POWER; keep SPELL_POWER at 1.0 to avoid double-scaling.
        double dmgScale = ZoltraakCinematicConfig.getFrierenEchoDamageScale();
        AttributeInstance zPower = this.getAttribute(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER);
        if (zPower != null) {
            zPower.setBaseValue(dmgScale);
        }
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public int getBlindspotWindowId() {
        return this.blindspotWindowId;
    }

    public boolean isStaggered() {
        return this.staggerTicks > 0;
    }

    public boolean isHeightOfMagicCharging() {
        return this.heightOfMagicTelegraphRemaining > 0;
    }

    /**
     * Opens a Mana Detection Blindspot window after a major cast cycle (Phase 2+).
     * Enables both 1.75x Counter Crits on the Echo and Stealth Blindspot Strikes on SpiegelCoreEntity.
     */
    public void openBlindspotWindow(int ticks) {
        int clamped = Math.max(10, ticks);
        this.blindspotWindowId++;
        setBlindspotTicks(clamped);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_BLINDSPOT_CHIME.get(), SoundSource.HOSTILE, 1.6f, 1.0f);
        }
    }

    /**
     * Starts the 1.0s telegraph for Phase 3 "Height of Magic" invisible telekinetic pressure crush.
     */
    public void beginHeightOfMagicTelegraph(LivingEntity target) {
        if (target == null) {
            return;
        }
        this.heightOfMagicTelegraphRemaining = SpiegelEncounterMath.HEIGHT_OF_MAGIC_TELEGRAPH_TICKS;
        this.pendingHeightOfMagicTarget = target.getEyePosition();
        setTelegraphTicks(this.heightOfMagicTelegraphRemaining);
        faceTargetDirectly(target);
        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.blockPosition(), ModCinematicSounds.SINGULARITY_CHARGE.get(), SoundSource.HOSTILE, 1.5f, 1.4f);
        }
    }

    private void executeHeightOfMagicCrush(ServerLevel sl) {
        Vec3 origin = this.getEyePosition();
        Vec3 look = (this.pendingHeightOfMagicTarget != null)
                ? this.pendingHeightOfMagicTarget.subtract(origin).normalize()
                : this.getLookAngle().normalize();

        sl.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 1.8f, 1.45f);

        double range = 16.0d;
        AABB search = this.getBoundingBox().inflate(range);
        List<LivingEntity> victims = sl.getEntitiesOfClass(
                LivingEntity.class,
                search,
                e -> e != this && e.isAlive() && !isAlliedMirrorSource(e) && !(e instanceof SpiegelCoreEntity)
        );

        float baseDamage = (float) (14.0d * ZoltraakCinematicConfig.getFrierenEchoDamageScale());
        for (LivingEntity victim : victims) {
            if (victim instanceof Player p && (p.isCreative() || p.isSpectator())) {
                continue;
            }
            Vec3 toVictim = victim.getEyePosition().subtract(origin);
            double dist = toVictim.length();
            if (dist < 0.001d || dist > range) {
                continue;
            }
            Vec3 dir = toVictim.scale(1.0d / dist);
            if (look.dot(dir) < 0.55d) {
                continue;
            }
            // Respect solid terrain/pillar cover (anime tactical counterplay)
            HitResult clip = sl.clip(new ClipContext(
                    origin, victim.getEyePosition(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this
            ));
            if (clip != null && clip.getType() == HitResult.Type.BLOCK) {
                continue;
            }
            // Respect DefenseBarrierEntity protection
            DefenseBarrierEntity barrier = DefenseBarrierEntity.find(victim);
            if (barrier != null && barrier.isAlive()) {
                barrier.absorb(baseDamage, victim.getEyePosition());
                Vec3 push = dir.scale(0.65d);
                victim.push(push.x, 0.20d, push.z);
                continue;
            }
            victim.hurt(this.damageSources().indirectMagic(this, this), baseDamage);
            Vec3 knock = dir.scale(1.35d);
            victim.push(knock.x, 0.35d, knock.z);
        }
        this.pendingHeightOfMagicTarget = null;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source != null && isAlliedMirrorSource(source.getEntity())) {
            return false;
        }
        boolean counterCrit = isInBlindspot() && source != null && source.getEntity() != null;
        float finalAmount = SpiegelEncounterMath.computeEchoBlindspotCounterDamage(amount, counterCrit);
        boolean applied = super.hurt(source, finalAmount);
        if (applied && counterCrit && !this.level().isClientSide()) {
            this.staggerTicks = SpiegelEncounterMath.BLINDSPOT_STAGGER_TICKS;
            this.cancelCast();
            this.heightOfMagicTelegraphRemaining = 0;
            setTelegraphTicks(0);
            setBlindspotTicks(0);
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), ModCinematicSounds.SPIEGEL_CORE_SHATTER.get(), SoundSource.HOSTILE, 1.35f, 1.35f);
            }
        }
        return applied;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        // Update phase state machine
        float ratio = this.getMaxHealth() > 0.0f ? (this.getHealth() / this.getMaxHealth()) : 1.0f;
        int phase = SpiegelEncounterMath.computeFrierenEchoPhase(ratio);
        if (phase != getPhase()) {
            this.entityData.set(DATA_PHASE, phase);
            serverLevel.playSound(null, this.blockPosition(), ModCinematicSounds.QUAL_PHASE_TRANSITION.get(), SoundSource.HOSTILE, 1.6f, 1.15f);
        }

        if (this.staggerTicks > 0) {
            this.staggerTicks--;
        }
        int blindspot = getBlindspotTicks();
        if (blindspot > 0) {
            setBlindspotTicks(blindspot - 1);
        }
        if (this.heightOfMagicTelegraphRemaining > 0) {
            this.heightOfMagicTelegraphRemaining--;
            setTelegraphTicks(this.heightOfMagicTelegraphRemaining);
            if (this.heightOfMagicTelegraphRemaining == 0) {
                executeHeightOfMagicCrush(serverLevel);
                openBlindspotWindow(SpiegelEncounterMath.BLINDSPOT_WINDOW_TICKS);
            }
        }

        // Leash Echo within ARENA_RADIUS + 8 of its anchor/core so it cannot be lured into unloaded chunks
        if (this.tickCount % 20 == 0) {
            SpiegelCoreEntity core = resolveLinkedCore(serverLevel);
            if (core != null) {
                this.homePos = core.position();
            } else if (this.homePos == null) {
                this.homePos = this.position();
            }
            if (this.homePos != null && this.distanceToSqr(this.homePos) > ARENA_LEASH_RADIUS * ARENA_LEASH_RADIUS) {
                Vec3 back = this.homePos.add(3.5d, 1.5d, 0.0d);
                if (!serverLevel.noCollision(this, this.getBoundingBox().move(back.subtract(this.position())))) {
                    back = this.homePos.add(0.0d, 1.5d, 0.0d);
                }
                this.teleportTo(back.x, back.y, back.z);
                this.setDeltaMovement(Vec3.ZERO);
            }
        }

        // Keep boss bar synced
        this.bossEvent.setProgress(Math.max(0.0f, Math.min(1.0f, ratio)));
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
    public void die(DamageSource cause) {
        super.die(cause);
        this.bossEvent.removeAllPlayers();
        if (this.level() instanceof ServerLevel sl) {
            SpiegelCoreEntity core = resolveLinkedCore(sl);
            if (core != null) {
                core.onFrierenEchoDefeated();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EchoPhase", getPhase());
        tag.putInt("BlindspotWindowId", this.blindspotWindowId);
        tag.putInt("BlindspotTicks", getBlindspotTicks());
        if (this.homePos != null) {
            tag.putDouble("HomeX", this.homePos.x);
            tag.putDouble("HomeY", this.homePos.y);
            tag.putDouble("HomeZ", this.homePos.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("EchoPhase")) {
            this.entityData.set(DATA_PHASE, Math.max(1, Math.min(3, tag.getInt("EchoPhase"))));
        }
        this.blindspotWindowId = tag.getInt("BlindspotWindowId");
        setBlindspotTicks(tag.getInt("BlindspotTicks"));
        if (tag.contains("HomeX")) {
            this.homePos = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        }
        setSlimModel(true);
        setFrierenEchoVisual(true);
    }
}
