// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.entity.mobs.abstract_spell_casting_mob.AbstractSpellCastingMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Shared humanoid mirror-construct base for {@link MirrorCloneEntity} and {@link FrierenEchoEntity}.
 * Inherits {@link AbstractSpellCastingMob} (for full cross-loader Iron's Spells casting support)
 * without importing any GeckoLib packages, and renders via vanilla {@code HumanoidMobRenderer} +
 * {@code PlayerModel}.
 */
public abstract class AbstractMirrorHumanoidEntity extends AbstractSpellCastingMob implements Enemy {

    private static final EntityDataAccessor<String> DATA_COPIED_UUID =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_COPIED_NAME =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_SLIM_MODEL =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BLINDSPOT_TICKS =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PLAYER_SUMMONED =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_TELEGRAPH_TICKS =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FRIEREN_ECHO =
            SynchedEntityData.defineId(AbstractMirrorHumanoidEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    protected UUID linkedCoreUuid;
    @Nullable
    protected UUID ownerPlayerUuid;

    protected AbstractMirrorHumanoidEntity(EntityType<? extends AbstractSpellCastingMob> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COPIED_UUID, "");
        builder.define(DATA_COPIED_NAME, "");
        builder.define(DATA_SLIM_MODEL, false);
        builder.define(DATA_BLINDSPOT_TICKS, 0);
        builder.define(DATA_PLAYER_SUMMONED, false);
        builder.define(DATA_TELEGRAPH_TICKS, 0);
        builder.define(DATA_FRIEREN_ECHO, false);
    }

    public String getCopiedPlayerUuidString() {
        return this.entityData.get(DATA_COPIED_UUID);
    }

    @Nullable
    public UUID getCopiedPlayerUuid() {
        String raw = getCopiedPlayerUuidString();
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public void setCopiedPlayerIdentity(@Nullable UUID uuid, @Nullable String name, boolean slim) {
        this.entityData.set(DATA_COPIED_UUID, uuid == null ? "" : uuid.toString());
        this.entityData.set(DATA_COPIED_NAME, name == null ? "" : name);
        this.entityData.set(DATA_SLIM_MODEL, slim);
    }

    public String getCopiedPlayerName() {
        return this.entityData.get(DATA_COPIED_NAME);
    }

    public boolean isSlimModel() {
        return this.entityData.get(DATA_SLIM_MODEL);
    }

    protected void setSlimModel(boolean slim) {
        this.entityData.set(DATA_SLIM_MODEL, slim);
    }

    public int getBlindspotTicks() {
        return this.entityData.get(DATA_BLINDSPOT_TICKS);
    }

    public boolean isInBlindspot() {
        return getBlindspotTicks() > 0;
    }

    protected void setBlindspotTicks(int ticks) {
        this.entityData.set(DATA_BLINDSPOT_TICKS, Math.max(0, ticks));
    }

    public boolean isPlayerSummoned() {
        return this.entityData.get(DATA_PLAYER_SUMMONED);
    }

    protected void setPlayerSummoned(boolean playerSummoned) {
        this.entityData.set(DATA_PLAYER_SUMMONED, playerSummoned);
    }

    public int getTelegraphTicks() {
        return this.entityData.get(DATA_TELEGRAPH_TICKS);
    }

    protected void setTelegraphTicks(int ticks) {
        this.entityData.set(DATA_TELEGRAPH_TICKS, Math.max(0, ticks));
    }

    public boolean isFrierenEchoVisual() {
        return this.entityData.get(DATA_FRIEREN_ECHO);
    }

    protected void setFrierenEchoVisual(boolean frierenEcho) {
        this.entityData.set(DATA_FRIEREN_ECHO, frierenEcho);
    }

    @Nullable
    public UUID getLinkedCoreUuid() {
        return this.linkedCoreUuid;
    }

    public void setLinkedCoreUuid(@Nullable UUID coreUuid) {
        this.linkedCoreUuid = coreUuid;
    }

    @Nullable
    public UUID getOwnerPlayerUuid() {
        return this.ownerPlayerUuid;
    }

    public void setOwnerPlayerUuid(@Nullable UUID ownerUuid) {
        this.ownerPlayerUuid = ownerUuid;
        setPlayerSummoned(ownerUuid != null);
    }

    @Nullable
    public SpiegelCoreEntity resolveLinkedCore(ServerLevel serverLevel) {
        if (this.linkedCoreUuid == null) {
            return null;
        }
        Entity entity = serverLevel.getEntity(this.linkedCoreUuid);
        return (entity instanceof SpiegelCoreEntity core && core.isAlive()) ? core : null;
    }

    /**
     * Prevents hostile Spiegel clones/echoes from damaging each other or the crystal core,
     * and prevents player-summoned clones from being damaged by their own summoner.
     */
    public boolean isAlliedMirrorSource(@Nullable Entity attacker) {
        if (attacker == null || attacker == this) {
            return false;
        }
        if (isPlayerSummoned()) {
            if (this.ownerPlayerUuid != null && this.ownerPlayerUuid.equals(attacker.getUUID())) {
                return true;
            }
            if (attacker instanceof AbstractMirrorHumanoidEntity other && other.isPlayerSummoned()
                    && this.ownerPlayerUuid != null && this.ownerPlayerUuid.equals(other.ownerPlayerUuid)) {
                return true;
            }
            if (this.ownerPlayerUuid != null && this.level() instanceof ServerLevel sl) {
                Entity owner = sl.getEntity(this.ownerPlayerUuid);
                if (owner != null) {
                    if (attacker == owner || attacker.isAlliedTo(owner) || owner.isAlliedTo(attacker)) {
                        return true;
                    }
                    if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isProtectAllies()
                            && io.redspace.ironsspellbooks.damage.DamageSources.isFriendlyFireBetween(owner, attacker)) {
                        return true;
                    }
                    if (owner instanceof net.minecraft.world.entity.player.Player op
                            && attacker instanceof net.minecraft.world.entity.player.Player ap
                            && !op.canHarmPlayer(ap)) {
                        return true;
                    }
                }
            }
            return false;
        }
        if (attacker instanceof SpiegelCoreEntity) {
            return true;
        }
        if (attacker instanceof AbstractMirrorHumanoidEntity other && !other.isPlayerSummoned()) {
            return true;
        }
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source != null && isAlliedMirrorSource(source.getEntity())) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /**
     * Silent water-mirror constructs emit glass/water resonance instead of voice sounds.
     */
    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.AMETHYST_BLOCK_CHIME;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GLASS_BREAK;
    }

    public void faceTargetDirectly(@Nullable LivingEntity target) {
        if (target == null) {
            return;
        }
        double dx = target.getX() - this.getX();
        double dy = (target.getY() + target.getBbHeight() * 0.5d) - this.getEyeY();
        double dz = target.getZ() - this.getZ();
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.atan2(dz, dx) * (180.0d / Math.PI)) - 90.0f;
        float pitch = (float) (-(Math.atan2(dy, Math.max(0.001d, horiz)) * (180.0d / Math.PI)));
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYHeadRot(yaw);
        this.yBodyRot = yaw;
        this.setXRot(pitch);
        this.xRotO = pitch;
    }

    /**
     * Guards mob spell casting so third-party spells expecting a ServerPlayer never crash the server.
     */
    public void safeInitiateCastSpell(@Nullable AbstractSpell spell, int level) {
        if (spell == null || !spell.isEnabled() || this.level().isClientSide()) {
            return;
        }
        try {
            this.initiateCastSpell(spell, Math.max(1, level));
        } catch (Throwable ignored) {
            // Skip player-only third-party spells safely without disturbing server ticks
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.linkedCoreUuid != null) {
            tag.putUUID("LinkedCoreUuid", this.linkedCoreUuid);
        }
        if (this.ownerPlayerUuid != null) {
            tag.putUUID("OwnerPlayerUuid", this.ownerPlayerUuid);
        }
        String copiedUuid = getCopiedPlayerUuidString();
        if (!copiedUuid.isEmpty()) {
            tag.putString("CopiedPlayerUuid", copiedUuid);
        }
        String copiedName = getCopiedPlayerName();
        if (!copiedName.isEmpty()) {
            tag.putString("CopiedPlayerName", copiedName);
        }
        tag.putBoolean("SlimModel", isSlimModel());
        tag.putBoolean("PlayerSummoned", isPlayerSummoned());
        tag.putBoolean("FrierenEchoVisual", isFrierenEchoVisual());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.linkedCoreUuid = tag.hasUUID("LinkedCoreUuid") ? tag.getUUID("LinkedCoreUuid") : null;
        this.ownerPlayerUuid = tag.hasUUID("OwnerPlayerUuid") ? tag.getUUID("OwnerPlayerUuid") : null;
        String copiedUuid = tag.getString("CopiedPlayerUuid");
        String copiedName = tag.getString("CopiedPlayerName");
        this.entityData.set(DATA_COPIED_UUID, copiedUuid);
        this.entityData.set(DATA_COPIED_NAME, copiedName);
        setSlimModel(tag.getBoolean("SlimModel"));
        setPlayerSummoned(tag.getBoolean("PlayerSummoned") || this.ownerPlayerUuid != null);
        setFrierenEchoVisual(tag.getBoolean("FrierenEchoVisual"));
    }
}
