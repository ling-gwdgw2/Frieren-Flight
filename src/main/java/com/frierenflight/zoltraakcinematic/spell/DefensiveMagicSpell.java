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
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Defensive Magic (Ordinary Magic).
 * Deploys an instant hexagonal directional shield (or 360-degree geodesic dome when sneaking)
 * that absorbs incoming projectiles, beams, and melee hits while allowing offensive casting.
 */
public class DefensiveMagicSpell extends ArcaneSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "defense");

    public DefensiveMagicSpell() {
        this.baseManaCost = 60;
        this.manaCostPerLevel = 6;
        this.baseSpellPower = 40;
        this.spellPowerPerLevel = 8; // Lv.1 = 40 (Dome 30), Lv.10 = 112 (Dome 84), scales with Spell Power
        this.baseCooldownTicks = 200; // 10.0s
        this.baseCastTimeTicks = 0; // Instant deployment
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
        return ArcaneRarity.UNCOMMON;
    }

    @Override
    public ArcaneCastType getCastType() {
        return ArcaneCastType.INSTANT;
    }

    public int getDurationTicks(int spellLevel, @Nullable LivingEntity caster) {
        int baseDuration = ZoltraakCinematicConfig.getBarrierDurationTicks();
        return baseDuration + (Math.max(1, spellLevel) - 1) * 18; // 12.0s at Lv.1 scaling to 20.1s at Lv.10
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity entity, @Nullable ArcanePlayerData data) {
        return SpellRuleChecks.canCastGeneralSpell(level, entity)
                && super.checkPreCastConditions(level, spellLevel, entity, data);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, ArcaneCastSource castSource, @Nullable ArcanePlayerData data) {
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            DefenseBarrierEntity existing = DefenseBarrierEntity.find(caster);
            int mode = caster.isCrouching() ? DefenseBarrierEntity.MODE_DOME : DefenseBarrierEntity.MODE_DIRECTIONAL;
            // 360-degree Dome trades 25% total absorption capacity for omnidirectional coverage.
            float modeScale = (mode == DefenseBarrierEntity.MODE_DOME) ? 0.75f : 1.0f;
            float capacity = getSpellPower(spellLevel, caster) * modeScale;
            int duration = getDurationTicks(spellLevel, caster);

            if (existing == null) {
                serverLevel.addFreshEntity(DefenseBarrierEntity.create(serverLevel, caster, capacity, mode, duration));
            } else {
                existing.refresh(capacity, mode, duration);
            }
        }
        super.onCast(level, spellLevel, caster, castSource, data);
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float shieldCapacity = getSpellPower(spellLevel, caster) * (float) ZoltraakCinematicConfig.getBarrierHpScale();
        float domeCapacity = shieldCapacity * 0.75f;
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.defense_capacity",
                        ArcaneCoreMath.formatDecimal(shieldCapacity, 1) + " / Dome " + ArcaneCoreMath.formatDecimal(domeCapacity, 1)),
                Component.translatable("ui.zoltraak_cinematic.defense_duration",
                        ArcaneCoreMath.formatDecimal(getDurationTicks(spellLevel, caster) / 20.0d, 1))
        );
    }
}
