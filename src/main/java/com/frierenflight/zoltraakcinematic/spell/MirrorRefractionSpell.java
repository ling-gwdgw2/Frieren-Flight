// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSounds;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Mirror Refraction ({@code zoltraak_cinematic:mirror_refraction}):
 * Instant tactical water-mirror parry crafted from Spiegel Crystal Shards.
 * Summons a short-lived water-mirror pane in front of the caster that reflects hostile
 * projectiles and Zoltraak beams back at their caster with boosted damage, or parries melee strikes.
 */
public class MirrorRefractionSpell extends AbstractSpell {

    private final ResourceLocation spellId =
            ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "mirror_refraction");

    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(ModCinematicSchools.ORDINARY_MAGIC_RESOURCE)
            .setMaxLevel(5)
            .setCooldownSeconds(9.0)
            .setAllowCrafting(false)
            .build();

    public MirrorRefractionSpell() {
        this.baseManaCost = 55;
        this.manaCostPerLevel = 10;
        this.baseSpellPower = 10;
        this.spellPowerPerLevel = 2;
        this.castTime = 0;
    }

    @Override
    public ResourceLocation getSpellResource() {
        return this.spellId;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return this.defaultConfig;
    }

    @Override
    public CastType getCastType() {
        return CastType.INSTANT;
    }

    @Override
    public boolean allowLooting() {
        return false;
    }

    @Override
    public boolean allowCrafting() {
        return false;
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return SpellAnimations.SELF_CAST_ANIMATION;
    }

    @Override
    public AnimationHolder getCastFinishAnimation() {
        return AnimationHolder.none();
    }

    @Override
    public CastResult canBeCastedBy(int spellLevel, CastSource castSource, MagicData magicData, Player player) {
        if (player != null && player.isCreative()) {
            return new CastResult(CastResult.Type.SUCCESS);
        }
        return super.canBeCastedBy(spellLevel, castSource, magicData, player);
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, MagicData playerMagicData) {
        if (!SpellRuleChecks.canCastGeneralSpell(level, entity)) {
            return false;
        }
        return super.checkPreCastConditions(level, spellLevel, entity, playerMagicData);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource castSource, MagicData playerMagicData) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            int duration = MirrorSpellMath.computeRefractionDurationTicks(
                    spellLevel, MirrorSpellMath.DEFAULT_REFRACTION_BASE_TICKS);
            MirrorRefractionEntity existing = MirrorRefractionEntity.findActiveFor(caster);
            if (existing != null) {
                existing.refresh(spellLevel, duration);
            } else {
                serverLevel.addFreshEntity(MirrorRefractionEntity.create(serverLevel, caster, spellLevel, duration));
            }
            serverLevel.playSound(null, caster.blockPosition(), ModCinematicSounds.MIRROR_REFRACTION_CAST.get(), SoundSource.PLAYERS, 1.4f, 1.0f);
        }
        super.onCast(level, spellLevel, caster, castSource, playerMagicData);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        float durationSec = MirrorSpellMath.computeRefractionDurationTicks(
                spellLevel, MirrorSpellMath.DEFAULT_REFRACTION_BASE_TICKS) / 20.0f;
        float reflectMult = MirrorSpellMath.computeRefractionMultiplier(
                spellLevel, ZoltraakCinematicConfig.getMirrorRefractionReflectMultiplier());
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.mirror_refraction_duration", Utils.stringTruncation(durationSec, 1)),
                Component.translatable("ui.zoltraak_cinematic.mirror_refraction_multiplier", Utils.stringTruncation(reflectMult, 2))
        );
    }
}
