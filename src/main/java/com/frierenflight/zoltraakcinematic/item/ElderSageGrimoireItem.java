// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Grimoire of the Elder Sage:
 * The ancient forbidden spellbook of Qual, containing the raw calculus of Killing Magic (Zoltraak).
 * <ul>
 *   <li>12 Spell Inscription Slots ({@link com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData})</li>
 *   <li>+15% Zoltraak Spell Power, +5% Overall Spell Power, +250 Max Mana</li>
 *   <li>+10% Cooldown Reduction, +10% Cast Time Reduction</li>
 * </ul>
 */
public class ElderSageGrimoireItem extends OrdinaryGrimoireItem {

    public static final int ELDER_SAGE_SLOTS = 12;

    public ElderSageGrimoireItem(Item.Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), ELDER_SAGE_SLOTS);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return ItemAttributeModifiers.builder()
                .add(
                        ModCinematicAttributes.ZOLTRAAK_SPELL_POWER,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "elder_sage_grimoire_zoltraak_power"),
                                0.15d,
                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .add(
                        ModCinematicAttributes.SPELL_POWER,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "elder_sage_grimoire_spell_power"),
                                0.05d,
                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .add(
                        ModCinematicAttributes.MAX_MANA,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "elder_sage_grimoire_max_mana"),
                                250.0d,
                                AttributeModifier.Operation.ADD_VALUE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .add(
                        ModCinematicAttributes.COOLDOWN_REDUCTION,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "elder_sage_grimoire_cdr"),
                                0.10d,
                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .add(
                        ModCinematicAttributes.CAST_TIME_REDUCTION,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "elder_sage_grimoire_ctr"),
                                0.10d,
                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .build();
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.elder_sage_grimoire.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.elder_sage_grimoire.usage")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        FrierenStaffItem.appendContainerSummary(stack, tooltipAdder);
    }
}
