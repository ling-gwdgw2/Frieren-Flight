// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.arcane.menu.ArcaneGrimoireMenu;
import com.frierenflight.zoltraakcinematic.platform.neoforge.NeoForgePlatformHelper;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
 * Frieren's Staff - Iconic mythic casting implement on MC 26.4 DataComponents (Zero ISS):
 * <ul>
 *   <li>Holds {@link SpellContainerData} (4 staff spell slots) and {@code CASTING_IMPLEMENT=true}.</li>
 *   <li>Right-Click casts the currently selected spell from the Staff or equipped Grimoire
 *       (including Hold-RMB Convergent Zoltraak!).</li>
 *   <li>Sneak + Right-Click opens {@link ArcaneGrimoireMenu} to inscribe/extract scrolls &amp; manage relics.</li>
 *   <li>Dynamic live attribute modifiers via {@link NeoForgePlatformHelper#getStaffAttributeModifiers()}.</li>
 * </ul>
 */
public class FrierenStaffItem extends Item {

    public static final int DEFAULT_STAFF_SLOTS = 4;

    public FrierenStaffItem(Item.Properties properties) {
        super(properties
                .stacksTo(1)
                .rarity(Rarity.EPIC)
                .fireResistant()
                .component(ModCinematicDataComponents.SPELL_CONTAINER.get(), SpellContainerData.create(DEFAULT_STAFF_SLOTS))
                .component(ModCinematicDataComponents.CASTING_IMPLEMENT.get(), Boolean.TRUE));
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return NeoForgePlatformHelper.getStaffAttributeModifiers();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                ensureContainerComponent(stack, DEFAULT_STAFF_SLOTS);
                serverPlayer.openMenu(ArcaneGrimoireMenu.createMenuProvider(hand, stack));
            }
            return InteractionResult.SUCCESS;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            Optional<SpellSlotEntry> selected = ArcaneServices.get().getSelectedSpell(serverPlayer, stack);
            if (selected.isPresent()) {
                SpellSlotEntry entry = selected.get();
                ArcaneSpell spell = ArcaneRegistries.getSpell(entry.spellId());
                if (spell != null && spell.isEnabled()) {
                    boolean initiated = spell.attemptInitiateCast(
                            stack, entry.level(), level, serverPlayer, ArcaneCastSource.STAFF, true);
                    return initiated ? InteractionResult.SUCCESS : InteractionResult.FAIL;
                }
            }
        }
        return InteractionResult.PASS;
    }

    static SpellContainerData ensureContainerComponent(ItemStack stack, int defaultSlots) {
        SpellContainerData existing = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (existing == null || existing.maxSlots() <= 0) {
            SpellContainerData created = SpellContainerData.create(defaultSlots);
            stack.set(ModCinematicDataComponents.SPELL_CONTAINER.get(), created);
            return created;
        }
        return existing;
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
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.frieren_staff.desc")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.frieren_staff.usage")
                .withStyle(ChatFormatting.AQUA));
        appendContainerSummary(stack, tooltipAdder);
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
    }

    static void appendContainerSummary(ItemStack stack, Consumer<Component> tooltipAdder) {
        SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container == null || container.isEmpty()) {
            return;
        }
        Optional<SpellSlotEntry> sel = container.getSelectedSpell();
        if (sel.isPresent()) {
            SpellSlotEntry entry = sel.get();
            ArcaneSpell spell = ArcaneRegistries.getSpell(entry.spellId());
            Component spellName = spell != null ? spell.getDisplayName() : Component.literal(entry.spellId().toString());
            tooltipAdder.accept(Component.literal("✦ ")
                    .append(spellName)
                    .append(Component.literal(" Lv." + entry.level() + " (" + container.count() + "/" + container.maxSlots() + ")"))
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
