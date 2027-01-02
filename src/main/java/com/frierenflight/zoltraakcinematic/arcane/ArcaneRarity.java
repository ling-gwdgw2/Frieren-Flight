// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import net.minecraft.ChatFormatting;

/**
 * Spell rarity tiers in the Standalone Zoltraak Arcane Core.
 */
public enum ArcaneRarity {
    COMMON(0, "common", ChatFormatting.GRAY, 0xAAAAAA),
    UNCOMMON(1, "uncommon", ChatFormatting.GREEN, 0x55FF55),
    RARE(2, "rare", ChatFormatting.AQUA, 0x55FFFF),
    EPIC(3, "epic", ChatFormatting.LIGHT_PURPLE, 0xFF55FF),
    LEGENDARY(4, "legendary", ChatFormatting.GOLD, 0xFFAA00);

    private final int value;
    private final String serializedName;
    private final ChatFormatting chatFormatting;
    private final int colorRgb;

    ArcaneRarity(int value, String serializedName, ChatFormatting chatFormatting, int colorRgb) {
        this.value = value;
        this.serializedName = serializedName;
        this.chatFormatting = chatFormatting;
        this.colorRgb = colorRgb;
    }

    public int getValue() {
        return this.value;
    }

    public String getSerializedName() {
        return this.serializedName;
    }

    public ChatFormatting getChatFormatting() {
        return this.chatFormatting;
    }

    public int getColorRgb() {
        return this.colorRgb;
    }
}
