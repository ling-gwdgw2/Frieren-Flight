// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Abstract base class for all 12 spells in the Standalone Zoltraak Arcane Core (Zero Iron's Spells).
 * Supports {@code INSTANT}, {@code CONTINUOUS}, {@code LONG}, {@code RECAST}, and {@code HOLD_RMB_CONVERGENT}
 * execution models uniformly for players and {@link com.frierenflight.zoltraakcinematic.arcane.entity.ArcaneSpellcasterMob}s.
 */
public abstract class ArcaneSpell {

    protected int baseManaCost = 40;
    protected int manaCostPerLevel = 5;
    protected int baseSpellPower = 10;
    protected int spellPowerPerLevel = 2;
    protected int baseCooldownTicks = 100;
    protected int baseCastTimeTicks = 0;
    protected int maxLevel = 10;
    protected boolean allowCrafting = true;
    protected boolean allowLooting = true;
    protected boolean enabled = true;

    protected ArcaneSpell() {}

    public abstract Identifier getSpellId();

    public String getSpellIdString() {
        return getSpellId().toString();
    }

    public abstract ArcaneSchool getSchool();

    public abstract ArcaneRarity getMinRarity();

    public abstract ArcaneCastType getCastType();

    public int getMaxLevel() {
        return Math.max(1, this.maxLevel);
    }

    public int getBaseManaCost() {
        return this.baseManaCost;
    }

    public int getManaCostPerLevel() {
        return this.manaCostPerLevel;
    }

    public int getManaCost(int spellLevel) {
        return ArcaneCoreMath.computeManaCost(this.baseManaCost, this.manaCostPerLevel, spellLevel);
    }

    public int getBaseSpellPower() {
        return this.baseSpellPower;
    }

    public int getSpellPowerPerLevel() {
        return this.spellPowerPerLevel;
    }

    public int getBaseCooldownTicks() {
        return Math.max(0, this.baseCooldownTicks);
    }

    public int getCooldownTicks(int spellLevel) {
        return getBaseCooldownTicks();
    }

    public int getBaseCastTimeTicks() {
        return Math.max(0, this.baseCastTimeTicks);
    }

    public int getCastTime(int spellLevel) {
        return getBaseCastTimeTicks();
    }

    /**
     * Effective cast time in ticks after applying the caster's {@code CAST_TIME_REDUCTION} attribute.
     * Continuous channel durations are intentionally not shortened so players keep full channel duration.
     */
    public int getEffectiveCastTime(int spellLevel, @Nullable LivingEntity caster) {
        int raw = getCastTime(spellLevel);
        if (raw <= 0 || getCastType() == ArcaneCastType.CONTINUOUS) {
            return raw;
        }
        double ctr = 1.0d;
        if (caster != null && caster.getAttributes().hasAttribute(ModCinematicAttributes.CAST_TIME_REDUCTION)) {
            ctr = caster.getAttributeValue(ModCinematicAttributes.CAST_TIME_REDUCTION);
        }
        return ArcaneCoreMath.computeEffectiveCastTimeTicks(raw, ctr);
    }

    /**
     * Total cast stages for {@link ArcaneCastType#RECAST} spells (e.g. {@code 2} for {@code mirror_clone}).
     */
    public int getRecastCount(int spellLevel, @Nullable LivingEntity entity) {
        return getCastType() == ArcaneCastType.RECAST ? 2 : 0;
    }

    /**
     * Computes scaled spell power from base power, level scaling, global {@code SPELL_POWER},
     * and this spell's school spell power attribute.
     */
    public float getSpellPower(int spellLevel, @Nullable Entity caster) {
        double globalPower = 1.0d;
        double schoolPower = 1.0d;
        if (caster instanceof LivingEntity living) {
            if (living.getAttributes().hasAttribute(ModCinematicAttributes.SPELL_POWER)) {
                globalPower = living.getAttributeValue(ModCinematicAttributes.SPELL_POWER);
            }
            ArcaneSchool school = getSchool();
            if (school != null && school.spellPowerAttribute() != null
                    && living.getAttributes().hasAttribute(school.spellPowerAttribute())) {
                schoolPower = living.getAttributeValue(school.spellPowerAttribute());
            }
        }
        return ArcaneCoreMath.computeEffectiveSpellPower(
                this.baseSpellPower,
                this.spellPowerPerLevel,
                spellLevel,
                globalPower,
                schoolPower
        );
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public boolean allowCrafting() {
        return this.allowCrafting;
    }

    public boolean allowLooting() {
        return this.allowLooting;
    }

    public Optional<SoundEvent> getCastStartSound() {
        return Optional.empty();
    }

    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.empty();
    }

    public String getTranslationKey() {
        Identifier id = getSpellId();
        return "spell." + id.getNamespace() + "." + id.getPath();
    }

    public MutableComponent getDisplayName() {
        return Component.translatable(getTranslationKey());
    }

    /**
     * High-level eligibility check (enabled, cooldown, mana, creative bypass).
     */
    public boolean canCast(
            Level level,
            int spellLevel,
            LivingEntity caster,
            ArcaneCastSource source,
            @Nullable ArcanePlayerData data
    ) {
        if (!isEnabled() || caster == null || !caster.isAlive()) {
            return false;
        }
        if (caster instanceof Player player) {
            if (player.isSpectator()) {
                return false;
            }
            if (player.isCreative()) {
                return true;
            }
        }
        if (data != null) {
            boolean isRecast = data.hasRecast(getSpellId());
            if (!isRecast && source != ArcaneCastSource.SCROLL && data.isOnCooldown(getSpellId())) {
                return false;
            }
            if (!isRecast && source != ArcaneCastSource.SCROLL && data.getMana() + 1.0e-4f < getManaCost(spellLevel)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Subclass-specific pre-cast rule check (dimension restrictions, level entity caps, recast target validation).
     */
    public boolean checkPreCastConditions(
            Level level,
            int spellLevel,
            LivingEntity entity,
            @Nullable ArcanePlayerData data
    ) {
        return true;
    }

    /**
     * Entry point for item-driven cast initiation (Grimoire / Staff / Scroll).
     * {@code HOLD_RMB_CONVERGENT} spells override this to open their hold-charge stance directly.
     */
    public boolean attemptInitiateCast(
            ItemStack stack,
            int spellLevel,
            Level level,
            Player player,
            ArcaneCastSource castSource,
            boolean triggerCooldown
    ) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        return ArcaneServices.get().tryInitiateCast(serverPlayer, this, spellLevel, castSource, stack, triggerCooldown);
    }

    /**
     * Executes the primary spell effect (called immediately for {@code INSTANT}, on channel start for
     * {@code CONTINUOUS} if desired, or on cast completion for {@code LONG}/{@code RECAST}).
     */
    public void onCast(
            Level level,
            int spellLevel,
            LivingEntity entity,
            ArcaneCastSource castSource,
            @Nullable ArcanePlayerData data
    ) {
        // Subclasses implement spell effect here
    }

    /**
     * Executes stage 2+ of a {@link ArcaneCastType#RECAST} spell when the player triggers the spell
     * while an active recast entry exists in {@link ArcaneRecastTracker}.
     */
    public void onRecast(
            ServerLevel level,
            int spellLevel,
            ServerPlayer player,
            ArcaneRecastTracker.RecastEntry entry,
            ArcanePlayerData data
    ) {
        onCast(level, spellLevel, player, ArcaneCastSource.SPELLBOOK, data);
    }

    /**
     * Invoked when an active recast entry finishes (all recasts consumed, expired, or cancelled).
     */
    public void onRecastFinished(
            ServerPlayer player,
            ArcaneRecastTracker.RecastEntry entry,
            ArcaneRecastTracker.ExpiryReason reason
    ) {
        // Optional subclass cleanup (e.g. dismissing orphaned Mirror Clone on timer expiry)
    }

    /**
     * Invoked every server tick while this spell is charging ({@code LONG}) or channeling ({@code CONTINUOUS}).
     */
    public void onServerCastTick(
            Level level,
            int spellLevel,
            LivingEntity entity,
            @Nullable ArcanePlayerData data
    ) {
        // Optional subclass per-tick cast logic
    }

    /**
     * Invoked when a {@code LONG} or {@code CONTINUOUS} cast finishes or is interrupted/cancelled.
     */
    public void onCastComplete(
            Level level,
            int spellLevel,
            LivingEntity entity,
            @Nullable ArcanePlayerData data,
            boolean cancelled
    ) {
        // Optional subclass cleanup
    }

    public DamageSource getDamageSource(Entity caster) {
        return getDamageSource(caster, caster);
    }

    public DamageSource getDamageSource(Entity directEntity, Entity caster) {
        Level level = directEntity != null ? directEntity.level() : (caster != null ? caster.level() : null);
        if (level == null) {
            throw new IllegalStateException("Cannot build DamageSource for " + getSpellId() + " without a Level");
        }
        return ArcaneDamageResolver.createSpellDamageSource(level, this, directEntity, caster);
    }

    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        return Collections.emptyList();
    }
}
