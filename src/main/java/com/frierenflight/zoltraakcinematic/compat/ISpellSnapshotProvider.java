// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.compat;

import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Set;

/**
 * Thin third-party spell-engine adapter boundary (MC 26.4 readiness — AGENTS.md §7).
 * Isolates player spellbook/imbue extraction so entity AI never couples directly to Iron's Spells.
 */
public interface ISpellSnapshotProvider {

    /**
     * Captures and normalizes copyable spells from the player's spellbook and held imbued gear.
     */
    List<MirrorCloneProfile.MirrorSpellEntry> capturePlayerSpells(
            Player player,
            Set<String> extraBlacklist,
            boolean targetWearingConcealmentPendant,
            int maxSpells,
            int maxSpellLevel
    );
}
