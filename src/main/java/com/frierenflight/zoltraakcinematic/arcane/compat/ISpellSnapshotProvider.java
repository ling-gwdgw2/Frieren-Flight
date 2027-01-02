// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.compat;

import com.frierenflight.zoltraakcinematic.logic.MirrorCloneProfile;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Set;

/**
 * Thin spell-engine adapter isolating Mirror Clone spell snapshot extraction so Spiegel AI
 * never couples directly to any third-party magic mod.
 */
public interface ISpellSnapshotProvider {

    /**
     * Captures and normalizes copyable spells from the player's equipped/held Grimoires and Staves.
     */
    List<MirrorCloneProfile.MirrorSpellEntry> capturePlayerSpells(
            Player player,
            Set<String> extraBlacklist,
            boolean targetWearingConcealmentPendant,
            int maxSpells,
            int maxSpellLevel
    );
}
