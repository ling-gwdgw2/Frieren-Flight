// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

/**
 * Measured Studio MADHOUSE Frieren Ep. 3 unified border color palettes for Zoltraak spells:
 * 1. DEMON_SLAYING (Human/Pure White: #FFFFFF core, #B7EBF9 ice-cyan shoulder, #4762C9/#26368B/#1B3468 royal periwinkle-cobalt halo)
 * 2. HUMAN_KILLING (Demon/Abyssal Black: #05030A void core, #697BC1/#8072D1/#DDE2FF crackling cold indigo-violet inner sparks, #B7EBF9 luminous ice-cyan outer rim, #274F85 deep cobalt-teal aura)
 */
public enum ZoltraakColorTheme {
    DEMON_SLAYING(
            // Layer 1 Core (Pure White #FFFFFF)
            255, 255, 255, 255,
            // Layer 2 Inner Rim (Luminous Ice-Cyan #B7EBF9)
            183, 235, 249, 245,
            // Layer 3 Outer Glow (Deep Royal Ultramarine #26368B)
            38, 54, 139, 215,
            // Spiral 1 (Ice-Cyan #B7EBF9)
            183, 235, 249, 240,
            // Spiral 2 (Royal Periwinkle-Cobalt #4762C9)
            71, 98, 201, 215,
            // Horizontal lens flare (Glacial Ice #D4F7FF)
            212, 247, 255, 255,
            // Radial starburst (Crisp Ice-White #F4F8FB)
            244, 248, 251, 255,
            // Shockwave halo ring (Luminous Ice-Cyan #B7EBF9)
            183, 235, 249, 240,
            // Electric arcs and sparks (Periwinkle-Ice #75A8F1)
            117, 168, 241, 240,
            // Muzzle flash (Crisp White #F8FAFC)
            248, 250, 252, 255,
            // Charge core (Luminous Ice-Cyan #B7EBF9)
            183, 235, 249, 210,
            // Disk ring tint (RGB)
            255, 255, 255
    ),
    HUMAN_KILLING(
            // Layer 1 Core (Void Black #05030A - Normal Blend)
            5, 3, 10, 255,
            // Layer 2 Inner Crackling Rim (Cold Indigo-Violet #8072D1)
            128, 114, 209, 240,
            // Layer 3 Outer Halo (Deep Cobalt-Teal #274F85)
            39, 79, 133, 165,
            // Spiral 1 (Periwinkle-Cobalt #697BC1)
            105, 123, 193, 240,
            // Spiral 2 (Cold Indigo-Violet #8072D1)
            128, 114, 209, 220,
            // Horizontal lens flare (Luminous Ice-Cyan #B7EBF9)
            183, 235, 249, 255,
            // Radial starburst (Electric White-Lavender #DDE2FF)
            221, 226, 255, 255,
            // Shockwave halo ring (Luminous Ice-Cyan #B7EBF9)
            183, 235, 249, 235,
            // Electric arcs and sparks (Periwinkle-Cobalt #697BC1)
            105, 123, 193, 235,
            // Muzzle flash (Luminous Ice-Cyan #B7EBF9)
            183, 235, 249, 255,
            // Charge core (Void Black #05030A)
            5, 3, 10, 250,
            // Disk ring tint (neutral white)
            255, 255, 255
    );

    // RGB + A components
    public final int coreR, coreG, coreB, coreA;
    public final int sheathR, sheathG, sheathB, sheathA;
    public final int haloR, haloG, haloB, haloA;
    public final int spiral1R, spiral1G, spiral1B, spiral1A;
    public final int spiral2R, spiral2G, spiral2B, spiral2A;
    public final int bladeR, bladeG, bladeB, bladeA;
    public final int starR, starG, starB, starA;
    public final int shockR, shockG, shockB, shockA;
    public final int arcR, arcG, arcB, arcA;
    public final int muzzleR, muzzleG, muzzleB, muzzleA;
    public final int absorbR, absorbG, absorbB, absorbA;
    public final int ringR, ringG, ringB;

    ZoltraakColorTheme(
            int coreR, int coreG, int coreB, int coreA,
            int sheathR, int sheathG, int sheathB, int sheathA,
            int haloR, int haloG, int haloB, int haloA,
            int spiral1R, int spiral1G, int spiral1B, int spiral1A,
            int spiral2R, int spiral2G, int spiral2B, int spiral2A,
            int bladeR, int bladeG, int bladeB, int bladeA,
            int starR, int starG, int starB, int starA,
            int shockR, int shockG, int shockB, int shockA,
            int arcR, int arcG, int arcB, int arcA,
            int muzzleR, int muzzleG, int muzzleB, int muzzleA,
            int absorbR, int absorbG, int absorbB, int absorbA,
            int ringR, int ringG, int ringB
    ) {
        this.coreR = coreR; this.coreG = coreG; this.coreB = coreB; this.coreA = coreA;
        this.sheathR = sheathR; this.sheathG = sheathG; this.sheathB = sheathB; this.sheathA = sheathA;
        this.haloR = haloR; this.haloG = haloG; this.haloB = haloB; this.haloA = haloA;
        this.spiral1R = spiral1R; this.spiral1G = spiral1G; this.spiral1B = spiral1B; this.spiral1A = spiral1A;
        this.spiral2R = spiral2R; this.spiral2G = spiral2G; this.spiral2B = spiral2B; this.spiral2A = spiral2A;
        this.bladeR = bladeR; this.bladeG = bladeG; this.bladeB = bladeB; this.bladeA = bladeA;
        this.starR = starR; this.starG = starG; this.starB = starB; this.starA = starA;
        this.shockR = shockR; this.shockG = shockG; this.shockB = shockB; this.shockA = shockA;
        this.arcR = arcR; this.arcG = arcG; this.arcB = arcB; this.arcA = arcA;
        this.muzzleR = muzzleR; this.muzzleG = muzzleG; this.muzzleB = muzzleB; this.muzzleA = muzzleA;
        this.absorbR = absorbR; this.absorbG = absorbG; this.absorbB = absorbB; this.absorbA = absorbA;
        this.ringR = ringR; this.ringG = ringG; this.ringB = ringB;
    }

    public static ZoltraakColorTheme fromId(int id) {
        return id == 1 ? HUMAN_KILLING : DEMON_SLAYING;
    }
}
