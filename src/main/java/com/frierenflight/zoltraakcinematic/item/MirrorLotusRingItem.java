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
 * Ring of the Mirror Lotus:
 * Gifted by Himmel to Frieren. Symbolizes eternal devotion and profound mana clarity.
 * +10% Zoltraak Spell Power, +10% Cooldown Reduction, +10% Cast Speed, +100 Max Mana.
 */
public class MirrorLotusRingItem extends ZoltraakCurioItem {

    private static final List<RelicAttributeEntry> RELIC_ATTRIBUTES = List.of(
            attr(() -> ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, "mirror_lotus_zoltraak_power", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.COOLDOWN_REDUCTION, "mirror_lotus_cdr", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.CAST_TIME_REDUCTION, "mirror_lotus_ctr", 0.10d, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
            attr(() -> ModCinematicAttributes.MAX_MANA, "mirror_lotus_max_mana", 100.0d, AttributeModifier.Operation.ADD_VALUE)
    );

    public MirrorLotusRingItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), RING_SLOT);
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.mirror_lotus_ring.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.mirror_lotus_ring.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
