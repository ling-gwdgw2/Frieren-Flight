// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.compat;

import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.api.util.Utils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Iron's Spells 'n Spellbooks implementation of {@link ISpellSnapshotProvider}.
 * Verified bytecode-identical across NeoForge 1.21.1 (3.16.3) and Forge 1.20.1 (3.16.2).
 */
public final class IronsSpellSnapshotProvider implements ISpellSnapshotProvider {

    public static final IronsSpellSnapshotProvider INSTANCE = new IronsSpellSnapshotProvider();

    private IronsSpellSnapshotProvider() {}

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
        extractFromStack(Utils.getPlayerSpellbookStack(player), collected);
        extractFromStack(player.getMainHandItem(), collected);
        extractFromStack(player.getOffhandItem(), collected);
        return MirrorCloneProfile.filterAndNormalizeSpells(
                collected,
                extraBlacklist,
                targetWearingConcealmentPendant,
                maxSpells,
                maxSpellLevel
        );
    }

    private static void extractFromStack(ItemStack stack, List<MirrorCloneProfile.MirrorSpellEntry> out) {
        if (stack == null || stack.isEmpty() || !ISpellContainer.isSpellContainer(stack)) {
            return;
        }
        ISpellContainer container = ISpellContainer.get(stack);
        if (container == null) {
            return;
        }
        List<SpellSlot> active = container.getActiveSpells();
        if (active == null || active.isEmpty()) {
            return;
        }
        for (SpellSlot slot : active) {
            if (slot == null) {
                continue;
            }
            AbstractSpell spell = slot.getSpell();
            if (spell == null || spell == SpellRegistry.none() || !spell.isEnabled()) {
                continue;
            }
            ResourceLocation id = spell.getSpellResource();
            if (id == null) {
                continue;
            }
            String idStr = id.toString();
            MirrorCloneProfile.SpellCategory category = MirrorCloneProfile.classifySpellPath(idStr);
            out.add(new MirrorCloneProfile.MirrorSpellEntry(idStr, Math.max(1, slot.getLevel()), category));
        }
    }

    /**
     * Resolves a normalized spell ID back to an enabled {@link AbstractSpell}, or {@code null} if missing/disabled.
     */
    @Nullable
    public static AbstractSpell resolveEnabledSpell(@Nullable String spellId) {
        if (spellId == null || spellId.isBlank()) {
            return null;
        }
        AbstractSpell spell = SpellRegistry.getSpell(spellId);
        if (spell == null || spell == SpellRegistry.none() || !spell.isEnabled()) {
            return null;
        }
        return spell;
    }
}
