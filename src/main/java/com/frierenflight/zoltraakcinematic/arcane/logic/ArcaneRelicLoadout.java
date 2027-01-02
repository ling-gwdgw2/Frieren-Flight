// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.logic;

import java.util.Locale;

/**
 * Pure-Java built-in relic slot indexing & resolution rules for the Curios-optional
 * 4-slot Arcane Relic loadout ({@code ring}, {@code necklace}, {@code charm}, {@code extra}).
 */
public final class ArcaneRelicLoadout {

    public static final int SLOT_COUNT = 4;
    public static final int SLOT_RING = 0;
    public static final int SLOT_NECKLACE = 1;
    public static final int SLOT_CHARM = 2;
    public static final int SLOT_EXTRA = 3;

    private static final String[] SLOT_NAMES = {"ring", "necklace", "charm", "extra"};

    private ArcaneRelicLoadout() {}

    public static boolean isValidSlotIndex(int index) {
        return index >= 0 && index < SLOT_COUNT;
    }

    public static String slotName(int index) {
        return isValidSlotIndex(index) ? SLOT_NAMES[index] : "extra";
    }

    /**
     * Maps a Curios-style slot identifier (e.g. {@code "ring"}, {@code "necklace"}, {@code "charm"},
     * {@code "hands"}, {@code "head"}) to a deterministic built-in relic slot index in {@code [0, 3]}.
     * Returns {@code -1} only if {@code slotId} is null or blank.
     */
    public static int resolveSlotIndex(String slotId) {
        if (slotId == null || slotId.isBlank()) {
            return -1;
        }
        String norm = slotId.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "ring", "rings", "finger", "hands" -> SLOT_RING;
            case "necklace", "neck", "pendant", "amulet" -> SLOT_NECKLACE;
            case "charm", "curio", "badge", "belt", "privilege" -> SLOT_CHARM;
            case "extra", "relic", "artifact", "watch", "core" -> SLOT_EXTRA;
            default -> SLOT_EXTRA;
        };
    }

    /**
     * Pure-Java helper matching spell container slot selection wraparound in {@code [0, slotCount - 1]}.
     */
    public static int normalizeSelectedSlot(int requestedIndex, int slotCount) {
        if (slotCount <= 0) {
            return 0;
        }
        int mod = requestedIndex % slotCount;
        return mod < 0 ? mod + slotCount : mod;
    }
}
