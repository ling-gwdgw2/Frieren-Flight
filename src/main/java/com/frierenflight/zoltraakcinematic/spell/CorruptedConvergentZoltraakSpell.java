// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.spell;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.minecraft.resources.Identifier;

/**
 * Upgraded Corrupted Zoltraak (Hold-RMB / Click-LMB Convergent Abyss):
 * Hold Right-Click on a Staff or Grimoire to manifest a growing abyssal magic circle (up to 5.0s),
 * then Click Left-Click repeatedly with zero cooldown to unleash Wither-inflicting, barrier-shattering
 * void beams scaled to charge duration (1.2x..2.4x Corrupted Zoltraak mana per shot).
 */
public class CorruptedConvergentZoltraakSpell extends ConvergentZoltraakSpell {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(
            ZoltraakCinematicMod.MODID, "corrupted_convergent_zoltraak");

    public CorruptedConvergentZoltraakSpell() {
        super("corrupted_convergent_zoltraak", 20, 0);
    }

    @Override
    public boolean isCorrupted() {
        return true;
    }
}
