// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Corrupted Rapid Barrage (Human-Killing Dark Matter Projectiles).
 * Fires rapid dark thorn projectiles that wither targets and bypass magical barriers.
 */
public class CorruptedBarrageSpell extends FernBarrageSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "corrupted_barrage");

    public CorruptedBarrageSpell() {
        super();
        // 18 mana per 10-tick deduct interval (~126 mana over 3.5s burst);
        // baseSpellPower is scaled by 0.01f per bolt (45 -> 0.45 dmg/bolt, ~50 dmg over 111 bolts + Wither + 1.5x barrier shred).
        this.baseManaCost = 18;
        this.manaCostPerLevel = 0;
        this.baseSpellPower = 45;
        this.spellPowerPerLevel = 0;
        this.baseCooldownTicks = 320; // 16.0s
        this.baseCastTimeTicks = 70;  // Continuous channel capped at 3.5 seconds (70 ticks -> ~111 bolts)
        this.maxLevel = 1;
        this.allowCrafting = false;
        this.allowLooting = false;
    }

    @Override
    public Identifier getSpellId() {
        return ID;
    }

    @Override
    protected int getColorTheme() {
        return 1; // 1 = HUMAN_KILLING / Dark Purple
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        float bulletDmg = getBulletDamage(spellLevel, caster) * (float) ZoltraakCinematicConfig.getBarrageDamageScale();
        float salvoDmg = bulletDmg * 24.0f;
        int estBolts = getEstimatedChannelBolts(spellLevel);
        float totalDmg = bulletDmg * estBolts;
        return List.of(
                Component.translatable("ui.zoltraak_cinematic.damage",
                        ArcaneCoreMath.formatDecimal(salvoDmg, 1) + " (" + ArcaneCoreMath.formatDecimal(bulletDmg, 2) + "x24)"),
                Component.translatable("ui.zoltraak_cinematic.barrage_total",
                        ArcaneCoreMath.formatDecimal(totalDmg, 1), estBolts),
                Component.translatable("spell.zoltraak_cinematic.barrage_rate", "24x Sequential Dark Thorns"),
                Component.translatable("spell.zoltraak_cinematic.corrupted_barrage.perk")
        );
    }
}
