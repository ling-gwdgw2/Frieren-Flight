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
 * Horn of Corruption: severed demonic horn of Qual, heavily saturated with primordial Zoltraak mana.
 * Acts as a legendary catalyst for dark staves and high-tier eldritch artifacts.
 */
public class HornOfCorruptionItem extends Item {

    public HornOfCorruptionItem(Item.Properties properties) {
        super(properties.stacksTo(16).rarity(Rarity.RARE).fireResistant());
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.horn_of_corruption.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.horn_of_corruption.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
