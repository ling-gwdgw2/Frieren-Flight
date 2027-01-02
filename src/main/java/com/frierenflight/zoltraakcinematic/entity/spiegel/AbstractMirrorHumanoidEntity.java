// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity.spiegel;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneDamageResolver;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.entity.ArcaneSpellcasterMob;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import net.minecraft.core.UUIDUtil;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Shared humanoid mirror-construct base for {@link MirrorCloneEntity} and {@link FrierenEchoEntity}.
 * Extends {@link ArcaneSpellcasterMob} (Zero ISS, Zero GeckoLib).
 */
public abstract class AbstractMirrorHumanoidEntity extends ArcaneSpellcasterMob implements Enemy {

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

    protected AbstractMirrorHumanoidEntity(EntityType<? extends ArcaneSpellcasterMob> entityType, Level level) {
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
                    if (ZoltraakCinematicConfig.isProtectAllies()
                            && ArcaneDamageResolver.isFriendlyFireBetween(owner, attacker)) {
                        return true;
                    }
                    if (owner instanceof Player op
                            && attacker instanceof Player ap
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
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        if (source != null && isAlliedMirrorSource(source.getEntity())) {
            return false;
        }
        return super.hurtServer(serverLevel, source, amount);
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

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
        return SoundEvents.GLASS.breakSound().map(net.minecraft.core.Holder::value).orElse(SoundEvents.AMETHYST_BLOCK_CHIME);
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

    public void safeInitiateCastSpell(@Nullable ArcaneSpell spell, int level) {
        if (spell == null || !spell.isEnabled() || this.level().isClientSide()) {
            return;
        }
        try {
            this.initiateCastSpell(spell, Math.max(1, level));
        } catch (Throwable ignored) {
            // Skip player-only spells safely without disturbing server ticks
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.linkedCoreUuid != null) {
            output.store("LinkedCoreUuid", UUIDUtil.CODEC, this.linkedCoreUuid);
        }
        if (this.ownerPlayerUuid != null) {
            output.store("OwnerPlayerUuid", UUIDUtil.CODEC, this.ownerPlayerUuid);
        }
        String copiedUuid = getCopiedPlayerUuidString();
        if (!copiedUuid.isEmpty()) {
            output.putString("CopiedPlayerUuid", copiedUuid);
        }
        String copiedName = getCopiedPlayerName();
        if (!copiedName.isEmpty()) {
            output.putString("CopiedPlayerName", copiedName);
        }
        output.putBoolean("SlimModel", isSlimModel());
        output.putBoolean("PlayerSummoned", isPlayerSummoned());
        output.putBoolean("FrierenEchoVisual", isFrierenEchoVisual());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.linkedCoreUuid = input.read("LinkedCoreUuid", UUIDUtil.CODEC).orElse(null);
        this.ownerPlayerUuid = input.read("OwnerPlayerUuid", UUIDUtil.CODEC).orElse(null);
        String copiedUuid = input.getStringOr("CopiedPlayerUuid", "");
        String copiedName = input.getStringOr("CopiedPlayerName", "");
        this.entityData.set(DATA_COPIED_UUID, copiedUuid);
        this.entityData.set(DATA_COPIED_NAME, copiedName);
        setSlimModel(input.getBooleanOr("SlimModel", false));
        setPlayerSummoned(input.getBooleanOr("PlayerSummoned", false) || this.ownerPlayerUuid != null);
        setFrierenEchoVisual(input.getBooleanOr("FrierenEchoVisual", false));
    }
}
