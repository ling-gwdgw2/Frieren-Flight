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
 * Zoltraak: Frieren Blast (Ordinary Offensive Magic).
 * Fires a high-velocity piercing photon beam with impact shockwave and dynamic lighting.
 */
public class ZoltraakCinematicSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "zoltraak");

    public ZoltraakCinematicSpell() {
        this.baseManaCost = 45;
        this.manaCostPerLevel = 5;
        this.baseSpellPower = 14;
        this.spellPowerPerLevel = 2;
        this.baseCooldownTicks = 120; // 6.0s
        this.baseCastTimeTicks = 0;
        this.maxLevel = 10;
        this.allowCrafting = true;
        this.allowLooting = true;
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
            float range = (float) ZoltraakCinematicConfig.getBeamRange();

            ZoltraakCinematicBeamEntity beam = new ZoltraakCinematicBeamEntity(serverLevel, entity, damage, range);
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
                Component.translatable("ui.zoltraak_cinematic.radius", ArcaneCoreMath.formatDecimal(ZoltraakCinematicConfig.getBeamSplashRadius(), 1))
        );
    }
}
