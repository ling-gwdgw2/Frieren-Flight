// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.relic;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneServices;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRelicLoadout;
import com.frierenflight.zoltraakcinematic.platform.Services;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 2-tier Curios-optional {@link IRelicSlotProvider} implementation:
 * <ol>
 *   <li>If Curios API is loaded at runtime, inspects/equips Curios slots via zero-import soft reflection.</li>
 *   <li>Always supports standalone mode with zero external mods via {@link ArcanePlayerData}'s 4 built-in
 *       relic slots ({@code ring}, {@code necklace}, {@code charm}, {@code extra}), offhand, and hotbar.</li>
 * </ol>
 */
public final class StandaloneRelicSlotProvider implements IRelicSlotProvider {

    public static final StandaloneRelicSlotProvider INSTANCE = new StandaloneRelicSlotProvider();

    private static volatile boolean curiosReflectionInitialized = false;
    private static Method curiosGetInventoryMethod;

    private StandaloneRelicSlotProvider() {}

    @Override
    public boolean hasEquippedRelic(@Nullable LivingEntity entity, @Nullable Item item) {
        if (entity == null || item == null) {
            return false;
        }
        // Tier 1: Optional Curios soft reflection (zero compile-time dependency)
        if (Services.PLATFORM.isModLoaded("curios") && hasInCuriosSoft(entity, item)) {
            return true;
        }

        // Tier 2: Built-in standalone ArcanePlayerData relic slots + offhand + hotbar
        if (entity instanceof Player player) {
            ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
            for (ItemStack relic : data.getRelicSlots()) {
                if (relic != null && !relic.isEmpty() && relic.is(item)) {
                    return true;
                }
            }
            if (player.getOffhandItem().is(item) || player.getMainHandItem().is(item)) {
                return true;
            }
            Inventory inv = player.getInventory();
            int hotbarSize = Inventory.getSelectionSize();
            for (int i = 0; i < hotbarSize; i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.isEmpty() && stack.is(item)) {
                    return true;
                }
            }
            return false;
        }

        return entity.getMainHandItem().is(item) || entity.getOffhandItem().is(item);
    }

    @Override
    public boolean tryEquipRelic(@Nullable LivingEntity entity, String slotId, ItemStack stack) {
        if (entity == null || slotId == null || slotId.isBlank() || stack == null) {
            return false;
        }
        if (Services.PLATFORM.isModLoaded("curios") && tryEquipInCuriosSoft(entity, slotId, stack)) {
            return true;
        }
        if (entity instanceof Player player) {
            int idx = ArcaneRelicLoadout.resolveSlotIndex(slotId);
            if (ArcaneRelicLoadout.isValidSlotIndex(idx)) {
                ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
                int targetIdx = idx;
                ItemStack existing = data.getRelicSlot(idx);
                if (!stack.isEmpty() && !existing.isEmpty() && idx != ArcaneRelicLoadout.SLOT_EXTRA
                        && data.getRelicSlot(ArcaneRelicLoadout.SLOT_EXTRA).isEmpty()) {
                    targetIdx = ArcaneRelicLoadout.SLOT_EXTRA;
                    existing = ItemStack.EMPTY;
                }
                ItemStack displaced = existing.isEmpty() ? ItemStack.EMPTY : existing.copy();
                data.setRelicSlot(targetIdx, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
                if (!displaced.isEmpty() && !player.isCreative()) {
                    if (!player.getInventory().add(displaced)) {
                        player.drop(displaced, false, Prediction.SERVER_ONLY);
                    }
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public List<ItemStack> getAllEquippedRelics(@Nullable LivingEntity entity) {
        if (entity == null) {
            return Collections.emptyList();
        }
        List<ItemStack> result = new ArrayList<>();
        if (entity instanceof Player player) {
            ArcanePlayerData data = ArcaneServices.get().getPlayerData(player);
            for (ItemStack relic : data.getRelicSlots()) {
                if (relic != null && !relic.isEmpty()) {
                    result.add(relic);
                }
            }
            ItemStack offhand = player.getOffhandItem();
            if (!offhand.isEmpty()) {
                result.add(offhand);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static void ensureCuriosReflection() {
        if (curiosReflectionInitialized) {
            return;
        }
        curiosReflectionInitialized = true;
        try {
            Class<?> apiClass = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            curiosGetInventoryMethod = apiClass.getMethod("getCuriosInventory", LivingEntity.class);
        } catch (Throwable ignored) {
            curiosGetInventoryMethod = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean hasInCuriosSoft(LivingEntity entity, Item item) {
        ensureCuriosReflection();
        if (curiosGetInventoryMethod == null) {
            return false;
        }
        try {
            Object optObj = curiosGetInventoryMethod.invoke(null, entity);
            if (!(optObj instanceof Optional<?> opt) || opt.isEmpty()) {
                return false;
            }
            Object inv = opt.get();
            Method findFirst = inv.getClass().getMethod("findFirstCurio", Predicate.class);
            Predicate<ItemStack> pred = s -> s != null && s.is(item);
            Object found = findFirst.invoke(inv, pred);
            return (found instanceof Optional<?> foundOpt) && foundOpt.isPresent();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean tryEquipInCuriosSoft(LivingEntity entity, String slotId, ItemStack stack) {
        ensureCuriosReflection();
        if (curiosGetInventoryMethod == null) {
            return false;
        }
        try {
            Object optObj = curiosGetInventoryMethod.invoke(null, entity);
            if (!(optObj instanceof Optional<?> opt) || opt.isEmpty()) {
                return false;
            }
            Object inv = opt.get();
            Method getHandler = inv.getClass().getMethod("getStacksHandler", String.class);
            Object handlerOptObj = getHandler.invoke(inv, slotId);
            if (!(handlerOptObj instanceof Optional<?> handlerOpt) || handlerOpt.isEmpty()) {
                return false;
            }
            Object handler = handlerOpt.get();
            Object stacks = handler.getClass().getMethod("getStacks").invoke(handler);
            int slots = (int) stacks.getClass().getMethod("getSlots").invoke(stacks);
            if (slots <= 0) {
                return false;
            }
            Method getStackInSlot = stacks.getClass().getMethod("getStackInSlot", int.class);
            Method setStackInSlot = stacks.getClass().getMethod("setStackInSlot", int.class, ItemStack.class);
            int targetSlot = 0;
            if (!stack.isEmpty()) {
                for (int i = 0; i < slots; i++) {
                    Object curObj = getStackInSlot.invoke(stacks, i);
                    if (curObj instanceof ItemStack cur && cur.isEmpty()) {
                        targetSlot = i;
                        break;
                    }
                }
            }
            ItemStack displaced = ItemStack.EMPTY;
            Object existingObj = getStackInSlot.invoke(stacks, targetSlot);
            if (existingObj instanceof ItemStack existing && !existing.isEmpty()) {
                displaced = existing.copy();
            }
            setStackInSlot.invoke(stacks, targetSlot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
            if (!displaced.isEmpty() && entity instanceof Player player && !player.isCreative()) {
                if (!player.getInventory().add(displaced)) {
                    player.drop(displaced, false, Prediction.SERVER_ONLY);
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
