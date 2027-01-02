// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastType;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRarity;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSchool;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Mirror Refraction ({@code zoltraak_cinematic:mirror_refraction}):
 * Instant tactical water-mirror parry crafted from Spiegel Crystal Shards.
 * Summons a short-lived water-mirror pane in front of the caster that reflects hostile
 * projectiles and Zoltraak beams back at their caster with boosted damage, or parries melee strikes.
 */
public class MirrorRefractionSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "mirror_refraction");

    public MirrorRefractionSpell() {
        this.baseManaCost = 55;
        this.manaCostPerLevel = 10;
        this.baseSpellPower = 10;
        this.spellPowerPerLevel = 2;
        this.baseCooldownTicks = 180; // 9.0s
        this.baseCastTimeTicks = 0;
        this.maxLevel = 5;
        this.allowCrafting = false;
        this.allowLooting = false;
    }

    @Override
    public Identifier getSpellId() {
        return ID;
    }

    @Override
    public ArcaneSchool getSchool() {
        return ModCinematicSchools.ORDINARY_MAGIC.get();
    }

    @Override
    public ArcaneRarity getMinRarity() {
        return ArcaneRarity.EPIC;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.INSTANT;
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        return SpellRuleChecks.canCastGeneralSpell(level, entity)
                && super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            int duration = MirrorSpellMath.computeRefractionDurationTicks(
                    spellLevel, MirrorSpellMath.DEFAULT_REFRACTION_BASE_TICKS);
            MirrorRefractionEntity existing = MirrorRefractionEntity.findActiveFor(caster);
            if (existing != null) {
                existing.refresh(spellLevel, duration);
            } else {
                serverLevel.addFreshEntity(MirrorRefractionEntity.create(serverLevel, caster, spellLevel, duration));
            }
            serverLevel.playSound(null, caster.blockPosition(),
                    ModCinematicSounds.MIRROR_REFRACTION_CAST.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
        }
        super.onCast(level, spellLevel, caster, castSource, data);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float durationSec = MirrorSpellMath.computeRefractionDurationTicks(
                spellLevel, MirrorSpellMath.DEFAULT_REFRACTION_BASE_TICKS) / 20.0f;
        float reflectMult = MirrorSpellMath.computeRefractionMultiplier(
                spellLevel, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier());
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.mirror_refraction_duration", ArcaneCoreMath.formatDecimal(durationSec, 1)),
                Component.translatable("ui.zoltraak_cinematic.mirror_refraction_multiplier", ArcaneCoreMath.formatDecimal(reflectMult, 2))
        );
    }
}
