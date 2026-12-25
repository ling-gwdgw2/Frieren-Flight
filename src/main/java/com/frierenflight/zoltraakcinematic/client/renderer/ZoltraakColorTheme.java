// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

/**
 * Measured Studio MADHOUSE Frieren Ep. 3 anime color palettes for Zoltraak spells:
 * 1. DEMON_SLAYING (Human/Pure White: #FFFFFF core, #ACC8E6/#6376C5 periwinkle rim, #414CA5/#313984 deep royal ultramarine-indigo aura)
 * 2. HUMAN_KILLING (Demon/Abyssal Black: #050208 void core, #8A2BE2->#C86DD7 electric violet rim, #2E0854->#5C164E deep indigo/magenta aura)
 */
public enum ZoltraakColorTheme {
    DEMON_SLAYING(
            // Layer 1 Core (Pure White #FFFFFF)
            255, 255, 255, 255,
            // Layer 2 Inner Rim (Royal Periwinkle-Cobalt #6376C5)
            99, 118, 197, 240,
            // Layer 3 Outer Glow (Deep Royal Ultramarine-Indigo #313984)
            49, 57, 132, 215,
            // Spiral 1 (Ice Periwinkle #ACC8E6)
            172, 200, 230, 240,
            // Spiral 2 (Ultramarine #414CA5)
            65, 76, 165, 210,
            // Horizontal lens flare (Ice Periwinkle #C8DBE9)
            200, 219, 233, 255,
            // Radial starburst (Crisp Ice-White #F4F8FB)
            244, 248, 251, 255,
            // Shockwave halo ring (Electric Sky-Cyan #3DC3F5)
            61, 195, 245, 240,
            // Electric arcs and sparks (Periwinkle-Ice #809ED2)
            128, 158, 210, 240,
            // Muzzle flash (Crisp White #F8FAFC)
            248, 250, 252, 255,
            // Charge core (Electric Sky-Cyan #3DC3F5)
            61, 195, 245, 200,
            // Disk ring tint (RGB)
            255, 255, 255
    ),
    HUMAN_KILLING(
            // Layer 1 Core (Void Black #050208 - Normal Blend)
            5, 2, 8, 255,
            // Layer 2 Inner Rim (Electric Violet #8A2BE2)
            138, 43, 226, 240,
            // Layer 3 Outer Glow (Deep Indigo #2E0854)
            46, 8, 84, 140,
            // Spiral 1 (Electric Violet #8A2BE2)
            138, 43, 226, 240,
            // Spiral 2 (Deep Magenta #5C164E)
            92, 22, 78, 210,
            // Horizontal lens flare (Orchid Violet #C86DD7)
            200, 109, 215, 255,
            // Radial starburst (Bright Violet #E0A3FF)
            224, 163, 255, 255,
            // Shockwave halo ring (Electric Violet #8A2BE2)
            138, 43, 226, 230,
            // Electric arcs and sparks (Crimson-Magenta #99004D)
            153, 0, 77, 235,
            // Muzzle flash (Orchid Violet #C86DD7)
            200, 109, 215, 255,
            // Charge core (Void Black #050208)
            5, 2, 8, 250,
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
