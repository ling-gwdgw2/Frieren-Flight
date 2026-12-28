// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Corrupted Rapid Barrage (Human-Killing Dark Matter Projectiles).
 * Fires rapid dark thorn projectiles that wither targets and bypass magical barriers.
 */
public class CorruptedBarrageSpell extends FernBarrageSpell {
    private final ResourceLocation spellId = ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "corrupted_barrage");
    private final DefaultConfig defaultConfig = new DefaultConfig()
            .setMinRarity(SpellRarity.EPIC)
            .setSchoolResource(com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools.ORDINARY_MAGIC_RESOURCE)
            .setMaxLevel(1)
            .setCooldownSeconds(16.0)
            .setAllowCrafting(false)
            .build();

    public CorruptedBarrageSpell() {
        super();
        // 18 mana per 10-tick ISS deduct interval (~126 mana over 3.5s burst); 36 mana needed on Tick 0.
        // baseSpellPower is scaled by 0.01f per bolt (45 -> 0.45 dmg/bolt, ~50 dmg over 111 bolts + Wither + 1.5x barrier shred).
        this.baseManaCost = 18;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 45;
        this.spellPowerPerLevel = 0;
        this.castTime = 70; // Continuous channel capped at 3.5 seconds (70 ticks -> ~111 bolts)
    }

    @Override
    public ResourceLocation getSpellResource() {
        return spellId;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return defaultConfig;
    }

    @Override
    public boolean allowLooting() {
        return false;
    }

    @Override
    protected int getColorTheme() {
        return 1; // 1 = HUMAN_KILLING / Dark Purple
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        // Scale strictly for tooltip display; ZoltraakBarrageProjectileEntity multiplies barrageDamageScale on hit.
        float bulletDmg = getBulletDamage(spellLevel, caster)
                * (float) com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getBarrageDamageScale();
        float salvoDmg = bulletDmg * 24.0f;
        int estBolts = getEstimatedChannelBolts(spellLevel);
        float totalDmg = bulletDmg * estBolts;
        return List.of(
                Component.translatable("ui.irons_spellbooks.damage", Utils.stringTruncation(salvoDmg, 1) + " (" + Utils.stringTruncation(bulletDmg, 2) + "x24)"),
                Component.translatable("ui.zoltraak_cinematic.barrage_total", Utils.stringTruncation(totalDmg, 1), estBolts),
                Component.translatable("spell.zoltraak_cinematic.barrage_rate", "24x Sequential Dark Thorns"),
                Component.translatable("spell.zoltraak_cinematic.corrupted_barrage.perk")
        );
    }
}
