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
 * Mana Concealment Pendant:
 * Flamme's ancient elven training: compresses mana leakage to near-invisibility.
 * +20% Zoltraak Resistance, +10% Spell Resist, +10% Cast Speed, +75 Max Mana.
 */
public class ManaConcealmentPendantItem extends ZoltraakCurioItem {

    private static final List<RelicAttributeEntry> RELIC_ATTRIBUTES = List.of(
            attr(() -> ModCinematicAttributes.ZOLTRAAK_MAGIC_RESIST, "mana_concealment_zoltraak_resist", 0.20d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.SPELL_RESIST, "mana_concealment_spell_resist", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.CAST_TIME_REDUCTION, "mana_concealment_ctr", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.MAX_MANA, "mana_concealment_max_mana", 75.0d, AttributeModifier.Operation.ADD_VALUE)
    );

    public ManaConcealmentPendantItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).fireResistant(), NECKLACE_SLOT);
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.mana_concealment_pendant.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.mana_concealment_pendant.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
