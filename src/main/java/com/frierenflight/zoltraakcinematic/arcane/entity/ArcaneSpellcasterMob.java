// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.entity;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastType;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCastState;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCooldowns;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Standalone spellcasting mob base replacing Iron's Spells {@code AbstractSpellCastingMob}
 * for {@code QualBossEntity}, {@code FrierenEchoEntity}, and {@code MirrorCloneEntity}.
 *
 * <p>Manages active cast ticking ({@code INSTANT}, {@code CONTINUOUS}, {@code LONG}), per-mob
 * spell cooldowns, spell power attributes, and synced {@link SynchedEntityData} cast state
 * for client animation renderers with zero third-party dependencies.</p>
 */
public abstract class ArcaneSpellcasterMob extends PathfinderMob {

    private static final EntityDataAccessor<Boolean> DATA_IS_CASTING =
            SynchedEntityData.defineId(ArcaneSpellcasterMob.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_CASTING_SPELL_ID =
            SynchedEntityData.defineId(ArcaneSpellcasterMob.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_CASTING_SPELL_LEVEL =
            SynchedEntityData.defineId(ArcaneSpellcasterMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CAST_ANIMATION_STATE =
            SynchedEntityData.defineId(ArcaneSpellcasterMob.class, EntityDataSerializers.INT);

    private final ArcanePlayerData mobArcaneData = new ArcanePlayerData();

    protected ArcaneSpellcasterMob(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.mobArcaneData.setMana(10000.0f);
    }

    public static AttributeSupplier.Builder createSpellcasterAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(ModCinematicAttributes.MAX_MANA, 1000.0d)
                .add(ModCinematicAttributes.MANA_REGEN, 1.0d)
                .add(ModCinematicAttributes.SPELL_POWER, 1.0d)
                .add(ModCinematicAttributes.CAST_TIME_REDUCTION, 1.0d)
                .add(ModCinematicAttributes.COOLDOWN_REDUCTION, 1.0d)
                .add(ModCinematicAttributes.SPELL_RESIST, 1.0d)
                .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, 1.0d)
                .add(ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST, 1.0d)
                .add(ModCinematicAttributes.BLACK_HOLE_SPELL_POWER, 1.0d)
                .add(ModCinematicAttributes.BLACK_HOLE_MAGIC_RESIST, 1.0d);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_IS_CASTING, false);
        builder.define(DATA_CASTING_SPELL_ID, "");
        builder.define(DATA_CASTING_SPELL_LEVEL, 0);
        builder.define(DATA_CAST_ANIMATION_STATE, 0);
    }

    @Override
    protected void customServerAiStep(ServerLevel serverLevel) {
        super.customServerAiStep(serverLevel);
        tickSpellCasting(serverLevel);
    }

    protected void tickSpellCasting(ServerLevel serverLevel) {
        this.mobArcaneData.getCooldowns().tick();

        if (!this.mobArcaneData.isCasting()) {
            if (this.entityData.get(DATA_IS_CASTING)) {
                syncCastingData(false, "", 0);
            }
            return;
        }

        if (!this.isAlive()) {
            cancelCast();
            return;
        }

        ArcaneCastState castState = this.mobArcaneData.getActiveCast();
        ArcaneSpell spell = ArcaneRegistries.getSpell(castState.getSpellId());
        if (spell == null || !spell.isEnabled()) {
            cancelCast();
            return;
        }

        int castLevel = castState.getSpellLevel();
        boolean continuous = castState.isContinuous();
        spell.onServerCastTick(serverLevel, castLevel, this, this.mobArcaneData);

        ArcaneCastState.TickOutcome outcome = castState.tick();
        if (outcome == ArcaneCastState.TickOutcome.COMPLETE) {
            castState.reset();
            syncCastingData(false, "", 0);
            if (!continuous) {
                spell.onCast(serverLevel, castLevel, this, ArcaneCastSource.MOB, this.mobArcaneData);
                playMobSound(serverLevel, spell.getCastFinishSound());
            }
            spell.onCastComplete(serverLevel, castLevel, this, this.mobArcaneData, false);
            int cd = spell.getCooldownTicks(castLevel);
            if (cd > 0) {
                this.mobArcaneData.addCooldown(spell.getSpellId(), cd);
            }
        }
    }

    /**
     * Initiates a spell cast on the server for this mob.
     * Supports {@code INSTANT}, {@code CONTINUOUS}, and {@code LONG} spells cleanly.
     */
    public void initiateCastSpell(@Nullable ArcaneSpell spell, int spellLevel) {
        if (spell == null || !spell.isEnabled() || !(this.level() instanceof ServerLevel serverLevel) || !this.isAlive()) {
            return;
        }
        int clampedLevel = Math.max(1, Math.min(spell.getMaxLevel(), spellLevel));
        if (this.mobArcaneData.isCasting()) {
            cancelCast();
        }
        if (!spell.checkPreCastConditions(serverLevel, clampedLevel, this, this.mobArcaneData)) {
            return;
        }

        ArcaneCastType type = spell.getCastType();
        int effectiveCastTicks = spell.getEffectiveCastTime(clampedLevel, this);

        if (type == ArcaneCastType.INSTANT
                || type == ArcaneCastType.HOLD_RMB_CONVERGENT
                || (type != ArcaneCastType.CONTINUOUS && effectiveCastTicks <= 0)) {
            playMobSound(serverLevel, spell.getCastStartSound());
            spell.onCast(serverLevel, clampedLevel, this, ArcaneCastSource.MOB, this.mobArcaneData);
            playMobSound(serverLevel, spell.getCastFinishSound());
            int cd = spell.getCooldownTicks(clampedLevel);
            if (cd > 0) {
                this.mobArcaneData.addCooldown(spell.getSpellId(), cd);
            }
            return;
        }

        boolean continuous = (type == ArcaneCastType.CONTINUOUS);
        int duration = continuous ? Math.max(1, spell.getCastTime(clampedLevel)) : Math.max(1, effectiveCastTicks);
        this.mobArcaneData.getActiveCast().startCast(spell.getSpellIdString(), clampedLevel, duration, continuous);
        syncCastingData(true, spell.getSpellIdString(), clampedLevel);
        playMobSound(serverLevel, spell.getCastStartSound());

        if (continuous) {
            spell.onCast(serverLevel, clampedLevel, this, ArcaneCastSource.MOB, this.mobArcaneData);
        }
    }

    public void cancelCast() {
        if (!this.mobArcaneData.isCasting()) {
            syncCastingData(false, "", 0);
            return;
        }
        String spellId = this.mobArcaneData.getCastingSpellId();
        int castLevel = this.mobArcaneData.getCastingSpellLevel();
        this.mobArcaneData.getActiveCast().cancel();
        syncCastingData(false, "", 0);

        ArcaneSpell spell = ArcaneRegistries.getSpell(spellId);
        if (spell != null && !this.level().isClientSide()) {
            spell.onCastComplete(this.level(), castLevel, this, this.mobArcaneData, true);
        }
    }

    public boolean isCasting() {
        return this.level().isClientSide()
                ? this.entityData.get(DATA_IS_CASTING)
                : this.mobArcaneData.isCasting();
    }

    public String getCastingSpellIdString() {
        return this.level().isClientSide()
                ? this.entityData.get(DATA_CASTING_SPELL_ID)
                : this.mobArcaneData.getCastingSpellId();
    }

    @Nullable
    public Identifier getCastingSpellId() {
        String raw = getCastingSpellIdString();
        return (raw == null || raw.isEmpty()) ? null : Identifier.tryParse(raw);
    }

    public int getCastingSpellLevel() {
        return this.level().isClientSide()
                ? this.entityData.get(DATA_CASTING_SPELL_LEVEL)
                : this.mobArcaneData.getCastingSpellLevel();
    }

    public int getCastDuration() {
        return this.mobArcaneData.getCastDuration();
    }

    public int getCastDurationRemaining() {
        return this.mobArcaneData.getCastDurationRemaining();
    }

    public int getCastElapsed() {
        return this.mobArcaneData.getCastElapsed();
    }

    public int getCastAnimationState() {
        return this.entityData.get(DATA_CAST_ANIMATION_STATE);
    }

    public void setCastAnimationState(int state) {
        this.entityData.set(DATA_CAST_ANIMATION_STATE, state);
    }

    public ArcaneCooldowns getSpellCooldowns() {
        return this.mobArcaneData.getCooldowns();
    }

    public ArcanePlayerData getMobArcaneData() {
        return this.mobArcaneData;
    }

    public float getSpellPower(@Nullable ArcaneSpell spell, int spellLevel) {
        return spell == null ? 0.0f : spell.getSpellPower(spellLevel, this);
    }

    private void syncCastingData(boolean casting, String spellId, int level) {
        this.entityData.set(DATA_IS_CASTING, casting);
        this.entityData.set(DATA_CASTING_SPELL_ID, spellId == null ? "" : spellId);
        this.entityData.set(DATA_CASTING_SPELL_LEVEL, Math.max(0, level));
    }

    private void playMobSound(ServerLevel serverLevel, Optional<SoundEvent> soundOpt) {
        if (soundOpt != null && soundOpt.isPresent()) {
            serverLevel.playSound(null, this.blockPosition(), soundOpt.get(), SoundSource.HOSTILE, 1.0f, 1.0f);
        }
    }
}
