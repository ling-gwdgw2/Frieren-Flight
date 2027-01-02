// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/**
 * GargantuaScrollItem:
 * Tier 3 Endgame spell scroll bound to the Gargantua black hole singularity spell.
 * Can be used directly or inscribed into any Grimoire / Staff via {@code ArcaneGrimoireMenu}.
 */
public class GargantuaScrollItem extends BoundSpellScrollItem {

    public GargantuaScrollItem(Item.Properties properties) {
        super(
                properties,
                ModCinematicSpells.GARGANTUA,
                1,
                Rarity.EPIC,
                "item.zoltraak_cinematic.gargantua_scroll.desc",
                ChatFormatting.GOLD
        );
    }
}
