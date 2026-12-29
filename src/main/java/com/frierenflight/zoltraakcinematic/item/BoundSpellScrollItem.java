// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.item.Scroll;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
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

    /**
     * Creates a genuine {@code irons_spellbooks:scroll} stack bound to the given spell and level.
     * Required so Iron's Spells' Inscription Table ({@code stack.is(ItemRegistry.SCROLL.get())})
     * and Alchemist Cauldron accept crafted and migrated scrolls natively without Mixins.
     */
    public static ItemStack createVanillaScrollStack(AbstractSpell spell, int level, int count) {
        int safeCount = Math.max(1, count);
        ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get(), safeCount);
        ISpellContainer.createScrollContainer(spell, Math.max(1, level), scroll);
        return scroll;
    }

    /**
     * Converts a legacy custom scroll stack into a genuine {@code irons_spellbooks:scroll},
     * preserving stack count as well as any existing spell ID or Arcane Anvil upgraded level.
     */
    public ItemStack toVanillaScroll(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        AbstractSpell resolvedSpell = this.spell.get();
        int resolvedLevel = this.spellLevel;
        if (ISpellContainer.isSpellContainer(stack)) {
            ISpellContainer existing = ISpellContainer.get(stack);
            if (existing != null && !existing.isEmpty()) {
                SpellData data = existing.getSpellAtIndex(0);
                if (data != null && data != SpellData.EMPTY
                        && data.getSpell() != null && data.getSpell() != SpellRegistry.none()) {
                    resolvedSpell = data.getSpell();
                    resolvedLevel = Math.max(1, data.getLevel());
                }
            }
        }
        return createVanillaScrollStack(resolvedSpell, resolvedLevel, stack.getCount());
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
            if (entity instanceof Player player) {
                var inv = player.getInventory();
                if (slotId >= 0 && slotId < inv.getContainerSize() && inv.getItem(slotId) == stack) {
                    inv.setItem(slotId, toVanillaScroll(stack));
                    return;
                }
                // Forge 1.20.1 IForgeItem.onInventoryTick passes compartment-local indices (0 for offhand, 0..3 for armor)
                if (!inv.offhand.isEmpty() && inv.offhand.get(0) == stack) {
                    inv.offhand.set(0, toVanillaScroll(stack));
                    return;
                }
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    if (inv.getItem(i) == stack) {
                        inv.setItem(i, toVanillaScroll(stack));
                        return;
                    }
                }
            }
            ensureBound(stack);
        }
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ItemStack vanillaScroll = toVanillaScroll(stack);
            if (!vanillaScroll.isEmpty()) {
                player.setItemInHand(hand, vanillaScroll);
                return vanillaScroll.use(level, player, hand);
            }
        }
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
