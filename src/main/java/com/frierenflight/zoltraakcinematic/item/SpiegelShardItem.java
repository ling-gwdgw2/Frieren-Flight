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
 * Spiegel Crystal Shard ({@code spiegel_shard}): Tier 2.5 crystalline drop from shattering
 * {@code SpiegelCoreEntity}, used to craft First-Class Mage Exam mirror spells and relics.
 */
public class SpiegelShardItem extends Item {

    public SpiegelShardItem() {
        super(new Item.Properties()
                .stacksTo(64)
                .rarity(Rarity.EPIC)
                .fireResistant());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable("item.zoltraak_cinematic.spiegel_shard.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("item.zoltraak_cinematic.spiegel_shard.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
