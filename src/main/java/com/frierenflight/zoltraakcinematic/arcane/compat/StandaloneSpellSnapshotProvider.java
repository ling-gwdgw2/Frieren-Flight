// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.compat;

import com.frierenflight.zoltraakcinematic.arcane.ArcaneRegistries;
import com.frierenflight.zoltraakcinematic.arcane.ArcaneSpell;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellContainerData;
import com.frierenflight.zoltraakcinematic.arcane.data.SpellSlotEntry;
import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Standalone Arcane Core implementation of {@link ISpellSnapshotProvider}.
 * Extracts spells from a player's Grimoire/Staff {@link SpellContainerData} components and
 * sanitizes them through pure-Java {@link MirrorCloneProfile} for {@code MirrorCloneEntity}.
 */
public final class StandaloneSpellSnapshotProvider implements ISpellSnapshotProvider {

    public static final StandaloneSpellSnapshotProvider INSTANCE = new StandaloneSpellSnapshotProvider();

    private StandaloneSpellSnapshotProvider() {}

    @Override
    public List<MirrorCloneProfile.MirrorSpellEntry> capturePlayerSpells(
            Player player,
            Set<String> extraBlacklist,
            boolean targetWearingConcealmentPendant,
            int maxSpells,
            int maxSpellLevel
    ) {
        if (player == null) {
            return List.of();
        }
        List<MirrorCloneProfile.MirrorSpellEntry> collected = new ArrayList<>();
        extractFromStack(player.getMainHandItem(), collected);
        extractFromStack(player.getOffhandItem(), collected);
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            extractFromStack(stack, collected);
        }
        return MirrorCloneProfile.filterAndNormalizeSpells(
                collected,
                extraBlacklist,
                targetWearingConcealmentPendant,
                maxSpells,
                maxSpellLevel
        );
    }

    private static void extractFromStack(@Nullable ItemStack stack, List<MirrorCloneProfile.MirrorSpellEntry> out) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        SpellContainerData container = stack.get(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (container == null || container.isEmpty()) {
            return;
        }
        for (SpellSlotEntry slot : container.spells()) {
            if (slot == null || slot.spellId() == null) {
                continue;
            }
            ArcaneSpell spell = ArcaneRegistries.getSpell(slot.spellId());
            if (spell == null || !spell.isEnabled()) {
                continue;
            }
            String idStr = spell.getSpellIdString();
            MirrorCloneProfile.SpellCategory category = MirrorCloneProfile.classifySpellPath(idStr);
            out.add(new MirrorCloneProfile.MirrorSpellEntry(idStr, Math.max(1, slot.level()), category));
        }
    }

    /**
     * Resolves a normalized spell ID back to an enabled {@link ArcaneSpell}, or {@code null} if missing/disabled.
     */
    @Nullable
    public static ArcaneSpell resolveEnabledSpell(@Nullable String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return null;
        }
        ArcaneSpell spell = ArcaneRegistries.getSpell(spellId);
        return (spell != null && spell.isEnabled()) ? spell : null;
    }
}
