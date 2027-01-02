// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.arcane.menu.ArcaneGrimoireMenu;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttributes;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Grimoire of Ordinary Magic:
 * 10-slot standalone Spellbook backed by MC 26.4 {@link SpellContainerData}.
 * <ul>
 *   <li>+10% Zoltraak Spell Power, +150 Max Mana, +5% Cooldown Reduction while held.</li>
 *   <li>Right-Click casts the active inscribed spell (or opens {@link ArcaneGrimoireMenu} if empty).</li>
 *   <li>Sneak + Right-Click opens {@link ArcaneGrimoireMenu} to inscribe/extract scrolls &amp; manage relics.</li>
 * </ul>
 */
public class OrdinaryGrimoireItem extends Item {

    public static final int DEFAULT_SLOTS = 10;

    private final int maxSlots;

    public OrdinaryGrimoireItem(Item.Properties properties) {
        this(properties.stacksTo(1).rarity(Rarity.RARE).fireResistant(), DEFAULT_SLOTS);
    }

    protected OrdinaryGrimoireItem(Item.Properties properties, int maxSlots) {
        super(properties
                .component(ModCinematicDataComponents.SPELL_CONTAINER.get(), SpellContainerData.create(maxSlots))
                .component(ModCinematicDataComponents.CASTING_IMPLEMENT.get(), Boolean.TRUE));
        this.maxSlots = Math.max(1, maxSlots);
    }

    public int getMaxSpellSlots() {
        return this.maxSlots;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return ItemAttributeModifiers.builder()
                .add(
                        ModCinematicAttributes.ZOLTRAAK_SPELL_POWER,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "ordinary_grimoire_zoltraak_power"),
                                0.10d,
                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .add(
                        ModCinematicAttributes.MAX_MANA,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "ordinary_grimoire_max_mana"),
                                150.0d,
                                AttributeModifier.Operation.ADD_VALUE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .add(
                        ModCinematicAttributes.COOLDOWN_REDUCTION,
                        new AttributeModifier(
                                Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "ordinary_grimoire_cdr"),
                                0.05d,
                                AttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        ),
                        EquipmentSlotGroup.HAND
                )
                .build();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SpellContainerData container = FrierenStaffItem.ensureContainerComponent(stack, this.maxSlots);

        if (player.isShiftKeyDown() || container.isEmpty()) {
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(ArcaneGrimoireMenu.createMenuProvider(hand, stack));
            }
            return InteractionResult.SUCCESS;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            Optional<SpellSlotEntry> selected = container.getSelectedSpell();
            if (selected.isPresent()) {
                SpellSlotEntry entry = selected.get();
                ArcaneSpell spell = ArcaneRegistries.getSpell(entry.spellId());
                if (spell != null && spell.isEnabled()) {
                    boolean initiated = spell.attemptInitiateCast(
                            stack, entry.level(), level, serverPlayer, ArcaneCastSource.SPELLBOOK, true);
                    return initiated ? InteractionResult.SUCCESS : InteractionResult.FAIL;
                }
            }
        }
        return InteractionResult.PASS;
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.ordinary_grimoire.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.ordinary_grimoire.usage")
                .withStyle(ChatFormatting.AQUA));
        FrierenStaffItem.appendContainerSummary(stack, tooltipAdder);
    }
}
