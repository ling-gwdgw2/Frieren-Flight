// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Tier 1 crafting catalyst and focus for the Ordinary Magic school
 * (Defense, Flight, Zoltraak, Rapid Barrage, and Spiegel Pedestal recharging).
 */
public class ArcaneManaCrystalItem extends Item {

    public ArcaneManaCrystalItem(Item.Properties properties) {
        super(properties.stacksTo(64).rarity(Rarity.UNCOMMON));
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.arcane_mana_crystal.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.arcane_mana_crystal.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
