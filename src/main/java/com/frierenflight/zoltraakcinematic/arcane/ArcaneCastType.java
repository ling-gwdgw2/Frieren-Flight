// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

/**
 * Execution model for Standalone Arcane Core spells.
 */
public enum ArcaneCastType {
    /** Immediate cast on trigger (e.g. Zoltraak, Corrupted Zoltraak, Defense, Flight, Mirror Refraction). */
    INSTANT,
    /** Ticked channeled stream while active (e.g. Fern's Barrage, Corrupted Barrage). */
    CONTINUOUS,
    /** Chanted cast with wind-up timer that executes on completion (e.g. Gargantua, Explosion). */
    LONG,
    /** Two-stage cast with an active recast window (e.g. Mirror Clone summon + swap). */
    RECAST,
    /** Hold-RMB charge circle + Click-LMB discharge (e.g. Convergent Zoltraak & Corrupted Convergent). */
    HOLD_RMB_CONVERGENT
}
