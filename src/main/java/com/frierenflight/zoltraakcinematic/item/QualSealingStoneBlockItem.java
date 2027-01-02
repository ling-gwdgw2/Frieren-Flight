// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/**
 * Block item for Qual's Sealing Stone with RPG lore and clear summoning instructions.
 */
public class QualSealingStoneBlockItem extends BlockItem {

    public QualSealingStoneBlockItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix().rarity(Rarity.EPIC).fireResistant());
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.qual_sealing_stone.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.qual_sealing_stone.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
