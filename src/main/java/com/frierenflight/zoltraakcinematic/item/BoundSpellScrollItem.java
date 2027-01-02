// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Legacy-compatible bound spell scroll base class for {@code gargantua_scroll},
 * {@code corrupted_zoltraak_scroll}, {@code corrupted_barrage_scroll}, and {@code explosion_scroll}.
 * Preserves existing v3.2.0 item IDs while converting seamlessly into unified
 * {@code zoltraak_cinematic:spell_scroll} stacks carrying {@link SpellScrollData}.
 */
public class BoundSpellScrollItem extends SpellScrollItem {

    private final Supplier<? extends ArcaneSpell> spell;
    private final int spellLevel;
    private final String tooltipKey;
    private final ChatFormatting tooltipColor;

    public BoundSpellScrollItem(
            Item.Properties properties,
            Supplier<? extends ArcaneSpell> spell,
            int spellLevel,
            Rarity rarity,
            String tooltipKey,
            ChatFormatting tooltipColor
    ) {
        super(properties.stacksTo(16).rarity(rarity).fireResistant());
        this.spell = spell;
        this.spellLevel = Math.max(1, spellLevel);
        this.tooltipKey = tooltipKey;
        this.tooltipColor = tooltipColor;
    }

    /**
     * Creates a unified {@code zoltraak_cinematic:spell_scroll} stack bound to the given spell and level.
     * Kept under the legacy helper name for seamless parity with creative tabs and test harnesses.
     */
    public static ItemStack createVanillaScrollStack(ArcaneSpell spell, int level, int count) {
        return SpellScrollItem.createScrollStack(spell, level, count);
    }

    /**
     * Converts a legacy bound scroll stack into a unified {@code zoltraak_cinematic:spell_scroll},
     * preserving stack count as well as any custom spell ID or upgraded level stored in {@link SpellScrollData}.
     */
    public ItemStack toVanillaScroll(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Identifier resolvedId = this.spell.get().getSpellId();
        int resolvedLevel = this.spellLevel;
        boolean locked = true;

        SpellScrollData existing = stack.get(ModCinematicDataComponents.SPELL_SCROLL.get());
        if (existing != null && ArcaneRegistries.hasSpell(existing.spellId())) {
            resolvedId = existing.spellId();
            resolvedLevel = Math.max(1, existing.level());
            locked = existing.locked();
        }
        return SpellScrollItem.createScrollStack(resolvedId, resolvedLevel, stack.getCount(), locked);
    }

    protected void ensureBound(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (!stack.has(ModCinematicDataComponents.SPELL_SCROLL.get())) {
            stack.set(ModCinematicDataComponents.SPELL_SCROLL.get(),
                    new SpellScrollData(this.spell.get().getSpellId(), this.spellLevel, true));
        }
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        ensureBound(stack);
        return stack;
    }

    @Override
    public void onCraftedBy(ItemStack stack, Player player) {
        ensureBound(stack);
        super.onCraftedBy(stack, player);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        if (entity instanceof Player player) {
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i) == stack) {
                    inv.setItem(i, toVanillaScroll(stack));
                    return;
                }
            }
        }
        ensureBound(stack);
        super.inventoryTick(stack, level, entity, slot);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ensureBound(stack);
        if (!level.isClientSide()) {
            ItemStack unified = toVanillaScroll(stack);
            if (!unified.isEmpty()) {
                player.setItemInHand(hand, unified);
                return unified.use(level, player, hand);
            }
        }
        return super.use(level, player, hand);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && !stack.has(ModCinematicDataComponents.SPELL_SCROLL.get())) {
            ItemStack preview = stack.copy();
            ensureBound(preview);
            return super.getName(preview);
        }
        return super.getName(stack);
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
        if (stack != null && !stack.isEmpty() && !stack.has(ModCinematicDataComponents.SPELL_SCROLL.get())) {
            ItemStack preview = stack.copy();
            ensureBound(preview);
            super.appendHoverText(preview, context, tooltipDisplay, tooltipAdder, flag);
        } else {
            super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        }
        tooltipAdder.accept(Component.translatable(this.tooltipKey)
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.translatable("item.zoltraak_cinematic.scroll.usage")
                .withStyle(this.tooltipColor));
    }
}
