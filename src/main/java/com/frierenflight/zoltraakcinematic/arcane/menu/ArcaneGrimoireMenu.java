// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.menu;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellScrollData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRelicLoadout;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicItems;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Built-in server-side Grimoire &amp; Relic Inscription menu replacing Iron's Spells Inscription Table.
 * Allows inscribing {@code zoltraak_cinematic:spell_scroll} items into held {@link SpellContainerData}
 * Grimoires/Staves, extracting unlocked spells back into scrolls via menu buttons, and managing
 * the 4 standalone built-in relic slots ({@code ring}, {@code necklace}, {@code charm}, {@code extra}).
 */
public final class ArcaneGrimoireMenu extends AbstractContainerMenu {

    public static final int SCROLL_INPUT_SLOT = 0;
    public static final int RELIC_SLOT_START = 1;
    public static final int RELIC_SLOT_COUNT = ArcaneRelicLoadout.SLOT_COUNT;
    public static final int CONTAINER_SLOT_COUNT = 1 + RELIC_SLOT_COUNT; // 5 slots total

    public static final int BUTTON_INSCRIBE = 0;
    public static final int BUTTON_SELECT_OFFSET = 100;   // 100 + index selects spell slot
    public static final int BUTTON_EXTRACT_OFFSET = 200;  // 200 + index extracts spell slot to scroll

    private final Player owner;
    private final InteractionHand hand;
    private final SimpleContainer workingSlots = new SimpleContainer(CONTAINER_SLOT_COUNT);

    public ArcaneGrimoireMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, InteractionHand.MAIN_HAND);
    }

    public ArcaneGrimoireMenu(int containerId, Inventory playerInventory, InteractionHand hand) {
        super(ModCinematicMenus.ARCANE_GRIMOIRE_MENU.get(), containerId);
        this.owner = playerInventory.player;
        this.hand = hand == null ? InteractionHand.MAIN_HAND : hand;

        // Populate built-in relic slots from ArcanePlayerData
        ArcanePlayerData data = ArcaneServices.get().getPlayerData(this.owner);
        for (int i = 0; i < RELIC_SLOT_COUNT; i++) {
            this.workingSlots.setItem(RELIC_SLOT_START + i, data.getRelicSlot(i).copy());
        }

        // Slot 0: Spell Scroll input for inscribing
        this.addSlot(new Slot(this.workingSlots, SCROLL_INPUT_SLOT, 26, 35, Slot.Section.INPUT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack != null && !stack.isEmpty() && stack.has(ModCinematicDataComponents.SPELL_SCROLL.get());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Slots 1..4: Built-in standalone Relic slots (Ring, Necklace, Charm, Extra)
        for (int i = 0; i < RELIC_SLOT_COUNT; i++) {
            final int relicIdx = i;
            this.addSlot(new Slot(this.workingSlots, RELIC_SLOT_START + i, 134, 17 + i * 18, Slot.Section.EQUIPMENT) {
                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public void setChanged() {
                    super.setChanged();
                    ArcaneServices.get().getPlayerData(owner).setRelicSlot(relicIdx, getItem());
                }
            });
        }

        this.addStandardInventorySlots(playerInventory, 8, 96);
    }

    public static MenuProvider createMenuProvider(InteractionHand hand, ItemStack containerStack) {
        Component title = (containerStack != null && !containerStack.isEmpty())
                ? containerStack.getHoverName()
                : Component.translatable("container.zoltraak_cinematic.arcane_grimoire");
        return new SimpleMenuProvider((syncId, inv, player) -> new ArcaneGrimoireMenu(syncId, inv, hand), title);
    }

    public ItemStack getTargetContainerStack() {
        return this.owner.getItemInHand(this.hand);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide()) {
            return true;
        }
        ItemStack target = getTargetContainerStack();
        SpellContainerData container = target.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container == null || container.maxSlots() <= 0) {
            return false;
        }

        if (id == BUTTON_INSCRIBE) {
            return tryInscribeFromInputSlot(player, target, container);
        }
        if (id >= BUTTON_SELECT_OFFSET && id < BUTTON_EXTRACT_OFFSET) {
            int slotIdx = id - BUTTON_SELECT_OFFSET;
            if (slotIdx >= 0 && slotIdx < container.count()) {
                target.set(ModCinematicDataComponents.SPELL_CONTAINER.get(), container.withSelectedIndex(slotIdx));
                ArcaneServices.get().getPlayerData(player).setSelectedSlot(slotIdx);
                broadcastChanges();
                return true;
            }
            return false;
        }
        if (id >= BUTTON_EXTRACT_OFFSET) {
            int slotIdx = id - BUTTON_EXTRACT_OFFSET;
            return tryExtractSpellToScroll(player, target, container, slotIdx);
        }
        return false;
    }

    private boolean tryInscribeFromInputSlot(Player player, ItemStack target, SpellContainerData container) {
        ItemStack scrollStack = this.workingSlots.getItem(SCROLL_INPUT_SLOT);
        if (scrollStack.isEmpty()) {
            return false;
        }
        SpellScrollData scrollData = scrollStack.get(ModCinematicDataComponents.SPELL_SCROLL.get());
        if (scrollData == null || !ArcaneRegistries.hasSpell(scrollData.spellId())) {
            return false;
        }
        SpellSlotEntry entry = scrollData.toSlotEntry();
        SpellContainerData updated = container.withSpellAdded(entry);
        if (updated.equals(container)) {
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.grimoire_full").withStyle(ChatFormatting.RED)
            );
            return false;
        }
        target.set(ModCinematicDataComponents.SPELL_CONTAINER.get(), updated);
        scrollStack.shrink(1);
        this.workingSlots.setItem(SCROLL_INPUT_SLOT, scrollStack.isEmpty() ? ItemStack.EMPTY : scrollStack);
        ArcaneSpell inscribedSpell = ArcaneRegistries.getSpell(scrollData.spellId());
        Component spellName = inscribedSpell != null
                ? inscribedSpell.getDisplayName()
                : Component.literal(scrollData.spellId().toString());
        player.sendOverlayMessage(
                Component.translatable("ui.zoltraak_cinematic.spell_inscribed", spellName).withStyle(ChatFormatting.AQUA)
        );
        broadcastChanges();
        return true;
    }

    private boolean tryExtractSpellToScroll(Player player, ItemStack target, SpellContainerData container, int slotIdx) {
        if (slotIdx < 0 || slotIdx >= container.count()) {
            return false;
        }
        SpellSlotEntry existing = container.spells().get(slotIdx);
        if (existing.locked()) {
            player.sendOverlayMessage(
                    Component.translatable("ui.zoltraak_cinematic.spell_locked").withStyle(ChatFormatting.RED)
            );
            return false;
        }
        SpellContainerData updated = container.withSpellRemoved(slotIdx);
        target.set(ModCinematicDataComponents.SPELL_CONTAINER.get(), updated);

        ItemStack extracted = new ItemStack(ModCinematicItems.SPELL_SCROLL.get());
        extracted.set(ModCinematicDataComponents.SPELL_SCROLL.get(),
                new SpellScrollData(existing.spellId(), existing.level(), true));
        if (!player.getInventory().add(extracted)) {
            player.drop(extracted, false, Prediction.SERVER_ONLY);
        }
        ArcaneSpell extractedSpell = ArcaneRegistries.getSpell(existing.spellId());
        Component spellName = extractedSpell != null
                ? extractedSpell.getDisplayName()
                : Component.literal(existing.spellId().toString());
        player.sendOverlayMessage(
                Component.translatable("ui.zoltraak_cinematic.spell_extracted", spellName).withStyle(ChatFormatting.AQUA)
        );
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < CONTAINER_SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, CONTAINER_SLOT_COUNT, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (stack.has(ModCinematicDataComponents.SPELL_SCROLL.get())) {
                if (!this.moveItemStackTo(stack, SCROLL_INPUT_SLOT, SCROLL_INPUT_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, RELIC_SLOT_START, CONTAINER_SLOT_COUNT, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        ItemStack held = player.getItemInHand(this.hand);
        return !held.isEmpty() && held.has(ModCinematicDataComponents.SPELL_CONTAINER.get());
    }

    @Override
    public void removed(Player player) {
        // Persist any final relic slot state back into ArcanePlayerData, and return uninscribed scroll
        ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
        for (int i = 0; i < RELIC_SLOT_COUNT; i++) {
            data.setRelicSlot(i, this.workingSlots.getItem(RELIC_SLOT_START + i));
        }
        ItemStack leftoverScroll = this.workingSlots.removeItemNoUpdate(SCROLL_INPUT_SLOT);
        if (!leftoverScroll.isEmpty() && !player.level().isClientSide()) {
            if (!player.getInventory().add(leftoverScroll)) {
                player.drop(leftoverScroll, false, Prediction.SERVER_ONLY);
            }
        }
        super.removed(player);
    }
}
