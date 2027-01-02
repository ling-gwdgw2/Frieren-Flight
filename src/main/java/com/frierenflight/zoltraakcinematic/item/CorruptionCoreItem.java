// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.List;
import java.util.function.Consumer;

/**
 * Qual's Core of Corruption:
 * Pulsating dark core harvested from Qual's chest cavity.
 * Necklace Relic: +15% Zoltraak Spell Power, +125 Max Mana, +15% Mana Regen.
 */
public class CorruptionCoreItem extends ZoltraakCurioItem {

    private static final List<RelicAttributeEntry> RELIC_ATTRIBUTES = List.of(
            attr(() -> ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, "corruption_core_zoltraak_power", 0.15d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.MAX_MANA, "corruption_core_max_mana", 125.0d, AttributeModifier.Operation.ADD_VALUE),
            attr(() -> ModCinematicAttributes.MANA_REGEN, "corruption_core_mana_regen", 0.15d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
    );

    public CorruptionCoreItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), NECKLACE_SLOT);
    }

    @Override
    public List<RelicAttributeEntry> getRelicAttributes() {
        return RELIC_ATTRIBUTES;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.corruption_core.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.corruption_core.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
