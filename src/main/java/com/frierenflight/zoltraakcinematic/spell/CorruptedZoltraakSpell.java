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
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Corrupted Zoltraak (Human-Killing Magic - Qual's Original Curse).
 * Heavy abyssal beam with Event-Horizon Dark Void &amp; Electric Magenta aesthetics.
 * Inflicts Wither, 1.5x barrier shred, and armor-piercing damage.
 */
public class CorruptedZoltraakSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "corrupted_zoltraak");

    public CorruptedZoltraakSpell() {
        this.baseManaCost = 60;
        this.manaCostPerLevel = 6;
        this.baseSpellPower = 18;
        this.spellPowerPerLevel = 2;
        this.baseCooldownTicks = 150; // 7.5s
        this.baseCastTimeTicks = 0;
        this.maxLevel = 10;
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
    public void onCast(Level level, int spellLevel, LivingEntity entity, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            float damage = getSpellPower(spellLevel, entity);
            Vec3 spawnPos = ZoltraakCinematicBeamEntity.getStaffAnchorPos(entity);
            boolean isLarge = entity instanceof QualBossEntity qualBoss
                    && qualBoss.getPhase() >= 4
                    && qualBoss.getRandom().nextFloat() < 0.30f;
            float range = (float) (isLarge
                    ? ZoltraakCinematicConfig.getGreatBeamRange()
                    : ZoltraakCinematicConfig.getBeamRange());

            // Spawns Beam with Color Theme 1 (HUMAN_KILLING / Dark Purple)
            ZoltraakCinematicBeamEntity beam = new ZoltraakCinematicBeamEntity(serverLevel, entity, damage, range, 1);
            if (isLarge) {
                beam.setMode(ZoltraakMode.LARGE);
            }
            beam.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            beam.setYRot(Mth.wrapDegrees(entity.getYRot()));
            beam.setXRot(Math.clamp(entity.getXRot(), -90.0f, 90.0f));
            serverLevel.addFreshEntity(beam);
        }
        super.onCast(level, spellLevel, entity, castSource, data);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float scaledDamage = getSpellPower(spellLevel, caster) * (float) ZoltraakCinematicConfig.getBeamDamageScale();
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.damage", ArcaneCoreMath.formatDecimal(scaledDamage, 1)),
                Component.translatable("ui.zoltraak_cinematic.distance", ArcaneCoreMath.formatDecimal(ZoltraakCinematicConfig.getBeamRange(), 1)),
                Component.translatable("ui.zoltraak_cinematic.radius", ArcaneCoreMath.formatDecimal(ZoltraakCinematicConfig.getBeamSplashRadius(), 1)),
                Component.translatable("spell.zoltraak_cinematic.corrupted_zoltraak.perk")
        );
    }
}
