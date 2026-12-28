// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Tier 1 crafting catalyst and Scroll Forge focus for the Ordinary Magic school
 * (Defense, Flight, Zoltraak, Rapid Barrage). Replaces the punitive Nether Star
 * focus requirement so mid-game survival players can craft foundational spells.
 */
public class ArcaneManaCrystalItem extends Item {

    public ArcaneManaCrystalItem() {
        super(new Item.Properties()
                .stacksTo(64)
                .rarity(Rarity.UNCOMMON));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("item.zoltraak_cinematic.arcane_mana_crystal.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("item.zoltraak_cinematic.arcane_mana_crystal.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
