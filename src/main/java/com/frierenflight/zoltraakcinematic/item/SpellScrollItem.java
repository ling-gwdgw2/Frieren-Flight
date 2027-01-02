// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneCastSource;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Unified Standalone Spell Scroll ({@code zoltraak_cinematic:spell_scroll}) backed by MC 26.4
 * {@code DataComponentType<SpellScrollData>} ({@code spell_id}, {@code level}, {@code locked}).
 * <ul>
 *   <li>Right-Click performs a single-use cast of the stored spell (consuming 1 scroll on success).</li>
 *   <li>Sneak + Right-Click while holding a Grimoire/Staff in the offhand (or placing in {@link com.frierenflight.zoltraakcinematic.arcane.menu.ArcaneGrimoireMenu})
 *       inscribes the spell permanently into that casting container!</li>
 * </ul>
 */
public class SpellScrollItem extends Item {

    public SpellScrollItem(Item.Properties properties) {
        super(properties.stacksTo(16).rarity(Rarity.RARE).fireResistant());
    }

    public static ItemStack createScrollStack(ArcaneSpell spell, int level, int count) {
        return createScrollStack(spell.getSpellId(), level, count, true);
    }

    public static ItemStack createScrollStack(Identifier spellId, int level, int count) {
        return createScrollStack(spellId, level, count, true);
    }

    public static ItemStack createScrollStack(Identifier spellId, int level, int count, boolean locked) {
        int safeCount = Math.max(1, count);
        ItemStack stack = new ItemStack(ModCinematicItems.SPELL_SCROLL.get(), safeCount);
        stack.set(ModCinematicDataComponents.SPELL_SCROLL.get(),
                new SpellScrollData(spellId, Math.max(1, level), locked));
        return stack;
    }

    @Nullable
    public static SpellScrollData getScrollData(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return stack.get(ModCinematicDataComponents.SPELL_SCROLL.get());
    }

    @Nullable
    public static ArcaneSpell getSpell(@Nullable ItemStack stack) {
        SpellScrollData data = getScrollData(stack);
        return data == null ? null : ArcaneRegistries.getSpell(data.spellId());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SpellScrollData scrollData = getScrollData(stack);
        if (scrollData == null) {
            return InteractionResult.PASS;
        }
        ArcaneSpell spell = ArcaneRegistries.getSpell(scrollData.spellId());
        if (spell == null || !spell.isEnabled()) {
            return InteractionResult.FAIL;
        }

        // Quick-inscribe shortcut: Sneak + Right-Click while holding a Grimoire/Staff in the other hand
        InteractionHand otherHand = (hand == InteractionHand.MAIN_HAND) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack otherStack = player.getItemInHand(otherHand);
        if (player.isShiftKeyDown() && !otherStack.isEmpty() && otherStack.has(ModCinematicDataComponents.SPELL_CONTAINER.get())) {
            if (!level.isClientSide()) {
                SpellContainerData container = otherStack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
                if (container != null && container.maxSlots() > 0) {
                    SpellContainerData updated = container.withSpellAdded(scrollData.toSlotEntry());
                    if (updated.equals(container)) {
                        player.sendOverlayMessage(
                                Component.translatable("ui.zoltraak_cinematic.grimoire_full").withStyle(ChatFormatting.RED)
                        );
                        return InteractionResult.FAIL;
                    }
                    otherStack.set(ModCinematicDataComponents.SPELL_CONTAINER.get(), updated);
                    if (!player.isCreative()) {
                        stack.shrink(1);
                    }
                    player.sendOverlayMessage(
                            Component.translatable("ui.zoltraak_cinematic.spell_inscribed", spell.getDisplayName())
                                    .withStyle(ChatFormatting.AQUA)
                    );
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            boolean castStarted = spell.attemptInitiateCast(
                    stack, scrollData.level(), level, serverPlayer, ArcaneCastSource.SCROLL, false);
            if (castStarted) {
                if (!serverPlayer.isCreative()) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    @Override
    public Component getName(ItemStack stack) {
        SpellScrollData data = getScrollData(stack);
        if (data != null) {
            ArcaneSpell spell = ArcaneRegistries.getSpell(data.spellId());
            if (spell != null) {
                ChatFormatting color = spell.getMinRarity().getChatFormatting();
                return Component.translatable("item.zoltraak_cinematic.spell_scroll")
                        .append(Component.literal(": "))
                        .append(spell.getDisplayName().withStyle(color))
                        .append(Component.literal(" (Lv." + data.level() + ")"));
            }
        }
        return super.getName(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        SpellScrollData data = getScrollData(stack);
        if (data != null) {
            ArcaneSpell spell = ArcaneRegistries.getSpell(data.spellId());
            if (spell != null && spell.getMinRarity().getValue() >= 3) {
                return true;
            }
        }
        return super.isFoil(stack);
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
        SpellScrollData data = getScrollData(stack);
        if (data != null) {
            ArcaneSpell spell = ArcaneRegistries.getSpell(data.spellId());
            if (spell != null) {
                tooltipAdder.accept(spell.getDisplayName().withStyle(spell.getMinRarity().getChatFormatting()));
                List<MutableComponent> info = spell.getUniqueInfo(data.level(), context.player());
                for (MutableComponent line : info) {
                    tooltipAdder.accept(line.withStyle(ChatFormatting.GRAY));
                }
            }
        }
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.scroll.usage")
                .withStyle(ChatFormatting.AQUA));
    }
}
