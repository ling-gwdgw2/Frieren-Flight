// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.relic;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Curios-optional relic slot SPI powering all 5 Zoltraak relics
 * (Mirror Lotus Ring, Mana Concealment Pendant, Corruption Core, Chronos Watch, First-Class Privilege).
 */
public interface IRelicSlotProvider {

    /**
     * Returns {@code true} if {@code entity} currently has {@code item} equipped in a Curios slot
     * (when Curios is loaded), a built-in {@link com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData}
     * relic slot, offhand, or hotbar.
     */
    boolean hasEquippedRelic(@Nullable LivingEntity entity, @Nullable Item item);

    /**
     * Equips {@code stack} into the named relic slot (Curios if loaded, else built-in ArcanePlayerData slot).
     */
    boolean tryEquipRelic(@Nullable LivingEntity entity, String slotId, ItemStack stack);

    /**
     * Returns all non-empty relic stacks currently equipped on {@code entity}.
     */
    List<ItemStack> getAllEquippedRelics(@Nullable LivingEntity entity);
}
