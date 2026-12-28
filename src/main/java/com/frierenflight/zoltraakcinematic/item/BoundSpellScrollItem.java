// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.item.Scroll;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Supplier;

/**
 * Reusable base class for dedicated craftable spell scrolls bound via {@link ISpellContainer}.
 * Preserves upgraded spell levels created at the Arcane Anvil by only initializing empty/unbound stacks.
 */
public class BoundSpellScrollItem extends Scroll {
    private final Supplier<? extends AbstractSpell> spell;
    private final int spellLevel;
    private final String tooltipKey;
    private final ChatFormatting tooltipColor;

    public BoundSpellScrollItem(
            Supplier<? extends AbstractSpell> spell,
            int spellLevel,
            Rarity rarity,
            String tooltipKey,
            ChatFormatting tooltipColor
    ) {
        super(new Item.Properties().stacksTo(16).rarity(rarity).fireResistant());
        this.spell = spell;
        this.spellLevel = spellLevel;
        this.tooltipKey = tooltipKey;
        this.tooltipColor = tooltipColor;
    }

    protected void ensureBound(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ISpellContainer existing = ISpellContainer.isSpellContainer(stack) ? ISpellContainer.get(stack) : null;
        if (existing == null || existing.isEmpty()) {
            ISpellContainer.createScrollContainer(this.spell.get(), this.spellLevel, stack);
        }
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        ensureBound(stack);
        return stack;
    }

    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        ensureBound(stack);
        super.onCraftedBy(stack, level, player);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!level.isClientSide) {
            ensureBound(stack);
        }
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ensureBound(stack);
        return super.use(level, player, hand);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (!stack.isEmpty() && (!ISpellContainer.isSpellContainer(stack) || ISpellContainer.get(stack).isEmpty())) {
            ItemStack preview = stack.copy();
            ensureBound(preview);
            return super.getName(preview);
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!stack.isEmpty() && (!ISpellContainer.isSpellContainer(stack) || ISpellContainer.get(stack).isEmpty())) {
            ItemStack preview = stack.copy();
            ensureBound(preview);
            super.appendHoverText(preview, context, tooltip, flag);
        } else {
            super.appendHoverText(stack, context, tooltip, flag);
        }
        tooltip.add(Component.translatable(this.tooltipKey)
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("item.zoltraak_cinematic.scroll.usage")
                .withStyle(this.tooltipColor));
    }
}
